package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.content.ContentPack
import io.github.maershal.spanigation.domain.content.Exercise
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.content.PackValidator
import io.github.maershal.spanigation.domain.content.ParsedPack
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbExample
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.content.answerKey

/** Compares a pack with the library. It only reads: storing and deciding belong to later steps. */
object PackComparer {
    /** [library] has to come from [LibraryRepository.excerptFor] for the same pack. One wrong record refuses it all. */
    fun compare(parsed: ParsedPack, library: LibraryExcerpt): PackResult<PackComparison> =
        when (val valid = PackValidator.validate(parsed, library.known)) {
            is PackResult.Rejected -> valid
            is PackResult.Accepted -> PackResult.Accepted(Comparison(valid.value.content, library).result())
        }

    private class Comparison(private val pack: ContentPack, private val library: LibraryExcerpt) {
        private val packForms = pack.forms.associateBy { it.id }
        private val exceptions = pack.notApplicable.mapTo(HashSet()) { it.slot.formId }

        // The library as it would be with every proposal accepted.
        private val exercises = library.exercises.active() + pack.exercises.associateBy { it.id }
        private val builds = library.builds.active() + pack.builds.associateBy { BuildKey(it.formId, it.answer) }
        private val examplesByForm =
            (library.examples.active() + pack.examples.associateBy { it.id }).values.groupBy { it.formId }
        private val exercisesByForm = exercises.values
            .flatMap { exercise -> exercise.formIds.map { it to exercise } }
            .groupBy({ it.first }, { it.second })
        private val buildsByForm = builds.values.groupBy { it.formId }
        private val buildsByVerb = builds.values.groupBy { it.formId.substringBefore('.') }
        private val sameQuestions = exercises.values.groupBy(::question)

        fun result() = PackComparison(
            packId = pack.id,
            titlePl = pack.titlePl,
            source = pack.source,
            baseBatchId = library.baseBatchId,
            revertedBatches = library.revertedBatches,
            verbs = pack.verbs.map(::verb).sortedBy { it.key },
            forms = pack.forms.map(::form).sortedBy { it.key },
            exercises = pack.exercises.map(::exercise).sortedBy { it.key },
            notes = pack.notes.map { record(it.category.code, library.notes[it.category], it) }.sortedBy { it.key },
            builds = pack.builds
                .map { BuildKey(it.formId, it.answer).let { key -> record(key.text, library.builds[key], it) } }
                .sortedBy { it.key },
            notApplicable = pack.notApplicable.map { exception ->
                val formId = exception.slot.formId
                val form = library.forms[formId]?.takeIf { it.isActive }?.value
                record(
                    key = formId,
                    stored = library.notApplicable[formId],
                    after = exception,
                    conflicts = listOfNotNull(form?.let { Conflict.ExceptionMeetsForm(it) }),
                    affected = if (form == null) Affected() else affectedByForm(formId),
                )
            }.sortedBy { it.key },
            examples = pack.examples.map(::example).sortedBy { it.key },
        )

        private fun verb(proposed: Verb): ComparedRecord<Verb> {
            val stored = library.verbs[proposed.id]
            val before = stored?.value ?: return record(proposed.id, null, proposed)
            val after = proposed.copy(
                rank = proposed.rank ?: before.rank,
                regularity = proposed.regularity ?: before.regularity,
                pronominal = proposed.pronominal ?: before.pronominal,
            )
            if (before.lemma == after.lemma) return record(after.id, stored, after)
            return record(
                key = after.id,
                stored = stored,
                after = after,
                conflicts = listOf(Conflict.InfinitiveChanged(before.lemma, after.lemma)),
                affected = Affected(
                    builds = buildsByVerb[after.id].orEmpty().filter { it.input != after.lemma }.sortedBy { it.formId },
                ),
            )
        }

        private fun form(after: VerbForm): ComparedRecord<VerbForm> {
            val stored = library.forms[after.id]
            val answersChanged = stored != null && stored.value.answers != after.answers
            return record(
                key = after.id,
                stored = stored,
                after = after,
                conflicts = listOfNotNull(
                    if (answersChanged) Conflict.AnswersChanged(stored.value.answers, after.answers) else null,
                    library.notApplicable[after.id]?.takeIf { it.isActive }?.let { Conflict.FormMeetsException(it.value) },
                ),
                affected = if (answersChanged) affectedByForm(after.id) else Affected(),
            )
        }

