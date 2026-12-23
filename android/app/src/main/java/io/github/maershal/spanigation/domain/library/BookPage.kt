package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.content.BuildBlock
import io.github.maershal.spanigation.domain.content.CategoryNote
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.NotApplicable
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.VerbForm

/** One verb in one tense: a row for every person the tense has, and the note about the tense if there is one. */
data class BookPage(val verb: Verb, val category: VerbCategory, val rows: List<BookRow>, val note: CategoryNote?) {
    companion object {
        /** Content of other tenses is ignored, so whole entries of the verb may be passed in. */
        fun of(
            verb: Verb,
            category: VerbCategory,
            forms: List<VerbForm>,
            notApplicable: List<NotApplicable>,
            builds: List<FormBuild>,
            note: CategoryNote?,
            others: List<OtherBuild> = emptyList(),
        ): BookPage {
            val formsBySlot = forms.associateBy { it.slot }
            val reasons = notApplicable.associate { it.slot to it.reasonPl }
            // Worked out once for all rows, and only if some row departs from the pattern.
            val similar by lazy {
                others.filter { it.slot.category == category && it.slot.verbId != verb.id }
                    .groupBy({ ChangeKey(it.slot.person, FormChange.of(it.slot, it.build)) }, { it.build.answer })
            }
            return BookPage(
                verb = verb,
                category = category,
                rows = category.persons.map { person ->
                    val slot = FormSlot(verb.id, category, person)
                    val form = formsBySlot[slot]
                    val reason = reasons[slot]
                    when {
                        form != null -> BookRow.Form(
                            slot = slot,
                            answers = form.answers.map { answer ->
                                explained(slot, answer, builds.find { it.explains(form, answer, verb) }) { similar[it].orEmpty() }
                            },
                        )
                        reason != null -> BookRow.DoesNotExist(slot, reason)
                        else -> BookRow.NoData(slot)
                    }
                },
                note = note,
            )
        }

        private fun explained(
            slot: FormSlot,
            answer: String,
            build: FormBuild?,
            similarTo: (ChangeKey) -> List<String>,
        ): ExplainedAnswer {
            val change = build?.let { FormChange.of(slot, it) }
            val isRegular = change == null || change.kind == ChangeKind.REGULAR
            val similar = if (isRegular) emptyList() else similarTo(ChangeKey(slot.person, change))
            return ExplainedAnswer(answer, build, change, similar.distinct() - answer)
        }

        /** Equal for forms of one tense that depart from the regular pattern in the same way. */
        private data class ChangeKey(val person: Person, val kind: ChangeKind, val pattern: List<BuildBlock>) {
            constructor(person: Person, change: FormChange) : this(person, change.kind, change.pattern)
        }

        /** Blocks that do not lead from the infinitive to the answer would teach something false. */
        private fun FormBuild.explains(form: VerbForm, answer: String, verb: Verb) =
            formId == form.id && this.answer == answer && input == verb.lemma && output == answer
    }
}

sealed interface BookRow {
    val slot: FormSlot

    data class Form(override val slot: FormSlot, val answers: List<ExplainedAnswer>) : BookRow

    /** A confirmed gap in the conjugation. */
    data class DoesNotExist(override val slot: FormSlot, val reasonPl: String) : BookRow

    /** The form may exist, but the library does not have it. */
    data class NoData(override val slot: FormSlot) : BookRow
}

/**
 * A null [build] means that nobody has explained this answer. Never make an explanation up.
 * [similar] are answers of other verbs that depart from the regular pattern in the same way.
 */
data class ExplainedAnswer(
    val answer: String,
    val build: FormBuild?,
    val change: FormChange? = null,
    val similar: List<String> = emptyList(),
)

/** An explanation of another verb, to look for similar forms. */
data class OtherBuild(val slot: FormSlot, val build: FormBuild)
