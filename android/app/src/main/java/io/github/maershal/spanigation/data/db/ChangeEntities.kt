package io.github.maershal.spanigation.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.maershal.spanigation.domain.library.ContentTrust

// Where content came from and how it changed. Room stores enum names, so never rename a constant
// of an enum used in any entity without a migration.

enum class BatchOrigin { BUNDLED, IMPORT, MANUAL }

/**
 * One approved change of the library. Ascending [id] gives the order in which batches can be undone. A batch may
 * have changed nothing: it then only remembers that its draft was approved, and there is nothing to undo.
 */
@Entity(
    tableName = "import_batches",
    foreignKeys = [ForeignKey(DraftEntity::class, ["id"], ["draftId"])],
    indices = [
        Index("packId"),
        // Approving the same draft twice cannot create a second batch.
        Index("draftId", unique = true),
    ],
)
data class ImportBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Null for a manual edit. */
    val packId: String?,
    val titlePl: String,
    val source: String,
    val origin: BatchOrigin,
    val trust: ContentTrust,
    /** SHA-256 of the pack text with LF line endings; null for a manual edit. */
    val contentHash: String?,
    val draftId: String?,
    val createdAt: Long,
    val revertedAt: Long? = null,
)

/** A pack or an edit that waits for a decision and does not affect learning. */
@Entity(tableName = "drafts")
data class DraftEntity(
    @PrimaryKey val id: String,
    val packId: String?,
    val titlePl: String,
    /** The pack in exchange format v1. */
    val content: String,
    /** Latest batch when the preview was made; a newer one means the differences must be refreshed. */
    val baseBatchId: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val rejectedAt: Long? = null,
)

/**
 * One record changed by a batch. A null [before] means the record was new. [recordType] is the name of a
 * [io.github.maershal.spanigation.domain.library.RecordType], and both versions are written by `recordSnapshot`.
 * Rows of type [DECISION] change nothing: they tell what the user chose for one record in conflict.
 */
@Entity(
    tableName = "changes",
    primaryKeys = ["batchId", "recordType", "recordKey"],
    foreignKeys = [ForeignKey(ImportBatchEntity::class, ["id"], ["batchId"])],
    indices = [Index("recordType", "recordKey")],
)
data class ChangeEntity(
    val batchId: Long,
    val recordType: String,
    val recordKey: String,
    val before: String?,
    val after: String?,
) {
    companion object {
        const val DECISION = "DECISION"
    }
}
