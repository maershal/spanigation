package io.github.maershal.spanigation.data.db

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** The log of changes. Undoing marks a batch and never deletes its log. */
@Dao
interface ChangeLogDao {
    /** Without the base deck and approvals that changed nothing: neither has a log of changed records. */
    @Query("SELECT * FROM import_batches WHERE $CAN_BE_UNDONE ORDER BY id DESC")
    fun undoable(): Flow<List<ImportBatchEntity>>

    /** As [undoable], from [batchId] up. */
    @Query("SELECT * FROM import_batches WHERE id >= :batchId AND $CAN_BE_UNDONE ORDER BY id DESC")
    suspend fun undoableFrom(batchId: Long): List<ImportBatchEntity>

    @Query("SELECT * FROM changes WHERE batchId = :batchId AND recordType <> '${ChangeEntity.DECISION}'")
    suspend fun changesOf(batchId: Long): List<ChangeEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM import_batches WHERE id = :batchId AND revertedAt IS NOT NULL)")
    suspend fun isReverted(batchId: Long): Boolean

    /** Also makes a new version of the library: see `LibraryExcerpt.revertedBatches`. */
    @Query("UPDATE import_batches SET revertedAt = :now WHERE id = :batchId AND revertedAt IS NULL")
    suspend fun markReverted(batchId: Long, now: Long): Int
}

private const val CAN_BE_UNDONE = "revertedAt IS NULL AND EXISTS (SELECT 1 FROM changes " +
    "WHERE batchId = import_batches.id AND recordType <> '${ChangeEntity.DECISION}')"
