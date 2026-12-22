package io.github.maershal.spanigation.domain.library

import java.time.Instant
import kotlinx.coroutines.flow.Flow

/**
 * One logged change of the content: an approved pack or a manual edit. The deck stored at the first start has
 * no log of what it changed. It is the base of the library, never one of these.
 */
data class LibraryChange(
    val batchId: Long,
    val titlePl: String,
    val source: String,
    val isManual: Boolean,
    val madeAt: Instant,
)

/** What undoing does to one record. Nothing is ever deleted. */
enum class UndoEffect {
    /** The record goes back to not being in use. */
    WITHDRAWN,

    /** The change had withdrawn the record, so it comes back. */
    RESTORED,

    /** The previous version replaces the present one. */
    CHANGED,
}

/** [now] and [after] are shown to the user: exercises come as [FilledExercise]. */
data class UndoneRecord(
    val type: RecordType,
    val key: String,
    val effect: UndoEffect,
    val now: Any,
    val after: Any,
    /** Sentences that stay in use, but will have another answer. */
    val affected: Affected = Affected(),
)

/** One exact record that makes undoing unsafe. */
sealed interface UndoBlocker {
    val type: RecordType
    val key: String

    /** What last changed the record that stands in the way. */
    val source: RecordSource?

    /** The record is not as the change left it, so undoing would silently drop a later correction. */
    data class ChangedLater(
        override val type: RecordType,
        override val key: String,
        override val source: RecordSource?,
    ) : UndoBlocker

    /** The record stays in use, but would no longer fit [neededKey]. */
    data class StillNeeds(
        override val type: RecordType,
        override val key: String,
        val neededKey: String,
        override val source: RecordSource?,
    ) : UndoBlocker
}

/**
 * What undoing [change] would do to the library as it is now. Nothing has been stored. Equal previews mean the same
 * state of the library: both batch numbers and the present revision of every record in [plan] are a part of it.
 */
data class UndoPreview(
    val change: LibraryChange,
    /** See [LibraryExcerpt.baseBatchId]. */
    val baseBatchId: Long?,
    /** See [LibraryExcerpt.revertedBatches]. */
    val revertedBatches: Int,
    /** Newer changes in the order in which they have to be undone before this one. */
    val undoFirst: List<LibraryChange>,
    val blockers: List<UndoBlocker>,
    val records: List<UndoneRecord>,
    val plan: ImportPlan,
) {
    val isAllowed: Boolean get() = undoFirst.isEmpty() && blockers.isEmpty()

    val counts: UndoCounts get() = UndoCounts.of(records.map { it.effect })
}

data class UndoCounts(val withdrawn: Int = 0, val restored: Int = 0, val changed: Int = 0) {
    companion object {
        fun of(effects: List<UndoEffect>) = UndoCounts(
            withdrawn = effects.count { it == UndoEffect.WITHDRAWN },
            restored = effects.count { it == UndoEffect.RESTORED },
            changed = effects.count { it == UndoEffect.CHANGED },
        )
    }
}

sealed interface UndoResult {
    /** Undone, now or by an earlier call for the same change. */
    data class Undone(val counts: UndoCounts) : UndoResult

    /** Nothing was stored: the library is not the one the user has seen, or something blocks undoing. */
    data class NotUndone(val now: UndoPreview) : UndoResult
}

/** Undoes changes of the content, from the newest one. Learning history and the log itself always stay. */
interface ChangeHistory {
    /** Changes that have not been undone, the newest first. Only the first one can be undone. */
    val undoable: Flow<List<LibraryChange>>

    /** Only reads. Null when the change has been undone, or there is nothing to undo. */
    suspend fun preview(batchId: Long): UndoPreview?

    /**
     * All or nothing. Call it only when the user has asked for it after seeing [seen]. It undoes exactly this change:
     * a repeated call, even after a restart, never reaches the one before it.
     */
    suspend fun undo(seen: UndoPreview): UndoResult
}
