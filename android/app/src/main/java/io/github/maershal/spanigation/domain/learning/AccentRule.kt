package io.github.maershal.spanigation.domain.learning

/** Why a Spanish word is written with an accent mark, or without one. */
enum class AccentRule {
    /** One syllable; the mark only tells it from another word, e.g. *dé* and *de*. */
    DIACRITIC_MONO,

    /** *Í* or *ú* next to *a, e, o* is a syllable of its own, e.g. *comía*. */
    HIATUS,

    /** Stress on the last syllable, which ends with a vowel, *n* or *s*, e.g. *hablaré*. */
    AGUDA,

    /** Stress on the last but one, and another ending, e.g. *cárcel*. */
    LLANA,

    /** Stress further from the end, e.g. *hablábamos*. */
    ESDRUJULA,

    /** The general rule already gives the stress, so a mark is one too many. */
    NO_ACCENT_NEEDED,

    /** As above, in a word of one syllable, e.g. *vio*. */
    NO_ACCENT_MONO;

    companion object {
        private const val STRONG = "aeoáéó"
        private const val ACCENTED = "áéíóú"
        private const val VOWELS = "aeiouáéíóúü"
        private const val FRONT = "eiéí"

        /** [word] is one properly written word in small letters. */
        fun of(word: String): AccentRule {
            val syllables = nuclei(word)
            val stressed = syllables.indexOfLast { nucleus -> nucleus.any { it in ACCENTED } }
            return when {
                stressed < 0 -> if (syllables.size <= 1) NO_ACCENT_MONO else NO_ACCENT_NEEDED
                syllables.size == 1 -> DIACRITIC_MONO
                hasHiatus(word) -> HIATUS
                stressed == syllables.lastIndex -> AGUDA
                stressed == syllables.lastIndex - 1 -> LLANA
                else -> ESDRUJULA
            }
        }

        fun hasMark(word: String): Boolean = word.any { it in ACCENTED }

        private fun hasHiatus(word: String): Boolean {
            val letters = withoutSilent(word)
            return letters.indices.any { index ->
                letters[index] in "íú" && listOf(index - 1, index + 1).any { letters.getOrNull(it).let { near -> near != null && near in STRONG } }
            }
        }

        /** The vowels of every syllable. */
        private fun nuclei(word: String): List<String> {
            val result = mutableListOf<StringBuilder>()
            var previous: Char? = null
            for (char in withoutSilent(word)) {
                if (char in VOWELS) {
                    val before = previous
                    if (before != null && before in VOWELS && !splits(before, char)) result.last().append(char) else result += StringBuilder().append(char)
                }
                previous = char
            }
            return result.map { it.toString() }
        }

        private fun splits(first: Char, second: Char): Boolean =
            first in STRONG && second in STRONG || first in "íú" || second in "íú" || first == second

        /** Without the *h* that separates no vowels, and without the *u* of *que, qui, gue, gui*. */
        private fun withoutSilent(word: String): String = word.filterIndexed { index, char ->
            val before = word.getOrNull(index - 1)
            val after = word.getOrNull(index + 1)
            when (char) {
                'h' -> before == 'c'
                'u' -> !((before == 'q' || before == 'g') && after != null && after in FRONT)
                else -> true
            }
        }
    }
}
