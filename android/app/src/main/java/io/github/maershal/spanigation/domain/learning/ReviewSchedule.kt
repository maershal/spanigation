package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.time.LocalDate

/** No state at all means that the item is new. [lastSeq] is the latest valid attempt. */
data class ReviewState(
    /** 0 waits for correction. Otherwise a description of the interval, see [ReviewSchedule.stepThresholds]. */
    val step: Int,
    val dueDay: LocalDate,
    val lastSeq: Long,
    /** Null when it was not read, or in a row of an older schedule that has not been counted again yet. */
    val memory: Memory? = null,
)

/** What the schedule needs to know about one valid attempt. [day] is the local date of grading. */
data class ReviewEvent(val seq: Long, val day: LocalDate, val isHit: Boolean, val helped: Boolean, val method: AnswerMethod) {
    val rating: Rating
        get() = when {
            !isHit || helped -> Rating.FORGOTTEN
            method == AnswerMethod.MULTIPLE_CHOICE -> Rating.WEAK_PROOF
            else -> Rating.REMEMBERED
        }
}

enum class ReviewStatus { NEW, TO_FIX, DUE, SCHEDULED }

/** Schedule v2 from chapter D: every item has an interval of its own, counted by [Fsrs] from the day of the answer. */
object ReviewSchedule {
    /**
     * Stored with every attempt. Other rules or weights need a new version. States of an older version are then counted
     * again from the attempts, both at the start of the app and in a restored backup.
     */
    const val VERSION = 2

    /** The shortest interval in days at step 1, 2, … Steps only describe an interval; they never decide about it. */
    val stepThresholds = listOf(1L, 3L, 7L, 14L, 30L, 60L, 120L)

    /** [previous] has to know its memory: a guess would differ from what [replay] gives. */
    fun next(previous: ReviewState?, event: ReviewEvent): ReviewState {
        val known = previous?.let { checkNotNull(it.memory) { "A state of an older schedule has to be counted again first" } }
        val memory = Fsrs.next(known, event.rating, event.day)
        if (event.rating == Rating.FORGOTTEN) return ReviewState(step = 0, event.day, event.seq, memory)
        val interval = Fsrs.interval(memory)
        val due = event.day.plusDays(interval)
        // A right answer never brings the next repetition closer.
        val kept = previous?.takeIf { it.step > 0 }?.dueDay
        return ReviewState(
            step = stepThresholds.count { it <= interval },
            dueDay = if (kept != null && kept > due) kept else due,
            lastSeq = event.seq,
            memory = memory,
        )
    }

    /** Rebuilds the state from all valid attempts of one item. Their order is decided by seq, not by date. */
    fun replay(events: List<ReviewEvent>): ReviewState? =
        events.sortedBy { it.seq }.fold(null as ReviewState?) { state, event -> next(state, event) }

    /** The chance of a right answer today, as far as it matters for the order of a round. */
    fun chance(state: ReviewState?, today: LocalDate): Double = when {
        state == null -> NEW_CHANCE
        state.step == 0 -> TO_FIX_CHANCE
        else -> state.memory?.let { Fsrs.chance(it, today) } ?: NEW_CHANCE
    }

    /** Assumed, because nothing is known about a new item. */
    const val NEW_CHANCE = 0.5

    /** Assumed: right after a mistake the memory alone would promise too much. */
    private const val TO_FIX_CHANCE = 0.4

    fun status(state: ReviewState?, today: LocalDate): ReviewStatus = when {
        state == null -> ReviewStatus.NEW
        state.step == 0 -> ReviewStatus.TO_FIX
        state.dueDay <= today -> ReviewStatus.DUE
        else -> ReviewStatus.SCHEDULED
    }
}
