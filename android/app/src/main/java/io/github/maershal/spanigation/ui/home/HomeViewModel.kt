package io.github.maershal.spanigation.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.course.CourseSummary
import io.github.maershal.spanigation.domain.exercises.GrammarExercise
import io.github.maershal.spanigation.domain.learning.AnswerPace
import io.github.maershal.spanigation.domain.learning.HardForm
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.PracticeOverview
import io.github.maershal.spanigation.domain.learning.ProgressPeriod
import io.github.maershal.spanigation.domain.learning.ProgressRepository
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionRepository
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.learning.TimedRound
import io.github.maershal.spanigation.domain.learning.WeeklyInsight
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.PackRelease
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.ui.progress.GoalWall
import io.github.maershal.spanigation.ui.progress.goalWall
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
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeState(
    val deck: StarterDeckState = StarterDeckState.Preparing,
    /** The importer offers approved packs of the app that the library lacks. */
    val areUpdatesOffered: Boolean = false,
    val practice: PracticeInfo = PracticeInfo.Loading,
    val command: CommandState = CommandState(),
    /** Null until today's answers have been counted, or when they cannot be. */
    val wall: GoalWall? = null,
    /** Null until they have been counted, which takes longer than the rest, or when they cannot be. */
    val recent: Recent? = null,
    /** Null until it has been read, or when the library has no forms for the path. */
    val course: CourseSummary? = null,
    /** Null until it is known, and then nothing is proposed. */
    val grammar: GrammarExercise? = null,
    /** Null until it has been counted, or when it cannot be. */
    val insight: WeeklyInsight? = null,
)

/** Days in a row with an answer, and the form that went worst in the last week, if any did. */
data class Recent(val streak: Int, val hardest: HardForm?)

sealed interface PracticeInfo {
    data object Loading : PracticeInfo

    data object Failed : PracticeInfo

    /** Another set has just been chosen and its cards are being counted. */
    data object Switching : PracticeInfo

    /** [overview] describes what [set] holds. [isAllSwitchedOff]: it would hold cards, but all of them are off. */
    data class Ready(
        val overview: PracticeOverview,
        val set: FormFilter = FormFilter(),
        val isAllSwitchedOff: Boolean = false,
        /** Rounds to choose by time. Empty when a round is open or there is nothing to ask. */
        val timedRounds: List<TimedRound> = emptyList(),
    ) : PracticeInfo
}

/** [openPractice] asks the screen to navigate once; [failed] means that the last command stored nothing. */
data class CommandState(val openPractice: Boolean = false, val failed: Boolean = false)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    library: LibraryRepository,
    starterDeck: StateFlow<StarterDeckState>,
    availableUpdates: Flow<List<PackRelease>>,
    private val sessions: SessionRepository,
    private val settings: SettingsRepository,
    progress: ProgressRepository,
    course: Flow<CourseSummary?> = flowOf(null),
    grammar: Flow<GrammarExercise?> = flowOf(null),
) : ViewModel() {
    private val deck: Flow<Pair<StarterDeckState, Boolean>> =
        combine(starterDeck, availableUpdates.onStart { emit(emptyList()) }.catch { emit(emptyList()) }) { state, updates ->
            state to updates.isNotEmpty()
        }

    private data class NextRound(val set: FormFilter, val size: Int, val newPerDay: Int?, val method: AnswerMethod)

    private var shownSet: FormFilter? = null

    private val practice: Flow<PracticeInfo> =
        settings.settings.map { NextRound(it.practiceSet, it.roundSize, it.newPerDay, it.answerMethod) }.distinctUntilChanged()
            .flatMapLatest { (set, roundSize, newPerDay, method) ->
                sessions.overview(ItemKind.FORM, SessionFilter(set), roundSize, newPerDay)
                    .map<PracticeOverview, PracticeInfo> {
                        val isEmpty = it.available == 0 && it.newCount == 0 && it.nextDueDay == null
                        PracticeInfo.Ready(
                            it, set, isAllSwitchedOff = isEmpty && library.countFormPool(set, ignoresExclusions = true).cards > 0,
                            timedRounds = if (it.open == null && it.available > 0) {
                                AnswerPace.rounds(sessions.secondsPerCard(method), it.available)
                            } else {
                                emptyList()
                            },
                        )
                    }
                    .onStart {
                        // Counting takes a moment in a big library, and the numbers of the old set would mislead.
                        if (shownSet != null && shownSet != set) emit(PracticeInfo.Switching)
                        shownSet = set
                    }
            }.catch { emit(PracticeInfo.Failed) }

    private val command = MutableStateFlow(CommandState())
    private var busy = false

    private val wall: Flow<GoalWall?> =
        goalWall(progress, settings)
            .map<GoalWall, GoalWall?> { it }
            .onStart { emit(null) }
            .catch { emit(null) }

    private val recent: Flow<Recent?> =
        // All of the progress would be read again after every answer, for these two alone.
        combine<_, _, Recent?>(progress.streak, progress.hardestForm(ProgressPeriod.WEEK)) { streak, hardest ->
            Recent(streak.current, hardest)
        }
            .onStart { emit(null) }
            .catch { emit(null) }

    /** Parts that the rest of the screen does not wait for. */
    private data class Extras(val course: CourseSummary?, val grammar: GrammarExercise?, val insight: WeeklyInsight?)

    private val extras: Flow<Extras> = combine(course.orNull(), grammar.orNull(), progress.weeklyInsight.orNull(), ::Extras)

    val state: StateFlow<HomeState> =
        combine(deck, practice, command, wall, recent) { deck, practice, command, wall, recent ->
            HomeState(deck.first, deck.second, practice, command, wall, recent)
        }.combine(extras) { state, extras -> state.copy(course = extras.course, grammar = extras.grammar, insight = extras.insight) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    /** Opens the stored round; a second tap finds the round planned by the first one. */
    fun start(correctionsOnly: Boolean) = start(correctionsOnly, isLimited = true)

    /** The user wants new forms although today's are done. */
    fun startBeyondLimit() = start(correctionsOnly = false, isLimited = false)

    /** An ordinary round, only with another number of cards. The settings stay as they are. */
    fun startTimed(round: TimedRound) = start(correctionsOnly = false, isLimited = true, cards = round.cards)

    private fun start(correctionsOnly: Boolean, isLimited: Boolean, cards: Int? = null) = execute {
        val chosen = settings.settings.first()
        val request = SessionRequest(
            ItemKind.FORM, SessionFilter(chosen.practiceSet), correctionsOnly, chosen.answerMethod,
            cards ?: chosen.roundSize,
            chosen.newPerDay.takeIf { isLimited },
        )
        sessions.start(request) !is StartResult.NothingToAsk
    }

    /** Ends the open round, also when the screen still shows one that has just been replaced from another section. */
    fun endRound(sessionId: String) = execute {
        if (!sessions.close(sessionId)) sessions.resume(ItemKind.FORM)?.let { sessions.close(it.id) }
        false
    }

    fun practiceOpened() = command.update { it.copy(openPractice = false) }

    /** [action] returns whether the practice screen should open. */
    private fun execute(action: suspend () -> Boolean) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            command.value = try {
                CommandState(openPractice = action())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                CommandState(failed = true)
            } finally {
                busy = false
            }
        }
    }
}

/** Null before the first value and after a failure. */
private fun <T : Any> Flow<T?>.orNull(): Flow<T?> = onStart { emit(null) }.catch { emit(null) }
