package io.github.maershal.spanigation.domain.exercises

import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.answerKey
import java.util.Random

/** Rows of every board, in the order of a table. The board itself shuffles them. */
val SUDOKU_PERSONS: List<Person> = Person.entries - Person.NONE

/** Tenses with all six persons that the exercise asks about. Commands have five, so they are left out. */
val SUDOKU_TENSES: List<VerbCategory> = listOf(
    VerbCategory.PRESENT, VerbCategory.PRETERITE, VerbCategory.IMPERFECT, VerbCategory.PERFECT,
    VerbCategory.PLUPERFECT, VerbCategory.FUTURE, VerbCategory.CONDITIONAL, VerbCategory.SUBJUNCTIVE_PRESENT,
)

/** The number of the most frequent verbs in the smaller pool. */
const val SUDOKU_TOP = 100

val SUDOKU_SIZES = listOf(3, 4)

enum class SudokuMode { SINGLE_VERB, SINGLE_TENSE, MIXED }

/** [clues] are the forms given at the start, by the number of columns. */
enum class SudokuDifficulty(private val clues: Map<Int, Int>) {
    EASY(mapOf(3 to 10, 4 to 13)),
    MEDIUM(mapOf(3 to 7, 4 to 10)),
    HARD(mapOf(3 to 5, 4 to 6));

    fun clues(columns: Int): Int = clues.getValue(columns)
}

data class SudokuForm(val formId: String, val answers: List<String>)

/** One verb in one tense, with a form for each of [SUDOKU_PERSONS]. */
data class SudokuColumnSource(
    val verbId: String,
    val category: VerbCategory,
    val lemma: String,
    val rank: Int?,
    val isPronominal: Boolean,
    val forms: Map<Person, SudokuForm>,
) {
    internal val keys: Map<Person, Set<String>> = forms.mapValues { (_, form) -> form.answers.mapTo(mutableSetOf(), ::answerKey) }

    /** False where *yo* and *él* share a form, e.g. *hablaba*. A board of such columns alone could never be solved. */
    internal val tellsFirstFromThird: Boolean =
        keys.getValue(Person.FIRST_SINGULAR).none { it in keys.getValue(Person.THIRD_SINGULAR) }
}

data class CellPos(val row: Int, val column: Int)

/** Who stands in which row and what in which column, and the [clues] shown from the start. */
data class SudokuBoard(
    val mode: SudokuMode,
    val difficulty: SudokuDifficulty,
    val rows: List<Person>,
    val columns: List<SudokuColumnSource>,
    val clues: Set<CellPos>,
) {
    /** Names the solution and the clues, so progress saved for another board, or before the content changed, does not fit. */
    val id: String = buildString {
        append(mode.name)
        columns.joinTo(this, ",", prefix = "|") { column ->
            val answers = rows.joinToString("/") { column.forms.getValue(it).answers.joinToString("+") }
            "${column.verbId}:${column.category.code}:${answers.hashCode()}"
        }
        rows.joinTo(this, ",", prefix = "|") { it.code }
        cells.filter { it in clues }.joinTo(this, ",", prefix = "|") { "${it.row}${it.column}" }
    }

    val cells: List<CellPos> get() = rows.indices.flatMap { row -> columns.indices.map { CellPos(row, it) } }

    fun form(cell: CellPos): SudokuForm = columns[cell.column].forms.getValue(rows[cell.row])
}

/** Verbs that share a form somewhere, so a board with both would be confusing. The second half shares forms only in other tenses. */
private val COLLISION_PAIRS: Set<Set<String>> = setOf(
    setOf("crear", "creer"), setOf("ir", "ser"), setOf("sentarse", "sentirse"),
    setOf("dar", "decir"), setOf("ir", "ver"), setOf("saber", "ser"), setOf("venir", "ver"),
)

internal fun canStandTogether(verbIds: Collection<String>): Boolean = COLLISION_PAIRS.none { verbIds.containsAll(it) }

/**
 * Finds out whether clues have exactly one solution among [allowed] columns. It knows what the player knows: the clues and
 * the mode, but not which verbs never meet on a board, because nobody tells the player.
 */
class SudokuSolver(private val allowed: List<SudokuColumnSource>) {
    private val byKey: Map<String, List<Int>> = buildMap<String, MutableList<Int>> {
        allowed.forEachIndexed { index, column ->
            for (key in column.keys.values.flatten().toSet()) getOrPut(key) { mutableListOf() } += index
        }
    }

