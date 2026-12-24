package io.github.maershal.spanigation.ui.confusion

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.learning.ProgressPeriod
import io.github.maershal.spanigation.domain.learning.ProgressRepository
import io.github.maershal.spanigation.domain.learning.SessionRepository
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The chosen period outlives the process. */
class ConfusionViewModel(
    progress: ProgressRepository,
    private val sessions: SessionRepository,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val period = MutableStateFlow(
        ConfusionState.PERIODS.find { it.name == saved.get<String>(PERIOD) } ?: ConfusionState().period,
    )
    private val start = MutableStateFlow(SniperStart.READY)
    private var busy = false

    private val content: Flow<ConfusionContent> =
        combine(progress.confusions, period, ConfusionContent::of).catch { emit(ConfusionContent.Failed) }

    val state: StateFlow<ConfusionState> = combine(content, period, start, ::ConfusionState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ConfusionState(period = period.value))

    fun choosePeriod(chosen: ProgressPeriod) {
        saved[PERIOD] = chosen.name
        period.value = chosen
    }

    /** Always typed, because only typing shows which form comes to mind. The method chosen for other rounds stays. */
    fun practise(formIds: List<String>) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            start.value = try {
                when (sessions.startSniper(formIds, AnswerMethod.TYPED)) {
                    is StartResult.Started -> SniperStart.OPENED
                    is StartResult.AlreadyOpen -> SniperStart.BLOCKED
                    is StartResult.NothingToAsk -> SniperStart.NOTHING
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                SniperStart.FAILED
            } finally {
                busy = false
            }
        }
    }

    /** The navigation or the notice has been dealt with. */
    fun settle() {
        start.value = SniperStart.READY
    }

    private companion object {
        const val PERIOD = "period"
    }
}
