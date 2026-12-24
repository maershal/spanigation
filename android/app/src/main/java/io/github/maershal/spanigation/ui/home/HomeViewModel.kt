package io.github.maershal.spanigation.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.AppInfo
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.PracticeOverview
import io.github.maershal.spanigation.domain.learning.ProgressRepository
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionRepository
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.LibrarySummary
import io.github.maershal.spanigation.domain.library.PackRelease
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.domain.settings.ThemeChoice
import io.github.maershal.spanigation.ui.progress.DailyGoal
import java.io.IOException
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [summary] is null until the library has been read, or when it cannot be read. */
data class HomeState(
    val appInfo: AppInfo,
    val deck: StarterDeckState = StarterDeckState.Preparing,
    /** The importer offers approved packs of the app that the library lacks. */
    val areUpdatesOffered: Boolean = false,
    val summary: LibrarySummary? = null,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    /** The last chosen theme that could not be stored; [theme] is still the stored one. */
    val unsavedTheme: ThemeChoice? = null,
    val practice: PracticeInfo = PracticeInfo.Loading,
    val command: CommandState = CommandState(),
    /** Null until today's answers have been counted, or when they cannot be. */
    val goal: DailyGoal? = null,
)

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
    ) : PracticeInfo
}

/** [openPractice] asks the screen to navigate once; [failed] means that the last command stored nothing. */
data class CommandState(val openPractice: Boolean = false, val failed: Boolean = false)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    appInfo: AppInfo,
    library: LibraryRepository,
    starterDeck: StateFlow<StarterDeckState>,
    availableUpdates: Flow<List<PackRelease>>,
    private val sessions: SessionRepository,
    private val settings: SettingsRepository,
    progress: ProgressRepository,
) : ViewModel() {
    // A database that cannot be opened is reported through starterDeck and must not crash the screen.
    private val summary: Flow<LibrarySummary?> =
        library.summary.map<LibrarySummary, LibrarySummary?> { it }.catch { emit(null) }

    private val deck: Flow<Pair<StarterDeckState, Boolean>> =
        combine(starterDeck, availableUpdates.onStart { emit(emptyList()) }.catch { emit(emptyList()) }) { state, updates ->
            state to updates.isNotEmpty()
        }

    private var shownSet: FormFilter? = null

    private val practice: Flow<PracticeInfo> =
        settings.settings.map { it.practiceSet to it.roundSize }.distinctUntilChanged().flatMapLatest { (set, roundSize) ->
            sessions.overview(ItemKind.FORM, SessionFilter(set), roundSize)
                .map<PracticeOverview, PracticeInfo> {
                    val isEmpty = it.available == 0 && it.nextDueDay == null
                    PracticeInfo.Ready(
                        it, set, isAllSwitchedOff = isEmpty && library.countFormPool(set, ignoresExclusions = true).cards > 0,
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
    private val unsavedTheme = MutableStateFlow<ThemeChoice?>(null)

    private val theme = combine(settings.settings, unsavedTheme) { stored, unsaved -> stored.theme to unsaved }

    private val goal: Flow<DailyGoal?> =
        combine(progress.answersToday, settings.settings) { answers, settings -> DailyGoal(answers, settings.dailyGoal) }
            .map<DailyGoal, DailyGoal?> { it }
            .onStart { emit(null) }
            .catch { emit(null) }

    val state: StateFlow<HomeState> =
        combine(deck, summary, theme, practice, command) { deck, summary, theme, practice, command ->
            HomeState(appInfo, deck.first, deck.second, summary, theme.first, theme.second, practice, command)
        }.combine(goal) { state, goal -> state.copy(goal = goal) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState(appInfo))

    /** Also retries a failed choice: storing the same theme again changes nothing. */
    fun setTheme(theme: ThemeChoice) {
        viewModelScope.launch {
            unsavedTheme.value = try {
                settings.setTheme(theme)
                null
            } catch (_: IOException) {
                theme
            }
        }
    }

    /** Opens the stored round; a second tap finds the round planned by the first one. */
    fun start(correctionsOnly: Boolean) = execute {
        val chosen = settings.settings.first()
        val request = SessionRequest(
            ItemKind.FORM, SessionFilter(chosen.practiceSet), correctionsOnly, chosen.answerMethod, chosen.roundSize,
        )
        sessions.start(request) !is StartResult.NothingToAsk
    }

    fun endRound(sessionId: String) = execute {
        sessions.close(sessionId)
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