    /** [clues] are keys of answers. A column without any clue could be anything, so it is never unique. */
    fun hasUniqueSolution(clues: Map<CellPos, String>, columnCount: Int, mode: SudokuMode): Boolean {
        val candidates = (0 until columnCount).map { column ->
            val keys = clues.filterKeys { it.column == column }.values
            if (keys.isEmpty()) return false
            keys.map { byKey[it].orEmpty().toSet() }.reduce(Set<Int>::intersect).map(allowed::get)
        }
        return countColumns(clues, candidates, mode, emptyList()) == 1
    }

    /** Stops at two, because more solutions change nothing. */
    private fun countColumns(
        clues: Map<CellPos, String>,
        candidates: List<List<SudokuColumnSource>>,
        mode: SudokuMode,
        chosen: List<SudokuColumnSource>,
    ): Int {
        if (chosen.size == candidates.size) return countRows(clues, chosen)
        var solutions = 0
        for (candidate in candidates[chosen.size]) {
            if (!mode.allows(chosen, candidate)) continue
            solutions += countColumns(clues, candidates, mode, chosen + candidate)
            if (solutions > 1) break
        }
        return solutions
    }

    private fun countRows(clues: Map<CellPos, String>, columns: List<SudokuColumnSource>): Int {
        val domains = SUDOKU_PERSONS.indices.map { row ->
            val inRow = clues.filterKeys { it.row == row }
            SUDOKU_PERSONS.filter { person -> inRow.all { (cell, key) -> key in columns[cell.column].keys.getValue(person) } }
        }
        return countPersons(domains)
    }

    /** The row with the fewest persons left goes first. */
    private fun countPersons(domains: List<List<Person>>): Int {
        if (domains.isEmpty()) return 1
        val row = domains.indices.minBy { domains[it].size }
        var solutions = 0
        for (person in domains[row]) {
            solutions += countPersons(domains.filterIndexed { index, _ -> index != row }.map { it - person })
            if (solutions > 1) break
        }
        return solutions
    }
}

private fun SudokuMode.allows(chosen: List<SudokuColumnSource>, next: SudokuColumnSource): Boolean = when (this) {
    SudokuMode.SINGLE_VERB -> chosen.all { it.verbId == next.verbId && it.category != next.category }
    SudokuMode.SINGLE_TENSE -> chosen.all { it.category == next.category && it.verbId != next.verbId }
    SudokuMode.MIXED -> chosen.all { it.verbId != next.verbId }
}

/** What the player chose. [tense] matters only in [SudokuMode.SINGLE_TENSE]; without one any tense may come. */
data class SudokuOptions(
    val mode: SudokuMode = SudokuMode.SINGLE_VERB,
    val columns: Int = 3,
    val difficulty: SudokuDifficulty = SudokuDifficulty.EASY,
    val topOnly: Boolean = true,
    val tense: VerbCategory? = null,
)

/**
 * Draws boards out of [library], which should have every complete column of the content: a verb outside the chosen pool may
 * share a form with one inside it, and the player cannot know that it does not count.
 */
class SudokuGenerator(library: List<SudokuColumnSource>) {
    // In an order of its own, so that a day has the same board whatever the order of the content.
    private val library = library.sortedWith(compareBy({ it.verbId }, { it.category }))
    private val top = this.library.filter { it.rank != null && it.rank <= SUDOKU_TOP }
    private val solver by lazy { SudokuSolver(this.library) }

    /** The same day has the same board on every phone with the same content. Null when no board can be made at all. */
    fun daily(epochDay: Long): SudokuBoard? {
        val mode = SudokuMode.entries[epochDay.mod(3)]
        val columns = if (epochDay.mod(2) == 0) 3 else 4
        val difficulty = SudokuDifficulty.entries[epochDay.floorDiv(3L).mod(3)]
        val seed = epochDay * SEED_MIX + SEED_SALT
        // A young library may lack places in the ranking, tenses or verbs.
        val modes = (listOf(mode, SudokuMode.SINGLE_TENSE) + SudokuMode.entries).distinct()
        for (size in listOf(columns, SUDOKU_SIZES.first()).distinct()) {
            for (candidate in modes) {
                for (topOnly in listOf(true, false)) {
                    create(SudokuOptions(candidate, size, difficulty, topOnly), seed)?.let { return it }
                }
            }
        }
        return null
    }

