package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.VerbCategory

/** Chooses forms for a round that sets mistaken forms against each other. */
object SniperRound {
    /**
     * Both forms of the most frequent pairs, at most [limit] different ones in all. A mistake made in both directions
     * is one pair. Only whole pairs are taken, because a form without the other gives nothing to tell apart; a place
     * left over goes to the next pair that shares a form with the round.
     * [canAsk] leaves out withdrawn forms and those switched off in practice.
     */
    fun choose(
        confusions: List<FormConfusion>,
        limit: Int = SessionPlanner.MAX_QUESTIONS,
        canAsk: (FormSlot) -> Boolean,
    ): List<String> {
        val counts = linkedMapOf<Set<String>, Int>()
        for (confusion in confusions) {
            pair(confusion, canAsk)?.let { counts.merge(it.toSet(), confusion.count) { a, b -> a + b } }
        }
        val chosen = linkedSetOf<String>()
        for ((forms, _) in counts.entries.sortedByDescending { it.value }) {
            if ((chosen + forms).size <= limit) chosen += forms
        }
        return chosen.toList()
    }

    /**
     * As [choose], for forms of the tense [expected] answered with the tense [typed]. A form of another tense that is
     * only spelled like the answer stays out, because the round would ask about a tense that was not chosen.
     */
    fun ofTenses(
        matrix: ConfusionMatrix,
        expected: VerbCategory,
        typed: VerbCategory,
        canAsk: (FormSlot) -> Boolean,
    ): List<String> = choose(
        matrix.formsOf(expected, typed).map { form -> form.copy(typed = form.typed.filter { it.category == typed }) },
        canAsk = canAsk,
    )

    /**
     * The expected form and one typed instead, or null when they cannot both be asked. Of several forms spelled alike
     * the one closest to the expected form is taken, since the others would have the same answer.
     */
    fun pair(confusion: FormConfusion, canAsk: (FormSlot) -> Boolean): List<String>? {
        val expected = confusion.expected.takeIf(canAsk) ?: return null
        val typed = confusion.typed.filter(canAsk).minWithOrNull(
            compareBy({ it.person != expected.person }, { it.category != expected.category }, { it.category }, { it.person }),
        ) ?: return null
        return listOf(expected.formId, typed.formId)
    }
}
