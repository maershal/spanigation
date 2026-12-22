package io.github.maershal.spanigation.ui.library

import io.github.maershal.spanigation.domain.content.searchKey
import io.github.maershal.spanigation.domain.library.MatchedForm
import io.github.maershal.spanigation.domain.library.VerbMatch

/** [others] counts the matching forms left out of [shown]. */
data class FoundForms(val shown: List<MatchedForm>, val others: Int)

/**
 * The forms that explain why the verb was found. Forms equal to the query come first and alone, e.g. only *fui*, not
 * *fuimos*. While the query is still a beginning of a form, one of them is enough, and none if the infinitive
 * begins in the same way.
 */
fun foundForms(match: VerbMatch, query: String): FoundForms {
    val key = searchKey(query)
    val exact = match.forms.mapNotNull { form ->
        form.answers.filter { searchKey(it) == key }.takeIf { it.isNotEmpty() }?.let { form.copy(answers = it) }
    }
    val shown = when {
        exact.isNotEmpty() -> exact
        searchKey(match.verb.lemma).startsWith(key) -> return FoundForms(emptyList(), 0)
        else -> match.forms.take(1)
    }
    return FoundForms(shown, match.forms.size - shown.size)
}
