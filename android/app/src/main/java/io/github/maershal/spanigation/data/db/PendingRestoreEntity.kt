package io.github.maershal.spanigation.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * The rest of a restore that has replaced the tables but not yet the preferences, because the two stores have no
 * common transaction. At most one row, written together with the restored tables and deleted once both files of
 * preferences hold [settings] and [guideProgress]. It is about this phone only, so a backup never contains it.
 */
@Entity(tableName = "pending_restore")
data class PendingRestoreEntity(
    @PrimaryKey val id: String,
    /** Typed preferences as JSON, exactly as in the backup. */
    val settings: String,
    /** Like [settings]; an empty object when the backup is older than this record. */
    val guideProgress: String,
)

@Dao
interface RestoreDao {
    /** Content counts like in the library, so only what is in use. */
    @Query(
        """
        SELECT
            (SELECT COUNT(*) FROM verbs WHERE active) AS verbs,
            (SELECT COUNT(*) FROM forms WHERE active) AS forms,
            (SELECT COUNT(*) FROM exercises WHERE active) AS exercises,
            (SELECT COUNT(*) FROM verb_examples WHERE active) AS examples,
            (SELECT COUNT(*) FROM attempts WHERE voidedAt IS NULL) AS grades,
            (SELECT COUNT(*) FROM review_states) AS schedules,
            (SELECT COUNT(*) FROM drafts WHERE $IS_WAITING) AS drafts,
            EXISTS(SELECT 1 FROM sessions WHERE openKind IS NOT NULL) AS hasOpenRound
        """,
    )
    suspend fun counts(): RestoreCountsRow

    @Query("SELECT * FROM pending_restore LIMIT 1")
    suspend fun pending(): PendingRestoreEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(row: PendingRestoreEntity)

    @Query("DELETE FROM pending_restore WHERE id = :id")
    suspend fun delete(id: String)
}

data class RestoreCountsRow(
    val verbs: Int,
    val forms: Int,
    val exercises: Int,
    val examples: Int,
    val grades: Int,
    val schedules: Int,
    val drafts: Int,
    val hasOpenRound: Boolean,
)
