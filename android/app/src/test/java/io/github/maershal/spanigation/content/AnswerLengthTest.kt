package io.github.maershal.spanigation.content

import io.github.maershal.spanigation.domain.content.IssueCode
import io.github.maershal.spanigation.domain.content.MAX_ANSWER_LENGTH
import io.github.maershal.spanigation.domain.content.PackStage.STRUCTURE
import io.github.maershal.spanigation.domain.content.fitsAnswer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnswerLengthTest {
    private fun pack(answer: String) = Packs.withoutExamples.edit("\"answers\": [\"volvisteis\"]", "\"answers\": [\"$answer\"]")

    /** Both sides have to agree, or a card could ask for an answer that cannot be typed. */
    @Test
    fun whateverAPackAcceptsCanBeTyped() {
        assertEquals(120, MAX_ANSWER_LENGTH)
        for (letter in listOf("a", "ñ", "😀")) {
            for (length in listOf(1, 60, 61, 119, 120)) {
                val answer = letter.repeat(length)
                assertTrue("$length × $letter", fitsAnswer(answer))
                assertEquals(listOf(answer), valid(pack(answer)).forms[1].answers)
            }
            val tooLong = letter.repeat(121)
            assertFalse("121 × $letter", fitsAnswer(tooLong))
            assertRefused(pack(tooLong), STRUCTURE, IssueCode.TOO_LONG, "forms[1].answers[0]", "volver.pret.2pl")
        }
    }

    @Test
    fun separateAccentCountsOnlyWhenItStaysSeparate() {
        assertTrue(fitsAnswer("e\u0301".repeat(120)))
        assertFalse(fitsAnswer("e\u0301".repeat(121)))
        // No single character exists for *x* with an accent.
        assertTrue(fitsAnswer("x\u0301".repeat(60)))
        assertFalse(fitsAnswer("x\u0301".repeat(60) + "x"))
    }

    @Test
    fun spacesCountAndNothingIsStillAllowedInTheField() {
        assertTrue(fitsAnswer(""))
        assertTrue(fitsAnswer(" ".repeat(120)))
        assertFalse(fitsAnswer("a".repeat(120) + " "))
    }
}