        private fun exercise(after: Exercise): ComparedRecord<FilledExercise> {
            val stored = library.exercises[after.id]
            val before = stored?.value
            val copies = if (stored?.isActive == true && before == after) {
                // Already there, so this pack does not add another queue.
                emptyList()
            } else {
                sameQuestions.getValue(question(after)).map { it.id }.filter { it != after.id }.sorted()
            }
            val conflicts = withCorrection(stored, after, listOfNotNull(
                when {
                    before == null || before.formIds == after.formIds -> null
                    before.formIds.first() != after.formIds.first() ->
                        Conflict.TargetChanged(before.formIds.first(), after.formIds.first())
                    else -> Conflict.AcceptedFormsChanged(before.formIds, after.formIds)
                },
                if (copies.isEmpty()) null else Conflict.PossibleCopy(copies),
            ))
            return ComparedRecord(
                key = after.id,
                status = status(stored, after, conflicts),
                before = before?.let { FilledExercise(it, it.sentences(::storedForm)) },
                beforeSource = stored?.source,
                after = FilledExercise(after, after.sentences(::proposedForm)),
                restores = stored?.isActive == false,
                conflicts = conflicts,
            )
        }

        private fun example(proposed: VerbExample): ComparedRecord<VerbExample> {
            val stored = library.examples[proposed.id]
            val after = proposed.copy(
                register = proposed.register ?: stored?.value?.register,
                whyPl = proposed.whyPl ?: stored?.value?.whyPl,
            )
            return record(after.id, stored, after)
        }

        private fun affectedByForm(formId: String): Affected {
            val answers = remainingForm(formId)?.answers.orEmpty()
            return Affected(
                exercises = exercisesByForm[formId].orEmpty().sortedBy { it.id }.map { exercise ->
                    AffectedExercise(
                        id = exercise.id,
                        before = library.exercises[exercise.id]?.let { it.value.sentences(::storedForm) }.orEmpty(),
                        after = exercise.sentences(::remainingForm),
                    )
                },
                builds = buildsByForm[formId].orEmpty().filter { it.answer !in answers }.sortedBy { it.answer },
                examples = examplesByForm[formId].orEmpty().filter { it.answer !in answers }.sortedBy { it.id },
            )
        }

        private fun storedForm(id: String): VerbForm? = library.forms[id]?.value

        private fun proposedForm(id: String): VerbForm? = packForms[id] ?: storedForm(id)

        /** Null also when the pack replaces the form with an exception. */
        private fun remainingForm(id: String): VerbForm? = if (id in exceptions) null else proposedForm(id)
    }

    /** What makes two exercises the same question. */
    private fun question(exercise: Exercise) = exercise.formIds.first() to answerKey(exercise.sentenceEs)

    private fun <T> record(
        key: String,
        stored: StoredRecord<T>?,
        after: T,
        conflicts: List<Conflict> = emptyList(),
        affected: Affected = Affected(),
    ): ComparedRecord<T> {
        val all = withCorrection(stored, after, conflicts)
        return ComparedRecord(
            key = key,
            status = status(stored, after, all),
            before = stored?.value,
            beforeSource = stored?.source,
            after = after,
            restores = stored?.isActive == false,
            conflicts = all,
            affected = affected,
        )
    }

    /** Any other conflict that lets the user replace the record already asks about the same thing. */
    private fun <T> withCorrection(stored: StoredRecord<T>?, after: T, conflicts: List<Conflict>): List<Conflict> {
        val source = stored?.takeIf { it.isCorrection && !it.holds(after) }?.source ?: return conflicts
        if (conflicts.any { it !is Conflict.PossibleCopy }) return conflicts
        return listOf(Conflict.LaterCorrection(source)) + conflicts
    }

    private fun <T> status(stored: StoredRecord<T>?, after: T, conflicts: List<Conflict>) = when {
        conflicts.isNotEmpty() -> RecordStatus.CONFLICT
        stored == null -> RecordStatus.NEW
        stored.holds(after) -> RecordStatus.IDENTICAL
        else -> RecordStatus.CHANGED
    }
}
