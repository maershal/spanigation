package io.github.maershal.spanigation.grammar

import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.VerbCategory.*
import io.github.maershal.spanigation.domain.content.meaningKey
import io.github.maershal.spanigation.domain.grammar.CalloutKind
import io.github.maershal.spanigation.domain.grammar.GrammarBlock
import io.github.maershal.spanigation.domain.grammar.GrammarSection
import io.github.maershal.spanigation.domain.grammar.GuideSearch
import io.github.maershal.spanigation.domain.grammar.GuideSearchResult
import io.github.maershal.spanigation.domain.grammar.GuideSnippet
import io.github.maershal.spanigation.domain.grammar.TextSpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideSearchTest {
    private val guides = Guides.all
    private val past = listOf(
        PRETERITE, IMPERFECT, PERFECT, PLUPERFECT, SUBJUNCTIVE_PERFECT, SUBJUNCTIVE_IMPERFECT, SUBJUNCTIVE_PLUPERFECT, JUST_DONE,
    )

    private fun tenses(query: String): List<VerbCategory> = GuideSearch.find(guides, query).tenses

    private fun ids(query: String): List<String> = GuideSearch.find(guides, query).guides.map { it.id }

    @Test
    fun polishLettersAreNotNeeded() {
        assertEquals(past, tenses("przeszly"))
        assertEquals(past, tenses("  PRZESZŁY "))
        assertEquals(listOf("indefinido-vs-imperfecto"), ids("przeszly"))
        assertEquals(
            "A keyword counts more than a section, and that more than a table",
            listOf("indefinido-vs-imperfecto", "ser-vs-estar", "subjuntivo", "falszywi-przyjaciele"), ids("przesz"),
        )
        assertEquals(past, tenses("przesz"))
        assertEquals("subjuntivo", ids("laczacy").first())
        assertEquals(listOf(SUBJUNCTIVE_PRESENT, SUBJUNCTIVE_PERFECT, SUBJUNCTIVE_IMPERFECT, SUBJUNCTIVE_PLUPERFECT), tenses("laczacy"))
    }

    @Test
    fun spanishAccentsAreNotNeeded() {
        assertEquals(FUTURE, tenses("hablare").first())
        assertEquals(PRETERITE, tenses("indefinido").first())
        assertEquals("indefinido-vs-imperfecto", ids("indefinido").first())
        assertTrue(tenses("prete").containsAll(listOf(PRETERITE, IMPERFECT, PERFECT, SUBJUNCTIVE_PERFECT)))
        assertEquals("An example of an irregular form", listOf(PRETERITE), tenses("oyó"))
        assertEquals("A code", listOf(PLUPERFECT), tenses("ind.plup"))
    }

    @Test
    fun commandsAreFoundInBothLists() {
        assertEquals(COMMAND, tenses("rozkaz").first())
        assertEquals("imperativo-zaimki", ids("rozkaz").first())
        assertEquals(PROHIBITION, tenses("zakaz").first())
    }

    @Test
    fun everyTenseIsFoundByItsName() {
        for (tense in VerbCategory.entries) assertTrue(tense.name, tense in tenses(tense.nameEs))
        for (guide in guides) assertEquals(guide.id, ids(guide.titlePl).first())
    }

    @Test
    fun oneLetterFindsOnlyTheStartOfAWord() {
        assertEquals(
            "A title or a keyword, in the usual order",
            listOf(
                "indefinido-vs-imperfecto", "gustar-i-podobne", "saber-vs-conocer", "zaimki-osobowe-i-ty",
                "przymiotniki-i-stopniowanie", "muy-czy-mucho", "przyimki-podstawowe", "por-vs-para", "czasowniki-z-przyimkami",
                "pytania-i-przeczenia", "falszywi-przyjaciele", "rzeczowniki-rodzaj-liczba",
            ),
            ids("p"),
        )
        assertTrue(ids("ż").contains("subjuntivo"))
        assertFalse("Only inside of words", ids("ż").contains("indefinido-vs-imperfecto"))
        assertTrue(tenses("z").size < VerbCategory.entries.size)
        assertTrue(PLUPERFECT in tenses("z") && PROHIBITION in tenses("z"))
    }

    @Test
    fun nothingMatchesABlankOrUnknownQuery() {
        for (query in listOf("", "   ", "qqqq", "przeszły deszcz")) assertEquals(query, GuideSearchResult(), GuideSearch.find(guides, query))
        assertTrue(GuideSearch.find(emptyList(), "przeszly").let { it.guides.isEmpty() && it.tenses == past })
    }

    @Test
    fun snippetShowsWhereAGuideWasFound() {
        fun snippet(id: String, query: String) = GuideSearch.snippet(guides.single { it.id == id }, query)
        fun GuideSnippet.match() = text.substring(start, end)

        val summary = checkNotNull(snippet("indefinido-vs-imperfecto", "przesz"))
        assertEquals(GuideSnippet.Source.SUMMARY to "przesz", summary.source to summary.match())
        val section = checkNotNull(snippet("ser-vs-estar", "przeszlosci"))
        assertEquals(GuideSnippet.Source.SECTION to "przeszłości", section.source to section.match())
        val keyword = checkNotNull(snippet("indefinido-vs-imperfecto", "przeszly"))
        assertEquals(GuideSnippet.Source.KEYWORD to "przeszły", keyword.source to keyword.match())
        val verb = checkNotNull(snippet("indefinido-vs-imperfecto", "conocer"))
        assertEquals(GuideSnippet.Source.VERB to "conocer", verb.source to verb.match())
        assertNull("The title says it", snippet("ser-vs-estar", "ESTAR"))
        assertNull(snippet("ser-vs-estar", "qqqq"))
        assertNull(snippet("ser-vs-estar", " "))
    }

    @Test
    fun tablesAndCalloutsAreSearchedAndLeadToTheirSection() {
        val ser = guides.single { it.id == "ser-vs-estar" }
        val table = checkNotNull(GuideSearch.snippet(ser, "aburrido"))
        assertEquals(GuideSnippet.Source.CONTENT to "przymiotniki", table.source to table.sectionId)
        assertTrue(ser.id in ids("aburrido"))

        for (guide in guides) for (section in guide.sections) {
            for (callout in section.blocks.filterIsInstance<GrammarBlock.Callout>()) {
                assertTrue(callout.titlePl, guide.id in ids(callout.titlePl))
                val snippet = GuideSearch.snippet(guide, callout.titlePl)
                assertTrue(callout.titlePl, snippet == null || snippet.source != GuideSnippet.Source.CONTENT || snippet.sectionId != null)
            }
        }
        val building = checkNotNull(GuideSearch.snippet(ser, "miejsce budynku"))
        assertEquals(GuideSnippet.Source.CONTENT, building.source)
        assertEquals("Na co uważać", ser.sections.single { it.id == building.sectionId }.titlePl)
    }

    /** Only the callout has the letters, so nothing else can find the guide. */
    @Test
    fun contentNeedsThreeLettersAndComesLast() {
        val ser = guides.single { it.id == "ser-vs-estar" }
        val callout = GrammarBlock.Callout(CalloutKind.TIP, "Ramka", listOf(TextSpan("Tu stoi "), TextSpan("xyzzy", isSpanish = true)))
        val inCallout = ser.copy(id = "ramka", sections = listOf(GrammarSection("tresc", "Treść", listOf(callout))))
        val inKeyword = ser.copy(id = "slowo", keywords = listOf("xyzzy"), order = 99)
        val inSection = ser.copy(id = "sekcja", order = 98, sections = listOf(ser.sections.first().copy(titlePl = "O xyzzy")))
        val all = listOf(inCallout, inSection, inKeyword)
        fun found(query: String) = GuideSearch.find(all, query).guides.map { it.id }
        assertEquals("Not in the callout", listOf("sekcja", "slowo"), found("xy").sorted())
        assertNull(GuideSearch.snippet(inCallout, "xy"))
        assertEquals(listOf("slowo", "sekcja", "ramka"), found("xyz"))
        val snippet = checkNotNull(GuideSearch.snippet(inCallout, "stoi xyz"))
        assertEquals("The pieces of a text are joined", "stoi xyz", snippet.text.substring(snippet.start, snippet.end))
        val inProse = ser.copy(sections = listOf(GrammarSection("a", "A", listOf(GrammarBlock.Prose(listOf(TextSpan("xyzzy")))))))
        assertTrue("A paragraph is not searched", GuideSearch.find(listOf(inProse), "xyzzy").guides.isEmpty())
    }

    @Test
    fun matchingSectionIsKnownOnlyWhenTheTextStandsInOne() {
        val ser = guides.single { it.id == "ser-vs-estar" }
        val past = ser.sections.single { it.titlePl == "Ser i estar w przeszłości" }.id
        assertEquals("The title of a section", past, GuideSearch.matchingSectionId(ser, "przeszlosci"))
        assertEquals("A table", "przymiotniki", GuideSearch.matchingSectionId(ser, "aburrido"))
        assertNull("The title of the guide", GuideSearch.matchingSectionId(ser, "estar"))
        assertNull("A keyword", GuideSearch.matchingSectionId(ser, "zawód"))
        assertNull(GuideSearch.matchingSectionId(ser, "qqqq"))
    }

    /** Whatever finds a guide can be shown on its tile. */
    @Test
    fun everyFoundGuideHasTheQueryInItsTitleOrInTheSnippet() {
        for (query in listOf("p", "s", "que", "czas", "akcent", "przesz", "tryb", "decir", "ż", "na")) {
            for (guide in GuideSearch.find(guides, query).guides) {
                val inTitle = meaningKey(query) in meaningKey(guide.titlePl)
                assertTrue("$query: ${guide.id}", inTitle || GuideSearch.snippet(guide, query) != null)
            }
        }
    }
}
