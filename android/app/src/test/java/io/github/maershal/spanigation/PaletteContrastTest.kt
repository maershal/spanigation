package io.github.maershal.spanigation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import io.github.maershal.spanigation.domain.grammar.GuideTopic
import io.github.maershal.spanigation.ui.confusion.cellColors
import io.github.maershal.spanigation.ui.grammar.topicColors
import io.github.maershal.spanigation.ui.theme.DarkPalette
import io.github.maershal.spanigation.ui.theme.LightPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteContrastTest {
    @Test
    fun textRolesReachRequiredContrast() {
        for ((name, p) in mapOf("light" to LightPalette, "dark" to DarkPalette)) {
            val pairs = mapOf(
                "text on background" to (p.text to p.background),
                "text on card" to (p.text to p.card),
                "text on selection" to (p.text to p.selection),
                "secondary text on background" to (p.secondaryText to p.background),
                "secondary text on card" to (p.secondaryText to p.card),
                "primary icon on background" to (p.primary to p.background),
                "primary icon on card" to (p.primary to p.card),
                "label on primary" to (p.onPrimary to p.primary),
                "success on card" to (p.success to p.card),
                "error on card" to (p.error to p.card),
                "help on card" to (p.help to p.card),
                "success on block" to (p.success to p.background),
                "error on block" to (p.error to p.background),
                "help on block" to (p.help to p.background),
                "primary on selection" to (p.primary to p.selection),
                "text on hero" to (p.onHero to p.hero),
                "solution on hero" to (p.accent to p.hero),
                "text on the quiet part of hero" to (p.onHero to p.heroDeep),
                "solution on the quiet part of hero" to (p.accent to p.heroDeep),
                "label on the main button" to (p.onAccent to p.accent),
                "vowel without an accent" to (p.vowel to p.background),
                "vowel with an accent" to (p.vowel to p.selection),
                "words found in a guide" to (p.vowel to p.card),
            )
            for ((pair, colors) in pairs) {
                val ratio = contrast(colors.first, colors.second)
                assertTrue("$name: $pair is $ratio:1", ratio >= 4.5f)
            }
        }
    }

    @Test
    fun numbersInTheGridOfConfusionsAreReadable() {
        for ((name, palette) in mapOf("light" to LightPalette, "dark" to DarkPalette)) {
            val steps = (1..100).map { cellColors(it.toDouble(), 100.0, palette) }
            assertEquals("$name: steps", 3, steps.distinct().size)
            for (colors in steps.distinct()) {
                val ratio = contrast(colors.digit, colors.fill)
                assertTrue("$name: number on ${colors.fill} is $ratio:1", ratio >= 4.5f && colors.fill.alpha == 1f)
            }
        }
    }

    /** Checked cells of the sudoku lie on a tenth of their own colour. */
    @Test
    fun checkedCellsReachRequiredContrast() {
        for ((name, palette) in mapOf("light" to LightPalette, "dark" to DarkPalette)) {
            for (color in listOf(palette.success, palette.help, palette.error)) {
                val ratio = contrast(color, color.copy(alpha = 0.10f).compositeOver(palette.card))
                assertTrue("$name: $color is $ratio:1", ratio >= 5.5f)
            }
        }
    }

    @Test
    fun topicColorsReachRequiredContrast() {
        for ((name, palette) in mapOf("light" to LightPalette, "dark" to DarkPalette)) {
            for (topic in GuideTopic.entries) {
                val (field, sign) = topicColors(topic, palette)
                val ratio = contrast(sign, field)
                assertTrue("$name: $topic is $ratio:1", ratio >= 4.5f && field.alpha == 1f && sign.alpha == 1f)
            }
        }
    }

    @Test
    fun mainTextMatchesValuesFromSpecification() {
        assertEquals(17.5f, contrast(LightPalette.text, LightPalette.card), 0.1f)
        assertEquals(13.9f, contrast(DarkPalette.text, DarkPalette.card), 0.1f)
    }

    private fun contrast(a: Color, b: Color): Float {
        val (darker, lighter) = listOf(a.luminance(), b.luminance()).sorted()
        return (lighter + 0.05f) / (darker + 0.05f)
    }
}
