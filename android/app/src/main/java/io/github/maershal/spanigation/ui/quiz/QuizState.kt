package io.github.maershal.spanigation.ui.quiz

import androidx.compose.foundation.text.input.TextFieldState
import io.github.maershal.spanigation.domain.content.FilledSentence
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.library.HintPermission
import io.github.maershal.spanigation.domain.library.VerbMarks
import io.github.maershal.spanigation.ui.practice.BookActions
import io.github.maershal.spanigation.ui.practice.Feedback
import io.github.maershal.spanigation.ui.practice.Mark
import io.github.maershal.spanigation.ui.practice.PracticeStep
import io.github.maershal.spanigation.ui.practice.SummaryActions
import io.github.maershal.spanigation.ui.practice.TypingActions
import io.github.maershal.spanigation.ui.practice.TypingProblem

data class QuizPlayState(
    val step: QuizStep = QuizStep.Loading,
    /** The last command has failed. The step stays as it was and the command can be repeated safely. */
    val failed: Boolean = false,
    /** The question whose typed text could not be stored. The text is still in the field. */
    val unsavedDraft: OccurrenceKey? = null,
    /** Why the last thing done with the field had no effect. Cleared by the next change of the text. */
    val problem: TypingProblem? = null,
    /** Grows with every problem, so that the same one, met again, is scrolled back into view. */
    val problemCount: Int = 0,
    /** The phone has a suitable voice. */
    val canListen: Boolean = false,
    /** Switches of practice and stars, for the book. Null until they have been read. */
    val marks: VerbMarks? = null,
    /** The question above which the cheat sheet is open. */
    val cheatSheet: OccurrenceKey? = null,
)

sealed interface QuizStep {
    /** The only texts that may be read aloud now. */
    val audible: Set<String> get() = emptySet()

    data object Loading : QuizStep

    /** No quiz is open any more. */
    data object Closed : QuizStep

    data class Question(
        val key: OccurrenceKey,
        /** The meaning of the whole sentence, which stands around the gap as [before] and [after]. */
        val pl: String,
        val before: String,
        val after: String,
        /** The infinitive, or several to choose from until the sentence is answered. */
        val lemma: String,
        val isPronominal: Boolean,
        val tense: Hint<VerbCategory>,
        /** Pronouns of the person; none for a form without one. */
        val person: Hint<List<String>>,
        val marks: List<Mark>,
        /** Counts stored grades, which is not the same as the position. */
        val graded: Int,
        val correctionsOnly: Boolean,
        val stage: QuizStage,
        /** The book was seen before answering, so even a correct answer comes back. */
        val helped: Boolean,
        /** The question whose grade can be taken back: this one after checking, or the one before. */
        val undoable: OccurrenceKey? = null,
        /** What later quizzes may hide in this sentence. */
        val permission: HintPermission = HintPermission(),
        /** Choosing the tense is the point of the sentence, so it is hidden before the answer whatever [permission] says. */
        val asksForTense: Boolean = false,
        /** The guide about the choice that the sentence asks for. */
        val guideId: String? = null,
    ) : QuizStep {
        override val audible: Set<String> get() = setOfNotNull((stage as? QuizStage.Answered)?.sentence?.text)
    }

    /** The conjugation of the target form, opened from a question. */
    data class Book(val book: PracticeStep.Book) : QuizStep {
        override val audible: Set<String> get() = book.audible
    }

    data class Finished(val result: PracticeStep.Finished) : QuizStep
}

/** Something that helps to choose the form. A hidden one is not in the state at all, so no screen can give it away. */
sealed interface Hint<out T> {
    data class Shown<T>(val value: T) : Hint<T>

    data object Hidden : Hint<Nothing>

    /** Spanish names to choose from, always in the same order, so they do not say which one is right. */
    data class Choice(val label: String) : Hint<Nothing>
}

/** Only the stage after answering carries the solution, so no screen can show it or read it out too early. */
sealed interface QuizStage {
    data object InMind : QuizStage

    data class Typing(val field: TextFieldState) : QuizStage

    data class Answered(
        val sentence: FilledSentence,
        /** All accepted answers. The first one stands in the [sentence]. */
        val answers: List<String>,
        val whyPl: String,
        /** Null until the user has judged the answer given in mind. */
        val feedback: Feedback?,
        /** The book explains how the form is built. Only known after grading. */
        val hasBuild: Boolean = false,
    ) : QuizStage
}

/** Commands name the question they were meant for, so a late tap never reaches another one. */
interface QuizPlayActions : BookActions, SummaryActions, TypingActions {
    fun reveal(question: OccurrenceKey)
    fun rate(question: OccurrenceKey, knewIt: Boolean)
    fun dontKnow(question: OccurrenceKey)
    fun openBook(question: OccurrenceKey)
    fun next(question: OccurrenceKey)

    /** Before the solution is visible this counts as help, like the book. */
    fun openCheatSheet(question: OccurrenceKey)
    fun closeCheatSheet()

    /** Decides what later quizzes may hide in the sentence of [question]. */
    fun setPermission(question: OccurrenceKey, permission: HintPermission)
    fun retryDraft(question: OccurrenceKey)
}
