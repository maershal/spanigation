package io.github.maershal.spanigation.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** The progress in one step of the path. The steps are defined in the code, so [stepId], e.g. *L01* or *M1*, is no foreign key. */
@Entity(tableName = "course_progress")
data class CourseProgressEntity(
    @PrimaryKey val stepId: String,
    /** Finished short quizzes. */
    @ColumnInfo(defaultValue = "0") val quizzesDone: Int,
    /** UTC milliseconds of the first time the step was passed, or null. */
    val passedAt: Long?,
    /** The best result that passed the step. */
    val bestCorrect: Int?,
    val bestTotal: Int?,
    /** UTC milliseconds. */
    val updatedAt: Long,
)

@Dao
interface CourseProgressDao {
    @Query("SELECT * FROM course_progress")
    fun observeAll(): Flow<List<CourseProgressEntity>>

    @Query("SELECT * FROM course_progress WHERE stepId = :stepId")
    suspend fun get(stepId: String): CourseProgressEntity?

    @Upsert
    suspend fun upsert(row: CourseProgressEntity)
}
