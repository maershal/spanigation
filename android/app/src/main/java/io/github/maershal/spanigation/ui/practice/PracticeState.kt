package io.github.maershal.spanigation.ui.practice

import androidx.compose.foundation.text.input.TextFieldState
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.learning.AnswerDiagnosis
import io.github.maershal.spanigation.domain.learning.AnswerDifference
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.PracticeOverview
import io.github.maershal.spanigation.domain.learning.RoundSummary
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.library.BookPage
import io.github.maershal.spanigation.domain.library.BookRow
import io.github.maershal.spanigation.domain.library.ExplainedAnswer
import io.github.maershal.spanigation.domain.library.FormHint
import io.github.maershal.spanigation.domain.library.FormTitle
import io.github.maershal.spanigation.domain.library.ShownExample
import io.github.maershal.spanigation.domain.library.VerbMarks
import io.github.maershal.spanigation.domain.library.isMixed
import io.github.maershal.spanigation.domain.settings.AccentPolicy
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.settings.Settings
import io.github.maershal.spanigation.domain.speech.SpeechSupport
import io.github.maershal.spanigation.ui.progress.TodayProgress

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
    /** Nobody knows yet whether the phone has a suitable voice. */
    val isSearchingVoice: Boolean = false,
    val speech: SpeechState = SpeechState(),
    val options: Settings = Settings(),
    /** The last change of [options] could not be stored, so they are as they were. */
    val optionFailed: Boolean = false,
    /** The question whose hidden meaning has been asked for. */
    val meaningShown: OccurrenceKey? = null,
    /** The audio question whose infinitive has been asked for in writing. */
    val infinitiveShown: OccurrenceKey? = null,
    /** Switches of practice and stars, for the book. Null until they have been read. */
    val marks: VerbMarks? = null,
    /** The question above which the cheat sheet is open. */
    val cheatSheet: OccurrenceKey? = null,
)

/** Speaking an answer. Everything except [support] is about the question on the screen. */
data class SpeechState(
    val support: SpeechSupport = SpeechSupport.UNAVAILABLE,
    /** The microphone is on. */
    val isListening: Boolean = false,
    /** Why the last attempt has given no grade. */
    val problem: SpeechProblem? = null,
    /** What the phone has heard instead of a right answer. Lives only here and is never stored. */
    val heard: String? = null,
) {
    /** While the system is still being asked, the way of answering must not change for a moment. */
    val mayWork: Boolean get() = support == SpeechSupport.READY || support == SpeechSupport.CHECKING
}

enum class SpeechProblem { NOT_HEARD, SILENCE, NO_PERMISSION, FAILED }

enum class TypingProblem {
    /** "Sprawdź" was used with nothing typed. */
    BLANK,

    /** The text would have become too long, so it was left as it was. */
    TOO_LONG,

    /** Only an accent is wrong. Nothing was graded and the text can be corrected once. */
    ACCENT,
}

