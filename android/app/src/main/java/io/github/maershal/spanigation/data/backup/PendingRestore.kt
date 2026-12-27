package io.github.maershal.spanigation.data.backup

import android.database.sqlite.SQLiteException
import android.util.Log
import io.github.maershal.spanigation.data.db.PendingRestoreEntity
import io.github.maershal.spanigation.data.db.RestoreDao
import io.github.maershal.spanigation.domain.backup.SettingsSnapshot
import io.github.maershal.spanigation.domain.backup.StartupRestoreState
import java.io.IOException
import java.time.DateTimeException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The second half of a restore: puts the preferences kept in the database into their files, then deletes the row.
 * Runs at every start and right after the tables have been replaced. An interruption anywhere leaves the row, and
 * the two files end up the same however many times this runs.
 *
 * Then [prepareStates] may bring the states of repetitions up to date, before any screen or backup can read them.
 */
class PendingRestore(
    private val dao: RestoreDao,
    private val settings: SettingsSnapshot,
    private val guideProgress: SettingsSnapshot,
    private val prepareStates: suspend () -> Unit,
) {
    private val mutableState = MutableStateFlow(StartupRestoreState.CHECKING)
    private val running = Mutex()

    val state: StateFlow<StartupRestoreState> = mutableState.asStateFlow()

    /** Returns whether both stores agree now and the states are up to date. */
    suspend fun finish(): Boolean = running.withLock {
        val pending = try {
            dao.pending()
        } catch (e: CancellationException) {
            throw e
        } catch (e: SQLiteException) {
            return@withLock unopened(e)
        } catch (e: IllegalStateException) {
            // Room reports a file with an unknown schema version this way.
            return@withLock unopened(e)
        }
        val isReady = (pending == null || isFinished(pending)) && areStatesPrepared()
        mutableState.value = if (isReady) StartupRestoreState.READY else StartupRestoreState.FAILED
        isReady
    }

    private suspend fun areStatesPrepared(): Boolean = try {
        prepareStates()
        true
    } catch (e: SQLiteException) {
        failed(e)
    } catch (e: DateTimeException) {
        failed(e)
    } catch (e: ArithmeticException) {
        failed(e)
    }

    private suspend fun isFinished(pending: PendingRestoreEntity): Boolean = try {
        val reader = BackupReader()
        settings.replaceAll(reader.preferences(pending.settings))
        guideProgress.replaceAll(reader.preferences(pending.guideProgress))
        dao.delete(pending.id)
        true
    } catch (e: IOException) {
        failed(e)
    } catch (e: SQLiteException) {
        failed(e)
    }

    /** The app has to start anyway: it says what is wrong, and a restore from the settings may be the only way out. */
    private fun unopened(cause: Exception): Boolean {
        failed(cause)
        mutableState.value = StartupRestoreState.READY
        return false
    }

    private fun failed(cause: Exception): Boolean {
        // The type alone: messages may quote content.
        Log.e("Restore", "Not finished: ${cause.javaClass.simpleName}")
        return false
    }
}
