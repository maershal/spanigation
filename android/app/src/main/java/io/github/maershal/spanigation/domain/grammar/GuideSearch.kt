package io.github.maershal.spanigation.domain.grammar

import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.VerbCategory.*
import io.github.maershal.spanigation.domain.content.formation
import io.github.maershal.spanigation.domain.content.isPatternSpace
import io.github.maershal.spanigation.domain.content.meaningKey
import io.github.maershal.spanigation.domain.content.mixedParts
import io.github.maershal.spanigation.domain.library.VerbSearch

data class GuideSearchResult(val tenses: List<VerbCategory> = emptyList(), val guides: List<GrammarGuide> = emptyList()) {
    val isEmpty: Boolean get() = tenses.isEmpty() && guides.isEmpty()
}

/**
 * Why a guide was found, when its title does not say it. The query stands at [start] until [end], exclusive.
 * [sectionId] names the section that the text belongs to, if it belongs to one.
 */
data class GuideSnippet(val text: String, val start: Int, val end: Int, val source: Source, val sectionId: String? = null) {
    /** [CONTENT] is a callout or a cell of a table. */
    enum class Source { SUMMARY, SECTION, KEYWORD, VERB, CONTENT }
}

/** Finds guides and tenses at once. Case, Polish letters and Spanish accents do not matter. */
object GuideSearch {
    /** From the best. Equal ones keep their usual order. */
    private enum class Relevance { NAME_START, NAME, DESCRIPTION, CONTENT }

    /** Shorter queries would find nearly every guide by its callouts and tables. */
    private const val MIN_LENGTH_CONTENT = 3

    /** Everything already as [meaningKey]. [names] count more than [descriptions], and those more than [content]. */
    private class Texts(names: List<String>, descriptions: List<String>, content: List<String> = emptyList()) {
        private val names = names.map(::meaningKey)
        private val descriptions = descriptions.map(::meaningKey)

        /** By far the longest part, and most queries are answered without it. */
        private val content by lazy { content.map(::meaningKey) }

        fun relevance(key: String): Relevance? = when {
            names.any { it.startsWith(key) } -> Relevance.NAME_START
            // One letter stands somewhere in nearly every text.
            !VerbSearch.looksInside(key) -> Relevance.NAME.takeIf { names.any { it.hasWordStartingWith(key) } }
            names.any { key in it } -> Relevance.NAME
            descriptions.any { key in it } -> Relevance.DESCRIPTION
            key.length >= MIN_LENGTH_CONTENT && content.any { key in it } -> Relevance.CONTENT
            else -> null
        }

        private fun String.hasWordStartingWith(key: String) =
            indices.any { startsWith(key, it) && getOrNull(it - 1)?.isLetterOrDigit() != true }
    }

    /** What people call the tenses in Polish. Their rules and names never say it. */
    private val TENSE_KEYWORDS: Map<VerbCategory, List<String>> = buildMap<VerbCategory, List<String>> {
        fun add(words: String, vararg tenses: VerbCategory) {
            for (tense in tenses) put(tense, get(tense).orEmpty() + words.split(", "))
        }
        add("teraźniejszy, teraz", PRESENT, PROGRESSIVE)
        add(
            "przeszły, przeszłość", PRETERITE, IMPERFECT, PERFECT, PLUPERFECT, JUST_DONE,
            SUBJUNCTIVE_IMPERFECT, SUBJUNCTIVE_PERFECT, SUBJUNCTIVE_PLUPERFECT,
        )
        add("zaprzeszły", PLUPERFECT)
        add("przyszły, przyszłość, bliska przyszłość", FUTURE, FUTURE_PERFECT, GOING_TO)
        add("warunkowy, przypuszczający", CONDITIONAL, CONDITIONAL_PERFECT)
        add(
            "łączący, tryb łączący, życzenie, wątpliwość",
            SUBJUNCTIVE_PRESENT, SUBJUNCTIVE_PERFECT, SUBJUNCTIVE_IMPERFECT, SUBJUNCTIVE_PLUPERFECT,
        )
        add("rozkaz, tryb rozkazujący", COMMAND)
        add("zakaz", PROHIBITION)
        add("imiesłów", GERUND, PARTICIPLE)
        add("właśnie", JUST_DONE)
        add("w trakcie", PROGRESSIVE)
    }

    /** The tenses never change, so their texts are prepared once. */
    private val tenseTexts: Map<VerbCategory, Texts> by lazy { VerbCategory.entries.associateWith(::textsOf) }

