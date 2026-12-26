package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.content.PackResult
import java.time.Instant
import kotlinx.coroutines.flow.Flow

/** Reads the one document the user has picked. */
interface PackFiles {
    /**
     * The text of the document at [address], at most 5 MiB whatever size the document claims to have.
     * Cancelling the caller stops the reading and closes the document.
     */
    suspend fun read(address: String): PackResult<String>
}

/**
 * A pack that passed every automatic check. [text] is exactly what was read, [library] is what it was compared with.
 * Nothing is stored yet. Compared by identity, because the text can take up to 5 MiB.
 */
class CheckedPack(val text: String, val comparison: PackComparison, private val library: LibraryExcerpt) {
    /** What the library would become. For a large pack call it off the main thread. */
    fun resolve(decisions: Map<ConflictId, Decision>): Resolution = PackResolver.resolve(comparison, library, decisions)
}

/** A stored pack that waits for a decision. It does not affect the library or learning. */
data class ImportDraft(val id: String, val titlePl: String, val savedAt: Instant)

/**
 * A draft checked again on opening. It may be refused now, for example when a form it needs has been withdrawn.
 * [isLibraryChanged] means that the differences are not the ones seen when the draft was saved.
 */
class OpenedDraft(val draft: ImportDraft, val pack: PackResult<CheckedPack>, val isLibraryChanged: Boolean)

sealed interface ApprovalResult {
    /** Stored, now or by an earlier call for the same draft. Both numbers are zero when nothing had to change. */
    data class Approved(val added: Int, val changed: Int) : ApprovalResult

    /** Nothing was stored: the library is not the one the user has seen. [draft] holds the differences of now. */
    class LibraryChanged(val draft: OpenedDraft) : ApprovalResult

    /** Nothing was stored: a conflict has no decision, or the decisions do not fit together. */
    class NotReady(val resolution: Resolution) : ApprovalResult

    /** The draft was rejected or never existed. */
    data object Gone : ApprovalResult
}

/** Checks packs and keeps drafts. Only [approve] and [saveAndApprove] change the library. */
interface PackImport {
    /** Drafts that wait for a decision, the newest first. */
    val drafts: Flow<List<ImportDraft>>

    /** Only reads. */
    suspend fun check(text: String): PackResult<CheckedPack>

    /** Stores the pack together with the state of the library it was compared with. The same text is kept only once. */
    suspend fun save(pack: CheckedPack): ImportDraft

    /** Only reads. Null when the draft no longer waits for a decision. */
    suspend fun open(draftId: String): OpenedDraft?

    /**
     * The way from a draft to the library, all or nothing. Call it only when the user has asked for it after
     * seeing [seen], which must come from this draft. Learning history is never touched.
     */
    suspend fun approve(draftId: String, seen: CheckedPack, decisions: Map<ConflictId, Decision>): ApprovalResult

    /**
     * [save] and [approve] in one step, for a pack that leaves nothing to decide. Call it only for an approved release
     * of the app, when the user has agreed to add it without a preview. Unless the pack is approved it throws and
     * stores nothing, not even a draft.
     */
    suspend fun saveAndApprove(pack: CheckedPack): ApprovalResult.Approved

    /** The draft is no longer offered. Rejecting it again, or after it was approved, changes nothing. */
    suspend fun reject(draftId: String)
}
