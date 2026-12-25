package io.github.maershal.spanigation.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Sets and lists of the owner, the ones changed last first. */
@Dao
interface SavedSetsDao {
    @Query("SELECT * FROM saved_sets ORDER BY updatedAt DESC, id")
    fun sets(): Flow<List<SavedSetEntity>>

    @Upsert
    suspend fun putSet(row: SavedSetEntity)

    @Query("UPDATE saved_sets SET name = :name, updatedAt = :now WHERE id = :id")
    suspend fun updateSetName(id: String, name: String, now: Long)

    @Query("DELETE FROM saved_sets WHERE id = :id")
    suspend fun deleteSet(id: String)

    @Query("SELECT * FROM verb_lists ORDER BY updatedAt DESC, id")
    fun lists(): Flow<List<VerbListEntity>>

    @Query("SELECT * FROM verb_lists WHERE id = :id")
    suspend fun list(id: String): VerbListEntity?

    @Upsert
    suspend fun putList(row: VerbListEntity)

    @Query("DELETE FROM verb_lists WHERE id = :id")
    suspend fun deleteList(id: String)

    /** One transaction, so that two quick changes cannot lose each other. [change] gives null to leave the list as it is. */
    @Transaction
    suspend fun changeList(id: String, change: (VerbListEntity) -> VerbListEntity?) {
        list(id)?.let(change)?.let { putList(it) }
    }
}