    /** Null when the pool is too small. Otherwise the board has as few clues as asked, or as few as could be reached. */
    fun create(options: SudokuOptions, seed: Long): SudokuBoard? {
        val random = Random(seed)
        val pool = Pool(if (options.topOnly) top else library)
        val target = options.difficulty.clues(options.columns)
        var best: SudokuBoard? = null
        repeat(ATTEMPTS) {
            val columns = pool.draw(options, random) ?: return@repeat
            val rows = SUDOKU_PERSONS.shuffled(random)
            val board = dig(SudokuBoard(options.mode, options.difficulty, rows, columns, emptySet()), target, random) ?: return@repeat
            if (board.clues.size == target) return board
            if (board.clues.size < (best?.clues?.size ?: Int.MAX_VALUE)) best = board
        }
        return best
    }

    /** Tenses that alone can fill a board of this size. */
    fun tenses(topOnly: Boolean, columns: Int): List<VerbCategory> = SUDOKU_TENSES.filter { tense ->
        val ofTense = (if (topOnly) top else library).filter { it.category == tense }
        ofTense.size >= columns && ofTense.any { it.tellsFirstFromThird }
    }

    /** Takes clues away in random order as long as the solution stays the only one. */
    private fun dig(empty: SudokuBoard, target: Int, random: Random): SudokuBoard? {
        val clues = empty.cells.associateWithTo(mutableMapOf()) { answerKey(empty.form(it).answers.first()) }
        fun isUnique() = solver.hasUniqueSolution(clues, empty.columns.size, empty.mode)
        if (!isUnique()) return null
        for (cell in empty.cells.shuffled(random)) {
            if (clues.size == target) break
            val key = clues.remove(cell) ?: continue
            if (!isUnique()) clues[cell] = key
        }
        return empty.copy(clues = clues.keys.toSet())
    }

    private class Pool(columns: List<SudokuColumnSource>) {
        private val byVerb = columns.groupBy { it.verbId }.values.toList()
        private val byTense = columns.groupBy { it.category }.toSortedMap()

        /** Null when these columns cannot make a board. Another draw may still give one. */
        fun draw(options: SudokuOptions, random: Random): List<SudokuColumnSource>? {
            val size = options.columns
            val drawn = when (options.mode) {
                SudokuMode.SINGLE_VERB -> byVerb.filter { it.size >= size }.randomOrNull(random)?.shuffled(random)?.take(size)
                SudokuMode.SINGLE_TENSE -> {
                    val tenses = byTense.filter { (tense, verbs) ->
                        (options.tense == null || tense == options.tense) && verbs.size >= size && verbs.any { it.tellsFirstFromThird }
                    }
                    tenses.values.toList().randomOrNull(random)?.let { verbs ->
                        // In some tenses only pronominal verbs do it, and they are few.
                        val first = verbs.filter { it.tellsFirstFromThird }.randomOrNull(random)
                        first?.let { fill(listOf(it), verbs.shuffled(random), size)?.shuffled(random) }
                    }
                }
                SudokuMode.MIXED -> fill(emptyList(), byVerb.shuffled(random).mapNotNull { it.randomOrNull(random) }, size)
            }
            // A mix in one tense would only pretend to be one.
            val isMixed = options.mode != SudokuMode.MIXED || drawn.orEmpty().distinctBy { it.category }.size > 1
            return drawn?.takeIf { columns -> isMixed && columns.any { it.tellsFirstFromThird } }
        }

        private fun fill(start: List<SudokuColumnSource>, others: List<SudokuColumnSource>, size: Int): List<SudokuColumnSource>? {
            val chosen = start.toMutableList()
            for (column in others) {
                if (chosen.size == size) break
                val verbs = chosen.map { it.verbId }
                if (column.verbId !in verbs && canStandTogether(verbs + column.verbId)) chosen += column
            }
            return chosen.takeIf { it.size == size }
        }
    }

    private companion object {
        const val ATTEMPTS = 80
        const val SEED_MIX = 1_000_003L
        const val SEED_SALT = 20_261_226L
    }
}

private fun <T> List<T>.randomOrNull(random: Random): T? = if (isEmpty()) null else this[random.nextInt(size)]
