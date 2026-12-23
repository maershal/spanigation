package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.content.meaningKey
import io.github.maershal.spanigation.domain.content.searchKey

/** One page of verbs. [total] counts the verbs on all pages. [hasRanks]: some verb in the library has a place. */
data class VerbSearchPage(val total: Int, val matches: List<VerbMatch>, val hasRanks: Boolean = false)

enum class VerbOrder {
    ALPHABET,

    /** By place in the frequency ranking. Verbs without a place come last: a place is never guessed. */
    FREQUENCY,
}

/** [forms] are the ones that match the query, by category and person. Empty when only the infinitive or meaning does. */
data class VerbMatch(val verb: Verb, val forms: List<MatchedForm>)

/** Only the [answers] that match, in the order of the content. */
data class MatchedForm(val slot: FormSlot, val answers: List<String>)

/** The little that has to be known about every active verb in order to search. [searchKey] is made of [lemma]. */
data class VerbSearchEntry(
    val id: String,
    val lemma: String,
    val searchKey: String,
    val pl: String,
    val hasMatchingForm: Boolean,
    val rank: Int? = null,
)

object VerbSearch {
    private val MEANING_SEPARATORS = charArrayOf(',', ';')

    /** IDs of all verbs found by [query], each once, in the given [order]. A blank query finds every verb. */
    fun find(entries: List<VerbSearchEntry>, query: String, order: VerbOrder = VerbOrder.ALPHABET): List<String> {
        val spanish = searchKey(query)
        val polish = meaningKey(query)
        return entries
            .filter { it.hasMatchingForm || it.searchKey.startsWith(spanish) || hasMeaning(it.pl, polish) }
            .map { Triple(if (order == VerbOrder.FREQUENCY) it.rank ?: Int.MAX_VALUE else 0, orderKey(it.lemma), it.id) }
            .sortedWith(compareBy({ it.first }, { it.second }, { it.third }))
            .map { it.third }
    }

    /** Whether any of the meanings listed in [pl] starts with [key], which has to come from [meaningKey]. */
    private fun hasMeaning(pl: String, key: String): Boolean {
        val text = meaningKey(pl)
        var start = 0
        while (!text.startsWith(key, start)) {
            val separator = text.indexOfAny(MEANING_SEPARATORS, start)
            if (separator < 0) return false
            start = separator + 1
            if (text.getOrNull(start) == ' ') start++
        }
        return true
    }

    /**
     * Spanish alphabet: *ñ* is a letter between *n* and *o*, other marks do not matter. DEL sorts after every basic
     * letter. A system collator would do the same, but its rules change with the version of Android.
     */
    private fun orderKey(lemma: String): String = searchKey(answerKey(lemma).replace("ñ", "n\u007F"))
}
