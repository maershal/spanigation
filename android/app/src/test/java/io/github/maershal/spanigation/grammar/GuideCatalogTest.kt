package io.github.maershal.spanigation.grammar

import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.grammar.GuideCatalog
import io.github.maershal.spanigation.domain.grammar.GuideIcon
import io.github.maershal.spanigation.domain.grammar.GuideLevelBand
import io.github.maershal.spanigation.domain.grammar.GuideMeta
import io.github.maershal.spanigation.domain.grammar.GuideTopic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideCatalogTest {
    private val guides = Guides.all
    private val ser = guide("ser-vs-estar")

    private fun guide(id: String) = guides.single { it.id == id }

    @Test
    fun everyGuideHasItsTopicAndSign() {
        val expected = mapOf(
            "ser-vs-estar" to (GuideTopic.VERBS to GuideIcon.BALANCE),
            "indefinido-vs-imperfecto" to (GuideTopic.VERBS to GuideIcon.TIMELINE),
            "subjuntivo" to (GuideTopic.VERBS to GuideIcon.MOOD),
            "imperativo-zaimki" to (GuideTopic.VERBS to GuideIcon.COMMAND),
            "por-vs-para" to (GuideTopic.PREPOSITIONS to GuideIcon.ARROW),
            "rzeczowniki-rodzaj-liczba" to (GuideTopic.NOUNS to GuideIcon.TAG),
            "zaimki-osobowe-i-ty" to (GuideTopic.PRONOUNS to GuideIcon.PERSON),
            "przymiotniki-i-stopniowanie" to (GuideTopic.ADJECTIVES to GuideIcon.SCALE),
            "pytania-i-przeczenia" to (GuideTopic.SENTENCE to GuideIcon.QUESTION),
            "przyimki-podstawowe" to (GuideTopic.PREPOSITIONS to GuideIcon.ARROW),
            "alfabet-sylaby-akcent" to (GuideTopic.SENTENCE to GuideIcon.SOUND),
            "gustar-i-podobne" to (GuideTopic.VERBS to GuideIcon.BALANCE),
            "zaimki-lo-la-le" to (GuideTopic.PRONOUNS to GuideIcon.PERSON),
            "od-kiedy-hace-desde" to (GuideTopic.VERBS to GuideIcon.TIMELINE),
            "falszywi-przyjaciele" to (GuideTopic.SENTENCE to GuideIcon.BOOK),
            "saber-vs-conocer" to (GuideTopic.VERBS to GuideIcon.BALANCE),
            "rozne-znaczenia-se" to (GuideTopic.PRONOUNS to GuideIcon.PERSON),
            "zdania-z-si" to (GuideTopic.SENTENCE to GuideIcon.MOOD),
            "czasowniki-z-przyimkami" to (GuideTopic.PREPOSITIONS to GuideIcon.ARROW),
            "muy-czy-mucho" to (GuideTopic.ADJECTIVES to GuideIcon.SCALE),
        )
        assertEquals(expected, guides.associate { guide -> guide.id to GuideCatalog.metaOf(guide).let { it.topic to it.icon } })
        assertTrue(guides.all { GuideCatalog.metaOf(it).keywords.isNotEmpty() })
    }

    @Test
    fun fileOfAGuideComesBeforeTheDefaults() {
        val own = ser.copy(topic = GuideTopic.SENTENCE, icon = GuideIcon.SOUND, keywords = listOf("wymowa"), order = 1)
        assertEquals(GuideMeta(GuideTopic.SENTENCE, GuideIcon.SOUND, listOf("wymowa"), 1), GuideCatalog.metaOf(own))
        val onlyOrder = GuideCatalog.metaOf(ser.copy(order = 5))
        assertEquals(GuideCatalog.DEFAULTS.getValue(ser.id).copy(order = 5), onlyOrder)
    }

    @Test
    fun unknownGuideStillHasAPlace() {
        val unknown = ser.copy(id = "nowy")
        assertFalse(GuideCatalog.hasExplicitTopic(unknown))
        assertTrue(GuideCatalog.hasExplicitTopic(unknown.copy(topic = GuideTopic.NOUNS)))
        assertEquals(GuideMeta(GuideTopic.SENTENCE, GuideIcon.BOOK, emptyList(), Int.MAX_VALUE), GuideCatalog.metaOf(unknown))
    }

    @Test
    fun topicsWithoutGuidesAreLeftOut() {
        val groups = GuideCatalog.groupByTopic(guides.reversed()).mapValues { (_, some) -> some.map { it.id } }
        assertEquals(GuideTopic.entries, groups.keys.toList())
        assertEquals(
            listOf(
                "ser-vs-estar", "indefinido-vs-imperfecto", "subjuntivo", "imperativo-zaimki", "gustar-i-podobne",
                "od-kiedy-hace-desde", "saber-vs-conocer",
            ),
            groups.getValue(GuideTopic.VERBS),
        )
        assertEquals(listOf("przyimki-podstawowe", "por-vs-para", "czasowniki-z-przyimkami"), groups.getValue(GuideTopic.PREPOSITIONS))
        assertEquals(
            listOf("pytania-i-przeczenia", "alfabet-sylaby-akcent", "falszywi-przyjaciele", "zdania-z-si"),
            groups.getValue(GuideTopic.SENTENCE),
        )
        val few = guides.filter { it.id in setOf("ser-vs-estar", "por-vs-para") }
        assertEquals(listOf(GuideTopic.VERBS, GuideTopic.PREPOSITIONS), GuideCatalog.groupByTopic(few).keys.toList())
        assertEquals(emptyMap<GuideTopic, Any>(), GuideCatalog.groupByTopic(emptyList()))
    }

    @Test
    fun levelsWithoutGuidesAreLeftOut() {
        val groups = GuideCatalog.groupByLevel(guides.reversed())
        assertEquals(listOf(Level.A1, Level.A2, Level.B1), groups.keys.toList())
        assertEquals(
            listOf(
                "rzeczowniki-rodzaj-liczba", "zaimki-osobowe-i-ty", "muy-czy-mucho", "pytania-i-przeczenia", "alfabet-sylaby-akcent",
            ),
            groups.getValue(Level.A1).map { it.id },
        )
        assertEquals(
            listOf(
                "ser-vs-estar", "indefinido-vs-imperfecto", "gustar-i-podobne", "od-kiedy-hace-desde", "saber-vs-conocer",
                "zaimki-lo-la-le", "przymiotniki-i-stopniowanie", "przyimki-podstawowe", "falszywi-przyjaciele",
            ),
            groups.getValue(Level.A2).map { it.id },
        )
        assertEquals(
            listOf(
                "subjuntivo", "imperativo-zaimki", "rozne-znaczenia-se", "por-vs-para", "czasowniki-z-przyimkami", "zdania-z-si",
            ),
            groups.getValue(Level.B1).map { it.id },
        )
    }

    @Test
    fun onlyBandsWithGuidesCanBeChosen() {
        assertEquals(listOf(GuideLevelBand.ALL, GuideLevelBand.A1_A2, GuideLevelBand.B1), GuideCatalog.availableBands(guides))
        assertEquals(listOf(GuideLevelBand.ALL), GuideCatalog.availableBands(emptyList()))
        val narrow = GuideLevelBand.entries - GuideLevelBand.ALL
        for (level in Level.entries) assertEquals("$level", 1, narrow.count { it.matches(level) })
        assertTrue(GuideLevelBand.B2.matches(Level.C2))
    }

    @Test
    fun nextGuideIsTheNearestUnreadOneOfTheTopic() {
        val some = listOf("ser-vs-estar", "indefinido-vs-imperfecto", "subjuntivo", "imperativo-zaimki", "por-vs-para").map(::guide)
        fun next(id: String, vararg read: String) = GuideCatalog.nextUnreadInTopic(some.reversed(), id, read.toSet())?.id
        assertEquals("indefinido-vs-imperfecto", next("ser-vs-estar"))
        assertEquals("subjuntivo", next("ser-vs-estar", "ser-vs-estar", "indefinido-vs-imperfecto"))
        assertEquals("Back to an earlier one", "ser-vs-estar", next("imperativo-zaimki"))
        assertEquals("indefinido-vs-imperfecto", next("imperativo-zaimki", "ser-vs-estar"))
        assertEquals("Only this one is left", null, next("subjuntivo", "ser-vs-estar", "indefinido-vs-imperfecto", "imperativo-zaimki"))
        assertEquals("Another topic is never offered", null, next("por-vs-para"))
        assertEquals(null, next("nie-istnieje"))
    }

    @Test
    fun sectionsAreCounted() {
        assertEquals(5, GuideCatalog.sectionCount(ser))
        assertEquals(6, GuideCatalog.sectionCount(guide("imperativo-zaimki")))
        assertEquals("With the time slider", 6, GuideCatalog.sectionCount(guide("indefinido-vs-imperfecto")))
    }

    @Test
    fun codesAreUniqueAndLeadBack() {
        for (topic in GuideTopic.entries) assertEquals(topic, GuideTopic.fromCode(topic.code))
        for (icon in GuideIcon.entries) assertEquals(icon, GuideIcon.fromCode(icon.code))
        assertEquals(null, GuideTopic.fromCode("VERBS"))
        assertEquals(listOf(GuideTopic.VERBS), GuideTopic.entries.filter { it.isFeatured })
    }
}
