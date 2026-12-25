package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.content.looksTheSame
import io.github.maershal.spanigation.domain.content.visibleText
import java.util.Locale
import kotlin.math.abs

/** One place where two texts differ: [typed] stands where [expected] should be. Either may be empty, not both. */
data class AnswerDifference(val typed: String, val expected: String) {
    companion object {
        /**
         * Null when the texts are equal, or so different that pointing at one place would explain nothing.
         * Case and spacing are ignored, just as in grading. Missing or extra words are given whole.
         */
        fun between(typed: String, expected: String): AnswerDifference? {
            val from = answerKey(typed)
            val to = answerKey(expected)
            extraWords(to, from)?.let { return AnswerDifference("", it) }
            extraWords(from, to)?.let { return AnswerDifference(it, "") }
            val prefix = from.commonPrefixWith(to).length
            val suffix = from.drop(prefix).commonSuffixWith(to.drop(prefix)).length
            val difference = AnswerDifference(
                typed = trimmed(from.drop(prefix).dropLast(suffix)),
                expected = trimmed(to.drop(prefix).dropLast(suffix)),
            )
            val isLocal = (prefix + suffix) * 2 >= maxOf(from.length, to.length)
            return difference.takeIf { it.typed != it.expected && isLocal }
        }

        /** The words that [longer] has in one place on top of all the words of [shorter], or null. */
        private fun extraWords(longer: String, shorter: String): String? {
            val long = longer.split(' ')
            val short = shorter.split(' ')
            if (long.size <= short.size) return null
            val prefix = long.zip(short).takeWhile { (a, b) -> a == b }.size
            val suffix = short.size - prefix
            return long.drop(prefix).dropLast(suffix).joinToString(" ").takeIf { long.takeLast(suffix) == short.drop(prefix) }
        }

        /** A space that is the whole difference stays, because then it is the mistake itself. */
        private fun trimmed(text: String): String = text.trim().ifEmpty { text }
    }
}

/** A piece of one of two compared texts. [isChanged] means that the other text does not have it in this place. */
data class DiffSpan(val text: String, val isChanged: Boolean)

/** Two whole texts for showing one above the other, letter by letter. Case never counts as a change, but it is kept. */
data class VerticalDiff(val expected: List<DiffSpan>, val typed: List<DiffSpan>) {
    companion object {
        /** Null when there is nothing to point at. */
        fun between(typed: String, expected: String): VerticalDiff? {
            val from = letters(typed)
            val to = letters(expected)
            if (from.isEmpty() || to.isEmpty() || looksTheSame(typed, expected)) return null
            val common = commonLetters(from, to)
            if (common.size == from.size && common.size == to.size) return null
            return VerticalDiff(
                expected = spans(to, common.mapTo(mutableSetOf()) { it.second }),
                typed = spans(from, common.mapTo(mutableSetOf()) { it.first }),
            )
        }

        /** The one of [accepted] that [typed] shares the most letters with, then the nearest in length, then the first. */
        fun closest(typed: String, accepted: List<String>): Pair<String, VerticalDiff?> {
            val from = letters(typed)
            val nearest = accepted.minWith(
                compareBy({ -commonLetters(from, letters(it)).size }, { abs(letters(it).size - from.size) }),
            )
            return nearest to between(typed, nearest)
        }

        /** Whole characters, so that no pair of surrogates is ever torn apart. */
        private fun letters(text: String): List<String> = buildList {
            val shown = visibleText(text)
            var index = 0
            while (index < shown.length) {
                val next = shown.offsetByCodePoints(index, 1)
                add(shown.substring(index, next))
                index = next
            }
        }

        /** Places of the longest common subsequence: in [from] and in [to]. */
        private fun commonLetters(from: List<String>, to: List<String>): List<Pair<Int, Int>> {
            val a = from.map { it.lowercase(SPANISH) }
            val b = to.map { it.lowercase(SPANISH) }
            val lengths = Array(a.size + 1) { IntArray(b.size + 1) }
            for (i in a.indices.reversed()) {
                for (j in b.indices.reversed()) {
                    lengths[i][j] = if (a[i] == b[j]) lengths[i + 1][j + 1] + 1 else maxOf(lengths[i + 1][j], lengths[i][j + 1])
                }
            }
            return buildList {
                var i = 0
                var j = 0
                while (i < a.size && j < b.size) {
                    when {
                        a[i] == b[j] -> add(i++ to j++)
                        lengths[i + 1][j] >= lengths[i][j + 1] -> i++
                        else -> j++
                    }
                }
            }
        }

        private fun spans(letters: List<String>, common: Set<Int>): List<DiffSpan> = buildList {
            letters.forEachIndexed { index, letter ->
                val isChanged = index !in common
                val last = lastOrNull()
                if (last?.isChanged == isChanged) {
                    set(lastIndex, last.copy(text = last.text + letter))
                } else {
                    add(DiffSpan(letter, isChanged))
                }
            }
        }

        private val SPANISH = Locale.forLanguageTag("es-ES")
    }
}
