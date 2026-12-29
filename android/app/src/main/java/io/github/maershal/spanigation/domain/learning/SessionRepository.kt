package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/**
 * [levels] and [topics] matter only for exercises; an empty set means no restriction.
 * [exerciseIds] narrow exercises to the ones named, and [formIds] do the same with forms.
 * [verbChoice] are infinitives shown together until the answer, where the right one is among them.
 * [hideCategory] and [hidePerson] leave no sentence out. They hide a hint where the owner has allowed it for the sentence.
 * [courseStepId] names the step of the path that the round belongs to, and [isCourseCheck] says that it may pass the step.
 */
data class SessionFilter(
    val forms: FormFilter = FormFilter(),
    val levels: Set<Level> = emptySet(),
    val topics: Set<String> = emptySet(),
    val hideCategory: Boolean = false,
    val hidePerson: Boolean = false,
    val exerciseIds: Set<String> = emptySet(),
    val verbChoice: Set<String> = emptySet(),
    val formIds: Set<String> = emptySet(),
    val courseStepId: String? = null,
    val isCourseCheck: Boolean = false,
) {
    /** The round trains named forms that are mistaken for each other. One with a pattern of a tense names its tense too. */
    val isSniper: Boolean get() = forms.categories.isEmpty() && formIds.isNotEmpty() && courseStepId == null
}

data class SessionRequest(
    val kind: ItemKind,
    val filter: SessionFilter = SessionFilter(),
    /** "Repeat mistakes": only unresolved corrections, never filled up with other cards. */
    val correctionsOnly: Boolean = false,
    val answerMethod: AnswerMethod = AnswerMethod.IN_MIND,
    val maxQuestions: Int = SessionPlanner.MAX_QUESTIONS,
    /** The most forms to start in one day, counting those started today in other rounds. Null means no limit. */
    val newPerDay: Int? = null,
)

/**
 * QUESTION → REVEALED → DONE in self-assessment, QUESTION → CHECKED → DONE when typing or choosing.
 * SKIPPED questions were never graded because their content had been withdrawn or its key changed.
 */
enum class OccurrencePhase { QUESTION, REVEALED, CHECKED, DONE, SKIPPED }

/** An unfinished typed answer. Of two saves the one with the higher [version] wins, whichever comes first. */
data class Draft(val text: String = "", val cursor: Int = 0, val version: Long = 0)

/** A question exactly as it was planned. [answers] are the accepted answers frozen with the plan. */
data class SessionQuestion(
    val key: OccurrenceKey,
    val item: ItemKey,
    val pronoun: String?,
    val revision: Int,
    val answers: List<String>,
    val substituteFor: String?,
    val phase: OccurrencePhase,
    val answerMethod: AnswerMethod,
    val helped: Boolean,
    /** What is being typed, then the graded text until the user goes on. Empty in every other phase. */
    val draft: Draft = Draft(),
    /** Forms unfolded in the open book, possibly none; null when the book is closed. */
    val openBookForms: Set<String>? = null,
)

data class Session(
    val id: String,
    val kind: ItemKind,
    val filter: SessionFilter,
    val correctionsOnly: Boolean,
    val seed: Long,
    val plannerVersion: Int,
    val answerMethod: AnswerMethod,
    val questions: List<SessionQuestion>,
    val position: Int,
) {
    /** Null when every question has been graded or skipped. */
    val current: SessionQuestion? get() = questions.getOrNull(position)

    /**
     * The question whose grade can still be taken back, given the valid [attempts] of this open round. It is the one
     * graded last, as long as nothing has been graded or left unread since: a self-assessed one from the next card or
     * the summary, any other only while its result is on the screen, because later its text is gone.
     */
    fun undoable(attempts: List<Attempt>): OccurrenceKey? {
        val last = attempts.filterNot { it.isVoided }.maxByOrNull { it.seq }?.occurrence ?: return null
        val question = questions.getOrNull(last.position) ?: return null
        val canReturn = when (question.phase) {
            OccurrencePhase.CHECKED -> position == last.position
            OccurrencePhase.DONE -> question.answerMethod.isSelfAssessed && position > last.position &&
                questions.subList(last.position + 1, position).all { it.phase == OccurrencePhase.SKIPPED }
            else -> false
        }
        return last.takeIf { canReturn }
    }
}

sealed interface StartResult {
    /** The whole plan is already stored. It may have fewer questions than requested. */
    data class Started(val session: Session) : StartResult

    /** An unfinished round of this kind exists and nothing new was drawn. Resume it or close it first. */
    data class AlreadyOpen(val session: Session) : StartResult

    /** Nothing to ask and nothing stored. [nextDueDay] is the nearest date among items that pass the filters. */
    data class NothingToAsk(val nextDueDay: LocalDate?) : StartResult
}

