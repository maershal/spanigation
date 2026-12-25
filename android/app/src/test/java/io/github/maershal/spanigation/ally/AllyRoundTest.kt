package io.github.maershal.spanigation.ally

import io.github.maershal.spanigation.domain.ally.AllyRound
import io.github.maershal.spanigation.domain.ally.AllyVerdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AllyRoundTest {
    private val ally = testCard("a1", "a", AllyVerdict.ALLY)
    private val other = testCard("b1", "b", AllyVerdict.TRAITOR)
    private val traitor = testCard("a2", "a", AllyVerdict.TRAITOR)
    private val round = AllyRound(listOf(ally, other, traitor))

    private fun AllyRound.answer(trusts: Boolean, knewIt: Boolean) = choose(trusts).reveal().rate(knewIt)

    @Test
    fun stagesCannotBeSkippedOrRepeated() {
        assertEquals("No solution before the choice", round, round.reveal())
        assertEquals("No grade before the choice", round, round.rate(true))
        val chosen = round.choose(true)
        assertEquals("No grade before the solution", chosen, chosen.rate(true))
        assertEquals("The choice stays", chosen, chosen.choose(false))
    }

    @Test
    fun earlierCardWithTheSameHintIsFound() {
        assertNull(round.previousSameCue)
        val second = round.answer(trusts = true, knewIt = true)
        assertNull(second.previousSameCue)
        assertEquals(0, second.answer(trusts = false, knewIt = true).previousSameCue)
    }

    @Test
    fun choicesAndSentencesAreCountedApart() {
        val end = round.answer(trusts = true, knewIt = false).answer(trusts = true, knewIt = true).answer(trusts = false, knewIt = true)
        assertNull(end.current)
        assertEquals(2, end.recognized)
        assertEquals(2, end.known)
        assertEquals("Unknown sentences come first", listOf(ally), end.hard)
    }

    @Test
    fun wrongChoicesAreRepeatedOnlyWhenAllSentencesWereKnown() {
        val end = round.answer(trusts = false, knewIt = true).answer(trusts = false, knewIt = true).answer(trusts = false, knewIt = true)
        assertEquals(listOf(ally), end.hard)
        val clean = round.answer(trusts = true, knewIt = true).answer(trusts = false, knewIt = true).answer(trusts = false, knewIt = true)
        assertEquals(emptyList<Any>(), clean.hard)
    }
}
