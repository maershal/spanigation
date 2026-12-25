package io.github.maershal.spanigation.domain.ally

import java.util.Random

const val ALLY_ROUND_SIZE = 10

/**
 * Draws at most [size] of [cards], the same ones for the same [seed]. Two cards with one hint never follow each other,
 * because the second would be answered from memory. Too many of them are kept apart as long as possible.
 */
fun planAllyRound(cards: List<AllyCard>, seed: Long, size: Int = ALLY_ROUND_SIZE): List<AllyCard> {
    val waiting = cards.shuffled(Random(seed)).take(size).groupByTo(LinkedHashMap()) { it.cueId }
    val planned = mutableListOf<AllyCard>()
    while (waiting.isNotEmpty()) {
        // The largest group first, or its cards would be left alone at the end.
        val cue = waiting.keys.filter { it != planned.lastOrNull()?.cueId }.maxByOrNull { waiting.getValue(it).size }
            ?: waiting.keys.first()
        val group = waiting.getValue(cue)
        planned += group.removeAt(0)
        if (group.isEmpty()) waiting -= cue
    }
    return planned
}
