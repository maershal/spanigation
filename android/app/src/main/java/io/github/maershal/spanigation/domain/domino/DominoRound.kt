package io.github.maershal.spanigation.domain.domino

import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.library.VerbEntry
import java.util.Random

const val DOMINO_ROUND_SIZE = 5

/** How a sentence ended: put right by the user, or shown on request. */
enum class DominoOutcome { SOLVED, SHOWN }

/**
 * A round kept only in memory: it stores no attempts and changes no reviews. The sentences before the current one have
 * their [outcomes]; once the current one is over, so has it.
 */
data class DominoRound(
    val tasks: List<DominoTask>,
    val position: Int = 0,
    val outcomes: List<DominoOutcome> = emptyList(),
    /** The new words of the current sentence by the place of a tile. */
    val changes: Map<Int, String> = emptyMap(),
    /** Tiles that a check or a hint has pointed at and that have not been touched since. */
    val marked: Set<Int> = emptySet(),
    val isChecked: Boolean = false,
) {
    init {
        require(position in tasks.indices && outcomes.size in position..position + 1) { "Sentence $position with ${outcomes.size} outcomes" }
        require((changes.keys + marked).all { it in tasks[position].tiles.indices }) { "No such tile" }
    }

    val task: DominoTask get() = tasks[position]

    /** Null while the current sentence is open. */
    val outcome: DominoOutcome? get() = outcomes.getOrNull(position)

    val isLast: Boolean get() = position == tasks.lastIndex

    /** Puts [word] on a tile. The word that has been there from the start takes the change back. */
    fun put(tile: Int, word: String): DominoRound {
        val target = task.tiles.getOrNull(tile)
        if (outcome != null || target == null || target.options.isEmpty() || answerKey(word).isEmpty()) return this
        val isBack = answerKey(word) == answerKey(target.from)
        if (if (isBack) tile !in changes else changes[tile] == word) return this
        return copy(changes = if (isBack) changes - tile else changes + (tile to word), marked = marked - tile)
    }

    fun check(): Pair<DominoRound, DominoCheck> {
        val check = task.check(changes)
        val checked = when (check) {
            DominoCheck.AllCorrect -> copy(outcomes = outcomes.take(position) + DominoOutcome.SOLVED, marked = emptySet(), isChecked = true)
            is DominoCheck.NeedsWork -> copy(marked = (check.missingIndexes + check.wrongIndexes).toSet(), isChecked = true)
        }
        return checked to check
    }

    /** Marks one tile. Null when nothing is wrong. */
    fun hint(): Pair<DominoRound, Int>? = task.hint(changes, marked)?.let { copy(marked = marked + it) to it }

    /** Ends the sentence with every tile put right. */
    fun showAll(): DominoRound = if (outcome != null) this else copy(
        outcomes = outcomes + DominoOutcome.SHOWN,
        changes = task.tiles.withIndex().filter { it.value.mustChange }.associate { it.index to it.value.to },
        marked = emptySet(),
    )

    fun next(): DominoRound = if (outcome == null || isLast) this else DominoRound(tasks, position + 1, outcomes)
}

/**
 * Draws at most [size] sentences, each with one of its pairs, the same ones for the same [seed] and library. [verb]
 * reads the library, once for each verb. Empty when no sentence has all its verbs there.
 */
suspend fun planDominoRound(
    templates: List<DominoTemplate>,
    seed: Long,
    size: Int = DOMINO_ROUND_SIZE,
    verb: suspend (verbId: String) -> VerbEntry?,
): List<DominoTask> {
    val random = Random(seed)
    val asked = mutableSetOf<String>()
    val verbs = mutableMapOf<String, VerbEntry>()
    val tasks = mutableListOf<DominoTask>()
    for (template in templates.shuffled(random)) {
        if (tasks.size == size) break
        for (token in template.tokens) {
            if (token is DominoToken.Verb && asked.add(token.verbId)) verb(token.verbId)?.let { verbs[token.verbId] = it }
        }
        template.pairs.shuffled(random).firstNotNullOfOrNull { buildDominoTask(template, it, verbs, random) }?.let(tasks::add)
    }
    return tasks
}
