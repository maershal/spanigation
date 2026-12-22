package io.github.maershal.spanigation.ui.undo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.library.ChangeHistory
import io.github.maershal.spanigation.domain.library.LibraryChange
import io.github.maershal.spanigation.domain.library.UndoCounts
import io.github.maershal.spanigation.domain.library.UndoPreview
import io.github.maershal.spanigation.domain.library.UndoResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UndoState(val step: UndoStep = UndoStep.Choice(), val changes: Changes = Changes.Loading)

sealed interface Changes {
    data object Loading : Changes

    data object Failed : Changes

    /** The newest first. */
    data class Ready(val list: List<LibraryChange>) : Changes
}

sealed interface UndoStep {
    data class Choice(val notice: UndoNotice? = null) : UndoStep

    data object Checking : UndoStep

    /**
     * [isInterrupted] means that nothing was undone, because the library had changed under the preview.
     * [failed] means that nothing was undone for another reason.
     */
    data class Preview(
        val preview: UndoPreview,
        val isInterrupted: Boolean = false,
        val failed: Boolean = false,
    ) : UndoStep

    data class Done(val titlePl: String, val counts: UndoCounts) : UndoStep
}

enum class UndoNotice { FAILED, GONE }

interface UndoActions {
    fun show(batchId: Long)

    /** Only for a tap that follows the preview and a confirmation. */
    fun undo()

    /** Returns to the list of changes. */
    fun back()
}

/** After a restart it starts from the list, so a confirmation given earlier never applies to another change. */
class UndoViewModel(private val history: ChangeHistory) : ViewModel(), UndoActions {
    private val step = MutableStateFlow<UndoStep>(UndoStep.Choice())
    private var checking: Job? = null
    private var storing = false

    val state: StateFlow<UndoState> = combine(
        step,
        history.undoable.map<List<LibraryChange>, Changes> { Changes.Ready(it) }.catch { emit(Changes.Failed) },
        ::UndoState,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UndoState())

    override fun show(batchId: Long) {
        if (step.value !is UndoStep.Choice) return
        step.value = UndoStep.Checking
        checking = viewModelScope.launch {
            step.value = try {
                history.preview(batchId)?.let { UndoStep.Preview(it) } ?: UndoStep.Choice(UndoNotice.GONE)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                UndoStep.Choice(UndoNotice.FAILED)
            }
        }
    }

    override fun undo() {
        val shown = step.value as? UndoStep.Preview ?: return
        if (storing || !shown.preview.isAllowed) return
        storing = true
        viewModelScope.launch {
            val next = try {
                // Finishes even if the user leaves meanwhile; the list then shows the result.
                when (val result = withContext(NonCancellable) { history.undo(shown.preview) }) {
                    is UndoResult.Undone -> UndoStep.Done(shown.preview.change.titlePl, result.counts)
                    is UndoResult.NotUndone -> UndoStep.Preview(result.now, isInterrupted = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                shown.copy(failed = true)
            } finally {
                storing = false
            }
            step.compareAndSet(shown, next)
        }
    }

    override fun back() {
        checking?.cancel()
        step.value = UndoStep.Choice()
    }
}
