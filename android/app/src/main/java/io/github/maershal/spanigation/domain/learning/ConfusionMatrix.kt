package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import java.time.LocalDate
import kotlin.math.roundToLong

/**
 * One valid answer that was another form of the same verb. [typed] are all forms spelled like it, e.g. both tenses of
 * *hablamos*, or null when the grade comes from before they were stored.
 */
data class FormMistake(val expected: FormSlot, val typed: List<FormSlot>?, val day: LocalDate)

/** What the screen of confusions has to know about a form, also about a withdrawn one. */
data class MistakenForm(
    val slot: FormSlot,
    val lemma: String,
    val answers: List<String>,
    /** Neither the form nor its verb is withdrawn. */
    val isActive: Boolean,
    /** Not switched off in practice by the user. */
    val isSwitchedOn: Boolean,
)

/** The whole history, oldest first, with every form named in it by its ID. */
data class ConfusionHistory(val today: LocalDate, val mistakes: List<FormMistake>, val forms: Map<String, MistakenForm>)

/** [count] is a sum of parts of mistakes, because one answer may match several forms. */
data class Confusion<T>(val expected: T, val typed: T, val count: Double)

/** [typed] holds every form that was spelled like the answer, so [count] stays a number of whole answers. */
data class FormConfusion(val expected: FormSlot, val typed: List<FormSlot>, val count: Int)

/** A form often mistaken for one that was not stored. */
data class LegacyForm(val slot: FormSlot, val count: Int)

/**
 * Which tenses, persons and forms are typed instead of others. The most frequent come first, and of equally frequent
 * ones the latest. A tense or person that was right is no confusion, so it is left out.
 */
data class ConfusionMatrix(
    val tenses: List<Confusion<VerbCategory>>,
    val persons: List<Confusion<Person>>,
    val forms: List<FormConfusion>,
    val legacyForms: List<LegacyForm>,
) {
    val legacyWithoutTarget: Int get() = legacyForms.sumOf { it.count }

    val isEmpty: Boolean get() = forms.isEmpty() && legacyForms.isEmpty()

    /** The forms behind one pair of [tenses], the most frequent first. */
    fun formsOf(expected: VerbCategory, typed: VerbCategory): List<FormConfusion> =
        forms.filter { form -> form.expected.category == expected && form.typed.any { it.category == typed } }

    companion object {
        /** Counts [mistakes] of one [period], given from the oldest. */
        fun of(mistakes: List<FormMistake>, period: ProgressPeriod, today: LocalDate): ConfusionMatrix {
            val range = period.range(today)
            val latestFirst = mistakes.filter { range == null || it.day in range }.asReversed()
            val (known, legacy) = latestFirst.partition { !it.typed.isNullOrEmpty() }
            return ConfusionMatrix(
                tenses = pairs(known) { it.category },
                persons = pairs(known) { it.person },
                forms = known.groupingBy { it.expected to it.typed.orEmpty().sortedBy(FormSlot::formId) }.eachCount()
                    .map { (pair, count) -> FormConfusion(pair.first, pair.second, count) }
                    .sortedByDescending { it.count },
                legacyForms = legacy.groupingBy { it.expected }.eachCount()
                    .map { (slot, count) -> LegacyForm(slot, count) }
                    .sortedByDescending { it.count },
            )
        }

        /** Grouping keeps the order of the first element and sorting is stable, so ties stay from the latest. */
        private fun <T> pairs(mistakes: List<FormMistake>, part: (FormSlot) -> T): List<Confusion<T>> {
            val counts = linkedMapOf<Pair<T, T>, Double>()
            for (mistake in mistakes) {
                val typed = mistake.typed.orEmpty()
                for (slot in typed) counts.merge(part(mistake.expected) to part(slot), 1.0 / typed.size) { a, b -> a + b }
            }
            return counts.filterKeys { (expected, typed) -> expected != typed }
                .map { (pair, count) -> Confusion(pair.first, pair.second, count) }
                // Three thirds must weigh as much as a whole.
                .sortedByDescending { (it.count * 1000).roundToLong() }
        }
    }
}
