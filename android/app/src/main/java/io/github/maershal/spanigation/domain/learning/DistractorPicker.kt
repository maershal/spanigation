package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.content.answerKey
import java.util.Random

/** Makes the options of a multiple choice question. Nothing is stored: the same question always gets the same ones. */
object DistractorPicker {
    /** Wrong options next to the right one. */
    const val DISTRACTORS = 3

    /** With fewer wrong options there would be hardly anything to choose from. */
    const val MIN_DISTRACTORS = 2

    /** Follows the seed of the round, so that a resumed question looks as it did. */
    fun random(session: Session, position: Int) = Random(session.seed xor position.toLong())

    /**
     * The first of [answers] among up to [DISTRACTORS] wrong options, or null when fewer than [MIN_DISTRACTORS] exist.
     *
     * Wrong options are other persons of the same verb and tense, then the same verb in other tenses, both from
     * [sameVerb], and at last [otherVerbs], which come in the order of preference. A form is left out when any of its
     * answers is also right or is among the options already. The order of [sameVerb] does not matter.
     */
    fun options(
        target: FormSlot,
        answers: List<String>,
        sameVerb: List<VerbForm>,
        otherVerbs: List<VerbForm>,
        random: Random,
    ): List<String>? {
        val (sameTense, otherTenses) = sameVerb.filter { it.slot != target }.sortedBy { it.id }
            .partition { it.slot.category == target.category }
        val used = answers.mapTo(mutableSetOf(), ::answerKey)
        val wrong = mutableListOf<String>()
        for (form in sameTense.shuffled(random) + otherTenses.shuffled(random) + otherVerbs) {
            if (wrong.size == DISTRACTORS) break
            val keys = form.answers.map(::answerKey)
            if (keys.isEmpty() || keys.any { it in used }) continue
            wrong += form.answers.first()
            used += keys
        }
        if (wrong.size < MIN_DISTRACTORS) return null
        return (wrong + answers.first()).shuffled(random)
    }
}
