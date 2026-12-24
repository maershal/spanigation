package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.content.isPatternSpace
import io.github.maershal.spanigation.domain.content.meaningKey
import io.github.maershal.spanigation.domain.content.searchKey
import java.util.Locale

/**
 * One page of verbs. [total] counts the verbs on all pages. [hasRanks]: some verb in the library has a place.
 * [switchedOff] is about the whole library as well. [letters] are filled in only for a long alphabetical list.
 */
data class VerbSearchPage(
    val total: Int,
    val matches: List<VerbMatch>,
    val hasRanks: Boolean = false,
    val switchedOff: SwitchedOff = SwitchedOff(),
    val letters: List<LetterStart> = emptyList(),
)

/** A letter that some verb of the list begins with: [count] verbs, the first of them at [index]. */
data class LetterStart(val letter: String, val count: Int, val index: Int)

/** Verbs switched off as a whole, and forms switched off on their own. */
data class SwitchedOff(val verbs: Int = 0, val forms: Int = 0) {
    val isNothing: Boolean get() = verbs == 0 && forms == 0
}

/** A verb without forms has nothing to practise, so it is neither [IN_PRACTICE] nor [SWITCHED_OFF]. */
enum class VerbFilter {
    ALL,

    /** At least one form can be asked for. */
    IN_PRACTICE,

    /** The verb is off, or every form of it is. */
    SWITCHED_OFF,
    FAVORITES,
}

enum class VerbOrder {
    ALPHABET,

    /** By place in the frequency ranking. Verbs without a place come last: a place is never guessed. */
    FREQUENCY,
}

/** [forms] are the ones that match the query, by category and person. Empty when only the infinitive or meaning does. */
data class VerbMatch(
    val verb: Verb,
    val forms: List<MatchedForm>,
    val practice: VerbPractice = VerbPractice(isOn = true, formsOn = 0, forms = 0),
    val isFavorite: Boolean = false,
)

/** Only the [answers] that match, in the order of the content. */
data class MatchedForm(val slot: FormSlot, val answers: List<String>)

/**
 * The little that has to be known about every active verb in order to search. [searchKey] is made of [lemma].
 * [hasMatchingForm]: some form begins with the query.
 */
data class VerbSearchEntry(
    val id: String,
    val lemma: String,
    val searchKey: String,
    val pl: String,
    val hasMatchingForm: Boolean,
    val rank: Int? = null,
    val isOn: Boolean = true,
    val formsOn: Int = 0,
    val forms: Int = 0,
    val isFavorite: Boolean = false,
    /** Some form is the query itself, not just a longer word. */
    val hasExactForm: Boolean = false,
    /** Some form has the query anywhere in it. Known only for queries long enough, see [VerbSearch.looksInside]. */
    val hasFormWithin: Boolean = false,
) {
    val practice: VerbPractice get() = VerbPractice(isOn, formsOn, forms)
}

object VerbSearch {
    /** A shorter list fits on a few screens and needs no jumping. */
    const val LETTERS_FROM = 200

    /** One letter stands somewhere in nearly every verb. */
    private const val MIN_LENGTH_INSIDE = 2
    private val MEANING_SEPARATORS = charArrayOf(',', ';', '/')

    /** Whether [key], made by [searchKey], is also looked for in the middle of words. */
    fun looksInside(key: String): Boolean = key.length >= MIN_LENGTH_INSIDE

    /**
     * IDs of all verbs found by [query], each once. The best matches come first, see [Relevance]; equal ones follow
     * [order]. A blank query finds every verb of [filter].
     */
    fun find(
        entries: List<VerbSearchEntry>,
        query: String,
        order: VerbOrder = VerbOrder.ALPHABET,
        filter: VerbFilter = VerbFilter.ALL,
    ): List<String> {
        val spanish = searchKey(query)
        val polish = meaningKey(query)
        return entries
            .filter { filter.includes(it) }
            .mapNotNull { entry ->
                val relevance = if (spanish.isEmpty()) Relevance.LEMMA else relevance(entry, spanish, polish)
                relevance?.let {
                    val place = if (order == VerbOrder.FREQUENCY) entry.rank ?: Int.MAX_VALUE else 0
                    Found(entry.id, it, place, orderKey(entry.lemma))
                }
            }
            .sortedWith(compareBy({ it.relevance }, { it.place }, { it.orderKey }, { it.id }))
            .map { it.id }
    }

    private class Found(val id: String, val relevance: Relevance, val place: Int, val orderKey: String)

    /** Why a verb has been found, the best reason first. */
    private enum class Relevance { LEMMA, FORM, LEMMA_START, MEANING_START, FORM_START, INSIDE }

    /** Null when the verb does not match at all. */
    private fun relevance(entry: VerbSearchEntry, spanish: String, polish: String): Relevance? = when {
        entry.searchKey == spanish -> Relevance.LEMMA
        entry.hasExactForm -> Relevance.FORM
        entry.searchKey.startsWith(spanish) -> Relevance.LEMMA_START
        hasMeaning(entry.pl, polish) -> Relevance.MEANING_START
        entry.hasMatchingForm -> Relevance.FORM_START
        !looksInside(spanish) -> null
        entry.hasFormWithin || spanish in entry.searchKey || polish in meaningKey(entry.pl) -> Relevance.INSIDE
        else -> null
    }

    /**
     * Where each letter begins in the alphabetical list of [lemmas]. *Ñ* is a letter of its own, *Á* is not. Empty for
     * a list too short to need it.
     */
    fun letters(lemmas: List<String>): List<LetterStart> {
        if (lemmas.size < LETTERS_FROM) return emptyList()
        val letters = lemmas.map { lemma ->
            val key = orderKey(lemma)
            if (key.startsWith("n\u007F")) "Ñ" else key.take(1).uppercase(Locale.ROOT)
        }
        return letters.withIndex().groupBy({ it.value }, { it.index }).map { (letter, places) ->
            LetterStart(letter, places.size, places.first())
        }
    }

    private fun VerbFilter.includes(entry: VerbSearchEntry): Boolean = when (this) {
        VerbFilter.ALL -> true
        VerbFilter.IN_PRACTICE -> entry.practice.practised > 0
        VerbFilter.SWITCHED_OFF -> entry.practice.isSwitchedOff
        VerbFilter.FAVORITES -> entry.isFavorite
    }

    /** Whether any of the meanings listed in [pl] starts with [key], which has to come from [meaningKey]. */
    private fun hasMeaning(pl: String, key: String): Boolean {
        val text = meaningKey(pl)
        var start = 0
        while (!text.startsWith(key, start)) {
            val separator = text.indexOfAny(MEANING_SEPARATORS, start)
            if (separator < 0) return false
            start = separator + 1
            while (text.getOrNull(start)?.isPatternSpace() == true) start++
        }
        return true
    }

    /**
     * Spanish alphabet: *ñ* is a letter between *n* and *o*, other marks do not matter. DEL sorts after every basic
     * letter. A system collator would do the same, but its rules change with the version of Android.
     */
    private fun orderKey(lemma: String): String = searchKey(answerKey(lemma).replace("ñ", "n\u007F"))
}
