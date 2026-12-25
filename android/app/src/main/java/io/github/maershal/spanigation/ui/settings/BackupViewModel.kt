package io.github.maershal.spanigation.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.backup.BackupCounts
import io.github.maershal.spanigation.domain.backup.BackupResult
import io.github.maershal.spanigation.domain.backup.PersonalBackup
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [mayHaveLeftPartialFile]: an incomplete document could not be deleted, also after a cancellation. */
data class BackupState(val step: BackupStep = BackupStep.Ready, val mayHaveLeftPartialFile: Boolean = false)

sealed interface BackupStep {
    data object Ready : BackupStep
    data object Preparing : BackupStep

    /** The private file waits for a place. [isPickerOpen] keeps a new activity from opening a second picker. */
    data class Choosing(val fileName: String, val isPickerOpen: Boolean = false) : BackupStep
    data object Copying : BackupStep
    data class Done(val bytes: Long, val counts: BackupCounts) : BackupStep
    data class Failed(val reason: BackupFailure) : BackupStep

    val isWorking get() = this is Preparing || this is Choosing || this is Copying
}

enum class BackupFailure { NOT_MADE, NOT_CHECKED, DRAFT_NOT_SAVED }

interface BackupActions {
    fun prepare()

    /** Call it just before opening the picker. */
    fun pickerOpened()
    fun pickerMissing()

    /** [address] is null when the user has left the picker without a choice. */
    fun picked(address: String?)
    fun cancel()
}

/** Leaving the screen ends the work, and [backup] then cleans up by itself. */
class BackupViewModel(private val backup: PersonalBackup) : ViewModel(), BackupActions {
    private val mutableState = MutableStateFlow(BackupState())
    private var work: Job? = null

    val state: StateFlow<BackupState> = mutableState.asStateFlow()

    override fun prepare() {
        if (state.value.step.isWorking) return
        run(BackupStep.Preparing) { backup.prepare() }
    }

    override fun pickerOpened() = mutableState.update { state ->
        val step = state.step
        if (step is BackupStep.Choosing) state.copy(step = step.copy(isPickerOpen = true)) else state
    }

    override fun pickerMissing() = discard(BackupStep.Failed(BackupFailure.NOT_MADE))

    /** The process may have been killed under the picker, so the answer can come to a new view model that has asked for nothing. */
    override fun picked(address: String?) {
        if (address == null) return discard(BackupStep.Ready)
        run(BackupStep.Copying) {
            backup.save(address, onPartialFile = { mutableState.update { it.copy(mayHaveLeftPartialFile = true) } })
        }
    }

    override fun cancel() = discard(BackupStep.Ready)

    /** The counts of a saved copy would look like those of the data that are about to replace the present ones. */
    fun forgetResult() = mutableState.update { if (it.step is BackupStep.Done) it.copy(step = BackupStep.Ready) else it }

    private fun discard(next: BackupStep) {
        // Before cancelling, because the work may answer at once that a partial file was left.
        mutableState.value = BackupState(next)
        work?.cancel()
        work = viewModelScope.launch { backup.discard() }
    }

    private fun run(step: BackupStep, call: suspend () -> BackupResult) {
        mutableState.value = BackupState(step)
        work = viewModelScope.launch {
            val next = when (val result = call()) {
                is BackupResult.Prepared -> BackupStep.Choosing(result.fileName)
                is BackupResult.Saved -> BackupStep.Done(result.bytes, result.counts)
                BackupResult.Unchecked -> BackupStep.Failed(BackupFailure.NOT_CHECKED)
                BackupResult.DraftSaveFailed -> BackupStep.Failed(BackupFailure.DRAFT_NOT_SAVED)
                BackupResult.Failed -> BackupStep.Failed(BackupFailure.NOT_MADE)
            }
            mutableState.update { it.copy(step = next) }
        }
    }
}
