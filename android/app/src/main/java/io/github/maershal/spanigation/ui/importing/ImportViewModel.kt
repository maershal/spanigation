package io.github.maershal.spanigation.ui.importing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.library.ApprovalResult
import io.github.maershal.spanigation.domain.library.BundledPacks
import io.github.maershal.spanigation.domain.library.CheckedPack
import io.github.maershal.spanigation.domain.library.ConflictId
import io.github.maershal.spanigation.domain.library.Decision
import io.github.maershal.spanigation.domain.library.ImportDraft
import io.github.maershal.spanigation.domain.library.OpenedDraft
import io.github.maershal.spanigation.domain.library.PackFiles
import io.github.maershal.spanigation.domain.library.PackImport
import io.github.maershal.spanigation.domain.library.PackRelease
import io.github.maershal.spanigation.domain.library.Resolution
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** [drafts] is null when they cannot be read. */
data class ImportState(
    val step: ImportStep = ImportStep.Start(),
    val drafts: List<ImportDraft>? = emptyList(),
    /** Approved packs of the app that the library lacks, in the order in which to add them. */
    val updates: List<PackUpdate> = emptyList(),
)

data class PackUpdate(val release: PackRelease, val titlePl: String)

sealed interface ImportStep {
    data class Start(val notice: StartNotice? = null) : ImportStep

    data object Checking : ImportStep

    /** [draft] is null when the pack has just been read, and nothing was stored. */
    class Refused(
        val reason: PackResult.Rejected,
        val draft: ImportDraft? = null,
        val failed: Boolean = false,
    ) : ImportStep

    /**
     * [draft] is null until the pack is saved; only a saved one can be decided about and approved.
     * [isInterrupted] means that an approval stored nothing, because the library had changed under the preview.
     * [failed] means that the last command stored nothing for another reason.
     */
    data class Preview(
        val pack: CheckedPack,
        val draft: ImportDraft? = null,
        val isLibraryChanged: Boolean = false,
        val isInterrupted: Boolean = false,
        val decisions: Map<ConflictId, Decision> = emptyMap(),
        /** What the [decisions] lead to, or null while it is being checked. */
        val resolution: Resolution? = null,
        val failed: Boolean = false,
    ) : ImportStep

    data class Approved(val titlePl: String, val result: ApprovalResult.Approved) : ImportStep

    /** Packs of the app are being added one by one. [number] counts from 1. */
    data class AddingAll(val titlePl: String, val number: Int, val total: Int) : ImportStep

    /** [packs] of [total] were added, with [added] and [changed] records. The [skipped] ones are still offered. */
    data class AddedAll(
        val total: Int,
        val packs: Int = 0,
        val added: Int = 0,
        val changed: Int = 0,
        val skipped: List<SkippedPack> = emptyList(),
    ) : ImportStep
}

data class SkippedPack(val titlePl: String, val reason: SkipReason)

enum class SkipReason {
    /** It meets a conflict or would withdraw something, so the user has to see it first. */
    NEEDS_DECISION,

    /** It did not pass the check, e.g. because it refers to a pack that the library lacks. */
    REFUSED,

    /** It could not be read or stored. The packs after it were not tried. */
    FAILED,
}

enum class StartNotice { NO_TEXT, NO_PICKER, FAILED, DRAFT_GONE, DRAFT_REJECTED }

interface ImportActions {
    /** [text] is null when the clipboard has none. */
    fun paste(text: String?)
    fun openFile(address: String)
    fun pickerMissing()
    fun openDraft(draftId: String)

    /** Shows what a pack of the app would change. It goes the same way as any other pack. */
    fun openUpdate(release: PackRelease)

    /**
     * Adds all the offered packs of the app in their order. Only for a tap that follows a confirmation. A pack that
     * needs a decision is left for [openUpdate].
     */
    fun addAllUpdates()
    fun save()
    fun decide(conflict: ConflictId, decision: Decision)

    /** Only for a tap that follows the preview and a confirmation. */
    fun approve()
    fun reject()

    /**
     * Returns to the start; stops a check on its way and forgets a pack that was not saved. It also stops adding all
     * packs: those already added stay, and the current one is added whole or not at all.
     */
    fun back()
}

