package io.github.maershal.spanigation.data.library

import androidx.room.withTransaction
import io.github.maershal.spanigation.data.db.ContentMeta
import io.github.maershal.spanigation.data.db.ImportBatchEntity
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.data.db.toAnswerEntities
import io.github.maershal.spanigation.data.db.toBlockEntities
import io.github.maershal.spanigation.data.db.toEntity
import io.github.maershal.spanigation.data.db.toExampleEntities
import io.github.maershal.spanigation.data.db.toFormEntities
import io.github.maershal.spanigation.domain.content.ValidPack
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.PackJoiner

/**
 * Adds a pack made only of new records, all or nothing. A clash with stored content throws
 * [android.database.sqlite.SQLiteConstraintException] and leaves the library as it was.
 */
class ContentInserter(private val database: SpanigationDatabase) {
    private val dao = database.contentInsertDao()

    /**
     * Returns false, changing nothing, when this bundled pack has been stored before. [intoNewLibrary] runs in the
     * same transaction, but only when nothing had been stored on this device yet.
     */
    suspend fun insertBundledOnce(
        pack: ValidPack,
        batch: ImportBatchEntity,
        intoNewLibrary: suspend () -> Unit = {},
    ): Boolean = database.withTransaction {
        // Checked inside the transaction, so two simultaneous starts cannot both insert.
        val isNew = !dao.hasBundledPack(pack.content.id)
        if (isNew) {
            val isNewLibrary = !dao.hasAnyPack()
            insert(pack, batch)
            if (isNewLibrary) intoNewLibrary()
        }
        isNew
    }

    suspend fun insert(addition: PackJoiner.Addition, batch: ImportBatchEntity) = database.withTransaction {
        insert(ValidPack(addition.content), batch)
        for ((verbId, rank) in addition.ranks) dao.addRank(verbId, rank)
    }

    suspend fun insert(pack: ValidPack, batch: ImportBatchEntity): Long = database.withTransaction {
        val content = pack.content
        dao.upsertCategories(VerbCategory.entries.map { it.toEntity() })
        val batchId = dao.insertBatch(batch)
        val meta = ContentMeta(revision = 1, active = true, batchId = batchId)
        dao.insertVerbs(content.verbs.map { it.toEntity(meta) })
        dao.insertForms(content.forms.map { it.toEntity(meta) })
        dao.insertAnswers(content.forms.flatMap { it.toAnswerEntities() })
        dao.insertNotApplicable(content.notApplicable.map { it.toEntity(meta) })
        dao.insertExercises(content.exercises.map { it.toEntity(meta) })
        dao.insertExerciseForms(content.exercises.flatMap { it.toFormEntities() })
        dao.insertNotes(content.notes.map { it.toEntity(meta) })
        dao.insertNoteExamples(content.notes.flatMap { it.toExampleEntities() })
        dao.insertBuilds(content.builds.map { it.toEntity(meta) })
        dao.insertBuildBlocks(content.builds.flatMap { it.toBlockEntities() })
        dao.insertVerbExamples(content.examples.map { it.toEntity(meta) })
        batchId
    }
}
