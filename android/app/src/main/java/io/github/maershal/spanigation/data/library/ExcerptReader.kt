package io.github.maershal.spanigation.data.library

import io.github.maershal.spanigation.data.db.BatchOrigin
import io.github.maershal.spanigation.data.db.ContentMeta
import io.github.maershal.spanigation.data.db.ExcerptDao
import io.github.maershal.spanigation.data.db.toDomain
import io.github.maershal.spanigation.domain.content.ContentPack
import io.github.maershal.spanigation.domain.content.KnownContent
import io.github.maershal.spanigation.domain.library.BuildKey
import io.github.maershal.spanigation.domain.library.LibraryExcerpt
import io.github.maershal.spanigation.domain.library.RecordSource
import io.github.maershal.spanigation.domain.library.StoredRecord

/** Finds what a pack touches. Call it inside one transaction, so that all the parts belong together. */
internal class ExcerptReader(private val dao: ExcerptDao, private val chunkSize: Int, private val draftBase: Long) {
    private var sources = emptyMap<Long, RecordSource>()

    suspend fun read(pack: ContentPack, known: KnownContent): LibraryExcerpt {
        sources = dao.batchSources().associate {
            it.id to RecordSource(it.id, it.titlePl, it.source, isManual = it.origin == BatchOrigin.MANUAL)
        }
        val verbs = inChunks(pack.verbs.map { it.id }, dao::verbs).associate { it.id to stored(it.toDomain(), it.meta) }

        val excludedIds = pack.notApplicable.map { it.slot.formId }
        val slotIds = (pack.forms.map { it.id } + excludedIds).toSet()
        val slotForms = forms(slotIds)
        val notApplicable = inChunks((pack.forms.map { it.slot } + pack.notApplicable.map { it.slot }).map { it.verbId }, dao::notApplicable)
            .associate { row -> row.toDomain().let { it.slot.formId to stored(it, row.meta) } }
            .filterKeys { it in slotIds }

        // Only a form that would change or disappear touches other records, so an unchanged one costs nothing more.
        val touchedForms = excludedIds.filter { it in slotForms } +
            pack.forms.filter { form -> slotForms[form.id]?.let { it.value.answers != form.answers } == true }.map { it.id }
        val renamedVerbs = pack.verbs.filter { verb -> verbs[verb.id]?.let { it.value.lemma != verb.lemma } == true }

        val exercises = inChunks(pack.exercises.map { it.id }, dao::exercises) +
            // Sentences with the same target may be copies.
            inChunks(touchedForms + pack.exercises.map { it.formIds.first() }, dao::activeExercisesUsing)
        val exercisesById = exercises.associate { it.exercise.id to stored(it.toDomain(), it.exercise.meta) }

        val buildForms = pack.builds.map { it.formId } + touchedForms + inChunks(renamedVerbs.map { it.id }, dao::formIdsOfVerbs)
        val blocks = inChunks(buildForms, dao::buildBlocks).groupBy { BuildKey(it.formId, it.answer) }
        val builds = inChunks(buildForms, dao::builds).associate {
            val key = BuildKey(it.formId, it.answer)
            key to stored(it.toDomain(blocks[key].orEmpty()), it.meta)
        }

        val sentenceForms = (pack.exercises + exercisesById.values.map { it.value }).flatMap { it.formIds }
        return LibraryExcerpt(
            baseBatchId = dao.newestBatch(),
            revertedBatches = dao.revertedBatches(),
            known = known,
            verbs = verbs,
            forms = slotForms + forms((sentenceForms + buildForms).toSet() - slotForms.keys),
            exercises = exercisesById,
            notes = inChunks(pack.notes.map { it.category.code }, dao::notes)
                .associate { row -> row.toDomain().let { it.category to stored(it, row.note.meta) } },
            builds = builds,
            notApplicable = notApplicable,
        )
    }

    private suspend fun forms(ids: Collection<String>) =
        inChunks(ids, dao::forms).associate { it.form.id to stored(it.toDomain(), it.form.meta) }

    private fun <T> stored(value: T, meta: ContentMeta): StoredRecord<T> {
        val source = sources.getValue(meta.batchId)
        return StoredRecord(
            value, meta.active, meta.revision, source,
            isCorrection = source.isManual || source.batchId > draftBase,
        )
    }

    private suspend fun <T> inChunks(ids: Collection<String>, read: suspend (List<String>) -> List<T>): List<T> =
        ids.distinct().chunked(chunkSize).flatMap { read(it) }
}
