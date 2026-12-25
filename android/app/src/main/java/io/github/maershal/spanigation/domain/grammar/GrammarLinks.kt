package io.github.maershal.spanigation.domain.grammar

import io.github.maershal.spanigation.domain.content.VerbCategory

data class GrammarGuideRef(val id: String, val titlePl: String)

/** The way back from verbs and tenses to the guides that name them. The guides are the only place where links are kept. */
class GrammarLinks(guides: List<GrammarGuide>) {
    private val byVerb: Map<String, List<GrammarGuideRef>> = index(guides) { it.relatedVerbs }
    private val byCategory: Map<VerbCategory, List<GrammarGuideRef>> = index(guides) { it.relatedCategories }

    private val categoryCounts: Map<String, Int> = guides.associate { it.id to it.relatedCategories.size }

    fun of(verbId: String): List<GrammarGuideRef> = byVerb[verbId].orEmpty()

    fun of(category: VerbCategory): List<GrammarGuideRef> = byCategory[category].orEmpty()

    /** For a tense of one verb: guides about the verb come first. */
    fun of(verbId: String, category: VerbCategory): List<GrammarGuideRef> = (of(verbId) + of(category)).distinct()

    /**
     * The guide about telling these two tenses apart, the most specific one, or null. The one about *ser* and *estar*
     * names tenses only because its verbs are used in them, so it never explains the choice between two of them.
     */
    fun ofTensePair(expected: VerbCategory, typed: VerbCategory): GrammarGuideRef? {
        val both = of(typed).toSet()
        return of(expected).filter { it in both && it.id != ABOUT_VERBS }.minByOrNull { categoryCounts.getValue(it.id) }
    }

    private fun <K> index(guides: List<GrammarGuide>, keys: (GrammarGuide) -> List<K>): Map<K, List<GrammarGuideRef>> =
        guides.flatMap { guide -> keys(guide).distinct().map { it to GrammarGuideRef(guide.id, guide.titlePl) } }
            .groupBy({ it.first }, { it.second })

    private companion object {
        const val ABOUT_VERBS = "ser-vs-estar"
    }
}
