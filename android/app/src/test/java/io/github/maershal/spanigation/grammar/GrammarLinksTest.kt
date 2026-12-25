package io.github.maershal.spanigation.grammar

import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.grammar.GrammarLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GrammarLinksTest {
    private val links = GrammarLinks(Guides.all)

    @Test
    fun everyLinkOfAGuideLeadsBackToIt() {
        for (guide in Guides.all) {
            for (verb in guide.relatedVerbs) assertTrue("$verb → ${guide.id}", links.of(verb).any { it.id == guide.id })
            for (tense in guide.relatedCategories) assertTrue("$tense → ${guide.id}", links.of(tense).any { it.id == guide.id })
        }
    }

    @Test
    fun verbsAndTensesKnowTheirGuides() {
        assertEquals(listOf("ser-vs-estar"), links.of("ser").map { it.id })
        assertEquals(listOf("Ser vs estar"), links.of("estar").map { it.titlePl })
        assertEquals(listOf("subjuntivo"), links.of(VerbCategory.SUBJUNCTIVE_PRESENT).map { it.id })
        assertEquals(listOf("imperativo-zaimki"), links.of(VerbCategory.PROHIBITION).map { it.id })
        assertTrue(links.of("comer").isEmpty() && links.of(VerbCategory.GOING_TO).isEmpty())
    }

    @Test
    fun verbsLeadToGuidesOutsideConjugation() {
        val expected = mapOf(
            "preguntar" to "pytania-i-przeczenia",
            "pronunciar" to "alfabet-sylaby-akcent",
            "ir" to "przyimki-podstawowe",
            "gustar" to "gustar-i-podobne",
            "ver" to "zaimki-lo-la-le",
            "llevar" to "od-kiedy-hace-desde",
            "molestar" to "falszywi-przyjaciele",
            "conocer" to "saber-vs-conocer",
            "irse" to "rozne-znaczenia-se",
            "llover" to "zdania-z-si",
            "depender" to "czasowniki-z-przyimkami",
            "trabajar" to "muy-czy-mucho",
        )
        for ((verb, guide) in expected) assertTrue("$verb → $guide", links.of(verb).any { it.id == guide })
    }

    @Test
    fun guidesOfTheVerbComeFirstAndOnlyOnce() {
        assertEquals(listOf("ser-vs-estar", "indefinido-vs-imperfecto"), links.of("ser", VerbCategory.IMPERFECT).map { it.id })
        assertEquals(
            listOf("indefinido-vs-imperfecto", "saber-vs-conocer", "ser-vs-estar"),
            links.of("saber", VerbCategory.IMPERFECT).map { it.id },
        )
        assertEquals(listOf("ser-vs-estar"), links.of("ser", VerbCategory.PRESENT).map { it.id })
    }

    @Test
    fun pairOfTensesHasOnlyAGuideAboutTheirDifference() {
        fun guide(expected: VerbCategory, typed: VerbCategory) = links.ofTensePair(expected, typed)?.id
        assertEquals("indefinido-vs-imperfecto", guide(VerbCategory.PRETERITE, VerbCategory.IMPERFECT))
        assertEquals("indefinido-vs-imperfecto", guide(VerbCategory.IMPERFECT, VerbCategory.PRETERITE))
        assertEquals("imperativo-zaimki", guide(VerbCategory.COMMAND, VerbCategory.PROHIBITION))
        assertEquals("subjuntivo", guide(VerbCategory.SUBJUNCTIVE_PRESENT, VerbCategory.SUBJUNCTIVE_IMPERFECT))
        assertNull("Not the one about ser and estar", guide(VerbCategory.PRESENT, VerbCategory.PRETERITE))
        assertNull(guide(VerbCategory.PRESENT, VerbCategory.SUBJUNCTIVE_PRESENT))
    }
}
