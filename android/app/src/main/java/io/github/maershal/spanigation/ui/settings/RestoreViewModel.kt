package io.github.maershal.spanigation.ui.settings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.backup.PersonalRestore
import io.github.maershal.spanigation.domain.backup.RestoreCheck
import io.github.maershal.spanigation.domain.backup.RestorePreview
import io.github.maershal.spanigation.domain.backup.RestoreProblem
import io.github.maershal.spanigation.domain.backup.RestoreResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface RestoreStep {
    data object Ready : RestoreStep
    data object Checking : RestoreStep
    data class Preview(val preview: RestorePreview) : RestoreStep
    data object Replacing : RestoreStep
    data object Done : RestoreStep
    data class Refused(val problem: RestoreProblem) : RestoreStep

    /** This process cannot go on, whether the restore has succeeded or left everything as it was. */
    data class RestartNeeded(val isRestored: Boolean) : RestoreStep

    /** Something of the restore is on the screen that a new copy must not interfere with. */
    val isBusy get() = this is Checking || this is Preview || this is Replacing || this is RestartNeeded
}

interface RestoreActions {
    /** [address] is null when the user has left the picker without a choice. */
    fun picked(address: String?)
    fun pickerMissing()

    /** Stops the check or leaves the preview. Nothing has changed until then. */
    fun cancel()

    /** Only for a tap that follows the preview and a confirmation. */
    fun replace()
}

/**
 * The checked copy waits in a private file. [saved] remembers only that there is one, so a process killed while the
 * present data were being saved comes back to the same preview. [cleaning] outlives this screen.
 */
class RestoreViewModel(
    private val restore: PersonalRestore,
    private val saved: SavedStateHandle,
    private val cleaning: CoroutineScope,
) : ViewModel(), RestoreActions {
    private val mutableStep = MutableStateFlow<RestoreStep>(RestoreStep.Ready)
    private var work: Job? = null

    val step: StateFlow<RestoreStep> = mutableStep.asStateFlow()

    init {
        if (saved.get<Boolean>(IS_PREVIEWED) == true) check(null)
    }

    override fun picked(address: String?) {
        if (address != null && !step.value.isBusy) check(address)
    }

    override fun pickerMissing() {
        mutableStep.value = RestoreStep.Refused(RestoreProblem.FAILED)
    }

    override fun cancel() {
        if (step.value !is RestoreStep.Checking && step.value !is RestoreStep.Preview) return
        work?.cancel()
        show(RestoreStep.Ready)
        cleaning.launch { restore.discard() }
    }

    override fun replace() {
        if (step.value !is RestoreStep.Preview) return
        show(RestoreStep.Replacing)
        work = viewModelScope.launch {
            show(
                when (restore.replace()) {
                    RestoreResult.DONE -> RestoreStep.Done
                    // The whole app gives way to a screen that finishes it.
                    RestoreResult.UNFINISHED -> RestoreStep.Ready
                    RestoreResult.FAILED -> RestoreStep.Refused(RestoreProblem.FAILED)
                    RestoreResult.RESTART_NEEDED -> RestoreStep.RestartNeeded(isRestored = true)
                    RestoreResult.FAILED_RESTART_NEEDED -> RestoreStep.RestartNeeded(isRestored = false)
                },
            )
        }
    }

    override fun onCleared() {
        cleaning.launch { restore.discard() }
    }

    private fun check(address: String?) {
        show(RestoreStep.Checking)
        work = viewModelScope.launch {
            show(
                when (val result = restore.check(address)) {
                    is RestoreCheck.Accepted -> RestoreStep.Preview(result.preview)
                    is RestoreCheck.Refused -> RestoreStep.Refused(result.problem)
                },
            )
        }
    }

    private fun show(next: RestoreStep) {
        saved[IS_PREVIEWED] = next is RestoreStep.Preview
        mutableStep.value = next
    }

    private companion object {
        const val IS_PREVIEWED = "restore_previewed"
    }
}
