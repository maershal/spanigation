package io.github.maershal.spanigation.data.library

import android.database.sqlite.SQLiteException
import android.util.JsonReader
import android.util.Log
import androidx.room.withTransaction
import io.github.maershal.spanigation.data.db.BatchOrigin
import io.github.maershal.spanigation.data.db.ImportBatchEntity
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.domain.content.ContentPackReader
import io.github.maershal.spanigation.domain.content.KnownContent
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.content.PackValidator
import io.github.maershal.spanigation.domain.content.ValidPack
import io.github.maershal.spanigation.domain.library.BundledPacks
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.library.PackJoiner
import io.github.maershal.spanigation.domain.library.PackRelease
import io.github.maershal.spanigation.domain.library.StarterDeckState
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.time.Clock
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Stores the bundled deck once. Later starts change nothing, even if a newer app bundles other content: an approved
 * release is then only offered in [availableUpdates], for the preview and conflict rules of the importer.
 *
 * A library that is still empty also gets the packs of [library], together with the deck or not at all. An installation
 * that already has something keeps what the owner chose to import: the packs it lacks are only offered too.
 *
 * [trustOf] decides about the exact text that was bundled; null means it is not approved for this build.
 * [load] and [lookForUpdates] read and parse on the calling thread, so call them off the main thread.
 */
class StarterDeckLoader(
    private val database: SpanigationDatabase,
    private val reader: ContentPackReader,
    private val clock: Clock,
    private val trustOf: (PackRelease) -> ContentTrust?,
    private val openDeck: () -> InputStream,
    private val library: List<PackRelease> = emptyList(),
    private val openPack: (PackRelease) -> InputStream = { throw IOException("No packs") },
) : BundledPacks {
    private class BundledDeck(val text: String, val pack: ValidPack) {
        val release = PackRelease(pack.content.id, contentHash(text))
    }

    private val inserter = ContentInserter(database)
    private val approved = MutableStateFlow<List<PackRelease>>(emptyList())

    /** By ID of the draft. The text of a draft never changes, so it is read only once. */
    private val draftHashes = ConcurrentHashMap<String, String>()

    private val titles = ConcurrentHashMap<PackRelease, String>()

    // Only names and hashes are kept: the texts together take several megabytes.
    @OptIn(ExperimentalCoroutinesApi::class)
    override val availableUpdates: Flow<List<PackRelease>> = approved.flatMapLatest { releases ->
        if (releases.isEmpty()) {
            flowOf(emptyList())
        } else {
            // One flow for both tables: an approval changes them together and must not be seen half done.
            database.invalidationTracker.createFlow("import_batches", "drafts").map { missing(releases) }
        }
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    private suspend fun missing(releases: List<PackRelease>): List<PackRelease> {
        val (inForce, drafts) = database.withTransaction {
            if (!database.contentInsertDao().hasAnyPack()) return@withTransaction null
            database.draftDao().run { releasesInForce() to unapproved(releases.map { it.packId }) }
        } ?: return emptyList()
        val decided = drafts.map { draft ->
            val hash = draftHashes[draft.id]
                ?: contentHash(database.draftDao().content(draft.id)).also { draftHashes[draft.id] = it }
            PackRelease(draft.packId, hash)
        }
        return releases - inForce.toSet() - decided.toSet()
    }

    override suspend fun read(release: PackRelease): String = withContext(Dispatchers.IO) {
        val text = readText { open(release) }
        if (contentHash(text) != release.contentHash) throw IOException("Not the approved release")
        text
    }

    override suspend fun titlePl(release: PackRelease): String? = titles[release] ?: withContext(Dispatchers.IO) {
        try {
            open(release).use { titleIn(it) }?.also { titles[release] = it }
        } catch (_: IOException) {
            null
        } catch (_: IllegalStateException) {
            // The reader reports a value of another type this way.
            null
        }
    }

    /** Stops at the title, which stands near the start, so the megabytes after it are not read. */
    private fun titleIn(pack: InputStream): String? {
        val json = JsonReader(pack.reader())
        json.beginObject()
        while (json.hasNext()) {
            if (json.nextName() == "titlePl") return json.nextString()
            json.skipValue()
        }
        return null
    }

    private fun open(release: PackRelease) = if (release.packId == PACK_ID) openDeck() else openPack(release)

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
     * Fills [availableUpdates] and stores nothing. Call it after [load], which does not wait for it: neither reading the
     * bundled file nor trouble with it may hold up learning from the library that is already there.
     */
    fun lookForUpdates() {
        val deck = try {
            (read() as? PackResult.Accepted)?.value?.release
        } catch (e: IOException) {
            failed(e)
            null
        }
        // A trial build does not offer an unapproved release: approving an import would mark it as approved.
        approved.value = listOfNotNull(deck?.takeIf { trustOf(it) == ContentTrust.APPROVED }) + library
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
        val text = readText(open)
        return when (val parsed = reader.read(text)) {
            is PackResult.Accepted -> when (val pack = PackValidator.validate(parsed.value, known)) {
                is PackResult.Accepted -> PackResult.Accepted(BundledDeck(text, pack.value))
                is PackResult.Rejected -> pack
            }
            is PackResult.Rejected -> parsed
        }
    }

    /** One spelling of line endings, so that a pack is recognised in a build made elsewhere. */
    private fun readText(open: () -> InputStream): String =
        open().use { it.readBytes() }.decodeToString(throwOnInvalidSequence = true).withLfEndings()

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
