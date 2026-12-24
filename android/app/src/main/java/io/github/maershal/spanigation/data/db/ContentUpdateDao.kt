package io.github.maershal.spanigation.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

/**
 * Changes existing content. Records are updated in place, so nothing that points at them is lost. Only their own
 * ordered parts, such as answers, are deleted, to be inserted again by [ContentInsertDao] in the same transaction.
 */
@Dao
interface ContentUpdateDao {
    @Update
    suspend fun updateVerbs(rows: List<VerbEntity>)

    @Update
    suspend fun updateForms(rows: List<FormEntity>)

    @Update
    suspend fun updateNotApplicable(rows: List<NotApplicableEntity>)

    @Update
    suspend fun updateExercises(rows: List<ExerciseEntity>)

    @Update
    suspend fun updateNotes(rows: List<NoteEntity>)

    @Update
    suspend fun updateBuilds(rows: List<BuildEntity>)

    @Update
    suspend fun updateVerbExamples(rows: List<VerbExampleEntity>)

    @Query("DELETE FROM answers WHERE formId = :formId")
    suspend fun deleteAnswers(formId: String)

    @Query("DELETE FROM exercise_forms WHERE exerciseId = :exerciseId")
    suspend fun deleteExerciseForms(exerciseId: String)

    @Query("DELETE FROM note_examples WHERE category = :category")
    suspend fun deleteNoteExamples(category: String)

    @Query("DELETE FROM build_blocks WHERE formId = :formId AND answer = :answer")
    suspend fun deleteBuildBlocks(formId: String, answer: String)

    /** The sentence itself keeps its revision when only the key of its form changes, so its consent has to go. */
    @Query(
        """
        DELETE FROM hint_permissions
        WHERE exerciseId IN (SELECT exerciseId FROM exercise_forms WHERE formId = :formId)
        """,
    )
    suspend fun withdrawHintPermissions(formId: String)

    @Insert
    suspend fun insertChanges(rows: List<ChangeEntity>)
}
