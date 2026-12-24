package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.content.Exercise
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.NotApplicable
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.VerbExample
import io.github.maershal.spanigation.domain.content.VerbForm

/** One record as the log keeps it. A null [before] means that the change added it. */
data class LoggedRecord(
    val type: RecordType,
    val key: String,
    val before: StoredRecord<Any>?,
    val after: StoredRecord<Any>,
) {
    val effect: UndoEffect
        get() {
            val returnsToUse = before?.isActive == true
            return when {
                after.isActive && !returnsToUse -> UndoEffect.WITHDRAWN
                !after.isActive && returnsToUse -> UndoEffect.RESTORED
                else -> UndoEffect.CHANGED
            }
        }
}

/** Works out how to undo one change and what stands in the way. It only reads. */
object UndoPlanner {
    /** [library] must hold every logged record, everything that depends on one, and everything these refer to. */
    fun preview(
        change: LibraryChange,
        log: List<LoggedRecord>,
        library: LibraryExcerpt,
        undoFirst: List<LibraryChange>,
    ): UndoPreview {
        val changes = log.sortedWith(compareBy({ it.type }, { it.key })).map { it to it.undo(library) }
        val now = State.of(library)
        val after = now.with(changes.map { it.second })

        val changedLater = changes.mapNotNull { (logged, undo) ->
            val present = checkNotNull(undo.stored)
            if (present.isLeftBy(logged.after)) null else UndoBlocker.ChangedLater(logged.type, logged.key, present.source)
        }
        // A contradiction that is there already does not come from undoing.
        val stillNeeds = (after.contradictions() - now.contradictions())
            .sortedWith(compareBy({ it.type }, { it.key }, { it.neededKey }))
            .map { UndoBlocker.StillNeeds(it.type, it.key, it.neededKey, library.stored(it.type, it.key)?.source) }
        return UndoPreview(
            change = change,
            baseBatchId = library.baseBatchId,
            revertedBatches = library.revertedBatches,
            undoFirst = undoFirst,
            blockers = changedLater + stillNeeds,
            records = changes.map { (logged, undo) -> undone(logged, undo, library, now, after) },
            plan = plan(changes.map { it.second }),
        )
    }

    private fun LoggedRecord.undo(library: LibraryExcerpt): RecordChange<Any> {
        val present = checkNotNull(library.stored(type, key)) { "A logged record is missing" }
        // Without a previous version the present one stays stored, for the sake of history.
        val target = before ?: present.copy(isActive = false)
        return RecordChange(key, present, target.value, target.isActive, checkNotNull(target.source).batchId)
    }

    /** Revisions differ after a later change has been undone, although the record is the same again. */
    private fun StoredRecord<Any>.isLeftBy(logged: StoredRecord<Any>) =
        value == logged.value && isActive == logged.isActive && source?.batchId == logged.source?.batchId

    private fun undone(
        logged: LoggedRecord,
        undo: RecordChange<Any>,
        library: LibraryExcerpt,
        now: State,
        after: State,
    ): UndoneRecord {
        val present = checkNotNull(undo.stored).value
        // Withdrawn forms still have answers to show in a sentence that goes away.
        fun nowForm(id: String) = library.forms[id]?.value
        fun formAfter(id: String) = after.forms[id] ?: nowForm(id)
        val affected = if (present is VerbForm && undo.value is VerbForm && present.answers != undo.value.answers) {
            after.exercisesByForm[present.id].orEmpty().filter { it.id in now.exercises }.sortedBy { it.id }
                .map { AffectedExercise(it.id, it.sentences(::nowForm), it.sentences(::formAfter)) }
        } else {
            emptyList()
        }
        return UndoneRecord(
            type = logged.type,
            key = logged.key,
            effect = logged.effect,
            now = if (present is Exercise) FilledExercise(present, present.sentences(::nowForm)) else present,
            after = undo.value.let { if (it is Exercise) FilledExercise(it, it.sentences(::formAfter)) else it },
            affected = Affected(exercises = affected),
        )
    }

