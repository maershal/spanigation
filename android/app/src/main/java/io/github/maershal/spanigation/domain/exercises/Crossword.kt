package io.github.maershal.spanigation.domain.exercises

import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import java.util.Random

/**
 * Tenses that the exercise asks about. *Hablara* and *hablase* are equally long, so an entry in the imperfect subjunctive
 * would have two right answers. Tenses with an auxiliary have no forms of one word.
 */
val CROSSWORD_TENSES: List<VerbCategory> = listOf(
    VerbCategory.PRESENT, VerbCategory.PRETERITE, VerbCategory.IMPERFECT, VerbCategory.FUTURE,
    VerbCategory.CONDITIONAL, VerbCategory.SUBJUNCTIVE_PRESENT, VerbCategory.COMMAND,
)

/** Cells in a row and in a column. */
const val CROSSWORD_SIZE = 9

/** Words on a full board. */
const val CROSSWORD_WORDS = 8

/** A board with fewer words is not worth showing. */
const val CROSSWORD_FEWEST_WORDS = 7

private val WORD_LENGTHS = 3..CROSSWORD_SIZE

/** The word that can stand on a board, or null when a form has more answers, more words or a length that does not fit. */
fun crosswordWord(answers: List<String>): String? =
    answers.singleOrNull()?.takeIf { it.length in WORD_LENGTHS && it.all(Char::isLetter) }

/** A form with one accepted answer, which is one [word]. */
data class CrosswordForm(
    val formId: String,
    val verbId: String,
    val lemma: String,
    /** The meaning of the infinitive, never of the form. */
    val pl: String,
    val rank: Int?,
    val category: VerbCategory,
    val person: Person,
    val word: String,
    /** Neither the form nor its verb is switched off in practice. */
    val isInPractice: Boolean = true,
)

data class PoolForm(val form: CrosswordForm, val isWeak: Boolean)

/** What one board is made of. */
object CrosswordPool {
    const val SIZE = 60
    const val MOST_WEAK = 15
    const val LAST_RANK = 300

    /**
     * At most [SIZE] forms, each of another verb and spelled in another way. The first of [weakIds] go first; the rest is
     * drawn with [seed]. The order of [library] does not matter.
     */
    fun draw(library: List<CrosswordForm>, weakIds: List<String>, seed: Long): List<PoolForm> {
        val usable = library.filter { it.isInPractice }.sortedBy { it.formId }
        val byId = usable.associateBy { it.formId }
        val pool = mutableListOf<PoolForm>()
        val verbs = mutableSetOf<String>()
        val words = mutableSetOf<String>()
        fun fill(forms: List<CrosswordForm>, size: Int, isWeak: Boolean) {
            for (form in forms) {
                if (pool.size >= size) return
                if (form.verbId in verbs || form.word in words) continue
                verbs += form.verbId
                words += form.word
                pool += PoolForm(form, isWeak)
            }
        }
        val random = Random(seed)
        fill(weakIds.mapNotNull(byId::get), MOST_WEAK, isWeak = true)
        fill(usable.filter { it.rank != null && it.rank in 1..LAST_RANK }.shuffled(random), SIZE, isWeak = false)
        // The starter deck has no ranking.
        fill(usable.filter { it.rank == null }.shuffled(random), SIZE, isWeak = false)
        return pool
    }
}

/** In the order in which entries with one number are listed. */
enum class CrosswordDirection {
    ACROSS, DOWN;

    val other: CrosswordDirection get() = if (this == ACROSS) DOWN else ACROSS
}

/** Where a word begins and which way it goes. */
data class CrosswordPlace(val row: Int, val column: Int, val direction: CrosswordDirection) {
    fun cell(index: Int): CellPos =
        if (direction == CrosswordDirection.ACROSS) CellPos(row, column + index) else CellPos(row + index, column)
}

data class PlacedForm(val form: CrosswordForm, val place: CrosswordPlace) {
    val cells: List<CellPos> = form.word.indices.map(place::cell)
}