sealed interface PracticeStep {
    /** The only texts that may be read aloud now. All of them are on the screen, except the question of an audio card. */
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
        /** A round of forms mistaken for each other. Repeating its mistakes is an ordinary repetition. */
        val isSniper: Boolean = false,
        /** The book or a part of the solution was seen before answering, so even a correct answer comes back. */
        val helped: Boolean,
        val variety: Variety = Variety.Mixed,
        /** What has been asked for so far. It stays after revealing, so that nothing on the screen moves. */
        val hint: FormHint? = null,
        /** The question whose grade can be taken back: this one after checking, or the one before. */
        val undoable: OccurrenceKey? = null,
        /** The method of the round. This card is shown in another way when it has a [fallback]. */
        val chosenMethod: AnswerMethod = stage.method,
        val fallback: Fallback? = null,
        /** Sentences with the form asked about. Empty until the answer is visible. */
        val examples: List<ShownExample> = emptyList(),
        /** Which one of [examples] is on the screen. */
        val exampleIndex: Int = 0,
    ) : PracticeStep {
        /** The sentence gives the solution away, so it is there only together with it. */
        val example: ShownExample? get() = if (stage.isAnswered) examples.getOrNull(exampleIndex) else null

        /** What the switch of methods should show as selected. */
        val method: AnswerMethod get() = if (fallback == null) stage.method else chosenMethod

        /** An audio card without a voice is an ordinary one with a notice, and the other way round once a voice is found. */
        fun withVoice(hasVoice: Boolean): Card = when {
            chosenMethod != AnswerMethod.AUDIO_ONLY -> this
            stage == CardStage.InMind || stage == CardStage.AudioOnly ->
                if (hasVoice) {
                    copy(stage = CardStage.AudioOnly, fallback = null)
                } else {
                    copy(stage = CardStage.InMind, fallback = Fallback.NO_VOICE)
                }
            // Revealed without a voice, unless it was asked before the method was changed.
            stage is CardStage.Revealed && stage.method == AnswerMethod.IN_MIND ->
                copy(fallback = Fallback.NO_VOICE.takeUnless { hasVoice })
            else -> this
        }

        /** The same for a card that waits for a spoken answer. */
        fun withSpeech(canSpeak: Boolean): Card = when {
            chosenMethod != AnswerMethod.SPOKEN -> this
            stage == CardStage.InMind || stage == CardStage.Speaking ->
                if (canSpeak) {
                    copy(stage = CardStage.Speaking, fallback = null)
                } else {
                    copy(stage = CardStage.InMind, fallback = Fallback.NO_SPEECH)
                }
            stage is CardStage.Revealed && stage.method == AnswerMethod.IN_MIND ->
                copy(fallback = Fallback.NO_SPEECH.takeUnless { canSpeak })
            else -> this
        }

        /** What may be read aloud now: the solution only once it is visible. */
        val spoken: String
            get() = when (stage) {
                CardStage.InMind, CardStage.AudioOnly, CardStage.Speaking -> title.verb.lemma
                is CardStage.Typing, is CardStage.Choosing -> title.verb.lemma
                is CardStage.Revealed -> stage.answers.first()
                is CardStage.Checked -> stage.answers.first()
            }

        override val audible get() = setOfNotNull(spoken, example?.es)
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
                    if (row is BookRow.Form) addAll(row.spoken(isOpen = row.slot.formId in openForms))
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
        /** The last question, if its grade can still be taken back. */
        val undoable: OccurrenceKey? = null,
        val today: TodayProgress = TodayProgress(),
    ) : PracticeStep
}

/** Texts with a listening button: every answer of an unfolded row, or all of them read together while it is folded. */
internal fun BookRow.Form.spoken(isOpen: Boolean): List<String> =
    if (isOpen) answers.map { it.answer } else listOf(answers.joinToString { it.answer })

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

/** Why a card is asked in mind although another method was chosen. */
enum class Fallback {
    /** The phone has no Spanish voice that works offline. */
    NO_VOICE,

    /** The phone cannot recognise Spanish speech without a network. */
    NO_SPEECH,

    /** The library has too few forms to make wrong options from. */
    NO_OPTIONS,
}

/** State of one question in the progress bar. */
enum class Mark { WAITING, GRADED, SKIPPED }

data class CardName(val title: FormTitle, val pronoun: String?)

/** Only the two stages after answering carry the solution, so no screen can show it or read it out too early. */
sealed interface CardStage {
    val method: AnswerMethod

    /** The solution is on the screen. */
    val isAnswered: Boolean get() = this is Revealed || this is Checked

    data object InMind : CardStage {
        override val method get() = AnswerMethod.IN_MIND
    }

    /** The infinitive is heard. It is not on the screen unless asked for. */
    data object AudioOnly : CardStage {
        override val method get() = AnswerMethod.AUDIO_ONLY
    }

    /** Waits for a spoken answer. The card can still be revealed, as in mind. */
    data object Speaking : CardStage {
        override val method get() = AnswerMethod.SPOKEN
    }

    data class Choosing(val options: List<String>) : CardStage {
        override val method get() = AnswerMethod.MULTIPLE_CHOICE
    }

    data class Typing(val field: TextFieldState) : CardStage {
        override val method get() = AnswerMethod.TYPED
    }

    /** Not graded yet. [explanation] is about the first of the [answers], null when nobody has written one. */
    data class Revealed(
        val answers: List<String>,
        override val method: AnswerMethod = AnswerMethod.IN_MIND,
        val explanation: ExplainedAnswer? = null,
    ) : CardStage

    /** Graded already; the only way out is the next card. [choice] is null unless an option was picked. */
    data class Checked(
        val answers: List<String>,
        val feedback: Feedback,
        val choice: Choice? = null,
        val explanation: ExplainedAnswer? = null,
        override val method: AnswerMethod = if (choice == null) AnswerMethod.TYPED else AnswerMethod.MULTIPLE_CHOICE,
    ) : CardStage
}

