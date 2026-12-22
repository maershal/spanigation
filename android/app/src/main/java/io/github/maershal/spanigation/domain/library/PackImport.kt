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

/** A pack that passed every automatic check. [text] is exactly what was read. Nothing is stored yet. */
class CheckedPack(val text: String, val comparison: PackComparison)

/** A stored pack that waits for a decision. It does not affect the library or learning. */
data class ImportDraft(val id: String, val titlePl: String, val savedAt: Instant)

/**
 * A draft checked again on opening. It may be refused now, for example when a form it needs has been withdrawn.
 * [isLibraryChanged] means that the differences are not the ones seen when the draft was saved.
 */
class OpenedDraft(val draft: ImportDraft, val pack: PackResult<CheckedPack>, val isLibraryChanged: Boolean)

/** Checks packs and keeps drafts. Nothing here changes the library: approving is a separate step. */
interface PackImport {
    /** Drafts that wait for a decision, the newest first. */
    val drafts: Flow<List<ImportDraft>>

    /** Only reads. */
    suspend fun check(text: String): PackResult<CheckedPack>

    /** Stores the pack together with the state of the library it was compared with. The same text is kept only once. */
    suspend fun save(pack: CheckedPack): ImportDraft

    /** Only reads. Null when the draft no longer waits for a decision. */
    suspend fun open(draftId: String): OpenedDraft?

    /** The draft is no longer offered. Rejecting it again changes nothing. */
    suspend fun reject(draftId: String)
}
