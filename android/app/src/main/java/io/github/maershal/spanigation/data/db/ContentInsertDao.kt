package io.github.maershal.spanigation.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert

/** Adds new content. A clash with an existing row aborts the statement and so the whole transaction. */
@Dao
interface ContentInsertDao {
    @Query("SELECT EXISTS(SELECT 1 FROM import_batches WHERE packId = :packId AND origin = 'BUNDLED')")
    suspend fun hasBundledPack(packId: String): Boolean

    @Upsert
    suspend fun upsertCategories(rows: List<CategoryEntity>)

    @Insert
    suspend fun insertBatch(row: ImportBatchEntity): Long

    @Insert
    suspend fun insertVerbs(rows: List<VerbEntity>)

    @Insert
    suspend fun insertForms(rows: List<FormEntity>)

    @Insert
    suspend fun insertAnswers(rows: List<AnswerEntity>)

    @Insert
    suspend fun insertNotApplicable(rows: List<NotApplicableEntity>)

    @Insert
    suspend fun insertExercises(rows: List<ExerciseEntity>)

    @Insert
    suspend fun insertExerciseForms(rows: List<ExerciseFormEntity>)

    @Insert
    suspend fun insertNotes(rows: List<NoteEntity>)

    @Insert
    suspend fun insertNoteExamples(rows: List<NoteExampleEntity>)

    @Insert
    suspend fun insertBuilds(rows: List<BuildEntity>)

    @Insert
    suspend fun insertBuildBlocks(rows: List<BuildBlockEntity>)
}
