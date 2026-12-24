package io.github.maershal.spanigation.practice

import androidx.compose.ui.text.TextRange
import io.github.maershal.spanigation.domain.content.TypedPiece
import io.github.maershal.spanigation.domain.content.toggleAcute
import io.github.maershal.spanigation.domain.content.typedPieces
import io.github.maershal.spanigation.domain.learning.Draft
import io.github.maershal.spanigation.domain.learning.DraftKeeper
import io.github.maershal.spanigation.domain.learning.ItemKey
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.OccurrencePhase
import io.github.maershal.spanigation.domain.learning.SessionQuestion
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.ui.practice.AnswerEditor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccentToggleTest {
    private val editor = AnswerEditor(DraftKeeper({ _, _ -> true }, CoroutineScope(Dispatchers.Unconfined)))

    private fun open(text: String, cursor: Int = text.length) = editor.fieldFor(
        SessionQuestion(
            key = OccurrenceKey("round", 0),
            item = ItemKey(ItemKind.FORM, "x"),
            pronoun = null,
            revision = 1,
            answers = listOf("x"),
            substituteFor = null,
            phase = OccurrencePhase.QUESTION,
            answerMethod = AnswerMethod.TYPED,
            helped = false,
            draft = Draft(text, cursor, 1),
        ),
    )

    @Test
    fun everyVowelChangesBothWaysAndKeepsItsCase() {
        for ((plain, accented) in "aeiouAEIOU".zip("áéíóúÁÉÍÓÚ")) {
            assertEquals(accented, toggleAcute(plain))
            assertEquals(plain, toggleAcute(accented))
        }
    }

    @Test
    fun nothingElseTakesAnAccent() {
        for (char in "ñÑüÜbzy -1à\u0301") assertNull("$char", toggleAcute(char))
    }

    @Test
    fun wordIsCutAtItsVowels() {
        val pieces = typedPieces("os levantáis")
        assertEquals(listOf("o", "s l", "e", "v", "a", "nt", "á", "i", "s"), pieces.map { it.text })
        assertEquals(listOf(0, 1, 4, 5, 6, 7, 9, 10, 11), pieces.map { it.start })
        assertEquals(listOf("á"), pieces.filter { it.isAccented }.map { it.text })
        assertEquals(emptyList<TypedPiece>(), typedPieces(""))
        assertEquals(1, typedPieces("güñ").size)
    }

    @Test
    fun accentLeavesTheCursorAndTheRestOfTheText() {
        for (cursor in listOf(0, 4, 5, 8, 9)) {
            val field = open("no hables", cursor)
            assertEquals(true, editor.toggleAccent(4))
            assertEquals("no hábles", field.text.toString())
            assertEquals(TextRange(cursor), field.selection)
            assertEquals(true, editor.toggleAccent(4))
            assertEquals("no hables", field.text.toString())
            assertEquals(TextRange(cursor), field.selection)
            editor.forgetOthers(null)
        }
    }

    @Test
    fun selectionStays() {
        val field = open("os levantais")
        field.edit { selection = TextRange(10, 2) }
        editor.toggleAccent(9)
        assertEquals("os levantáis", field.text.toString())
        assertEquals(TextRange(10, 2), field.selection)
    }

    @Test
    fun placesWithoutAVowelChangeNothing() {
        val field = open("año")
        assertEquals("ñ is a letter of its own", true, editor.toggleAccent(1))
        for (index in listOf(-1, 3, 99)) assertEquals(false, editor.toggleAccent(index))
        assertEquals("año", field.text.toString())
    }

    /** As some keyboards and copied texts have it. No mark may be left without its letter. */
    @Test
    fun separateAccentIsOneLetterWithItsVowel() {
        val field = open("cafe\u0301s", cursor = 6)
        assertEquals(listOf("é"), typedPieces(field.text.toString()).filter { it.isAccented }.map { it.text })
        assertEquals(true, editor.toggleAccent(3))
        assertEquals("cafes", field.text.toString())
        assertEquals(TextRange(5), field.selection)
        editor.toggleAccent(3)
        assertEquals("cafés", field.text.toString())
        assertEquals("ü is not a vowel to accent", 1, typedPieces("gu\u0308").size)
    }

    @Test
    fun longestAnswerCanStillBeAccented() {
        val field = open("a".repeat(120))
        assertEquals(true, editor.toggleAccent(119))
        assertEquals("a".repeat(119) + "á", field.text.toString())
        assertEquals(TextRange(120), field.selection)
    }
}