/** The [options] of a question together with the one that was [picked]. */
data class Choice(val options: List<String>, val picked: String)

sealed interface Feedback {
    /** Why the answer was wrong, when that is certain. */
    val diagnosis: AnswerDiagnosis? get() = null

    /**
     * [typedVariant] is what was typed when it does not look like the answer shown, otherwise null.
     * [spelling] is the proper form of an answer that was accepted in spite of its accent.
     */
    data class Right(val helped: Boolean, val typedVariant: String?, val spelling: String? = null) : Feedback

    data class Accent(
        val typed: String,
        val expected: String,
        override val diagnosis: AnswerDiagnosis? = null,
    ) : Feedback

    /**
     * [matches] is empty when the typed form has left the library since. [expected] is the accepted answer nearest to
     * what was typed, null after a choice, where letters are not compared.
     */
    data class OtherForm(
        val typed: String,
        val matches: List<FormSlot>,
        val expected: String? = null,
        override val diagnosis: AnswerDiagnosis? = null,
    ) : Feedback

    /** [expected] as in [OtherForm]. */
    data class Wrong(
        val typed: String,
        val difference: AnswerDifference?,
        val expected: String? = null,
        override val diagnosis: AnswerDiagnosis? = null,
    ) : Feedback

    data object DontKnow : Feedback
}

/** Preferences that can be changed during a round. All of them are stored at once. */
interface OptionActions {
    fun setHideTranslation(isHidden: Boolean)
    fun setAccentPolicy(policy: AccentPolicy)
    fun setSpeechRate(rate: Float)
    fun setAutoPlayTts(isOn: Boolean)
    fun setRoundSize(size: Int)
    fun setNewPerDay(limit: Int?)

    /** Asks the system to fetch Spanish for the recognition of speech. */
    fun downloadSpeech()
}

/** What the book opened from a question can do. */
interface BookActions {
    fun setUnfolded(question: OccurrenceKey, formId: String, isUnfolded: Boolean)
    fun closeBook(question: OccurrenceKey)

    /** Counts from the next round on. Neither this nor the star is help, and no grade changes. */
    fun setFormInPractice(formId: String, isIn: Boolean)
    fun setFavorite(verbId: String, isFavorite: Boolean)
    fun listen(text: String)
    fun retry()
}

/** What the summary of a round can do. */
interface SummaryActions {
    /** Takes back the grade of [question] and returns to it. */
    fun undo(question: OccurrenceKey)
    fun startAnother(correctionsOnly: Boolean)
    fun finish()
}

/** What can be done with the field for an answer. */
interface TypingActions {
    fun insert(char: Char)

    /** Puts the acute accent on the vowel at [index] of the typed text, or takes it off. The cursor stays. */
    fun toggleAccent(index: Int)

    /** The field has just refused a text over the limit. */
    fun refuseTooLong()
    fun check(question: OccurrenceKey)
}

/** Commands name the question they were meant for, so a late tap never reaches another one. */
interface PracticeActions : OptionActions, BookActions, SummaryActions, TypingActions {
    fun setMethod(method: AnswerMethod)
    fun reveal(question: OccurrenceKey)
    fun rate(question: OccurrenceKey, knewIt: Boolean)

    /** The next step of the hint. The second one counts as help. */
    fun hint(question: OccurrenceKey)
    fun showMeaning(question: OccurrenceKey)

    /** Before the solution is visible this counts as help, like the book. */
    fun openCheatSheet(question: OccurrenceKey)
    fun closeCheatSheet()

    /** Shows the infinitive of an audio card. It is the question itself, so this is no help. */
    fun showInfinitive(question: OccurrenceKey)

    /** Answers a multiple choice question with one of its options. */
    fun choose(question: OccurrenceKey, option: String)

    /** Turns the microphone on for one answer, or ends that answer when it is on already. Needs the permission. */
    fun speak(question: OccurrenceKey)

    /** The phone has not recognised the answer, but the user is sure of it. Does nothing in any other situation. */
    fun confirmSpoken(question: OccurrenceKey)

    /** The user has not allowed the microphone. */
    fun refuseMicrophone(question: OccurrenceKey)
    fun dontKnow(question: OccurrenceKey)
    fun openBook(question: OccurrenceKey)
    fun next(question: OccurrenceKey)

    /** Shows another sentence with the same form, after the last one the first again. */
    fun nextExample(question: OccurrenceKey)
    fun retryDraft(question: OccurrenceKey)
}
