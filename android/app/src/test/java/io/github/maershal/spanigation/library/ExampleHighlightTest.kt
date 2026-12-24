package io.github.maershal.spanigation.library

import io.github.maershal.spanigation.domain.content.FilledSentence
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.VerbExample
import io.github.maershal.spanigation.domain.library.ExampleHighlight
import io.github.maershal.spanigation.domain.library.ShownExample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExampleHighlightTest {
    private fun example(es: String, start: Int, end: Int, answer: String) =
        VerbExample("t.1", "x", "x.pres.1sg", answer, es, "Test", start, end)

    private fun marked(es: String, start: Int, end: Int, answer: String): String? =
        ExampleHighlight.of(example(es, start, end, answer))?.let { es.substring(it) }

    @Test
    fun placeOfThePackIsMarked() {
        assertEquals("Ten", marked("Ten cuidado.", 0, 3, "ten"))
        assertEquals("Levántate", marked("¡Levántate ya!", 1, 10, "levántate"))
        assertEquals("se ha levantado", marked("Hoy se ha levantado tarde.", 4, 19, "se ha levantado"))
        assertEquals("The second one, as the pack says", 10..12, ExampleHighlight.of(example("Voy donde voy.", 10, 13, "voy")))
    }

    @Test
    fun placesAreCountedInCodePoints() {
        assertEquals("voy", marked("😀😀 Ya voy.", 6, 9, "voy"))
    }

    @Test
    fun wrongPlaceFallsBackToAWholeWord() {
        assertEquals("voy", marked("Ya voy.", 0, 2, "voy"))
        assertEquals("sal", marked("Ponle salsa y sal.", 90, 95, "sal"))
        assertNull("Another form", marked("Ayer hablo con ella.", 5, 10, "habló"))
        assertNull("Only a part of a word", marked("La salsa.", 0, 2, "sal"))
        assertNull(marked("Ya voy.", 0, 0, ""))
    }

    @Test
    fun answerPutIntoAGapIsMarkedToo() {
        val slot = checkNotNull(FormSlot.parse("salir.imp.aff.2sg"))
        val shown = ShownExample.of("q.1", slot, FilledSentence.of("¡___ de ahí!", "sal"), "Wyjdź!", "Test")
        assertEquals("¡Sal de ahí!" to "Sal", shown.es to shown.es.substring(checkNotNull(shown.marked)))
    }
}