/** The pack lives only here until it is saved, never in navigation arguments or in the saved state of the screen. */
class ImportViewModel(
    private val files: PackFiles,
    private val packs: PackImport,
    private val bundled: BundledPacks,
) : ViewModel(), ImportActions {
    private val step = MutableStateFlow<ImportStep>(ImportStep.Start())
    private var checking: Job? = null
    private var resolving: Job? = null
    private var storing = false

    val state: StateFlow<ImportState> = combine(
        step,
        packs.drafts.map<List<ImportDraft>, List<ImportDraft>?> { it }.catch { emit(null) },
        bundled.availableUpdates.map { releases ->
            releases.map { PackUpdate(it, bundled.titlePl(it) ?: it.packId) }
        }.onStart { emit(emptyList()) }.catch { emit(emptyList()) },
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
        packs.open(draftId)?.let { show(it) } ?: ImportStep.Start(StartNotice.DRAFT_GONE)
    }

    override fun openUpdate(release: PackRelease) = check { check(bundled.read(release)) }

    override fun addAllUpdates() {
        val updates = state.value.updates
        if (step.value !is ImportStep.Start || updates.isEmpty()) return
        step.value = ImportStep.AddingAll(updates.first().titlePl, number = 1, total = updates.size)
        checking = viewModelScope.launch { step.value = addAll(updates) }
    }

    private suspend fun addAll(updates: List<PackUpdate>): ImportStep.AddedAll {
        var result = ImportStep.AddedAll(total = updates.size)
        updates.forEachIndexed { index, update ->
            step.value = ImportStep.AddingAll(update.titlePl, index + 1, updates.size)
            val reason = try {
                when (val pack = packs.check(bundled.read(update.release))) {
                    is PackResult.Rejected -> SkipReason.REFUSED
                    is PackResult.Accepted -> if (needsDecision(pack.value)) {
                        SkipReason.NEEDS_DECISION
                    } else {
                        val stored = packs.saveAndApprove(pack.value)
                        result = result.copy(
                            packs = result.packs + 1,
                            added = result.added + stored.added,
                            changed = result.changed + stored.changed,
                        )
                        null
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                SkipReason.FAILED
            }
            if (reason != null) result = result.copy(skipped = result.skipped + SkippedPack(update.titlePl, reason))
            // Trouble with reading or storing would most likely meet the next packs as well.
            if (reason == SkipReason.FAILED) return result
        }
        return result
    }

    private suspend fun needsDecision(pack: CheckedPack): Boolean = withContext(Dispatchers.Default) {
        val resolution = pack.resolve(emptyMap())
        resolution !is Resolution.Ready || resolution.plan.withdrawn > 0
    }

    override fun save() {
        val shown = step.value as? ImportStep.Preview ?: return
        store(shown, onFailure = shown.copy(failed = true)) {
            resolved(ImportStep.Preview(shown.pack, packs.save(shown.pack)))
        }
    }

    override fun decide(conflict: ConflictId, decision: Decision) {
        val shown = step.value as? ImportStep.Preview ?: return
        if (storing || shown.draft == null || decision !in conflict.conflict.decisions) return
        val next = shown.copy(decisions = shown.decisions + (conflict to decision), resolution = null, failed = false)
        step.value = next
        resolving?.cancel()
        resolving = viewModelScope.launch { step.compareAndSet(next, resolved(next)) }
    }

    override fun approve() {
        val shown = step.value as? ImportStep.Preview ?: return
        val draft = shown.draft ?: return
        if (shown.resolution !is Resolution.Ready) return
        store(shown, onFailure = shown.copy(failed = true)) {
            when (val result = packs.approve(draft.id, shown.pack, shown.decisions)) {
                is ApprovalResult.Approved -> ImportStep.Approved(draft.titlePl, result)
                // Old decisions were about other differences, so none is carried over.
                is ApprovalResult.LibraryChanged -> show(result.draft, isInterrupted = true)
                is ApprovalResult.NotReady -> shown.copy(resolution = result.resolution)
                ApprovalResult.Gone -> ImportStep.Start(StartNotice.DRAFT_GONE)
            }
        }
    }

    override fun reject() {
        val shown = step.value
        val (draft, onFailure) = when (shown) {
            is ImportStep.Preview -> shown.draft to shown.copy(failed = true)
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

    private suspend fun show(opened: OpenedDraft, isInterrupted: Boolean = false): ImportStep =
        when (val pack = opened.pack) {
            is PackResult.Accepted ->
                resolved(ImportStep.Preview(pack.value, opened.draft, opened.isLibraryChanged, isInterrupted))
            is PackResult.Rejected -> ImportStep.Refused(pack, opened.draft)
        }

    private suspend fun resolved(preview: ImportStep.Preview): ImportStep.Preview =
        preview.copy(resolution = withContext(Dispatchers.Default) { preview.pack.resolve(preview.decisions) })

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
