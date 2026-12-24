package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.domain.learning.SpokenAnswer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpokenAnswerTest {
    private fun hit(accepted: String, vararg heard: String) = SpokenAnswer.isHit(heard.toList(), listOf(accepted))

    @Test
    fun wordsAroundTheFormDoNotMatter() {
        for (text in listOf("consiguió", "Consiguió.", "él consiguió", "el consiguió", "¿Él consiguió?", "que él consiguió")) {
            assertTrue(text, hit("consiguió", text))
        }
        assertTrue(hit("me levanto", "yo me levanto"))
        assertTrue(hit("habéis vuelto", "vosotros habéis vuelto"))
        assertTrue(hit("habla", "habla tú"))
        assertFalse("The pronoun of the verb belongs to the answer", hit("me levanto", "levanto"))
        assertFalse(hit("no hables", "hables"))
        assertFalse(hit("consiguió", "él"))
        assertFalse(hit("consiguió"))
    }

    @Test
    fun wordsThatSoundTheSameAreEqual() {
        val pairs = listOf(
            "tuvo" to "tubo", "haya" to "halla", "cayó" to "calló", "hecho" to "echo", "sé" to "se", "dé" to "de",
            "vio" to "vió", "recoge" to "recoje", "hay" to "ay", "voy" to "boy",
        )
        for ((form, heard) in pairs) assertTrue("$form / $heard", hit(form, heard))
    }

    @Test
    fun differencesThatCanBeHeardStay() {
        val pairs = listOf(
            "habló" to "hablo", "hable" to "hablé", "caza" to "casa", "conseguí" to "consigue", "año" to "ano",
            "averigüe" to "averigue", "leí" to "leí ayer", "pague" to "page", "reí" to "rey",
        )
        for ((form, heard) in pairs) assertFalse("$form / $heard", hit(form, heard))
    }

    @Test
    fun onlyFirstHeardCandidateDecides() {
        val misses = listOf(
            "habló" to listOf("ablación", "habló"),
            "habló" to listOf("hablo", "habló"),
            "habló" to listOf("hablo ya", "habló"),
            "hablará" to listOf("hablara", "hablará"),
            "hablad" to listOf("hablar", "hablad"),
            "durmió" to listOf("dormió", "durmió"),
            "hizo" to listOf("hació", "hizo"),
            "hizo" to listOf("hizó", "hizo"),
            "sé" to listOf("sabo", "sé"),
            "habló" to emptyList(),
        )
        for ((form, heard) in misses) assertFalse("$form / $heard", hit(form, *heard.toTypedArray()))
        assertTrue(hit("habló", "habló", "hablo"))
        assertTrue(hit("habló", "él habló", "hablo"))
    }
}
