package io.github.maershal.spanigation.data.learning

import androidx.room.withTransaction
import io.github.maershal.spanigation.data.db.LearningDao
import io.github.maershal.spanigation.data.db.ReviewStateEntity
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.domain.learning.ItemKey
import io.github.maershal.spanigation.domain.learning.ReviewSchedule

/** What the valid grades say about every item. Fails when a grade has a day that no calendar knows. */
internal suspend fun LearningDao.replayedStates(): List<ReviewStateEntity> =
    allEvents().groupBy { ItemKey(it.kind, it.itemId) }.mapNotNull { (item, events) ->
        ReviewSchedule.replay(events.map { it.toEvent() })?.toEntity(item)
    }

/** Call it in a transaction. */
internal suspend fun LearningDao.rebuildStates() {
    val states = replayedStates()
    deleteStates()
    insertStates(states)
}

/**
 * Counts all states again when some still come from the schedule with fixed intervals. Grades stay as they are, and
 * another call changes nothing. Everything that needs the memory of an item calls it first in its own transaction.
 */
internal suspend fun SpanigationDatabase.rebuildOldStates() = withTransaction {
    val dao = learningDao()
    if (dao.hasOldStates()) dao.rebuildStates()
}