    private fun plan(changes: List<RecordChange<Any>>) = ImportPlan(
        verbs = changes.of(),
        forms = changes.of(),
        exercises = changes.of(),
        notes = changes.of(),
        builds = changes.of(),
        notApplicable = changes.of(),
        examples = changes.of(),
    )

    /** Both versions of a record always have the same type. */
    @Suppress("UNCHECKED_CAST")
    private inline fun <reified T : Any> List<RecordChange<Any>>.of() = filter { it.value is T } as List<RecordChange<T>>

    /** [neededKey] is what the record lacks or clashes with. */
    private data class Contradiction(val type: RecordType, val key: String, val neededKey: String)

    /** Content in use at one moment. */
    private class State(
        val verbs: Map<String, Verb>,
        val forms: Map<String, VerbForm>,
        val exercises: Map<String, Exercise>,
        val builds: Map<BuildKey, FormBuild>,
        val exceptions: Map<String, NotApplicable>,
        val examples: Map<String, VerbExample>,
    ) {
        val exercisesByForm by lazy {
            exercises.values.flatMap { exercise -> exercise.formIds.map { it to exercise } }
                .groupBy({ it.first }, { it.second })
        }

        fun with(changes: List<RecordChange<Any>>) = State(
            verbs = verbs.changed(changes) { it.id },
            forms = forms.changed(changes) { it.id },
            exercises = exercises.changed(changes) { it.id },
            builds = builds.changed(changes) { BuildKey(it.formId, it.answer) },
            exceptions = exceptions.changed(changes) { it.slot.formId },
            examples = examples.changed(changes) { it.id },
        )

        private inline fun <K, reified V> Map<K, V>.changed(changes: List<RecordChange<Any>>, key: (V) -> K): Map<K, V> {
            val result = toMutableMap()
            for (change in changes) {
                val value = change.value as? V ?: continue
                if (change.isActive) result[key(value)] = value else result -= key(value)
            }
            return result
        }

        fun contradictions(): Set<Contradiction> = buildSet {
            for (form in forms.values) {
                if (form.slot.verbId !in verbs) add(Contradiction(RecordType.FORM, form.id, form.slot.verbId))
            }
            for ((formId, exception) in exceptions) {
                fun report(neededKey: String) = add(Contradiction(RecordType.NOT_APPLICABLE, formId, neededKey))
                if (exception.slot.verbId !in verbs) report(exception.slot.verbId)
                if (formId in forms) report(formId)
            }
            for (exercise in exercises.values) {
                for (formId in exercise.formIds) {
                    if (formId !in forms) add(Contradiction(RecordType.EXERCISE, exercise.id, formId))
                }
            }
            for ((key, build) in builds) {
                val form = forms[build.formId]
                if (form == null || build.answer !in form.answers) {
                    add(Contradiction(RecordType.BUILD, key.text, build.formId))
                } else if (verbs[form.slot.verbId]?.lemma != build.input) {
                    add(Contradiction(RecordType.BUILD, key.text, form.slot.verbId))
                }
            }
            for (example in examples.values) {
                if (example.answer !in forms[example.formId]?.answers.orEmpty()) {
                    add(Contradiction(RecordType.EXAMPLE, example.id, example.formId))
                }
            }
        }

        companion object {
            fun of(library: LibraryExcerpt) = State(
                library.verbs.active(), library.forms.active(), library.exercises.active(), library.builds.active(),
                library.notApplicable.active(), library.examples.active(),
            )
        }
    }

    private fun LibraryExcerpt.stored(type: RecordType, key: String): StoredRecord<Any>? = when (type) {
        RecordType.VERB -> verbs[key]
        RecordType.FORM -> forms[key]
        RecordType.EXERCISE -> exercises[key]
        RecordType.NOTE -> VerbCategory.fromCode(key)?.let { notes[it] }
        RecordType.BUILD -> builds[BuildKey.parse(key)]
        RecordType.NOT_APPLICABLE -> notApplicable[key]
        RecordType.EXAMPLE -> examples[key]
    }
}
