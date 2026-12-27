package io.github.maershal.spanigation.data.backup

import android.util.Log
import androidx.room.withTransaction
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.data.learning.rebuildOldStates
import io.github.maershal.spanigation.domain.AppInfo
import io.github.maershal.spanigation.domain.backup.BackupCounts
import io.github.maershal.spanigation.domain.backup.BackupHeader
import io.github.maershal.spanigation.domain.backup.BackupResult
import io.github.maershal.spanigation.domain.backup.PersonalBackup
import io.github.maershal.spanigation.domain.backup.SettingsSnapshot
import io.github.maershal.spanigation.domain.learning.AnswerGrader
import io.github.maershal.spanigation.domain.learning.DraftKeeper
import io.github.maershal.spanigation.domain.learning.ReviewSchedule
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.time.Clock
import java.time.Duration
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * [folder] is private and may hold files of other owners, so only names that start with [EXPORT] are touched here.
 * Nothing about the data, the name of the file or its address may ever be logged.
 */
class RoomPersonalBackup(
    private val database: SpanigationDatabase,
    private val settings: SettingsSnapshot,
    private val guideProgress: SettingsSnapshot,
    private val drafts: List<DraftKeeper>,
    private val documents: BackupDocuments,
    private val folder: File,
    private val appInfo: AppInfo,
    private val clock: Clock,
    private val zone: () -> ZoneId,
) : PersonalBackup {
    /** Has this name only once it is complete and checked, so that finding it after a restart is enough. */
    private val prepared = folder.resolve("${EXPORT}pending.jsonl")
    private val unchecked = folder.resolve("${EXPORT}pending.tmp")

    /** What a cancelled call still has to clean up must not touch the file of the next one. */
    private val working = Mutex()

    /** Known since [prepare]; null after a restart. */
    private var preparedCounts: BackupCounts? = null

    override suspend fun prepare(): BackupResult = working.withLock {
        withContext(Dispatchers.IO) {
            var isReady = false
            try {
                if (!drafts.map { it.save() }.all { it }) return@withContext BackupResult.DraftSaveFailed
                deleteExports()
                check(folder.isDirectory || folder.mkdirs()) { "No folder" }
                unchecked.outputStream().use { writeImage(it) }
                val counts = checkedCounts(unchecked)
                check(unchecked.renameTo(prepared)) { "Not renamed" }
                preparedCounts = counts
                isReady = true
                BackupResult.Prepared("spanigation-kopia-${clock.instant().atZone(zone()).toLocalDate()}.jsonl")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed(e)
            } finally {
                if (!isReady) deleteExports()
            }
        }
    }

    override suspend fun save(address: String, onPartialFile: () -> Unit): BackupResult {
        var isSaved = false
        val document = Target(address)
        try {
            val result = working.withLock {
                try {
                    withContext(Dispatchers.IO) { copy(document) }
                } finally {
                    withContext(NonCancellable + Dispatchers.IO) { deleteExports() }
                }
            }
            isSaved = result is BackupResult.Saved
            return result
        } finally {
            if (!isSaved) withContext(NonCancellable + Dispatchers.IO) { if (!document.delete()) onPartialFile() }
        }
    }

    override suspend fun discard() = working.withLock {
        withContext(NonCancellable + Dispatchers.IO) { deleteExports() }
    }

    /** Clears what a killed process has left. */
    suspend fun deleteOld() = working.withLock {
        withContext(Dispatchers.IO) {
            val limit = clock.millis() - KEPT.toMillis()
            folder.listFiles().orEmpty().filter { it.lastModified() < limit }.forEach { it.delete() }
        }
    }

    /** One transaction holds back every other write, so records and preferences show the same moment. */
    private suspend fun writeImage(output: OutputStream) = database.withTransaction {
        database.rebuildOldStates()
        val writer = BackupWriter(output)
        writer.header(
            BackupHeader(
                createdAt = clock.instant().truncatedTo(ChronoUnit.SECONDS),
                appVersion = appInfo.versionName,
                isTrial = appInfo.isTrialBuild,
                databaseVersion = SpanigationDatabase.VERSION,
                gradingVersion = AnswerGrader.VERSION,
                scheduleVersion = ReviewSchedule.VERSION,
            ),
        )
        writer.preferences(BackupKind.SETTINGS, settings.snapshot())
        writer.preferences(BackupKind.GUIDE_PROGRESS, guideProgress.snapshot())
        val context = coroutineContext
        val db = database.openHelper.writableDatabase
        db.writeTables(writer, onRow = context::ensureActive)
        db.checkCounts(writer.end())
    }

    private suspend fun checkedCounts(file: File): BackupCounts {
        val context = coroutineContext
        return when (val reading = file.inputStream().use { BackupReader().read(it) { context.ensureActive() } }) {
            is BackupReading.Valid -> reading.counts
            is BackupReading.Damaged -> error("The private file is damaged: ${reading.problem}")
        }
    }

    private suspend fun copy(document: Target): BackupResult = try {
        val counts = preparedCounts ?: checkedCounts(prepared)
        val sent = document.write(prepared)
        val received = try {
            document.read()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed(e)
            null
        }
        if (received == sent) BackupResult.Saved(sent.bytes, counts) else BackupResult.Unchecked
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        failed(e)
    }

    private fun deleteExports() {
        preparedCounts = null
        folder.listFiles().orEmpty().filter { it.name.startsWith(EXPORT) }.forEach { it.delete() }
    }

    private fun failed(cause: Exception): BackupResult {
        // The type alone: messages may quote content, names and addresses.
        Log.e("PersonalBackup", "Failed: ${cause.javaClass.simpleName}")
        return BackupResult.Failed
    }

    private data class Content(val bytes: Long, val hash: String)

    /** The picked document. It may be an older copy that the user wants to replace. */
    private inner class Target(private val address: String) {
        private var isTouched = false

        suspend fun write(source: File): Content = source.inputStream().use { input ->
            useCancellably({ isTouched = true; documents.write(address, it) }) { output ->
                input.pass(output).also { output.flush() }
            }
        }

        suspend fun read(): Content = useCancellably({ documents.read(address, it) }) { it.pass(null) }

        /**
         * Returns false when an incomplete document may be left. One that was not written to yet is deleted only when
         * it is empty, as the picker makes it: otherwise it is an older file, still whole.
         */
        suspend fun delete(): Boolean = try {
            val hasOldContent = !isTouched && useCancellably({ documents.read(address, it) }) { it.read() >= 0 }
            hasOldContent || documents.delete(address)
        } catch (_: Exception) {
            false
        }
    }

    /** Reads to the end and copies to [output], if there is any. */
    private suspend fun InputStream.pass(output: OutputStream?): Content {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER)
        var bytes = 0L
        while (true) {
            coroutineContext.ensureActive()
            val count = read(buffer)
            if (count < 0) return Content(bytes, digest.digest().toHex())
            output?.write(buffer, 0, count)
            digest.update(buffer, 0, count)
            bytes += count
        }
    }

    companion object {
        const val EXPORT = "export-"
        private val KEPT = Duration.ofHours(24)
        private const val BUFFER = 64 * 1024
    }
}