    private fun textsOf(tense: VerbCategory): Texts = with(tense.formation) {
        Texts(
            names = listOf(tense.nameEs, anchor.form) + TENSE_KEYWORDS[tense].orEmpty() + cues,
            descriptions = listOf(tense.code, tense.idCode, plain(rulePl), anchor.es, anchor.pl) +
                groups.flatMap { group -> listOf(plain(group.titlePl)) + group.examples.flatMap { listOf(it.lemma, it.answer) } },
        )
    }

    private fun textsOf(guide: GrammarGuide) = Texts(
        names = listOf(guide.titlePl) + GuideCatalog.metaOf(guide).keywords,
        descriptions = listOf(guide.summaryPl) + guide.sections.map { it.titlePl } + guide.relatedVerbs,
        content = guide.sections.flatMap(::contentOf),
    )

    /** The callouts and tables of [section]. Its paragraphs and sentences are left out on purpose. */
    private fun contentOf(section: GrammarSection): List<String> = section.blocks.flatMap { block ->
        when (block) {
            is GrammarBlock.Callout -> listOf(block.titlePl, whole(block.body))
            is GrammarBlock.ComparisonTable -> (listOf(block.headers) + block.rows).flatten().map(::whole)
            else -> emptyList()
        }
    }

    private fun whole(text: List<TextSpan>) = text.joinToString("") { it.text }

    /** Without the asterisks around Spanish words. */
    private fun plain(text: String) = mixedParts(text).joinToString("") { it.text }

    /** A blank [query] finds nothing. */
    fun find(guides: List<GrammarGuide>, query: String): GuideSearchResult {
        val key = meaningKey(query)
        if (key.isEmpty()) return GuideSearchResult()
        return GuideSearchResult(
            tenses = ranked(VerbCategory.entries) { tenseTexts.getValue(it).relevance(key) },
            guides = ranked(guides.sortedWith(GuideCatalog.NATURAL_ORDER)) { textsOf(it).relevance(key) },
        )
    }

    /** The sorting is stable, so equal ones stay as they were. */
    private fun <T> ranked(all: List<T>, relevance: (T) -> Relevance?): List<T> =
        all.mapNotNull { item -> relevance(item)?.let { item to it } }.sortedBy { it.second }.map { it.first }

    /** Null when the title of [guide] has the query itself, or nothing has. */
    fun snippet(guide: GrammarGuide, query: String): GuideSnippet? {
        val key = meaningKey(query)
        if (key.isEmpty() || key in meaningKey(guide.titlePl)) return null
        val texts = listOf(Candidate(guide.summaryPl, GuideSnippet.Source.SUMMARY)) +
            guide.sections.map { Candidate(it.titlePl, GuideSnippet.Source.SECTION, it.id) } +
            GuideCatalog.metaOf(guide).keywords.map { Candidate(it, GuideSnippet.Source.KEYWORD) } +
            guide.relatedVerbs.map { Candidate(it, GuideSnippet.Source.VERB) } +
            guide.sections.flatMap { section -> contentOf(section).map { Candidate(it, GuideSnippet.Source.CONTENT, section.id) } }
        // Short queries are never looked for in some of the texts, so they must not be shown there either.
        return texts.asSequence()
            .filter { (_, source) ->
                when (source) {
                    GuideSnippet.Source.KEYWORD -> true
                    GuideSnippet.Source.CONTENT -> key.length >= MIN_LENGTH_CONTENT
                    else -> VerbSearch.looksInside(key)
                }
            }
            // Finding the exact place is slow, so only a text that has the query is worth it.
            .filter { key in meaningKey(it.text) }
            .firstNotNullOfOrNull { (text, source, sectionId) ->
                find(text, key)?.let { GuideSnippet(text, it.first, it.last + 1, source, sectionId) }
            }
    }

    private data class Candidate(val text: String, val source: GuideSnippet.Source, val sectionId: String? = null)

    /** The section to show after [query] led to [guide]. Null means its beginning, e.g. when the title has the query. */
    fun matchingSectionId(guide: GrammarGuide, query: String): String? = snippet(guide, query)?.sectionId

    /** Where [text] has [key], counted in its own characters, which may be more or fewer than those of its key. */
    private fun find(text: String, key: String): IntRange? {
        val isInside = VerbSearch.looksInside(key)
        val start = text.indices.firstOrNull { index ->
            !text[index].isPatternSpace() && (isInside || text.getOrNull(index - 1)?.isLetterOrDigit() != true) &&
                meaningKey(text.substring(index)).startsWith(key)
        } ?: return null
        val end = (start + 1..text.length).first { meaningKey(text.substring(start, it)).startsWith(key) }
        return start until end
    }
}
