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
        WHERE rejectedAt IS NULL AND packId IS NOT NULL ORDER BY updatedAt DESC, id
        """,
    )
    fun waiting(): Flow<List<DraftRow>>

    @Query(
        "SELECT id, titlePl, baseBatchId, updatedAt FROM drafts " +
            "WHERE id = :id AND rejectedAt IS NULL AND packId IS NOT NULL",
    )
    suspend fun waiting(id: String): DraftRow?

    /** [start] counts from 1. Both numbers count code points, not UTF-16 units. */
    @Query("SELECT substr(content, :start, :length) FROM drafts WHERE id = :id")
    suspend fun contentPart(id: String, start: Int, length: Int): String

    @Query("SELECT id FROM drafts WHERE packId = :packId AND rejectedAt IS NULL AND content = :content LIMIT 1")
    suspend fun waitingWith(packId: String, content: String): String?

    @Insert
    suspend fun insert(draft: DraftEntity)

    @Query("UPDATE drafts SET baseBatchId = :baseBatchId, updatedAt = :now WHERE id = :id")
    suspend fun refresh(id: String, baseBatchId: Long?, now: Long)

    @Query("UPDATE drafts SET rejectedAt = :now, updatedAt = :now WHERE id = :id AND rejectedAt IS NULL")
    suspend fun reject(id: String, now: Long)
}

data class DraftRow(val id: String, val titlePl: String, val baseBatchId: Long?, val updatedAt: Long)
