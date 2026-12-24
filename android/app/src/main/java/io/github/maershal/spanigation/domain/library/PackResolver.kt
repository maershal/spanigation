package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.content.CategoryNote
import io.github.maershal.spanigation.domain.content.ContentPack
import io.github.maershal.spanigation.domain.content.Exercise
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.KnownContent
import io.github.maershal.spanigation.domain.content.NotApplicable
import io.github.maershal.spanigation.domain.content.PackIssue
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.content.PackValidator
import io.github.maershal.spanigation.domain.content.ParsedPack
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbExample
import io.github.maershal.spanigation.domain.content.VerbForm

/** One record to write. [stored] is null when it is new; an inactive one is withdrawn, never deleted. */
data class RecordChange<out T>(
    val key: String,
    val stored: StoredRecord<T>?,
    val value: T,
    val isActive: Boolean = true,
    /** The batch that [value] comes from when an earlier version returns; null when the change being made brings it. */
    val batchId: Long? = null,
)

/** Exactly what an approval, or undoing one, writes. Records that stay as they are, by themselves or by a decision, are left out. */
data class ImportPlan(
    val verbs: List<RecordChange<Verb>>,
    val forms: List<RecordChange<VerbForm>>,
    val exercises: List<RecordChange<Exercise>>,
    val notes: List<RecordChange<CategoryNote>>,
    val builds: List<RecordChange<FormBuild>>,
    val notApplicable: List<RecordChange<NotApplicable>>,
    val examples: List<RecordChange<VerbExample>>,
) {
    private val all get() = verbs + forms + exercises + notes + builds + notApplicable + examples

    val added: Int get() = all.count { it.stored == null }

    /** Includes the [withdrawn] ones. */
    val changed: Int get() = all.count { it.stored != null }
    val withdrawn: Int get() = all.count { !it.isActive }
}

sealed interface Resolution {
    data class Undecided(val conflicts: Int) : Resolution

    /** Every conflict is decided, but the library would contradict itself. */
    data class Inconsistent(val issues: List<PackIssue>, val totalIssues: Int) : Resolution

    data class Ready(val plan: ImportPlan) : Resolution
}

/**
 * Turns decisions into the library as it would be, and checks that whole result again: keeping a local record can
 * break the rest of the pack just as well as replacing one can break the library.
 */
object PackResolver {
    /** [comparison] and [library] have to belong together. */
    fun resolve(
        comparison: PackComparison,
        library: LibraryExcerpt,
        decisions: Map<ConflictId, Decision>,
    ): Resolution {
        val undecided = comparison.conflicts.count { id -> decisions[id]?.let { it in id.conflict.decisions } != true }
        if (undecided > 0) return Resolution.Undecided(undecided)

        fun <T, R> accepted(
            type: RecordType,
            records: List<ComparedRecord<T>>,
            value: (T) -> R,
            stored: (R) -> StoredRecord<R>?,
        ): List<RecordChange<R>> = records
            .filter { record -> record.conflicts.none { decisions[ConflictId(type, record.key, it)] == Decision.KEEP } }
            .map { RecordChange(it.key, stored(value(it.after)), value(it.after)) }
            .filter { it.stored?.holds(it.value) != true }

        val verbs = accepted(RecordType.VERB, comparison.verbs, { it }) { library.verbs[it.id] }
        val forms = accepted(RecordType.FORM, comparison.forms, { it }) { library.forms[it.id] }
        val exercises = accepted(RecordType.EXERCISE, comparison.exercises, { it.exercise }) { library.exercises[it.id] }
        val notes = accepted(RecordType.NOTE, comparison.notes, { it }) { library.notes[it.category] }
        val builds = accepted(RecordType.BUILD, comparison.builds, { it }) { library.builds[it.key] }
        val exceptions = accepted(RecordType.NOT_APPLICABLE, comparison.notApplicable, { it }) {
            library.notApplicable[it.slot.formId]
        }

        val examples = accepted(RecordType.EXAMPLE, comparison.examples, { it }) { library.examples[it.id] }

        // A slot has either a form or an exception. The user has decided about each of these pairs.
        val withdrawnForms = exceptions.mapNotNull { withdrawal(it.key, library.forms[it.key]) }
        val withdrawnExceptions = forms.mapNotNull { withdrawal(it.key, library.notApplicable[it.key]) }

        val verbsAfter = library.known.verbs + library.verbs.active() + verbs.associate { it.key to it.value }
        val formsAfter = library.known.forms + library.forms.active() + forms.associate { it.key to it.value } -
            withdrawnForms.map { it.key }.toSet()

        // The conflict about a form or a verb lists the explanations that go away together with the old answer.
        val touchedForms = (forms + withdrawnForms).mapTo(HashSet()) { it.key }
        val touchedVerbs = verbs.mapTo(HashSet()) { it.key }
        val oldBuilds = library.builds.filter { it.value.isActive } - builds.map { it.value.key }.toSet()
        val outdatedBuilds = oldBuilds.filter { (key, stored) ->
            val verbId = key.formId.substringBefore('.')
            val isTouched = key.formId in touchedForms || verbId in touchedVerbs
            isTouched && !(
                formsAfter[key.formId]?.answers.orEmpty().contains(key.answer) &&
                    stored.value.input == verbsAfter[verbId]?.lemma
                )
        }

        // The same goes for example sentences, except that the infinitive does not matter to them.
        val outdatedExamples = (library.examples - examples.map { it.key }.toSet()).filter { (_, stored) ->
            val example = stored.value
            example.formId in touchedForms && example.answer !in formsAfter[example.formId]?.answers.orEmpty()
        }

        val result = ContentPack(
            id = comparison.packId,
            titlePl = comparison.titlePl,
            source = comparison.source,
            verbs = verbs.map { it.value },
            forms = forms.map { it.value },
            exercises = (library.exercises.active() + exercises.associate { it.key to it.value }).values.toList(),
            notes = notes.map { it.value },
            builds = (oldBuilds - outdatedBuilds.keys).values.map { it.value } + builds.map { it.value },
            notApplicable = exceptions.map { it.value },
            // The other ones have just been compared with the forms that change.
            examples = examples.map { it.value },
        )
        return when (val checked = PackValidator.validate(ParsedPack(result), KnownContent(verbsAfter, formsAfter))) {
            // Paths would point into this temporary pack, which nobody can see.
            is PackResult.Rejected ->
                Resolution.Inconsistent(checked.issues.map { it.copy(path = "") }, checked.totalIssues)
            is PackResult.Accepted -> Resolution.Ready(
                ImportPlan(
                    verbs = verbs,
                    forms = forms + withdrawnForms,
                    exercises = exercises,
                    notes = notes,
                    builds = builds + outdatedBuilds.mapNotNull { withdrawal(it.key.text, it.value) },
                    notApplicable = exceptions + withdrawnExceptions,
                    examples = examples + outdatedExamples.mapNotNull { withdrawal(it.key, it.value) },
                ),
            )
        }
    }

    private fun <T> withdrawal(key: String, stored: StoredRecord<T>?): RecordChange<T>? =
        stored?.takeIf { it.isActive }?.let { RecordChange(key, it, it.value, isActive = false) }

    private val FormBuild.key get() = BuildKey(formId, answer)
}