data class CrosswordEntry(val number: Int, val placed: PlacedForm) {
    val form: CrosswordForm get() = placed.form
    val word: String get() = form.word
    val direction: CrosswordDirection get() = placed.place.direction
    val cells: List<CellPos> get() = placed.cells
}

/** All that is needed to lay the same board again. */
data class CrosswordSlot(val formId: String, val place: CrosswordPlace)

/** A finished layout. [entries] go by number, and across before down where two share it. */
class CrosswordBoard private constructor(val entries: List<CrosswordEntry>) {
    /** Indices of [entries] over each cell that is used, one or two. */
    val byCell: Map<CellPos, List<Int>> =
        entries.flatMapIndexed { index, entry -> entry.cells.map { it to index } }.groupBy({ it.first }, { it.second })

    val layout: List<CrosswordSlot> get() = entries.map { CrosswordSlot(it.form.formId, it.placed.place) }

    fun letter(cell: CellPos): Char = byCell.getValue(cell).first().let { index -> entries[index].run { word[cells.indexOf(cell)] } }

    /** The number written in a cell where a word begins. */
    fun number(cell: CellPos): Int? = byCell[cell].orEmpty().map(entries::get).find { it.cells.first() == cell }?.number

    override fun equals(other: Any?) = other is CrosswordBoard && other.entries == entries

    override fun hashCode() = entries.hashCode()

    companion object {
        fun of(placed: List<PlacedForm>): CrosswordBoard {
            val sorted = placed.sortedWith(compareBy({ it.place.row }, { it.place.column }, { it.place.direction }))
            val starts = sorted.map { it.cells.first() }.distinct()
            return CrosswordBoard(sorted.map { CrosswordEntry(starts.indexOf(it.cells.first()) + 1, it) })
        }

        /**
         * Lays a stored board again. Null when one of its forms is gone from [library] or no longer fits. A form switched off
         * in practice since then stays.
         */
        fun restore(layout: List<CrosswordSlot>, library: List<CrosswordForm>): CrosswordBoard? {
            val byId = library.associateBy { it.formId }
            val placed = layout.map { PlacedForm(byId[it.formId] ?: return null, it.place) }
            val grid = CrosswordGrid()
            for (next in placed) if (grid.crossings(next.form.word, next.place) == null) return null else grid.put(next)
            return of(placed)
        }
    }
}

/** Letters laid so far, with the directions of the words that go through each of them. */
private class CrosswordGrid {
    private class Square(val letter: Char, val directions: MutableSet<CrosswordDirection>)

    private val squares = arrayOfNulls<Square>(CROSSWORD_SIZE * CROSSWORD_SIZE)

    private fun square(row: Int, column: Int): Square? =
        if (row in 0 until CROSSWORD_SIZE && column in 0 until CROSSWORD_SIZE) squares[row * CROSSWORD_SIZE + column] else null

    private fun square(cell: CellPos) = square(cell.row, cell.column)

    fun put(placed: PlacedForm) = placed.cells.forEachIndexed { index, cell ->
        val old = square(cell)
        if (old != null) {
            old.directions += placed.place.direction
        } else {
            squares[cell.row * CROSSWORD_SIZE + cell.column] = Square(placed.form.word[index], mutableSetOf(placed.place.direction))
        }
    }

    /** Places where [word] would go across a word already laid, each once. */
    fun candidates(word: String): Set<CrosswordPlace> = buildSet {
        for (row in 0 until CROSSWORD_SIZE) for (column in 0 until CROSSWORD_SIZE) {
            val square = square(row, column) ?: continue
            val direction = square.directions.singleOrNull()?.other ?: continue
            word.forEachIndexed { index, letter ->
                if (letter != square.letter) return@forEachIndexed
                add(if (direction == CrosswordDirection.ACROSS) CrosswordPlace(row, column - index, direction) else CrosswordPlace(row - index, column, direction))
            }
        }
    }

