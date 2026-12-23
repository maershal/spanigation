package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.content.searchKey
import kotlin.math.abs

val INFINITIVE_ENDINGS = listOf("ar", "er", "ir")

/** One of [INFINITIVE_ENDINGS], also for *oír* and *levantarse*; null for an entry that is not an infinitive. */
fun infinitiveEnding(lemma: String): String? =
    searchKey(lemma).removeSuffix("se").takeLast(2).takeIf { it in INFINITIVE_ENDINGS }

/** What decides whether the form [formId] of one verb could be taken for a form of another one. */
data class VerbLikeness(val formId: String, val lemma: String, val rank: Int?) {
    private val isReflexive get() = searchKey(lemma).endsWith("se")

    companion object {
        /**
         * At most [limit] of [others] with the infinitive ending of [target]. Verbs used with *me, te, se* go with one
         * another, because the pronoun shows at once. Then the nearest places in the ranking come first and verbs
         * without a place last. The order of [others] does not matter.
         */
        fun nearest(target: VerbLikeness, others: List<VerbLikeness>, limit: Int): List<VerbLikeness> {
            val ending = infinitiveEnding(target.lemma)
            return others.filter { infinitiveEnding(it.lemma) == ending }
                .sortedWith(
                    compareBy(
                        { it.isReflexive != target.isReflexive },
                        { distance(it.rank, target.rank) },
                        { it.formId },
                    ),
                )
                .take(limit)
        }

        private fun distance(a: Int?, b: Int?): Int = if (a == null || b == null) Int.MAX_VALUE else abs(a - b)
    }
}
