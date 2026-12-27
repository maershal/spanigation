package io.github.maershal.spanigation.data.backup

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabaseLockedException
import android.database.sqlite.SQLiteDiskIOException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import android.util.Log
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.room.withTransaction
import io.github.maershal.spanigation.data.db.PendingRestoreEntity
import io.github.maershal.spanigation.data.db.RestoreCountsRow
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.data.settings.DataStoreSettingsRepository
import io.github.maershal.spanigation.domain.backup.BackupHeader
import io.github.maershal.spanigation.domain.backup.BackupProblem
import io.github.maershal.spanigation.domain.backup.PersonalRestore
import io.github.maershal.spanigation.domain.backup.RestoreCheck
import io.github.maershal.spanigation.domain.backup.RestoreCounts
import io.github.maershal.spanigation.domain.backup.RestorePreview
import io.github.maershal.spanigation.domain.backup.RestoreProblem
import io.github.maershal.spanigation.domain.backup.RestoreResult
import io.github.maershal.spanigation.domain.backup.SettingsSnapshot
import io.github.maershal.spanigation.domain.backup.StoredPreference
import io.github.maershal.spanigation.domain.learning.DraftKeeper
import io.github.maershal.spanigation.domain.learning.ReviewSchedule
import java.io.File
import java.io.IOException
import java.time.Clock
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The document is copied to [folder] first and never read again, so what replaces the data is exactly what was checked.
 * The check loads that copy into a database of its own, [ASIDE], by the same code as the real replacement.
 * Nothing about the data, the name of the file or its address may ever be logged.
 */
