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

    /** The order from before cards could have priority. */
    @Test
    fun withoutPriorityNothingChanges() {
        assertEquals(GOLDEN, planAllyRound(cards, 7).map { it.id })
        assertEquals(planAllyRound(cards, 7), planAllyRound(cards, 7, priorityCues = emptySet()))
    }

    @Test
    fun priorityCardsAreAllInTheRoundAndTheRestFillsItUp() {
        val since = cards.filter { it.cueId == "desde" }
        assertEquals(3, since.size)
        val rounds = (0L..<100L).map { planAllyRound(cards, it, priorityCues = setOf("desde")) }
        for (round in rounds) {
            assertEquals(10, round.map { it.id }.toSet().size)
            assertTrue(round.containsAll(since))
            assertEquals(0, round.repeatedHints())
        }
        assertEquals("The rest is still drawn", cards.toSet(), rounds.flatten().toSet())
        assertEquals(rounds[7], planAllyRound(cards, 7, priorityCues = setOf("desde")))
    }

    @Test
    fun moreThanARoundOfPriorityCardsLeavesNoRoomForOthers() {
        val pool = cardsOf("aaaabbbbccccdddd")
        for (seed in 0L..<100L) {
            val round = planAllyRound(pool, seed, priorityCues = setOf("a", "b", "c"))
            assertEquals(10, round.size)
            assertTrue(round.none { it.cueId == "d" })
        }
    }

    private fun List<AllyCard>.repeatedHints() = zipWithNext().count { (one, next) -> one.cueId == next.cueId }

    private fun cardsOf(cues: String) = cues.mapIndexed { index, cue -> testCard("$cue$index", cue.toString()) }

    private companion object {
        val GOLDEN = listOf(
            "cuando-02", "w-02", "aspekt-02", "rodzajnik-01", "cuando-01", "na-01", "zeby-02", "w-01", "jesli-02", "dla-02",
        )
    }
}

internal fun testCard(id: String, cue: String = id, verdict: AllyVerdict = AllyVerdict.ALLY) = AllyCard(
    id, cue, listOf(TextSpan("podpowiedź")), listOf(TextSpan("zdanie")), verdict, "Frase $id.", 0, 5, listOf(TextSpan("powód")),
)
