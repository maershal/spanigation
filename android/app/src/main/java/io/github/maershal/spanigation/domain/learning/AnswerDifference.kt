package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.content.answerKey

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
