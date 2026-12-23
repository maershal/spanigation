package io.github.maershal.spanigation.ui.practice

import androidx.compose.foundation.text.input.TextFieldState
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.learning.AnswerDifference
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.PracticeOverview
import io.github.maershal.spanigation.domain.learning.RoundSummary
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.library.BookPage
import io.github.maershal.spanigation.domain.library.BookRow
import io.github.maershal.spanigation.domain.library.FormTitle
import io.github.maershal.spanigation.domain.library.isMixed
import io.github.maershal.spanigation.domain.settings.AnswerMethod

data class PracticeState(
    val step: PracticeStep = PracticeStep.Loading,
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
)

enum class TypingProblem {
    /** "Sprawdź" was used with nothing typed. */
    BLANK,

    /** The text would have become too long, so it was left as it was. */
    TOO_LONG,
}

sealed interface PracticeStep {
    /** The only texts that may be read aloud now. All of them are on the screen. */
    val audible: Set<String> get() = emptySet()

    data object Loading : PracticeStep

    /** No round is open any more. */
    data object Closed : PracticeStep

    /** [graded] counts stored grades, which is not the same as the position. */
    data class Card(
        val key: OccurrenceKey,
        val title: FormTitle,
        val pronoun: String?,
        val marks: List<Mark>,
        val graded: Int,
        val correctionsOnly: Boolean,
        val stage: CardStage,
        /** The book was used before answering, so even a correct answer comes back as a correction. */
        val helped: Boolean,
        val variety: Variety = Variety.Mixed,
    ) : PracticeStep {
        /** What may be read aloud now: the solution only once it is visible. */
        val spoken: String
            get() = when (stage) {
                CardStage.InMind, is CardStage.Typing -> title.verb.lemma
                is CardStage.Revealed -> stage.answers.first()
                is CardStage.Checked -> stage.answers.first()
            }

        override val audible get() = setOf(spoken)
    }

    /** The book opened from the question [key]. [openForms] are unfolded, [questionForm] is what it asks for. */
    data class Book(
        val key: OccurrenceKey,
        val page: BookPage,
        val questionForm: String,
        val openForms: Set<String>,
        /** The verb has forms in at least two tenses, so the table of all of them has something to add. */
        val hasOtherTenses: Boolean,
    ) : PracticeStep {
        override val audible: Set<String>
            get() = buildSet {
                add(page.verb.lemma)
                for (row in page.rows) {
                    if (row is BookRow.Form && row.slot.formId in openForms) addAll(row.answers.map { it.answer })
                }
                addAll(page.note?.examples.orEmpty().map { it.es })
            }
    }

    data class Finished(
        val summary: RoundSummary,
        val toRepeat: List<CardName>,
        val skipped: Int,
        /** What can be practised next: mistakes within [filter], new rounds within the chosen set. It keeps changing. */
        val overview: PracticeOverview,
        val filter: SessionFilter,
    ) : PracticeStep
}

/** What the questions of one round have in common, for the caption of the card. */
sealed interface Variety {
    data object Mixed : Variety

    /** Several verbs, always the person with these [pronouns]. */
    data class OnePerson(val pronouns: List<String>) : Variety

    /** One verb, or no persons at all: the card says it all. */
    data object Other : Variety

    companion object {
        fun of(slots: List<FormSlot>): Variety {
            val person = slots.map { it.person }.distinct().singleOrNull()
            return when {
                isMixed(slots) -> Mixed
                person != null && person != Person.NONE && slots.distinctBy { it.verbId }.size > 1 -> OnePerson(slots.flatMap { it.category.pronouns(person) }.distinct())
                else -> Other
            }
        }
    }
}

/** State of one question in the progress bar. */
enum class Mark { WAITING, GRADED, SKIPPED }

data class CardName(val title: FormTitle, val pronoun: String?)

/** Only the two stages after answering carry the solution, so no screen can show it or read it out too early. */
sealed interface CardStage {
    val method: AnswerMethod

    data object InMind : CardStage {
        override val method get() = AnswerMethod.IN_MIND
    }

    data class Typing(val field: TextFieldState) : CardStage {
        override val method get() = AnswerMethod.TYPED
    }

    /** Not graded yet. */
    data class Revealed(val answers: List<String>) : CardStage {
        override val method get() = AnswerMethod.IN_MIND
    }

    /** Graded already; the only way out is the next card. */
    data class Checked(val answers: List<String>, val feedback: Feedback) : CardStage {
        override val method get() = AnswerMethod.TYPED
    }
}

sealed interface Feedback {
    /** [typedVariant] is what was typed when it does not look like the answer shown, otherwise null. */
    data class Right(val helped: Boolean, val typedVariant: String?) : Feedback

    data class Accent(val typed: String, val expected: String) : Feedback

    /** [matches] is empty when the typed form has left the library since. */
    data class OtherForm(val typed: String, val matches: List<FormSlot>) : Feedback

    data class Wrong(val typed: String, val difference: AnswerDifference?) : Feedback

    data object DontKnow : Feedback
}

/** Commands name the question they were meant for, so a late tap never reaches another one. */
interface PracticeActions {
    fun setMethod(method: AnswerMethod)
    fun reveal(question: OccurrenceKey)
    fun rate(question: OccurrenceKey, knewIt: Boolean)
    fun insert(char: Char)

    /** The field has just refused a text over the limit. */
    fun refuseTooLong()
    fun check(question: OccurrenceKey)
    fun dontKnow(question: OccurrenceKey)
    fun openBook(question: OccurrenceKey)
    fun setUnfolded(question: OccurrenceKey, formId: String, isUnfolded: Boolean)
    fun closeBook(question: OccurrenceKey)
    fun listen(text: String)
    fun next(question: OccurrenceKey)
    fun startAnother(correctionsOnly: Boolean)
    fun finish()
    fun retry()
    fun retryDraft(question: OccurrenceKey)
}
