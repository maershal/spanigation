package io.github.maershal.spanigation.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Never select `content` whole: a pack takes up to 5 MiB, while Android reads rows through a window of about
 * 2 MiB and fails on a longer one.
 */
@Dao
interface DraftDao {
    @Query(
        """
        SELECT id, titlePl, baseBatchId, updatedAt FROM drafts
        WHERE $IS_WAITING ORDER BY updatedAt DESC, id
        """,
    )
    fun waiting(): Flow<List<DraftRow>>

    @Query("SELECT id, titlePl, baseBatchId, updatedAt FROM drafts WHERE id = :id AND $IS_WAITING")
    suspend fun waiting(id: String): DraftRow?

    /** [start] counts from 1. Both numbers count code points, not UTF-16 units. */
    @Query("SELECT substr(content, :start, :length) FROM drafts WHERE id = :id")
    suspend fun contentPart(id: String, start: Int, length: Int): String

    @Query("SELECT id FROM drafts WHERE packId = :packId AND $IS_WAITING AND content = :content LIMIT 1")
    suspend fun waitingWith(packId: String, content: String): String?

    @Insert
    suspend fun insert(draft: DraftEntity)

    @Query("UPDATE drafts SET baseBatchId = :baseBatchId, updatedAt = :now WHERE id = :id")
    suspend fun refresh(id: String, baseBatchId: Long?, now: Long)

    @Query("UPDATE drafts SET rejectedAt = :now, updatedAt = :now WHERE id = :id AND $IS_WAITING")
    suspend fun reject(id: String, now: Long)

    /** The batch made by approving the draft, or null. */
    @Query("SELECT id FROM import_batches WHERE draftId = :draftId")
    suspend fun approvedAs(draftId: String): Long?

    @Query(
        """
        SELECT COALESCE(SUM(`before` IS NULL), 0) AS added, COALESCE(SUM(`before` IS NOT NULL), 0) AS changed
        FROM changes WHERE batchId = :batchId AND recordType <> '${ChangeEntity.DECISION}'
        """,
    )
    suspend fun changeCounts(batchId: Long): ChangeCountsRow

    /**
     * Whether a newer release of the bundled pack is still to be decided about: the library has another one, this
     * one is not in force, and its text is neither waiting among the drafts nor rejected.
     */
    @Query(
        """
        SELECT EXISTS(SELECT 1 FROM import_batches WHERE packId = :packId AND origin = 'BUNDLED')
            AND NOT EXISTS(
                SELECT 1 FROM import_batches
                WHERE packId = :packId AND contentHash = :contentHash AND revertedAt IS NULL
            )
            AND NOT EXISTS(
                SELECT 1 FROM drafts WHERE packId = :packId AND content = :content
                AND NOT EXISTS (SELECT 1 FROM import_batches WHERE draftId = drafts.id)
            )
        """,
    )
    fun canBeOffered(packId: String, contentHash: String, content: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM import_batches WHERE revertedAt >= :time)")
    suspend fun wasAnythingRevertedSince(time: Long): Boolean
}

/** An approved draft is recognised by its batch, so both facts are always stored together. */
private const val IS_WAITING = "rejectedAt IS NULL AND packId IS NOT NULL " +
    "AND NOT EXISTS (SELECT 1 FROM import_batches WHERE draftId = drafts.id)"

data class ChangeCountsRow(val added: Int, val changed: Int)

data class DraftRow(val id: String, val titlePl: String, val baseBatchId: Long?, val updatedAt: Long)
