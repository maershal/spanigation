package io.github.maershal.spanigation.data.backup

import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.maershal.spanigation.data.db.LearningDao
import io.github.maershal.spanigation.data.db.ReviewStateEntity
import io.github.maershal.spanigation.data.learning.replayedStates
import java.time.DateTimeException

/** Rules between rows of a loaded backup that no key of the database can express. */
internal suspend fun checkConsistency(db: SupportSQLiteDatabase, learning: LearningDao) {
    if (db.exists(QUESTIONS_WITH_GAPS)) unfit("session_occurrences", "missing question")
    if (db.exists(IMPOSSIBLE_POSITION)) unfit("sessions", "impossible position")
    if (learning.allStates().toSet() != statesOfGrades(learning).toSet()) unfit("review_states", "other than the grades")
}

/** For a backup made with an older schedule, whose states cannot match the present rules. */
internal suspend fun replaceStates(learning: LearningDao) {
    val states = statesOfGrades(learning)
    learning.deleteStates()
    learning.insertStates(states)
}

private suspend fun statesOfGrades(learning: LearningDao): List<ReviewStateEntity> = try {
    learning.replayedStates()
} catch (_: DateTimeException) {
    unfit("attempts", "impossible day")
} catch (_: ArithmeticException) {
    unfit("attempts", "impossible day")
}

/** Whether something in use is only a sample that nobody has approved. The everyday build must not show it. */
internal fun hasActiveExamples(db: SupportSQLiteDatabase): Boolean =
    db.columnsToBackUp().filterValues { "batchId" in it && "active" in it }.keys.any { table ->
        db.exists("SELECT 1 FROM `$table` r JOIN import_batches b ON b.id = r.batchId WHERE r.active AND b.trust = 'EXAMPLE'")
    }

private fun SupportSQLiteDatabase.exists(sql: String): Boolean = query("$sql LIMIT 1").use { it.moveToFirst() }

private const val QUESTIONS_WITH_GAPS =
    "SELECT 1 FROM session_occurrences GROUP BY sessionId HAVING MIN(position) <> 0 OR MAX(position) <> COUNT(*) - 1"

private const val IMPOSSIBLE_POSITION =
    """
    SELECT 1 FROM sessions s WHERE s.currentPosition NOT BETWEEN 0 AND
        (SELECT COUNT(*) FROM session_occurrences o WHERE o.sessionId = s.id)
    """
