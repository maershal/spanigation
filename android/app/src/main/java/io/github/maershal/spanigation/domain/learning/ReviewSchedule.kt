package io.github.maershal.spanigation.domain.learning

import java.time.LocalDate

/** No state at all means that the item is new. [lastSeq] is the latest valid attempt. */
data class ReviewState(val step: Int, val dueDay: LocalDate, val lastSeq: Long)

/** What the schedule needs to know about one valid attempt. [day] is the local date of grading. */
data class ReviewEvent(val seq: Long, val day: LocalDate, val isHit: Boolean, val helped: Boolean)

enum class ReviewStatus { NEW, TO_FIX, DUE, SCHEDULED }

/** Schedule v1 from chapter D: fixed intervals in calendar days, always counted from the day of the answer. */
object ReviewSchedule {
    /** Stored with every attempt. Other intervals or rules need a new version and a decision about old states. */
    const val VERSION = 1

    /** Days to wait after reaching step 1, 2, … */
    private val intervals = listOf(1L, 3L, 7L, 14L, 30L, 60L, 120L)

    fun next(previous: ReviewState?, event: ReviewEvent): ReviewState {
        if (!event.isHit || event.helped) return ReviewState(step = 0, event.day, event.seq)
        val isEarly = previous != null && previous.step > 0 && event.day < previous.dueDay
        if (isEarly) return previous.copy(lastSeq = event.seq)
        val step = minOf((previous?.step ?: 0) + 1, intervals.size)
        return ReviewState(step, event.day.plusDays(intervals[step - 1]), event.seq)
    }

    /** Rebuilds the state from all valid attempts of one item. Their order is decided by seq, not by date. */
    fun replay(events: List<ReviewEvent>): ReviewState? =
        events.sortedBy { it.seq }.fold(null as ReviewState?) { state, event -> next(state, event) }

    fun status(state: ReviewState?, today: LocalDate): ReviewStatus = when {
        state == null -> ReviewStatus.NEW
        state.step == 0 -> ReviewStatus.TO_FIX
        state.dueDay <= today -> ReviewStatus.DUE
        else -> ReviewStatus.SCHEDULED
    }
}
