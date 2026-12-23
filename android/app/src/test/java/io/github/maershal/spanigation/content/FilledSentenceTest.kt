package io.github.maershal.spanigation.content

import io.github.maershal.spanigation.domain.content.FilledSentence
import org.junit.Assert.assertEquals
import org.junit.Test

class FilledSentenceTest {
    private fun filled(sentence: String, answer: String) = FilledSentence.of(sentence, answer).text

    @Test
    fun answerThatOpensASentenceGetsACapital() {
        assertEquals("Creo que va a llover.", filled("___ que va a llover.", "creo"))
        assertEquals("¡Mira, está nevando!", filled("¡___, está nevando!", "mira"))
        assertEquals("Buenos días. Pase, por favor.", filled("Buenos días. ___, por favor.", "pase"))
        assertEquals("¡Hola! ¿Os levantáis ya?", filled("¡Hola! ¿___ ya?", "os levantáis"))
        assertEquals("¿Él?", filled("¿___?", "él"))
    }

    @Test
    fun answerInsideASentenceStaysAsItIs() {
        assertEquals("No sé dónde está.", filled("No ___ dónde está.", "sé"))
        assertEquals("Chicos, ¿habéis visto mis gafas?", filled("Chicos, ¿___ mis gafas?", "habéis visto"))
        assertEquals("No puedo: tengo cita.", filled("No puedo: ___ cita.", "tengo"))
    }

    @Test
    fun partsShowWhereTheAnswerStands() {
        assertEquals(FilledSentence("¿Me ", "puedes", " ayudar?"), FilledSentence.of("¿Me ___ ayudar?", "puedes"))
    }
}
