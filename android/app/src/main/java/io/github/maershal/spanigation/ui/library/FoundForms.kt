package io.github.maershal.spanigation.ui.library

import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.searchKey
import io.github.maershal.spanigation.domain.library.MatchedForm
import io.github.maershal.spanigation.domain.library.VerbMatch

/**
 * [others] counts the matching forms left out of [shown]. [tense] is set when only one tense has been found, so that the
 * verb can be opened right there.
 */
data class FoundForms(val shown: List<MatchedForm>, val others: Int, val tense: VerbCategory? = null) {
    /** The only form that has been found in full or in part. */
    val form: MatchedForm? get() = shown.singleOrNull()?.takeIf { tense != null }
}

/**
 * The forms that explain why the verb was found. Forms equal to the query come first and alone, e.g. only *fui*, not
 * *fuimos*. While the query is still a part of a form, one of them is enough, and none if the infinitive
 * explains the result just as well.
 */
fun foundForms(match: VerbMatch, query: String): FoundForms {
    val key = searchKey(query)
    val exact = match.forms.mapNotNull { form ->
        form.answers.filter { searchKey(it) == key }.takeIf { it.isNotEmpty() }?.let { form.copy(answers = it) }
    }
    val lemma = searchKey(match.verb.lemma)
    fun hasFormStart() = match.forms.any { form -> form.answers.any { searchKey(it).startsWith(key) } }
    val shown = when {
        exact.isNotEmpty() -> exact
        lemma.startsWith(key) || (key in lemma && !hasFormStart()) -> return FoundForms(emptyList(), 0)
        else -> match.forms.take(1)
    }
    val tenses = exact.ifEmpty { match.forms }.map { it.slot.category }.distinct()
    return FoundForms(shown, match.forms.size - shown.size, tenses.singleOrNull())
}
