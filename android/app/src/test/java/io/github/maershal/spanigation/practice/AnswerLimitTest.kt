package io.github.maershal.spanigation.practice

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.text.TextRange
import io.github.maershal.spanigation.ui.practice.keepWithinLimit
import org.junit.Assert.assertEquals
import org.junit.Test

/** The cursor is a UTF-16 position, whatever the length of the text is counted in. */
class AnswerLimitTest {
    private fun TextFieldState.replaceSelection(text: String): Boolean {
        var fits = false
        edit {
            val start = selection.min
            replace(start, selection.max, text)
            selection = TextRange(start + text.length)
            fits = keepWithinLimit()
        }
        return fits
    }

    private fun TextFieldState.assertIs(text: String, selection: TextRange) {
        assertEquals(text, this.text.toString())
        assertEquals(selection, this.selection)
    }

    @Test
    fun refusedEditLeavesTextAndSelection() {
        val full = "😀".repeat(120)
        val field = TextFieldState(full, TextRange(4))
        assertEquals(false, field.replaceSelection("ñ"))
        field.assertIs(full, TextRange(4))

        field.edit { selection = TextRange(4, 6) }
        assertEquals(false, field.replaceSelection("ab"))
        field.assertIs(full, TextRange(4, 6))
    }

    @Test
    fun selectionMakesRoomForAsMuchAsItHolds() {
        val field = TextFieldState("😀".repeat(120), TextRange(6, 4))
        assertEquals(true, field.replaceSelection("ñ"))
        field.assertIs("😀😀ñ" + "😀".repeat(117), TextRange(5))
    }
}
