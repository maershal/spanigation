package io.github.maershal.spanigation.domain.ally

import java.util.Random

const val ALLY_ROUND_SIZE = 10

/**
 * Draws at most [size] of [cards], the same ones for the same [seed]. Two cards with one hint never follow each other,
 * because the second would be answered from memory. Too many of them are kept apart as long as possible. Cards with one
 * of [priorityCues] are drawn first, and the others only fill the round up.
 */
fun planAllyRound(
    cards: List<AllyCard>,
    seed: Long,
    size: Int = ALLY_ROUND_SIZE,
    priorityCues: Set<String> = emptySet(),
): List<AllyCard> {
    val random = Random(seed)
    // Nothing is shuffled twice without a priority, so the same seed still gives the same round as before.
    val drawn = if (priorityCues.isEmpty()) {
        cards.shuffled(random)
    } else {
        val (priority, rest) = cards.partition { it.cueId in priorityCues }
        priority.shuffled(random) + rest.shuffled(random)
    }
    val waiting = drawn.take(size).groupByTo(LinkedHashMap()) { it.cueId }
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