/** What can be practised today within given filters. */
data class PracticeOverview(
    /** The unfinished round, if it still has a question to answer. */
    val open: Session?,
    /** Unresolved corrections. */
    val toFix: Int,
    /** Learned before and due today or earlier, without corrections. */
    val due: Int,
    /** Never answered yet. */
    val newCount: Int,
    /** The nearest date among items that are not due yet. */
    val nextDueDay: LocalDate?,
    /** Categories of all items that pass the filters, in display order. */
    val categories: List<VerbCategory>,
    /** The next round would hold several verbs and several persons. */
    val nextRoundIsMixed: Boolean = false,
    /** The most questions a new round may have. */
    val roundSize: Int = SessionPlanner.MAX_QUESTIONS,
    /** How many of [newCount] may still be asked today. */
    val newToday: Int = newCount,
) {
    /** Everything a new round could ask today. */
    val available: Int get() = toFix + due + newToday

    /** Something new is left, but not for today. */
    val isNewLimitReached: Boolean get() = newCount > 0 && newToday == 0

    val nextRoundSize: Int get() = minOf(available, roundSize)
}

interface SessionRepository {
    /** Emits again after every change of content, exclusions from practice, rounds, grades or the local date. */
    fun overview(
        kind: ItemKind,
        filter: SessionFilter = SessionFilter(),
        maxQuestions: Int = SessionPlanner.MAX_QUESTIONS,
        newPerDay: Int? = null,
    ): Flow<PracticeOverview>

    /** Seconds that one form answered with [method] is expected to take, see [AnswerPace]. */
    suspend fun secondsPerCard(method: AnswerMethod): Double

    /** Plans a round and stores it completely before returning it. */
    suspend fun start(request: SessionRequest): StartResult

    /**
     * Plans a round of exactly these forms, whatever their due days and switches of practice. Withdrawn ones are left
     * out; without any other [StartResult.NothingToAsk] is returned.
     * [formIds] must name from 1 to [SessionPlanner.MAX_QUESTIONS] different forms.
     */
    suspend fun startSniper(formIds: List<String>, answerMethod: AnswerMethod): StartResult

    /**
     * Plans a round of the path with exactly these forms or sentences, whatever their due days. It is a kind of its own, so
     * an open round of practice or a quiz stays as it is. Withdrawn items are left out; without any other
     * [StartResult.NothingToAsk] is returned. [itemIds] must name from 1 to [SessionPlanner.MAX_QUESTIONS] different items.
     * [isCheck] is stored with the round and says that its result may pass the step.
     */
    suspend fun startCourse(
        kind: ItemKind,
        itemIds: List<String>,
        stepId: String,
        answerMethod: AnswerMethod,
        isCheck: Boolean = false,
    ): StartResult

    /** The open round of the path, or null. Skips withdrawn questions as [resume] does. */
    suspend fun resumeCourse(): Session?

    /**
     * The open round of [kind], or null. Call it before showing any question: it first skips the current
     * question, without a grade, as long as its content has been withdrawn or its key has changed.
     */
    suspend fun resume(kind: ItemKind): Session?

    /**
     * Changes how the current and later questions are answered, never which questions they are.
     * Returns false and changes nothing once the solution of the current question is visible.
     */
    suspend fun setAnswerMethod(sessionId: String, method: AnswerMethod): Boolean

    /**
     * Uncovers the solution in self-assessment and drops anything typed before. Records no grade.
     * Returns false when the question is not the current unanswered one.
     *
     * [shownAs] is how the question was really asked. It is [AnswerMethod.IN_MIND] also when the method of the round
     * could not be used, e.g. without a voice, and is then stored with this question only, so that its grade is
     * reported in the right group.
     */
    suspend fun reveal(question: OccurrenceKey, shownAs: AnswerMethod = AnswerMethod.IN_MIND): Boolean

    /**
     * Returns false and changes nothing when the stored draft is as new or newer, or when the question no longer
     * takes any text: it has been answered or skipped, is not the current one or its round is closed.
     */
    suspend fun saveDraft(question: OccurrenceKey, draft: Draft): Boolean

    /**
     * Marks the current unanswered question as helped for good. Call it before showing any part of the solution.
     * Returns false when the question is not the current one or its solution is visible already.
     */
    suspend fun recordHelp(question: OccurrenceKey): Boolean

    /**
     * Opens the book at the form of the current question. Before the solution is visible this marks the question
     * as helped for good; later it changes nothing about the grade. Returns false when it is not the current one.
     */
    suspend fun openBook(question: OccurrenceKey): Boolean

    /**
     * Folds or unfolds one form in the open book. The question and the other forms stay the same. Returns false and
     * changes nothing when the question is not the current one, its book is closed or the form is not on its page.
     */
    suspend fun setUnfolded(question: OccurrenceKey, formId: String, isUnfolded: Boolean): Boolean

    /** Returns false and changes nothing when the question is not the current one or its book is closed already. */
    suspend fun closeBook(question: OccurrenceKey): Boolean

    /** Leaves a checked question for the next one. Repeating it does not skip another question. */
    suspend fun advance(question: OccurrenceKey): Boolean

    /** Valid grades of one round in the order they were given. */
    suspend fun attempts(sessionId: String): List<Attempt>

    /** Ends the round. Questions without a grade stay ungraded, typed texts are dropped. Returns false when it is not open. */
    suspend fun close(sessionId: String): Boolean
}
