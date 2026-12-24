package io.github.maershal.spanigation.data.db

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction

/**
 * Read-only queries for comparing a pack with the library. Withdrawn rows are included unless the query says
 * otherwise, because their IDs are taken. Lists must be split into chunks by the caller.
 */
@Dao
interface ExcerptDao {
    @Query("SELECT MAX(id) FROM import_batches")
    suspend fun newestBatch(): Long?

    @Query("SELECT COUNT(*) FROM import_batches WHERE revertedAt IS NOT NULL")
    suspend fun revertedBatches(): Int

    @Query("SELECT id, titlePl, source, origin FROM import_batches")
    suspend fun batchSources(): List<BatchSourceRow>

    @Query("SELECT * FROM verbs WHERE id IN (:ids)")
    suspend fun verbs(ids: List<String>): List<VerbEntity>

    @Transaction
    @Query("SELECT * FROM forms WHERE id IN (:ids)")
    suspend fun forms(ids: List<String>): List<FormWithAnswers>

    @Query("SELECT * FROM not_applicable WHERE verbId IN (:verbIds)")
    suspend fun notApplicable(verbIds: List<String>): List<NotApplicableEntity>

    @Transaction
    @Query("SELECT * FROM notes WHERE category IN (:categories)")
    suspend fun notes(categories: List<String>): List<NoteWithExamples>

    @Transaction
    @Query("SELECT * FROM exercises WHERE id IN (:ids)")
    suspend fun exercises(ids: List<String>): List<ExerciseWithForms>

    @Transaction
    @Query(
        """
        SELECT * FROM exercises
        WHERE active AND id IN (SELECT exerciseId FROM exercise_forms WHERE formId IN (:formIds))
        """,
    )
    suspend fun activeExercisesUsing(formIds: List<String>): List<ExerciseWithForms>

    @Query("SELECT id FROM forms WHERE verbId IN (:verbIds)")
    suspend fun formIdsOfVerbs(verbIds: List<String>): List<String>

    @Query("SELECT * FROM builds WHERE formId IN (:formIds)")
    suspend fun builds(formIds: List<String>): List<BuildEntity>

    @Query("SELECT * FROM build_blocks WHERE formId IN (:formIds) ORDER BY position")
    suspend fun buildBlocks(formIds: List<String>): List<BuildBlockEntity>

    @Query("SELECT * FROM verb_examples WHERE id IN (:ids)")
    suspend fun verbExamples(ids: List<String>): List<VerbExampleEntity>

    @Query("SELECT * FROM verb_examples WHERE active AND formId IN (:formIds)")
    suspend fun activeVerbExamplesOf(formIds: List<String>): List<VerbExampleEntity>
}

data class BatchSourceRow(val id: Long, val titlePl: String, val source: String, val origin: BatchOrigin)

/** Room does not promise any order of related rows; sort them by position. */
data class ExerciseWithForms(
    @Embedded val exercise: ExerciseEntity,
    @Relation(parentColumn = "id", entityColumn = "exerciseId") val forms: List<ExerciseFormEntity>,
)
