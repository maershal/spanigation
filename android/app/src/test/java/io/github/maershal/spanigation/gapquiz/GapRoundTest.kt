package io.github.maershal.spanigation.gapquiz

import io.github.maershal.spanigation.domain.gapquiz.GapAnswer
import io.github.maershal.spanigation.domain.gapquiz.GapMethod
import io.github.maershal.spanigation.domain.gapquiz.GapQuestion
import io.github.maershal.spanigation.domain.gapquiz.planGapRound
import io.github.maershal.spanigation.domain.grammar.TextSpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GapRoundTest {
    private val pool = List(12) { question("q$it") }

    private fun question(id: String) =
        GapQuestion(id, "guide", "Voy ___ casa $id.", "a", listOf("en", "de", "con"), "Idę do domu.", listOf(TextSpan("Kierunek.")))

    @Test
    fun roundIsDrawnBySeed() {
        val round = planGapRound(pool, 7)
        assertEquals(10, round.questions.toSet().size)
        assertEquals(round, planGapRound(pool, 7))
        assertTrue((1L..5L).map { planGapRound(pool, it).questions }.toSet().size > 1)
    }

    @Test
    fun rightOptionHasNoFixedPlace() {
        val places = (1L..40L).map { pool[0].options(it).indexOf("a") }.toSet()
        assertEquals(setOf(0, 1, 2, 3), places)
        assertEquals(pool[0].options(5), pool[0].options(5))
    }

    @Test
    fun questionIsAnsweredOnceAndLeftOnlyAfterwards() {
        val start = planGapRound(pool, 7, size = 2)
        assertEquals(start, start.next())
        assertEquals("Not an option", start, start.choose("por"))
        val answered = start.choose("en")
        assertEquals(start.current, answered.current)
        assertEquals(GapAnswer("en", GapMethod.CHOICE, isRight = false), answered.answer)
        assertEquals(answered, answered.choose("a"))
        val second = answered.next()
        assertEquals(1, second.position)
        assertNull(second.answer)
        val end = second.choose("a").next()
        assertNull(end.current)
        assertEquals(1, end.right)
        assertEquals(listOf(start.questions[0]), end.wrong)
        assertEquals(end, end.choose("a"))
    }
}
