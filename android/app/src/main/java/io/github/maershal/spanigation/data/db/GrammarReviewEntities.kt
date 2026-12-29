package io.github.maershal.spanigation.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A guide whose questions the user repeats. Guides are files of the app, so [guideId] is no foreign key. */
@Entity(tableName = "grammar_tracked_guides")
data class GrammarTrackedGuideEntity(
    @PrimaryKey val guideId: String,
    /** UTC milliseconds. */
    val addedAt: Long,
)

/**
 * The present state of one question "Jakie słowo pasuje?". Unlike `review_states` it cannot be counted again: the answers
 * themselves are not stored, so another schedule has to go on from these numbers.
 */
@Entity(tableName = "grammar_reviews", indices = [Index("guideId"), Index("dueDay", "step")])
data class GrammarReviewEntity(
    @PrimaryKey val questionId: String,
    val guideId: String,
    /** 0 waits for correction, see `ReviewSchedule.stepThresholds`. */
    val step: Int,
    /** This and [lastDay] are days since 1970-01-01. */
    val dueDay: Long,
    /** Thousandths, as in `Memory`. */
    val stability: Long,
    val difficulty: Long,
    val lastDay: Long,
    val answers: Int,
    val hits: Int,
)
