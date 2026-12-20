package io.github.maershal.spanigation.data.library

import android.database.sqlite.SQLiteException
import android.util.Log
import io.github.maershal.spanigation.data.db.BatchOrigin
import io.github.maershal.spanigation.data.db.ImportBatchEntity
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.domain.content.ContentPackReader
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.content.PackValidator
import io.github.maershal.spanigation.domain.content.ValidPack
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.library.StarterDeckState
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.time.Clock

/**
 * Stores the bundled deck once. Later starts change nothing, even if a newer app bundles other content:
 * such differences need the preview and conflict rules of the importer.
 *
 * Reads and parses on the calling thread, so call it off the main thread.
 */
class StarterDeckLoader(
    private val database: SpanigationDatabase,
    private val reader: ContentPackReader,
    private val clock: Clock,
    private val openDeck: () -> InputStream,
) {
    private val inserter = ContentInserter(database)

    /** Null [trust] means the deck has not been approved for this build. */
    suspend fun load(trust: ContentTrust?): StarterDeckState {
        if (trust == null) return StarterDeckState.AwaitingApproval
        return try {
            if (database.contentInsertDao().hasBundledPack(PACK_ID)) {
                StarterDeckState.Ready(loadedNow = false)
            } else {
                readAndStore(trust)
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

    private suspend fun readAndStore(trust: ContentTrust): StarterDeckState {
        val text = openDeck().use { it.readBytes() }.decodeToString(throwOnInvalidSequence = true)
        val pack = when (val result = check(text)) {
            is PackResult.Accepted -> result.value
            is PackResult.Rejected -> return StarterDeckState.Failed(result.issues)
        }
        val batch = ImportBatchEntity(
            packId = pack.content.id,
            titlePl = pack.content.titlePl,
            source = pack.content.source,
            origin = BatchOrigin.BUNDLED,
            trust = trust,
            contentHash = contentHash(text),
            draftId = null,
            createdAt = clock.millis(),
        )
        return StarterDeckState.Ready(loadedNow = inserter.insertBundledOnce(pack, batch))
    }

    /** The bundled deck must be complete by itself, so nothing is looked up in the library. */
    private fun check(text: String): PackResult<ValidPack> = when (val parsed = reader.read(text)) {
        is PackResult.Accepted -> PackValidator.validate(parsed.value)
        is PackResult.Rejected -> parsed
    }

    private fun failed(cause: Exception): StarterDeckState {
        // The type alone: messages may quote content.
        Log.e("StarterDeck", "Not loaded: ${cause.javaClass.simpleName}")
        return StarterDeckState.Failed()
    }

    companion object {
        const val PACK_ID = "talia-startowa-01"
        const val ASSET_PATH = "packs/talia-startowa-01.json"

        /** Approved by the owner after a clean spanish-checker report. Repeat the check when the deck changes. */
        const val LANGUAGE_APPROVED = true
    }
}

/** Git may check the same file out with different line endings, so they do not count. */
internal fun contentHash(text: String): String =
    MessageDigest.getInstance("SHA-256").digest(text.replace("\r\n", "\n").encodeToByteArray())
        .joinToString("") { "%02x".format(it) }
