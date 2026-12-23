package io.github.maershal.spanigation.ui.practiceset

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.PoolSize
import io.github.maershal.spanigation.domain.library.PracticeSetDraft
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PracticeSetState(
    /** Null until the library and the stored set have been read. */
    val draft: PracticeSetDraft? = null,
    /** Null until counted for the first time. After a change it shows the previous numbers for a moment. */
    val size: PoolSize? = null,
    val readFailed: Boolean = false,
    val saveFailed: Boolean = false,
    /** Stored, so the screen may close. */
    val isApplied: Boolean = false,
)

interface PracticeSetActions {
    fun change(change: (PracticeSetDraft) -> PracticeSetDraft)
    fun apply()
}

/** Edits a copy of the stored set. Leaving without [apply] changes nothing, and no open round ever changes. */
@OptIn(FlowPreview::class)
class PracticeSetViewModel(
    private val library: LibraryRepository,
    private val settings: SettingsRepository,
) : ViewModel(), PracticeSetActions {
    private val mutableState = MutableStateFlow(PracticeSetState())
    val state: StateFlow<PracticeSetState> = mutableState.asStateFlow()
    private var isSaving = false

    init {
        viewModelScope.launch {
            try {
                val draft = PracticeSetDraft.of(settings.settings.first().practiceSet, library.practiceChoices())
                mutableState.update { it.copy(draft = draft) }
                mutableState.map { it.draft }.filterNotNull().distinctUntilChanged().debounce(QUICK_TAPS)
                    .collectLatest { current ->
                        val size = current.toFilter()?.let { library.countFormPool(it) } ?: PoolSize(0, 0)
                        mutableState.update { it.copy(size = size) }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutableState.update { it.copy(readFailed = true) }
            }
        }
    }

    override fun change(change: (PracticeSetDraft) -> PracticeSetDraft) =
        mutableState.update { it.copy(draft = it.draft?.let(change), saveFailed = false) }

    override fun apply() {
        val set = mutableState.value.draft?.toFilter() ?: return
        if (isSaving) return
        isSaving = true
        viewModelScope.launch {
            try {
                settings.setPracticeSet(set)
                mutableState.update { it.copy(isApplied = true) }
            } catch (_: IOException) {
                mutableState.update { it.copy(saveFailed = true) }
            } finally {
                isSaving = false
            }
        }
    }

    private companion object {
        /** Several choices made one after another are counted once. */
        val QUICK_TAPS = 100.milliseconds
    }
}
