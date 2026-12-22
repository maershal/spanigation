package io.github.maershal.spanigation.ui.importing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.library.CheckedPack
import io.github.maershal.spanigation.domain.library.ImportDraft
import io.github.maershal.spanigation.domain.library.PackFiles
import io.github.maershal.spanigation.domain.library.PackImport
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

/** [drafts] is null when they cannot be read. */
data class ImportState(val step: ImportStep = ImportStep.Start(), val drafts: List<ImportDraft>? = emptyList())

// Steps with a pack are compared by identity: it can take up to 5 MiB.
sealed interface ImportStep {
    data class Start(val notice: StartNotice? = null) : ImportStep

    data object Checking : ImportStep

    /** [draft] is null when the pack has just been read, and nothing was stored. */
    class Refused(
        val reason: PackResult.Rejected,
        val draft: ImportDraft? = null,
        val failed: Boolean = false,
    ) : ImportStep

    /** [draft] is null until the pack is saved. [failed] means that the last command stored nothing. */
    class Preview(
        val pack: CheckedPack,
        val draft: ImportDraft? = null,
        val isLibraryChanged: Boolean = false,
        val failed: Boolean = false,
    ) : ImportStep
}

enum class StartNotice { NO_TEXT, NO_PICKER, FAILED, DRAFT_GONE, DRAFT_REJECTED }

interface ImportActions {
    /** [text] is null when the clipboard has none. */
    fun paste(text: String?)
    fun openFile(address: String)
    fun pickerMissing()
    fun openDraft(draftId: String)
    fun save()
    fun reject()

    /** Returns to the start; stops a check on its way and forgets a pack that was not saved. */
    fun back()
}

/** The pack lives only here until it is saved, never in navigation arguments or in the saved state of the screen. */
class ImportViewModel(private val files: PackFiles, private val packs: PackImport) : ViewModel(), ImportActions {
    private val step = MutableStateFlow<ImportStep>(ImportStep.Start())
    private var checking: Job? = null
    private var storing = false

    val state: StateFlow<ImportState> = combine(
        step,
        packs.drafts.map<List<ImportDraft>, List<ImportDraft>?> { it }.catch { emit(null) },
        ::ImportState,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ImportState())

    override fun paste(text: String?) {
        if (text.isNullOrBlank()) return showStart(StartNotice.NO_TEXT)
        check { check(text) }
    }

    override fun openFile(address: String) = check {
        when (val text = files.read(address)) {
            is PackResult.Accepted -> check(text.value)
            is PackResult.Rejected -> ImportStep.Refused(text)
        }
    }

    override fun pickerMissing() = showStart(StartNotice.NO_PICKER)

    override fun openDraft(draftId: String) = check {
        val opened = packs.open(draftId)
        when (val pack = opened?.pack) {
            null -> ImportStep.Start(StartNotice.DRAFT_GONE)
            is PackResult.Accepted -> ImportStep.Preview(pack.value, opened.draft, opened.isLibraryChanged)
            is PackResult.Rejected -> ImportStep.Refused(pack, opened.draft)
        }
    }

    override fun save() {
        val shown = step.value as? ImportStep.Preview ?: return
        store(
            from = shown,
            onFailure = ImportStep.Preview(shown.pack, shown.draft, shown.isLibraryChanged, failed = true),
        ) { ImportStep.Preview(shown.pack, packs.save(shown.pack)) }
    }

    override fun reject() {
        val shown = step.value
        val (draft, onFailure) = when (shown) {
            is ImportStep.Preview ->
                shown.draft to ImportStep.Preview(shown.pack, shown.draft, shown.isLibraryChanged, failed = true)
            is ImportStep.Refused -> shown.draft to ImportStep.Refused(shown.reason, shown.draft, failed = true)
            else -> return
        }
        if (draft == null) return
        store(shown, onFailure) {
            packs.reject(draft.id)
            ImportStep.Start(StartNotice.DRAFT_REJECTED)
        }
    }

    override fun back() {
        checking?.cancel()
        step.value = ImportStep.Start()
    }

    private suspend fun check(text: String): ImportStep = when (val pack = packs.check(text)) {
        is PackResult.Accepted -> ImportStep.Preview(pack.value)
        is PackResult.Rejected -> ImportStep.Refused(pack)
    }

    /** A second tap finds the first check already on its way. */
    private fun check(next: suspend () -> ImportStep) {
        if (step.value !is ImportStep.Start) return
        step.value = ImportStep.Checking
        checking = viewModelScope.launch {
            step.value = try {
                next()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ImportStep.Start(StartNotice.FAILED)
            }
        }
    }

    /** Finishes even if the user leaves meanwhile; the result is then shown only by the list of drafts. */
    private fun store(from: ImportStep, onFailure: ImportStep, write: suspend () -> ImportStep) {
        if (storing) return
        storing = true
        viewModelScope.launch {
            val next = try {
                withContext(NonCancellable) { write() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onFailure
            } finally {
                storing = false
            }
            step.compareAndSet(from, next)
        }
    }

    private fun showStart(notice: StartNotice) {
        if (step.value is ImportStep.Start) step.value = ImportStep.Start(notice)
    }
}
