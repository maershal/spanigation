package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.content.answerKey

/** One place where two texts differ: [typed] stands where [expected] should be. Either may be empty, not both. */
data class AnswerDifference(val typed: String, val expected: String) {
    companion object {
        /**
         * Null when the texts are equal, or so different that pointing at one place would explain nothing.
         * Case and spacing are ignored, just as in grading.
         */
        fun between(typed: String, expected: String): AnswerDifference? {
            val from = answerKey(typed)
            val to = answerKey(expected)
            val prefix = from.commonPrefixWith(to).length
            val suffix = from.drop(prefix).commonSuffixWith(to.drop(prefix)).length
            val difference = AnswerDifference(from.drop(prefix).dropLast(suffix), to.drop(prefix).dropLast(suffix))
            val isLocal = (prefix + suffix) * 2 >= maxOf(from.length, to.length)
            return difference.takeIf { from != to && isLocal }
        }
    }
}