    /**
     * The number of letters that [word] would share, or null when it may not stand there. It has to fit in the grid with an
     * empty cell before and after it, share only equal letters of words that go the other way, and touch no other word.
     */
    fun crossings(word: String, place: CrosswordPlace): Int? {
        val last = place.cell(word.length - 1)
        if (place.row < 0 || place.column < 0 || last.row >= CROSSWORD_SIZE || last.column >= CROSSWORD_SIZE) return null
        if (square(place.cell(-1)) != null || square(place.cell(word.length)) != null) return null
        var shared = 0
        for (index in word.indices) {
            val cell = place.cell(index)
            val square = square(cell)
            if (square != null) {
                if (square.letter != word[index] || place.direction in square.directions) return null
                shared++
            } else {
                val across = place.direction == CrosswordDirection.ACROSS
                val before = if (across) square(cell.row - 1, cell.column) else square(cell.row, cell.column - 1)
                val after = if (across) square(cell.row + 1, cell.column) else square(cell.row, cell.column + 1)
                if (before != null || after != null) return null
            }
        }
        return shared
    }
}

/** The same pool and seed always give the same board, whatever the order of the pool. */
object CrosswordGenerator {
    private const val LEAST_ATTEMPTS = 20
    private const val MOST_ATTEMPTS = 60
    private const val SEEDS_APART = 1_000L

    /** How many of the first words may begin a board. */
    private const val STARTERS = 4

    private class Attempt(val placed: List<PlacedForm>, val weak: Int, val shared: Int)

    private class Move(val form: PoolForm, val place: CrosswordPlace, val shared: Int, val score: Double)

    private val bestAttempt = compareBy<Attempt>({ it.placed.size }, { it.weak }, { it.shared })

    /** The greatest move is the best one. Of equal ones it is the one with the smaller word, row, column and direction. */
    private val bestMove = compareBy<Move> { it.score }.thenByDescending { it.form.form.word }
        .thenByDescending { it.place.row }.thenByDescending { it.place.column }.thenByDescending { it.place.direction }

    /** Null when [pool] cannot give even [CROSSWORD_FEWEST_WORDS] words. Every word of [pool] has to be different. */
    fun create(pool: List<PoolForm>, seed: Long): CrosswordBoard? {
        if (pool.size < CROSSWORD_FEWEST_WORDS) return null
        val sorted = pool.sortedBy { it.form.word }
        var best: Attempt? = null
        for (number in 0 until MOST_ATTEMPTS) {
            if (number >= LEAST_ATTEMPTS && best?.placed?.size == CROSSWORD_WORDS) break
            val attempt = attempt(sorted, Random(seed * SEEDS_APART + number))
            if (best == null || bestAttempt.compare(attempt, best) > 0) best = attempt
        }
        return best?.placed?.takeIf { it.size >= CROSSWORD_FEWEST_WORDS }?.let(CrosswordBoard::of)
    }

    private fun attempt(sorted: List<PoolForm>, random: Random): Attempt {
        val left = sorted.shuffled(random).toMutableList()
        val grid = CrosswordGrid()
        val placed = mutableListOf<PlacedForm>()
        var weak = 0
        var shared = 0
        fun put(form: PoolForm, place: CrosswordPlace) {
            left -= form
            placed += PlacedForm(form.form, place).also(grid::put)
            if (form.isWeak) weak++
        }
        val first = left.filter { it.isWeak }.ifEmpty { left }.take(STARTERS).maxBy { it.form.word.length }
        put(first, CrosswordPlace(CROSSWORD_SIZE / 2, (CROSSWORD_SIZE - first.form.word.length) / 2, CrosswordDirection.ACROSS))
        while (placed.size < CROSSWORD_WORDS) {
            var best: Move? = null
            for (form in left) for (place in grid.candidates(form.form.word)) {
                val crossings = grid.crossings(form.form.word, place) ?: continue
                val score = 3 * crossings - 0.2 * form.form.word.length + 1.5 * random.nextDouble() + if (form.isWeak) 2 else 0
                val move = Move(form, place, crossings, score)
                if (best == null || bestMove.compare(move, best) > 0) best = move
            }
            val move = best ?: break
            put(move.form, move.place)
            shared += move.shared
        }
        return Attempt(placed, weak, shared)
    }
}