class RoomPersonalRestore(
    private val context: Context,
    private val database: SpanigationDatabase,
    private val databaseName: String,
    private val settings: SettingsSnapshot,
    private val guideProgress: SettingsSnapshot,
    private val drafts: List<DraftKeeper>,
    private val pending: PendingRestore,
    private val documents: BackupDocuments,
    private val folder: File,
    private val isTrialBuild: Boolean,
    private val clock: Clock,
    /** For the replacement, which has to finish even when the screen is gone. */
    private val scope: CoroutineScope,
) : PersonalRestore {
    private val copy = folder.resolve("restore-input.jsonl")
    private val working = Mutex()

    /** Whether the present database can be opened. Null until a [copy] is accepted. */
    private var isDatabaseReadable: Boolean? = null

    private class Contents(
        val header: BackupHeader,
        val settings: Map<String, StoredPreference>,
        val guideProgress: Map<String, StoredPreference>,
    )

    private class RefusedException(val problem: RestoreProblem) : Exception(problem.name)

    override suspend fun check(address: String?): RestoreCheck = working.withLock {
        withContext(Dispatchers.IO) {
            isDatabaseReadable = null
            try {
                if (address != null) copyFrom(address)
                val (contents, after) = loadAside()
                val now = presentCounts()
                isDatabaseReadable = now != null
                val header = contents.header
                RestoreCheck.Accepted(RestorePreview(header.createdAt, header.appVersion, header.isTrial, now, after))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed(e)
                RestoreCheck.Refused(e.toProblem())
            } finally {
                withContext(NonCancellable) {
                    context.deleteDatabase(ASIDE)
                    if (isDatabaseReadable == null) copy.delete()
                }
            }
        }
    }

    override suspend fun replace(): RestoreResult = scope.async {
        working.withLock {
            withContext(Dispatchers.IO) {
                try {
                    when (isDatabaseReadable) {
                        null -> RestoreResult.FAILED
                        true -> replaceTables()
                        false -> replaceFile()
                    }
                } finally {
                    forget()
                }
            }
        }
    }.await()

    override suspend fun discard() = working.withLock { withContext(NonCancellable + Dispatchers.IO) { forget() } }

    /** Clears what a killed process has left. */
    suspend fun deleteOld() = working.withLock {
        withContext(Dispatchers.IO) { context.deleteDatabase(ASIDE) }
        Unit
    }

    private fun forget() {
        isDatabaseReadable = null
        copy.delete()
    }

    private suspend fun copyFrom(address: String) {
        if (!folder.isDirectory && !folder.mkdirs()) throw IOException("No folder")
        useCancellably({ documents.read(address, it) }) { input ->
            copy.outputStream().use { output ->
                val buffer = ByteArray(BUFFER)
                var bytes = 0L
                while (true) {
                    coroutineContext.ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    bytes += count
                    if (bytes > MAX_BYTES) throw RefusedException(RestoreProblem.DAMAGED)
                    if (folder.usableSpace < KEPT_FREE) throw IOException("No room")
                    output.write(buffer, 0, count)
                }
            }
        }
    }

    /**
     * The file is read once, so its rows are here before its end tells whether it is whole and unchanged. That is safe,
     * because this database is thrown away.
     */
    private suspend fun loadAside(): Pair<Contents, RestoreCounts> {
        // The rows are written twice: to the log of the transaction and then to the database.
        if (folder.usableSpace < 2 * copy.length() + KEPT_FREE) throw IOException("No room")
        context.deleteDatabase(ASIDE)
        val aside = SpanigationDatabase.open(context, ASIDE)
        try {
            val db = aside.openHelper.writableDatabase
            // The loader compares all relations at the end anyway. Doing it also for every row only takes time.
            db.setForeignKeyConstraintsEnabled(false)
            val contents = aside.load(onRow = ::checkRow)
            checkConsistency(db, aside.learningDao())
            if (!isTrialBuild && hasActiveExamples(db)) throw RefusedException(RestoreProblem.EXAMPLE)
            return contents to aside.restoreDao().counts().toDomain(contents.guideProgress)
        } finally {
            aside.close()
        }
    }

    /**
     * Replaces every table in one transaction, together with whatever [alsoWrite] adds. Nothing stays when the file
     * turns out to be incomplete, changed or contradictory.
     */
    private suspend fun SpanigationDatabase.load(
        onRow: (String, Map<String, Any?>) -> Unit = { _, _ -> },
        alsoWrite: suspend (Contents) -> Unit = {},
    ): Contents = withTransaction {
        val contents = RowLoader(openHelper.writableDatabase).use { loader ->
            var settings = emptyMap<String, StoredPreference>()
            // A backup from before this record says nothing about guides, and then none is read.
            var guideProgress = emptyMap<String, StoredPreference>()
            val reading = read(
                onHeader = {
                    val isNewer = it.databaseVersion > SpanigationDatabase.VERSION || it.scheduleVersion > ReviewSchedule.VERSION
                    if (isNewer) throw RefusedException(RestoreProblem.NEWER)
                    if (it.databaseVersion < 1 || it.scheduleVersion < 1) throw UnfitBackupException("Impossible version")
                    loader.start(isOfThisVersion = it.databaseVersion == SpanigationDatabase.VERSION)
                },
                onRecord = {
                    when (it) {
                        is BackupRecord.Settings -> settings = it.values
                        is BackupRecord.GuideProgress -> guideProgress = it.values
                        is BackupRecord.Row -> {
                            onRow(it.table, it.values)
                            loader.insert(it.table, it.values)
                        }
                    }
                },
            )
            checkPreferences(settings, guideProgress)
            loader.finish(reading.counts.perKind.keys - BackupKind.SETTINGS - BackupKind.GUIDE_PROGRESS)
            Contents(reading.header, settings, guideProgress)
        }
        if (contents.header.hasOldStates()) replaceStates(learningDao())
        alsoWrite(contents)
        contents
    }

    private fun BackupHeader.hasOldStates() =
        databaseVersion < FIRST_WITH_MEMORY || scheduleVersion < ReviewSchedule.VERSION

    private suspend fun read(onHeader: (BackupHeader) -> Unit, onRecord: (BackupRecord) -> Unit): BackupReading.Valid {
        val context = coroutineContext
        val reading = copy.inputStream().use { input ->
            BackupReader().read(input, onHeader) {
                context.ensureActive()
                onRecord(it)
            }
        }
        return when (reading) {
            is BackupReading.Valid -> reading
            is BackupReading.Damaged -> throw RefusedException(
                if (reading.problem == BackupProblem.UNSUPPORTED_VERSION) RestoreProblem.NEWER else RestoreProblem.DAMAGED,
            )
        }
    }

    private suspend fun SpanigationDatabase.loadWithPreferences() = load { contents ->
        restoreDao().insert(
            PendingRestoreEntity(PENDING_ID, preferencesJson(contents.settings), preferencesJson(contents.guideProgress)),
        )
    }

    private suspend fun replaceTables(): RestoreResult {
        // Only so that no write is on its way. Whether it succeeds does not matter: the text is about to be replaced.
        drafts.forEach { it.save() }
        try {
            database.loadWithPreferences()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed(e)
            return RestoreResult.FAILED
        }
        drafts.forEach { it.forgetOthers(null) }
        // A transaction does this by itself; asking again costs nothing and does not depend on how rows were written.
        database.invalidationTracker.refreshAsync()
        return if (pending.finish()) RestoreResult.DONE else RestoreResult.UNFINISHED
    }

    /** The preferences follow at the next start, from the row that waits in the new file. */
    private suspend fun replaceFile(): RestoreResult {
        val files = DatabaseFiles(context, databaseName)
        try {
            context.deleteDatabase(files.newName)
            val restored = SpanigationDatabase.open(context, files.newName)
            try {
                restored.loadWithPreferences()
            } finally {
                restored.close()
            }
        } catch (e: Exception) {
            context.deleteDatabase(files.newName)
            if (e is CancellationException) throw e
            failed(e)
            return RestoreResult.FAILED
        }
        database.close()
        return try {
            files.swap(folder = clock.millis().toString())
            RestoreResult.RESTART_NEEDED
        } catch (e: IOException) {
            context.deleteDatabase(files.newName)
            failed(e)
            RestoreResult.FAILED_RESTART_NEEDED
        }
    }

    /** Null when the database cannot be opened. Trouble that may pass is a failure instead: nothing may be put aside for it. */
    private suspend fun presentCounts(): RestoreCounts? {
        val guides = try {
            guideProgress.snapshot()
        } catch (_: IOException) {
            emptyMap()
        }
        return try {
            database.restoreDao().counts().toDomain(guides)
        } catch (e: SQLiteException) {
            if (e is SQLiteFullException || e is SQLiteDatabaseLockedException || e is SQLiteDiskIOException) throw e
            failed(e)
            null
        } catch (e: IllegalStateException) {
            if (e is CancellationException) throw e
            // Room reports a file with an unknown schema version this way.
            failed(e)
            null
        }
    }

    private fun Exception.toProblem(): RestoreProblem = when (this) {
        is RefusedException -> problem
        is UnfitBackupException, is SQLiteConstraintException -> RestoreProblem.DAMAGED
        else -> RestoreProblem.FAILED
    }

    private fun failed(cause: Exception) {
        // The type alone: messages may quote content, names and addresses.
        Log.e("PersonalRestore", "Failed: ${cause.javaClass.simpleName}")
    }

    private companion object {
        const val ASIDE = "restore-check.db"
        const val PENDING_ID = "current"

        /** The first version of the database whose states know their memory. */
        const val FIRST_WITH_MEMORY = 11
        const val MAX_BYTES = 512L * 1024 * 1024
        const val KEPT_FREE = 16L * 1024 * 1024
        const val BUFFER = 64 * 1024
    }
}

private const val READ_IDS = "read_ids"

/** A known key with a value of another type would stop the app at every start. */
internal fun checkPreferences(settings: Map<String, StoredPreference>, guideProgress: Map<String, StoredPreference>) {
    try {
        DataStoreSettingsRepository.settingsOf(mutablePreferencesOf().apply { putAll(settings) })
    } catch (_: ClassCastException) {
        throw UnfitBackupException("Wrong type of a setting")
    }
    val readIds = guideProgress[READ_IDS]
    if (readIds != null && readIds !is StoredPreference.StringSetValue) throw UnfitBackupException("Wrong type of $READ_IDS")
}

private fun RestoreCountsRow.toDomain(guideProgress: Map<String, StoredPreference>) = RestoreCounts(
    verbs = verbs,
    forms = forms,
    exercises = exercises,
    examples = examples,
    grades = grades,
    schedules = schedules,
    guides = (guideProgress[READ_IDS] as? StoredPreference.StringSetValue)?.value.orEmpty().size,
    drafts = drafts,
    hasOpenRound = hasOpenRound,
)
