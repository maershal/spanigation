package io.github.maershal.spanigation.domain.gapquiz

import io.github.maershal.spanigation.domain.learning.Fsrs
import io.github.maershal.spanigation.domain.learning.Memory
import io.github.maershal.spanigation.domain.learning.Rating
import io.github.maershal.spanigation.domain.learning.ReviewSchedule
import io.github.maershal.spanigation.domain.learning.ReviewStatus
import java.time.LocalDate
import kotlin.random.Random

/** What is known about one question. No state at all means that it has never been answered. */
data class GrammarReviewState(
    /** 0 waits for correction. Otherwise a description of the interval, see [ReviewSchedule.stepThresholds]. */
    val step: Int,
    val dueDay: LocalDate,
    val memory: Memory,
    val answers: Int,
    val hits: Int,
)

/** The same rules as in [ReviewSchedule], for questions whose answers are not stored one by one. */
object GrammarReviewSchedule {
    /** From this step on a question was remembered for at least three days. */
    const val LONG_STEP = 2

    /** How many questions not seen before a round about all chosen guides may bring. */
    const val NEW_IN_MIXED_ROUND = 5

    /** An answer given after help comes back like a mistake, as with verbs. */
    fun next(previous: GrammarReviewState?, answer: GapAnswer, today: LocalDate, isHelped: Boolean = false): GrammarReviewState {
        val rating = if (answer.isRight && !isHelped) answer.method.rating else Rating.FORGOTTEN
        val memory = Fsrs.next(previous?.memory, rating, today)
        val answers = (previous?.answers ?: 0) + 1
        val hits = previous?.hits ?: 0
        if (rating == Rating.FORGOTTEN) return GrammarReviewState(step = 0, today, memory, answers, hits)
        val interval = Fsrs.interval(memory)
        val due = today.plusDays(interval)
        // A right answer never brings the next repetition closer.
        val kept = previous?.takeIf { it.step > 0 }?.dueDay ?: due
        return GrammarReviewState(ReviewSchedule.stepThresholds.count { it <= interval }, maxOf(kept, due), memory, answers, hits + 1)
    }

    fun status(state: GrammarReviewState?, today: LocalDate): ReviewStatus = when {
        state == null -> ReviewStatus.NEW
        state.step == 0 -> ReviewStatus.TO_FIX
        state.dueDay <= today -> ReviewStatus.DUE
        else -> ReviewStatus.SCHEDULED
    }

    /**
     * Mistakes first, then what is due, the oldest day first, and then at most [newLimit] new questions. Those of the same
     * day are mixed by the [seed]. Null when nothing is left for [today].
     */
    fun plan(
        questions: List<GapQuestion>,
        states: Map<String, GrammarReviewState>,
        today: LocalDate,
        seed: Long,
        newLimit: Int = GAP_ROUND_SIZE,
    ): GapRound? {
        val byStatus = questions.shuffled(Random(seed)).groupBy { status(states[it.id], today) }
        fun waiting(status: ReviewStatus) = byStatus[status].orEmpty().sortedBy { states.getValue(it.id).dueDay }
        val queue = waiting(ReviewStatus.TO_FIX) + waiting(ReviewStatus.DUE) + byStatus[ReviewStatus.NEW].orEmpty().take(newLimit)
        return queue.take(GAP_ROUND_SIZE).takeIf { it.isNotEmpty() }?.let { GapRound(it, seed) }
    }

    /** A round that nothing asks for yet: the questions whose day comes first. Null when none waits for its day. */
    fun planExtra(
        questions: List<GapQuestion>,
        states: Map<String, GrammarReviewState>,
        today: LocalDate,
        seed: Long,
    ): GapRound? = questions.shuffled(Random(seed))
        .filter { status(states[it.id], today) == ReviewStatus.SCHEDULED }
        .sortedBy { states.getValue(it.id).dueDay }
        .take(GAP_ROUND_SIZE)
        .takeIf { it.isNotEmpty() }
        ?.let { GapRound(it, seed) }

    /** At least 80% of [all] questions were remembered for long enough. */
    fun isMastered(long: Int, all: Int): Boolean = all > 0 && long * 5 >= all * 4
}
