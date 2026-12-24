package io.github.maershal.spanigation.data.library

import io.github.maershal.spanigation.data.db.BatchOrigin
import io.github.maershal.spanigation.data.db.ContentMeta
import io.github.maershal.spanigation.data.db.ExcerptDao
import io.github.maershal.spanigation.data.db.toDomain
import io.github.maershal.spanigation.domain.content.CategoryNote
import io.github.maershal.spanigation.domain.content.ContentPack
import io.github.maershal.spanigation.domain.content.Exercise
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.KnownContent
import io.github.maershal.spanigation.domain.content.NotApplicable
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbExample
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.library.BuildKey
import io.github.maershal.spanigation.domain.library.LibraryExcerpt
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.LoggedRecord
import io.github.maershal.spanigation.domain.library.RecordSource
import io.github.maershal.spanigation.domain.library.StoredRecord

/** SQLite in Android 8 accepts at most 999 bound values. */
internal const val MAX_VARIABLES = 900

/**
 * Finds what a pack, or undoing one, touches. Call it inside one transaction, so that all the parts belong together.
 * See [LibraryRepository.excerptFor] for [draftBase].
 */
internal class ExcerptReader(private val dao: ExcerptDao, private val draftBase: Long = Long.MAX_VALUE) {
    private var sources = emptyMap<Long, RecordSource>()

    suspend fun read(pack: ContentPack, known: KnownContent): LibraryExcerpt {
        sources = dao.sources()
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
        val builds = builds(buildForms)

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
            examples = examples(pack.examples.map { it.id }, touchedForms),
        )
    }

    /** The present state of the logged records, of everything that depends on them and of what all these refer to. */
    suspend fun read(log: List<LoggedRecord>): LibraryExcerpt {
        sources = dao.sources()
        val values = log.flatMap { listOfNotNull(it.before?.value, it.after.value) }
        val loggedVerbs = values.filterIsInstance<Verb>().map { it.id }
        val loggedForms = values.filterIsInstance<VerbForm>()
        val loggedBuilds = values.filterIsInstance<FormBuild>()
        val exceptions = values.filterIsInstance<NotApplicable>()
        val loggedExercises = values.filterIsInstance<Exercise>()

        val exercises = (inChunks(loggedExercises.map { it.id }, dao::exercises) +
            inChunks(loggedForms.map { it.id }, dao::activeExercisesUsing))
            .associate { it.exercise.id to stored(it.toDomain(), it.exercise.meta) }

        // Explanations are made from the infinitive, so they depend on the verb as well.
        val buildForms = (loggedBuilds.map { it.formId } + loggedForms.map { it.id } +
            inChunks(loggedVerbs, dao::formIdsOfVerbs)).distinct()
        val builds = builds(buildForms)

        val loggedExamples = values.filterIsInstance<VerbExample>()
        val examples = examples(loggedExamples.map { it.id }, loggedForms.map { it.id })

        val notApplicable = inChunks(
            loggedVerbs + loggedForms.map { it.slot.verbId } + exceptions.map { it.slot.verbId }, dao::notApplicable,
        ).associate { row -> row.toDomain().let { it.slot.formId to stored(it, row.meta) } }
        val forms = forms(
            (buildForms + notApplicable.keys + (loggedExercises + exercises.values.map { it.value }).flatMap { it.formIds } +
                (loggedExamples + examples.values.map { it.value }).map { it.formId }).distinct(),
        )
        val verbIds = loggedVerbs + forms.values.map { it.value.slot.verbId } + notApplicable.values.map { it.value.slot.verbId }
        return LibraryExcerpt(
            baseBatchId = dao.newestBatch(),
            revertedBatches = dao.revertedBatches(),
            verbs = inChunks(verbIds, dao::verbs).associate { it.id to stored(it.toDomain(), it.meta) },
            forms = forms,
            exercises = exercises,
            notes = inChunks(values.filterIsInstance<CategoryNote>().map { it.category.code }, dao::notes)
                .associate { row -> row.toDomain().let { it.category to stored(it, row.note.meta) } },
            builds = builds,
            notApplicable = notApplicable,
            examples = examples,
        )
    }

    /** Those with the given IDs, and those in use that show one of the forms. */
    private suspend fun examples(ids: List<String>, formIds: List<String>): Map<String, StoredRecord<VerbExample>> =
        (inChunks(ids, dao::verbExamples) + inChunks(formIds, dao::activeVerbExamplesOf))
            .associate { it.id to stored(it.toDomain(), it.meta) }

    private suspend fun builds(formIds: Collection<String>): Map<BuildKey, StoredRecord<FormBuild>> {
        val blocks = inChunks(formIds, dao::buildBlocks).groupBy { BuildKey(it.formId, it.answer) }
        return inChunks(formIds, dao::builds).associate {
            val key = BuildKey(it.formId, it.answer)
            key to stored(it.toDomain(blocks[key].orEmpty()), it.meta)
        }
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
        ids.distinct().chunked(MAX_VARIABLES).flatMap { read(it) }
}

/** Every batch by its ID, as the source of the records it changed. */
internal suspend fun ExcerptDao.sources(): Map<Long, RecordSource> = batchSources().associate {
    it.id to RecordSource(it.id, it.titlePl, it.source, isManual = it.origin == BatchOrigin.MANUAL)
}
