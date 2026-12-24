package io.github.maershal.spanigation.ui.progress

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.PracticeOverview
import io.github.maershal.spanigation.domain.learning.ProgressPeriod
import io.github.maershal.spanigation.domain.learning.ProgressRepository
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionRepository
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The chosen period outlives the process. */
@OptIn(ExperimentalCoroutinesApi::class)
class ProgressViewModel(
    progress: ProgressRepository,
    private val sessions: SessionRepository,
    private val settings: SettingsRepository,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private data class Command(val opensPractice: Boolean = false, val failed: Boolean = false)

    private val period = MutableStateFlow(
        ProgressPeriod.entries.find { it.name == saved.get<String>(PERIOD) } ?: ProgressState().period,
    )
    private val command = MutableStateFlow(Command())
    private var busy = false

    private val practice: Flow<PracticeOverview?> =
        settings.settings.map { it.practiceSet to it.roundSize }.distinctUntilChanged().flatMapLatest { (set, roundSize) ->
            sessions.overview(ItemKind.FORM, SessionFilter(set), roundSize).map<PracticeOverview, PracticeOverview?> { it }
        }.onStart { emit(null) }

    private val content: Flow<ProgressContent> =
        combine(period.flatMapLatest(progress::progress), practice) { stats, practice ->
            ProgressContent.Ready(stats, practice) as ProgressContent
        }.catch { emit(ProgressContent.Failed) }

    val state: StateFlow<ProgressState> =
        combine(content, period, settings.settings, command) { content, period, settings, command ->
            ProgressState(content, period, settings.dailyGoal, command.opensPractice, command.failed)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressState(period = period.value))

    fun choosePeriod(chosen: ProgressPeriod) {
        saved[PERIOD] = chosen.name
        period.value = chosen
    }

    fun setGoal(goal: Int) = execute {
        settings.setDailyGoal(goal)
        false
    }

    /** The same round as from "Dzisiaj": only mistakes from the practice set. */
    fun repeatMistakes() = execute {
        val chosen = settings.settings.first()
        val request = SessionRequest(
            ItemKind.FORM, SessionFilter(chosen.practiceSet), correctionsOnly = true, chosen.answerMethod, chosen.roundSize,
        )
        sessions.start(request) !is StartResult.NothingToAsk
    }

    fun practiceOpened() = command.update { it.copy(opensPractice = false) }

    /** [action] returns whether the practice screen should open. */
    private fun execute(action: suspend () -> Boolean) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            command.value = try {
                Command(opensPractice = action())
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
        const val PERIOD = "period"
    }
}
