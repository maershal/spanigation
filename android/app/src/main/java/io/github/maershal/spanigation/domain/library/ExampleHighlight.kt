package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.content.ExampleRegister
import io.github.maershal.spanigation.domain.content.FilledSentence
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.VerbExample

/** A sentence shown with its form marked: an example, or a sentence of a quiz with the gap filled. */
data class ShownExample(
    val id: String,
    /** The form that it shows. */
    val slot: FormSlot,
    val es: String,
    /** The place of the form in [es], in UTF-16 units. Null leaves the sentence without a mark. */
    val marked: IntRange?,
    val pl: String,
    val whyPl: String? = null,
    val register: ExampleRegister? = null,
) {
    companion object {
        fun of(example: VerbExample) = ShownExample(
            id = example.id,
            slot = checkNotNull(FormSlot.parse(example.formId)) { "Unchecked form ID" },
            es = example.es,
            marked = ExampleHighlight.of(example),
            pl = example.pl,
            whyPl = example.whyPl,
            register = example.register,
        )

        fun of(exerciseId: String, slot: FormSlot, sentence: FilledSentence, pl: String, whyPl: String) = ShownExample(
            id = exerciseId,
            slot = slot,
            es = sentence.text,
            marked = sentence.before.length until sentence.before.length + sentence.answer.length,
            pl = pl,
            whyPl = whyPl,
        )
    }
}

object ExampleHighlight {
    /**
     * The place given by the pack. If the form is not there, its first occurrence as a whole word, and null without any:
     * a missing mark does less harm than one on a wrong word.
     */
    fun of(example: VerbExample): IntRange? = example.target ?: wholeWord(example.es, example.answer)

    private fun wholeWord(sentence: String, answer: String): IntRange? {
        if (answer.isEmpty()) return null
        return sentence.indices.firstOrNull { start ->
            sentence.regionMatches(start, answer, 0, answer.length, ignoreCase = true) &&
                sentence.getOrNull(start - 1)?.isLetterOrDigit() != true &&
                sentence.getOrNull(start + answer.length)?.isLetterOrDigit() != true
        }?.let { it until it + answer.length }
    }
}
