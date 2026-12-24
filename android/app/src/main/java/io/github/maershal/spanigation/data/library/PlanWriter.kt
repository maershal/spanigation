package io.github.maershal.spanigation.data.library

import io.github.maershal.spanigation.data.content.recordSnapshot
import io.github.maershal.spanigation.data.db.ChangeEntity
import io.github.maershal.spanigation.data.db.ContentMeta
import io.github.maershal.spanigation.data.db.ImportBatchEntity
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.data.db.toAnswerEntities
import io.github.maershal.spanigation.data.db.toBlockEntities
import io.github.maershal.spanigation.data.db.toEntity
import io.github.maershal.spanigation.data.db.toExampleEntities
import io.github.maershal.spanigation.data.db.toFormEntities
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.Conflict
import io.github.maershal.spanigation.domain.library.ConflictId
import io.github.maershal.spanigation.domain.library.Decision
import io.github.maershal.spanigation.domain.library.ImportPlan
import io.github.maershal.spanigation.domain.library.RecordChange
import io.github.maershal.spanigation.domain.library.RecordType
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Writes a checked plan. Call it inside a transaction in which the plan was made. */
internal class PlanWriter(database: SpanigationDatabase) {
    private val inserts = database.contentInsertDao()
    private val updates = database.contentUpdateDao()

    /** Stores the approved [plan] as a new batch with its log. */
    suspend fun approve(batch: ImportBatchEntity, plan: ImportPlan, decisions: Map<ConflictId, Decision>) {
        val batchId = inserts.insertBatch(batch)
        inserts.upsertCategories(VerbCategory.entries.map { it.toEntity() })
        store(plan, batchId)
        updates.insertChanges(
            log(batchId, RecordType.VERB, plan.verbs) + log(batchId, RecordType.FORM, plan.forms) +
                log(batchId, RecordType.EXERCISE, plan.exercises) + log(batchId, RecordType.NOTE, plan.notes) +
                log(batchId, RecordType.BUILD, plan.builds) +
                log(batchId, RecordType.NOT_APPLICABLE, plan.notApplicable) +
                log(batchId, RecordType.EXAMPLE, plan.examples) + log(batchId, decisions),
        )
    }

    /** [batchId] is the batch being undone. Every record gets a new revision, even when an old version returns. */
    suspend fun undo(batchId: Long, plan: ImportPlan) = store(plan, batchId)

    private suspend fun store(plan: ImportPlan, batchId: Long) {
        // Parents first: a new form may belong to a new verb, and a new sentence may ask for a new form.
        plan.verbs.store(inserts::insertVerbs, updates::updateVerbs) { it.value.toEntity(it.meta(batchId)) }
        plan.forms.store(inserts::insertForms, updates::updateForms) { it.value.toEntity(it.meta(batchId)) }
        for (form in plan.forms.stored()) {
            updates.deleteAnswers(form.id)
            // A stored form is in the plan only if its answers change or it goes away or comes back.
            updates.withdrawHintPermissions(form.id)
        }
        inserts.insertAnswers(plan.forms.flatMap { it.value.toAnswerEntities() })
        plan.notApplicable.store(inserts::insertNotApplicable, updates::updateNotApplicable) {
            it.value.toEntity(it.meta(batchId))
        }
        plan.exercises.store(inserts::insertExercises, updates::updateExercises) { it.value.toEntity(it.meta(batchId)) }
        for (exercise in plan.exercises.stored()) updates.deleteExerciseForms(exercise.id)
        inserts.insertExerciseForms(plan.exercises.flatMap { it.value.toFormEntities() })
        plan.notes.store(inserts::insertNotes, updates::updateNotes) { it.value.toEntity(it.meta(batchId)) }
        for (note in plan.notes.stored()) updates.deleteNoteExamples(note.category.code)
        inserts.insertNoteExamples(plan.notes.flatMap { it.value.toExampleEntities() })
        plan.builds.store(inserts::insertBuilds, updates::updateBuilds) { it.value.toEntity(it.meta(batchId)) }
        for (build in plan.builds.stored()) updates.deleteBuildBlocks(build.formId, build.answer)
        inserts.insertBuildBlocks(plan.builds.flatMap { it.value.toBlockEntities() })
        plan.examples.store(inserts::insertVerbExamples, updates::updateVerbExamples) { it.value.toEntity(it.meta(batchId)) }
    }

    private fun RecordChange<*>.meta(batchId: Long) =
        ContentMeta((stored?.revision ?: 0) + 1, isActive, this.batchId ?: batchId)

    private fun <T> List<RecordChange<T>>.stored(): List<T> = filter { it.stored != null }.map { it.value }

    private suspend fun <T, E> List<RecordChange<T>>.store(
        insert: suspend (List<E>) -> Unit,
        update: suspend (List<E>) -> Unit,
        toEntity: (RecordChange<T>) -> E,
    ) {
        val (new, old) = partition { it.stored == null }
        insert(new.map(toEntity))
        update(old.map(toEntity))
    }

    private fun <T : Any> log(batchId: Long, type: RecordType, changes: List<RecordChange<T>>) = changes.map { change ->
        ChangeEntity(
            batchId = batchId,
            recordType = type.name,
            recordKey = change.key,
            before = change.stored?.let {
                recordSnapshot(it.value, it.revision, it.isActive, checkNotNull(it.source).batchId)
            },
            after = change.meta(batchId).let { recordSnapshot(change.value, it.revision, it.active, batchId) },
        )
    }

    /** What the user decided, one row for a record: `{"ANSWERS_CHANGED": "KEEP"}`. */
    private fun log(batchId: Long, decisions: Map<ConflictId, Decision>) = decisions.entries
        .groupBy { "${it.key.type.name} ${it.key.recordKey}" }
        .map { (key, entries) ->
            val chosen = buildJsonObject { for ((id, decision) in entries) put(id.conflict.code, decision.name) }
            ChangeEntity(batchId, ChangeEntity.DECISION, key, before = null, after = chosen.toString())
        }

    /** Stored for good, unlike class names, which the release build shortens. */
    private val Conflict.code
        get() = when (this) {
            is Conflict.InfinitiveChanged -> "INFINITIVE_CHANGED"
            is Conflict.AnswersChanged -> "ANSWERS_CHANGED"
            is Conflict.TargetChanged -> "TARGET_CHANGED"
            is Conflict.AcceptedFormsChanged -> "ACCEPTED_FORMS_CHANGED"
            is Conflict.PossibleCopy -> "POSSIBLE_COPY"
            is Conflict.LaterCorrection -> "LATER_CORRECTION"
            is Conflict.FormMeetsException -> "FORM_MEETS_EXCEPTION"
            is Conflict.ExceptionMeetsForm -> "EXCEPTION_MEETS_FORM"
        }
}
