package io.github.maershal.spanigation.ui.quiz

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.exercises.InSentence
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.PracticeOverview
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionRepository
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.ExerciseChoices
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class QuizHomeState(
    val content: QuizContent = QuizContent.Loading,
    val picks: QuizPicks = QuizPicks(),
    /** Asks the screen to navigate once. */
    val opensQuiz: Boolean = false,
    /** The last command stored nothing. */
    val failed: Boolean = false,
)

sealed interface QuizContent {
    data object Loading : QuizContent

    /** The library is still being filled for the first time. */
    data object Preparing : QuizContent

    data object Failed : QuizContent

    /** The library has no sentence that could be asked. */
    data object Empty : QuizContent

    /**
     * [overview] describes the sentences that pass [filter], and [inSentence] those of the round "W zdaniu". It is null
     * until the library has their pack.
     */
    data class Ready(
        val choices: ExerciseChoices,
        val filter: SessionFilter,
        val overview: PracticeOverview,
        val inSentence: PracticeOverview? = null,
    ) : QuizContent {
        val shortage: Shortage?
            get() = when {
                overview.available > 0 || overview.nextDueDay != null -> null
                filter.forms.pronouns.isNotEmpty() -> Shortage.PRONOUNS
                filter.forms != FormFilter() -> Shortage.SET
                else -> Shortage.CHOICE
            }
    }
}

/** Why no sentence is left, although the library has some. */
enum class Shortage {
    /** Sentences do not say which pronoun of a person they mean, so a set narrowed to some pronouns leaves them out. */
    PRONOUNS,

    /** The practice set, perhaps together with the level and topic. */
    SET,

    /** The level and topic together, or everything is switched off in practice. */
    CHOICE,
}

/** What the user has chosen for the next quiz. Null means any [level] or [topic]. */
data class QuizPicks(
    val level: Level? = null,
    val topic: String? = null,
    val method: AnswerMethod = AnswerMethod.TYPED,
    val hideTense: Boolean = false,
    val hidePerson: Boolean = false,
) {
    /** Without what the library no longer offers. */
    fun within(choices: ExerciseChoices) = copy(
        level = level?.takeIf { it in choices.levels },
        topic = topic?.takeIf { it in choices.topics },
        hideTense = hideTense && choices.canHideCategory,
        hidePerson = hidePerson && choices.canHidePerson,
    )

    fun toFilter(set: FormFilter) = SessionFilter(set, setOfNotNull(level), setOfNotNull(topic), hideTense, hidePerson)
}

/** The choices for quizzes outlive the process. The practice set and the length of a round are shared with practice. */
@OptIn(ExperimentalCoroutinesApi::class)
class QuizHomeViewModel(
    private val library: LibraryRepository,
    private val sessions: SessionRepository,
    private val settings: SettingsRepository,
    starterDeck: StateFlow<StarterDeckState>,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private data class Command(val opensQuiz: Boolean = false, val failed: Boolean = false)

    private data class Query(val choices: ExerciseChoices, val filter: SessionFilter, val roundSize: Int)

    private val picks = MutableStateFlow(
        QuizPicks(
            level = Level.entries.find { it.name == saved.get<String>(LEVEL) },
            topic = saved[TOPIC],
            method = if (saved.get<Boolean>(IN_MIND) == true) AnswerMethod.IN_MIND else AnswerMethod.TYPED,
            hideTense = saved[HIDE_TENSE] ?: false,
            hidePerson = saved[HIDE_PERSON] ?: false,
        ),
    )
    private val command = MutableStateFlow(Command())
    private var busy = false

    private val content: Flow<QuizContent> =
        combine(library.changes.map { library.exerciseChoices() }, picks, settings.settings) { choices, picks, settings ->
            Query(choices, picks.within(choices).toFilter(settings.practiceSet), settings.roundSize)
        }.distinctUntilChanged().flatMapLatest { (choices, filter, roundSize) ->
            if (choices.sentences == 0) {
                flowOf(QuizContent.Empty)
            } else {
                val overview = sessions.overview(ItemKind.EXERCISE, filter, roundSize)
                if (InSentence.TOPIC in choices.topics) {
                    val own = sessions.overview(ItemKind.EXERCISE, inSentence(filter.forms), roundSize)
                    combine(overview, own) { all, inSentence -> QuizContent.Ready(choices, filter, all, inSentence) }
                } else {
                    overview.map { QuizContent.Ready(choices, filter, it) }
                }
            }
        }.catch { emit(QuizContent.Failed) }

    val state: StateFlow<QuizHomeState> = combine(content, picks, starterDeck, command) { content, picks, deck, command ->
        QuizHomeState(
            content = if (content == QuizContent.Empty && deck == StarterDeckState.Preparing) QuizContent.Preparing else content,
            picks = if (content is QuizContent.Ready) picks.within(content.choices) else picks,
            opensQuiz = command.opensQuiz,
            failed = command.failed,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QuizHomeState())

    fun choose(change: QuizPicks) {
        saved[LEVEL] = change.level?.name
        saved[TOPIC] = change.topic
        saved[IN_MIND] = change.method == AnswerMethod.IN_MIND
        saved[HIDE_TENSE] = change.hideTense
        saved[HIDE_PERSON] = change.hidePerson
        picks.value = change
    }

    /** Opens the stored quiz; a second tap finds the one planned by the first. */
    fun start(correctionsOnly: Boolean) = execute {
        val chosen = settings.settings.first()
        val own = picks.value.within(library.exerciseChoices())
        val request = SessionRequest(
            ItemKind.EXERCISE, own.toFilter(chosen.practiceSet), correctionsOnly, own.method, chosen.roundSize,
        )
        sessions.start(request) !is StartResult.NothingToAsk
    }

    /** Always typed, and from every level: what the user picks for other quizzes does not apply here. */
    fun startInSentence() = execute {
        val chosen = settings.settings.first()
        val request = SessionRequest(
            ItemKind.EXERCISE, inSentence(chosen.practiceSet), answerMethod = AnswerMethod.TYPED, maxQuestions = chosen.roundSize,
        )
        sessions.start(request) !is StartResult.NothingToAsk
    }

    private fun inSentence(set: FormFilter) = SessionFilter(set, topics = setOf(InSentence.TOPIC))

    fun endRound(sessionId: String) = execute {
        sessions.close(sessionId)
        false
    }

    fun quizOpened() = command.update { it.copy(opensQuiz = false) }

    /** [action] returns whether the quiz should open. */
    private fun execute(action: suspend () -> Boolean) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            command.value = try {
                Command(opensQuiz = action())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Command(failed = true)
            } finally {
                busy = false
            }
        }
    }

    private companion object {
        const val LEVEL = "level"
        const val TOPIC = "topic"
        const val IN_MIND = "inMind"
        const val HIDE_TENSE = "hideTense"
        const val HIDE_PERSON = "hidePerson"
    }
}
