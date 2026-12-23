package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.content.searchKey

/**
 * What a card may say before the answer, in two steps. Never holds the answer itself, so no screen can show it early.
 * The first step says only how the form is built. The second one has an [opening], which gives a part of it away.
 */
data class FormHint(
    /** *ar*, *er* or *ir*; null for an entry that is not an infinitive. */
    val infinitiveEnding: String?,
    /** Null when nobody has explained this form. */
    val kind: ChangeKind?,
    val opening: Opening? = null,
) {
    /**
     * [mask] is the beginning of the verb itself: of the whole answer, or of its [isLastWord] when others stand before it.
     * [way] is null when nobody has explained this form.
     */
    data class Opening(val mask: String, val isLastWord: Boolean, val way: FormChange?)

    companion object {
        fun of(infinitive: String, answer: String, change: FormChange?, withOpening: Boolean) = FormHint(
            infinitiveEnding = searchKey(infinitive).removeSuffix("se").takeLast(2).takeIf { it in setOf("ar", "er", "ir") },
            kind = change?.kind,
            opening = if (withOpening) Opening(maskOf(answer), isLastWord = ' ' in answer, change?.withoutResult()) else null,
        )

        /**
         * E.g. *co…* for *consiguió*, *f…* for *fui*. In *he comido* or *no te levantes* the verb itself comes last, so
         * it is *c…* and *l…*. A second letter with an accent is left out, because the accent is what has to be known:
         * *f…* for *fíjate*. The mask never tells the length of a word.
         */
        fun maskOf(answer: String): String {
            val verb = answer.substringAfterLast(' ')
            val isLong = ' ' !in answer && verb.length >= LONG_WORD
            return verb.take(if (isLong && verb[1] !in ACCENTED) 2 else 1) + "…"
        }

        private const val LONG_WORD = 5
        private const val ACCENTED = "áéíóú"
    }
}
