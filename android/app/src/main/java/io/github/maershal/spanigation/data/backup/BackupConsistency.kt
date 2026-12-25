package io.github.maershal.spanigation.data.backup

import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.maershal.spanigation.data.db.LearningDao
import io.github.maershal.spanigation.data.db.ReviewStateEntity
import io.github.maershal.spanigation.data.learning.toEntity
import io.github.maershal.spanigation.data.learning.toEvent
import io.github.maershal.spanigation.domain.learning.ItemKey
import io.github.maershal.spanigation.domain.learning.ReviewSchedule
import java.time.DateTimeException

/** Rules between rows of a loaded backup that no key of the database can express. */
internal suspend fun checkConsistency(db: SupportSQLiteDatabase, learning: LearningDao) {
    if (db.exists(QUESTIONS_WITH_GAPS)) damaged("session_occurrences", "missing question")
    if (db.exists(IMPOSSIBLE_POSITION)) damaged("sessions", "impossible position")
    if (learning.allStates().toSet() != replayedStates(learning)) damaged("review_states", "other than the grades")
}

/** What `RoomReviewRepository.rebuildStates` would store. */
private suspend fun replayedStates(learning: LearningDao): Set<ReviewStateEntity> = try {
    learning.allEvents().groupBy { ItemKey(it.kind, it.itemId) }.mapNotNullTo(mutableSetOf()) { (item, events) ->
        ReviewSchedule.replay(events.map { it.toEvent() })?.toEntity(item)
    }
} catch (_: DateTimeException) {
    damaged("attempts", "impossible day")
} catch (_: ArithmeticException) {
    damaged("attempts", "impossible day")
}

/** Whether something in use is only a sample that nobody has approved. The everyday build must not show it. */
internal fun hasActiveExamples(db: SupportSQLiteDatabase): Boolean =
    db.backedUpTables().filterValues { "batchId" in it && "active" in it }.keys.any { table ->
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
