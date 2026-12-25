package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.settings.AccentPolicy
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Which queue an item belongs to. A form and an exercise never share progress. */
enum class ItemKind { FORM, EXERCISE }

/** [id] is a form ID or an exercise ID, depending on [kind]. */
data class ItemKey(val kind: ItemKind, val id: String)

/** One question of one round. It has at most one valid grade. */
data class OccurrenceKey(val sessionId: String, val position: Int)

/** Groups of answers that G01a reports separately, because they are not equally hard. */
enum class AnswerSource { SELF_ASSESSED, AUDIO_ONLY, SPOKEN, TYPED, MULTIPLE_CHOICE, QUIZ }

/** A stored grade. Voided attempts stay in history but count neither for the schedule nor for statistics. */
data class Attempt(
    val seq: Long,
    val occurrence: OccurrenceKey,
    val item: ItemKey,
    val grade: Grade,
    val source: AnswerSource,
    val helped: Boolean,
    val gradedAt: Instant,
    val zone: ZoneId,
    val day: LocalDate,
    val isVoided: Boolean,
)

sealed interface Answer {
    /** 👍 or 👎 after the solution was revealed. */
    data class SelfAssessed(val knewIt: Boolean) : Answer

    data class Typed(val text: String) : Answer

    /** The option picked in [AnswerMethod.MULTIPLE_CHOICE]. */
    data class Chosen(val text: String) : Answer

    /** What the phone may have heard in [AnswerMethod.SPOKEN], the most likely first. Never stored. */
    data class Spoken(val heard: List<String>) : Answer

    /**
     * The user confirmed their spoken answer after [GradingResult.NotHeard]. The question stays on the screen with the
     * solution, so that the grade can still be taken back.
     */
    data object SpokenConfirmed : Answer

    data object DontKnow : Answer
}

sealed interface GradingResult {
    /** [state] is null for a placement test, which never affects the schedule. */
    data class Recorded(val attempt: Attempt, val state: ReviewState?) : GradingResult

    /** The question had been graded before; [attempt] is that first grade and nothing has changed. */
    data class AlreadyRecorded(val attempt: Attempt, val state: ReviewState?) : GradingResult

    /** Only an accent was wrong and [AccentPolicy.RETRY_ONCE] leaves the question open. Nothing was stored. */
    data object AccentRetry : GradingResult

    /** The phone has not heard a right answer, which proves nothing. The question stays open and nothing was stored. */
    data object NotHeard : GradingResult

    /** Nothing was stored. */
    data class Refused(val reason: RefusalReason) : GradingResult
}

enum class RefusalReason {
    BLANK_ANSWER,
    UNKNOWN_QUESTION,
    SESSION_CLOSED,

    /** The round is at another question. */
    NOT_CURRENT,

    /** E.g. 👍 before the solution was revealed, or a typed text in self-assessment. */
    WRONG_PHASE,
}

interface ReviewRepository {
    /**
     * Stores the grade, the new schedule and the new phase of the question together or not at all.
     * Whether help was used is taken from the stored question, not from the caller.
     *
     * [accents] matters only for typed answers. The caller has to remember an [GradingResult.AccentRetry] and pass
     * [AccentPolicy.STRICT] with the next answer to the same question.
     */
    suspend fun grade(
        occurrence: OccurrenceKey,
        answer: Answer,
        accents: AccentPolicy = AccentPolicy.STRICT,
    ): GradingResult

    /**
     * Takes back the grade of [question] and returns to it: to the revealed solution in self-assessment and after
     * a spoken answer, to the typed text or the options otherwise. Help stays recorded. Returns false and changes nothing unless [Session.undoable] names it.
     */
    suspend fun undoLast(question: OccurrenceKey): Boolean

    /**
     * Takes an attempt out of the schedule and recomputes the item from what remains. The question stays as it is.
     * Returns false when there is no such attempt or it has been voided before.
     */
    suspend fun voidAttempt(seq: Long): Boolean

    suspend fun state(item: ItemKey): ReviewState?

    /** Recomputes every schedule from valid attempts, e.g. after restoring a backup. */
    suspend fun rebuildStates()
}
