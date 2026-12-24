package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.learning.SpokenAnswer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpokenAnswerTest {
    private fun hit(accepted: String, vararg heard: String, others: List<VerbForm> = emptyList()) =
        SpokenAnswer.isHit(heard.toList(), listOf(accepted), others)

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
    fun likelierFormOfTheVerbDecides() {
        val others = listOf(form("hablo"))
        assertFalse(hit("habló", "hablo", "habló", others = others))
        assertTrue(hit("habló", "habló", "hablo", others = others))
        assertTrue("Words that are no form of the verb decide nothing", hit("habló", "ablación", "habló", others = others))
    }

    private fun form(answer: String) =
        FormSlot("hablar", VerbCategory.PRESENT, Person.FIRST_SINGULAR).let { VerbForm(it.formId, it, listOf(answer)) }
}
