package io.github.maershal.spanigation.ui.course

import androidx.compose.foundation.text.input.TextFieldState
import io.github.maershal.spanigation.domain.content.FilledSentence
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.course.CourseMode
import io.github.maershal.spanigation.domain.course.CourseProgress
import io.github.maershal.spanigation.domain.course.CourseScore
import io.github.maershal.spanigation.domain.course.CourseStep
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.library.FormTitle
import io.github.maershal.spanigation.ui.practice.Feedback
import io.github.maershal.spanigation.ui.practice.Mark
import io.github.maershal.spanigation.ui.practice.TypingActions
import io.github.maershal.spanigation.ui.practice.TypingProblem
import io.github.maershal.spanigation.ui.quiz.Hint

/** A step never closes the way to another one, so the state says only where the user is. */
enum class StepStatus { PASSED, CURRENT, OPEN }

data class CoursePathState(
    /** Null until the progress has been read. */
    val steps: List<PathStep>? = null,
    val passedLevels: Int = 0,
    val failed: Boolean = false,
) {
    val currentIndex: Int get() = steps.orEmpty().indexOfFirst { it.status == StepStatus.CURRENT }
}

data class PathStep(
    val step: CourseStep,
    val status: StepStatus,
    /** The best result that passed the step. */
    val best: CourseScore? = null,
    /** Its tense is not in the library yet. */
    val lacksPack: Boolean = false,
)

data class CourseStepState(
    val step: CourseStep,
    /** Null until it has been read. */
    val progress: CourseProgress? = null,
    val practice: StepPractice = StepPractice.Loading,
    val canListen: Boolean = false,
    val failed: Boolean = false,
)

/** What can be started from the screen of a step. */
sealed interface StepPractice {
    data object Loading : StepPractice

    /** A pack has to be imported first. */
    data object LacksPack : StepPractice

    /** With none [available] everything is there, but switched off in practice. */
    data class Ready(val available: Int) : StepPractice
}

data class CourseRoundState(
    val step: RoundStep = RoundStep.Loading,
    val failed: Boolean = false,
    /** The question whose typed text could not be stored. The text is still in the field. */
    val unsavedDraft: OccurrenceKey? = null,
    /** Why the last thing done with the field had no effect. Cleared by the next change of the text. */
    val problem: TypingProblem? = null,
    /** Grows with every problem, so that the same one, met again, is scrolled back into view. */
    val problemCount: Int = 0,
    val canListen: Boolean = false,
    /** The question above which the cheat sheet is open. */
    val cheatSheet: OccurrenceKey? = null,
)

sealed interface RoundStep {
    data object Loading : RoundStep

    /** The round and its results are gone, e.g. after a restart of the app. */
    data object Closed : RoundStep

    /** Every form or sentence of the step is switched off in practice. */
    data object Empty : RoundStep

    /** A round of [open] is still unfinished, while [wanted] has been asked for. */
    data class Conflict(val open: CourseStep, val wanted: CourseStep) : RoundStep

    data class Question(
        val key: OccurrenceKey,
        val step: CourseStep,
        val cue: Cue,
        /** The name of the tense, or several to choose from until the question is answered. */
        val tense: Hint<VerbCategory>,
        val isPronominal: Boolean,
        val marks: List<Mark>,
        /** Counts stored grades, which is not the same as the position. */
        val graded: Int,
        val stage: RoundStage,
        /** The cheat sheet was seen before answering, so even a correct answer comes back. */
        val helped: Boolean = false,
        /** False in a round that passes the step: there everything has to come from memory. */
        val hasCheatSheet: Boolean = false,
    ) : RoundStep {
        val isLast: Boolean get() = key.position == marks.lastIndex
    }

    data class Finished(val result: CourseResult) : RoundStep
}

/** What a question shows before the answer. */
sealed interface Cue {
    data class Form(val verb: Verb, val pronoun: String?) : Cue

    /** The sentence stands around the gap. [lemma] may name several verbs to choose from until the question is answered. */
    data class Sentence(val before: String, val after: String, val lemma: String, val pronouns: List<String>) : Cue
}

/** Only the stage after answering carries the solution, so no screen can show it or read it out too early. */
sealed interface RoundStage {
    data class Typing(val field: TextFieldState) : RoundStage

    data class Checked(
        val solution: RightAnswer,
        /** All accepted answers. The first one stands in the [solution]. */
        val answers: List<String>,
        val feedback: Feedback,
    ) : RoundStage
}

/** The right answer with its reason. */
sealed interface RightAnswer {
    /** Read aloud. */
    val spoken: String

    /** [rulePl] says how the form is made. Not every form has such an explanation. */
    data class Form(val answer: String, val rulePl: String?) : RightAnswer {
        override val spoken: String get() = answer
    }

    data class Sentence(val sentence: FilledSentence, val pl: String, val whyPl: String, val rulePl: String?) : RightAnswer {
        override val spoken: String get() = sentence.text
    }
}

data class CourseResult(
    val step: CourseStep,
    val mode: CourseMode,
    val score: CourseScore,
    val mistakes: List<CourseMistake>,
    /** Ended before the last question, so it counts neither as a finished quiz nor as a passed step. */
    val isEarly: Boolean,
    /** Null after the last step. */
    val next: CourseStep?,
) {
    val hasPassed: Boolean get() = !isEarly && mode.canPass && score.passes
}

data class CourseMistake(val title: FormTitle, val pronoun: String?, val solution: RightAnswer)

/** Commands name the question they were meant for, so a late tap never reaches another one. */
interface CourseRoundActions : TypingActions {
    fun dontKnow(question: OccurrenceKey)
    fun next(question: OccurrenceKey)

    /** Does nothing in a round that passes the step. Before the answer this counts as help. */
    fun openCheatSheet(question: OccurrenceKey)
    fun closeCheatSheet()

    /** Ends the round before its last question and shows the mistakes made so far. */
    fun finishEarly()
    fun resumeOpen()

    /** Closes the unfinished round of another step. */
    fun startWanted()
    fun startAgain()
    fun listen(text: String)
    fun retry()
    fun retryDraft(question: OccurrenceKey)
}
