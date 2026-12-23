package io.github.maershal.spanigation.data.library

import android.database.sqlite.SQLiteException
import android.util.Log
import io.github.maershal.spanigation.data.db.BatchOrigin
import io.github.maershal.spanigation.data.db.ImportBatchEntity
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.domain.content.ContentPackReader
import io.github.maershal.spanigation.domain.content.KnownContent
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.content.PackValidator
import io.github.maershal.spanigation.domain.content.ValidPack
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.library.PackJoiner
import io.github.maershal.spanigation.domain.library.PackRelease
import io.github.maershal.spanigation.domain.library.StarterDeckState
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Stores the bundled deck once. Later starts change nothing, even if a newer app bundles other content: an approved
 * release is then only offered as [update], for the preview and conflict rules of the importer.
 *
 * A library that is still empty also gets the packs of [library], together with the deck or not at all. An installation
 * that already has something keeps what the owner chose to import, so it never gets them by itself.
 *
 * [trustOf] decides about the exact text that was bundled; null means it is not approved for this build.
 * Reads and parses on the calling thread, so call it off the main thread.
 */
class StarterDeckLoader(
    private val database: SpanigationDatabase,
    private val reader: ContentPackReader,
    private val clock: Clock,
    private val trustOf: (PackRelease) -> ContentTrust?,
    private val openDeck: () -> InputStream,
    private val library: List<PackRelease> = emptyList(),
    private val openPack: (PackRelease) -> InputStream = { throw IOException("No packs") },
) {
    private class BundledDeck(val text: String, val pack: ValidPack) {
        val release = PackRelease(pack.content.id, contentHash(text))
    }

    private val inserter = ContentInserter(database)
    private val approved = MutableStateFlow<BundledDeck?>(null)

    /**
     * The text of an approved release that an earlier one in the library could be updated to, or null. It is not
     * offered while its draft waits for a decision, after the draft was rejected, or once it was approved here and
     * not undone.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val update: Flow<String?> = approved.flatMapLatest { deck ->
        if (deck == null) {
            flowOf(null)
        } else {
            database.draftDao().canBeOffered(deck.release.packId, deck.release.contentHash, deck.text)
                .map { canBeOffered -> deck.text.takeIf { canBeOffered } }
        }
    }

    suspend fun load(): StarterDeckState {
        return try {
            if (database.contentInsertDao().hasBundledPack(PACK_ID)) {
                StarterDeckState.Ready(loadedNow = false)
            } else {
                readAndStore()
            }
        } catch (e: IOException) {
            failed(e)
        } catch (e: SQLiteException) {
            failed(e)
        } catch (e: IllegalStateException) {
            // Room reports a file with an unknown schema version this way.
            failed(e)
        }
    }

    /**
     * Fills [update] and stores nothing. Call it after [load], which does not wait for it: neither reading the
     * bundled file nor trouble with it may hold up learning from the library that is already there.
     */
    fun lookForUpdate() {
        val deck = try {
            (read() as? PackResult.Accepted)?.value
        } catch (e: IOException) {
            failed(e)
            null
        }
        // A trial build does not offer an unapproved release: approving an import would mark it as approved.
        approved.value = deck?.takeIf { trustOf(it.release) == ContentTrust.APPROVED }
    }

    private suspend fun readAndStore(): StarterDeckState {
        val deck = when (val result = read()) {
            is PackResult.Accepted -> result.value
            is PackResult.Rejected -> return StarterDeckState.Failed(result.issues)
        }
        val trust = trustOf(deck.release) ?: return StarterDeckState.AwaitingApproval
        val pack = deck.pack
        val isLoadedNow = inserter.insertBundledOnce(pack, deck.batch(trust)) { insertLibrary(after = pack) }
        return StarterDeckState.Ready(isLoadedNow)
    }

    /** One pack at a time, because all of them together would take a lot of memory. */
    private suspend fun insertLibrary(after: ValidPack) {
        val joiner = PackJoiner().apply { add(after.content) }
        for (release in library) {
            val pack = when (val result = read(joiner.known) { openPack(release) }) {
                is PackResult.Accepted -> result.value
                is PackResult.Rejected -> error("${release.packId} is broken")
            }
            check(pack.release == release) { "${release.packId} is not the approved release" }
            inserter.insert(joiner.add(pack.pack.content), pack.batch(ContentTrust.APPROVED))
        }
    }

    private fun BundledDeck.batch(trust: ContentTrust) = ImportBatchEntity(
        packId = release.packId,
        titlePl = pack.content.titlePl,
        source = pack.content.source,
        origin = BatchOrigin.BUNDLED,
        trust = trust,
        contentHash = release.contentHash,
        draftId = null,
        createdAt = clock.millis(),
    )

    /** The bundled deck must be complete by itself, so nothing is looked up in the library. */
    private fun read(
        known: KnownContent = KnownContent.Empty,
        open: () -> InputStream = openDeck,
    ): PackResult<BundledDeck> {
        // One spelling of line endings, so that a rejected draft is recognised in a build made elsewhere.
        val text = open().use { it.readBytes() }.decodeToString(throwOnInvalidSequence = true).withLfEndings()
        return when (val parsed = reader.read(text)) {
            is PackResult.Accepted -> when (val pack = PackValidator.validate(parsed.value, known)) {
                is PackResult.Accepted -> PackResult.Accepted(BundledDeck(text, pack.value))
                is PackResult.Rejected -> pack
            }
            is PackResult.Rejected -> parsed
        }
    }

    private fun failed(cause: Exception): StarterDeckState {
        // The type alone: messages may quote content.
        Log.e("StarterDeck", "Not loaded: ${cause.javaClass.simpleName}")
        return StarterDeckState.Failed()
    }

    companion object {
        const val PACK_ID = "talia-startowa-01"
        const val ASSET_PATH = "packs/talia-startowa-01.json"

        fun assetPath(release: PackRelease) = "packs/${release.packId}.json"
    }
}

/** Git may check the same file out with different line endings, so they do not count. */
internal fun contentHash(text: String): String =
    MessageDigest.getInstance("SHA-256").digest(text.withLfEndings().encodeToByteArray())
        .joinToString("") { "%02x".format(it) }

private fun String.withLfEndings() = replace("\r\n", "\n")
