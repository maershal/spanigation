package io.github.maershal.spanigation.ally

import io.github.maershal.spanigation.domain.ally.AllyCard
import io.github.maershal.spanigation.domain.ally.AllyVerdict
import io.github.maershal.spanigation.domain.ally.planAllyRound
import io.github.maershal.spanigation.domain.grammar.TextSpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AllyRoundPlannerTest {
    private val cards = AllyFile.deck.cards

    @Test
    fun sameSeedGivesTheSameRound() {
        assertEquals(planAllyRound(cards, 7), planAllyRound(cards, 7))
        assertNotEquals(planAllyRound(cards, 7), planAllyRound(cards, 8))
    }

    @Test
    fun roundHasTenDifferentCardsAndNoHintTwiceInARow() {
        val rounds = (0L..<100L).map { planAllyRound(cards, it) }
        for (round in rounds) {
            assertEquals(10, round.map { it.id }.toSet().size)
            assertEquals(0, round.repeatedHints())
        }
        assertTrue("Some hints come back later", rounds.any { round -> round.map { it.cueId }.toSet().size < round.size })
        assertEquals("Every card is drawn sometimes", cards.toSet(), rounds.flatten().toSet())
    }

    @Test
    fun smallPoolIsUsedWhole() {
        val pool = cardsOf("aabbc")
        for (seed in 0L..<100L) {
            val round = planAllyRound(pool, seed)
            assertEquals(pool.toSet(), round.toSet())
            assertEquals(pool.size, round.size)
            assertEquals(0, round.repeatedHints())
        }
        assertEquals(emptyList<AllyCard>(), planAllyRound(emptyList(), 1))
    }

    @Test
    fun tooManyCardsWithOneHintAreKeptApartAsLongAsPossible() {
        for (seed in 0L..<100L) {
            assertEquals("a b a c a a", 1, planAllyRound(cardsOf("aaaabc"), seed).repeatedHints())
            assertEquals("Just possible", 0, planAllyRound(cardsOf("aaabc"), seed).repeatedHints())
            assertEquals(2, planAllyRound(cardsOf("aaa"), seed).repeatedHints())
        }
    }

    private fun List<AllyCard>.repeatedHints() = zipWithNext().count { (one, next) -> one.cueId == next.cueId }

    private fun cardsOf(cues: String) = cues.mapIndexed { index, cue -> testCard("$cue$index", cue.toString()) }
}

internal fun testCard(id: String, cue: String = id, verdict: AllyVerdict = AllyVerdict.ALLY) = AllyCard(
    id, cue, listOf(TextSpan("podpowiedź")), listOf(TextSpan("zdanie")), verdict, "Frase $id.", 0, 5, listOf(TextSpan("powód")),
)
