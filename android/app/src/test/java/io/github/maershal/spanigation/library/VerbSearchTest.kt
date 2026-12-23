package io.github.maershal.spanigation.library

import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.content.meaningKey
import io.github.maershal.spanigation.domain.content.searchKey
import io.github.maershal.spanigation.domain.library.VerbOrder
import io.github.maershal.spanigation.domain.library.VerbSearch
import io.github.maershal.spanigation.domain.library.VerbSearchEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Rules of searching without a database. Matching answers is up to SQL, see LibraryRepositoryTest. */
class VerbSearchTest {
    private val verbs = listOf(
        entry("vivir", "mieszkać, żyć"),
        entry("salir", "wychodzić"),
        entry("oír", "słyszeć; słuchać"),
        entry("aprender", "uczyć się"),
    )

    private fun entry(lemma: String, pl: String, id: String = lemma, hasMatchingForm: Boolean = false) =
        VerbSearchEntry(id, lemma, searchKey(lemma), pl, hasMatchingForm)

    @Test
    fun infinitiveAndEveryMeaningAreSearched() {
        for (query in listOf("salir", "SAL", "wychodzić", "wychodzic", " Wychodzi ")) {
            assertEquals(query, listOf("salir"), VerbSearch.find(verbs, query))
        }
        for (query in listOf("żyć", "zyc", "Z\u0307YC\u0301", "mieszk", "mieszkać,  żyć")) {
            assertEquals(query, listOf("vivir"), VerbSearch.find(verbs, query))
        }
        for (query in listOf("oir", "oír", "słuchać", "sluchac", "SŁYSZ")) {
            assertEquals(query, listOf("oír"), VerbSearch.find(verbs, query))
        }
        assertEquals(listOf("aprender"), VerbSearch.find(verbs, "uczyć  się"))
    }

    @Test
    fun onlyTheBeginningOfAMeaningMatches() {
        for (query in listOf("się", "chodzić", "%", "_", "xyz", ",")) {
            assertEquals(query, emptyList<String>(), VerbSearch.find(verbs, query))
        }
    }

    @Test
    fun blankQueryFindsEverything() {
        for (query in listOf("", "  \u00A0\t")) {
            assertEquals(listOf("aprender", "oír", "salir", "vivir"), VerbSearch.find(verbs, query))
        }
    }

    @Test
    fun verbFoundInSeveralWaysIsListedOnce() {
        val entries = listOf(entry("salir", "salutować", hasMatchingForm = true), entry("ir", "iść", hasMatchingForm = true))
        assertEquals(listOf("ir", "salir"), VerbSearch.find(entries, "sal"))
    }

    @Test
    fun orderIsTheSpanishAlphabetThenTheId() {
        val lemmas = listOf("soñar", "sonreír", "sonar", "oír", "opinar", "ofrecer", "sopar", "tener que", "tener")
        val expected = listOf("ofrecer", "oír", "opinar", "sonar", "sonreír", "soñar", "sopar", "tener", "tener que")
        assertEquals(expected, VerbSearch.find(lemmas.map { entry(it, "x") }, ""))
        assertEquals(expected, VerbSearch.find(lemmas.reversed().map { entry(it, "x") }, ""))

        val same = listOf(entry("ir", "x", id = "ir-b"), entry("ir", "x", id = "ir-a"))
        assertEquals(listOf("ir-a", "ir-b"), VerbSearch.find(same, "ir"))
    }

    @Test
    fun frequencyPutsVerbsWithoutAPlaceLast() {
        val ranks = mapOf("ser" to 1, "tener" to 3, "abrir" to 90, "zurcir" to null, "coser" to null)
        val entries = ranks.map { (lemma, rank) -> entry(lemma, "x").copy(rank = rank) }
        assertEquals(listOf("ser", "tener", "abrir", "coser", "zurcir"), VerbSearch.find(entries, "", VerbOrder.FREQUENCY))
        assertEquals(listOf("abrir", "coser", "ser", "tener", "zurcir"), VerbSearch.find(entries, ""))
    }

    @Test
    fun polishKeyHasItsOwnRuleForOneLetter() {
        assertEquals("zazolc gesla jazn", meaningKey("Zażółć GĘŚLĄ jaźń"))
        assertEquals("The stored key stays as it was", "zazołc", searchKey("Zażółć"))
        assertNotEquals(answerKey("ł"), answerKey("l"))
        assertNotEquals(answerKey("ñ"), answerKey("n"))
    }
}
