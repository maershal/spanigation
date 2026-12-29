package io.github.maershal.spanigation.domain.exercises

import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.learning.AnswerCheck
import io.github.maershal.spanigation.domain.learning.AnswerGrader
import io.github.maershal.spanigation.domain.learning.Grade
import io.github.maershal.spanigation.domain.learning.Mistake
import io.github.maershal.spanigation.domain.learning.SessionPlanner
import kotlinx.coroutines.flow.Flow

/** What is known about a word that the player has put in. Only [RIGHT] and [SHOWN] cannot be changed any more. */
enum class CrosswordMark {
    TYPED, RIGHT, SHOWN, ACCENT, WRONG;

    val isSolved: Boolean get() = this == RIGHT || this == SHOWN
}

data class CrosswordFill(val mark: CrosswordMark, val text: String)

/** The most serious first. A shown letter counts as a shown form. */
enum class CrosswordMistake { SHOWN, WRONG, ACCENT }

/** What one cell shows. [isConflict] means that two words, or a word and a shown letter, disagree about it. */
data class CrosswordLetter(val letter: Char?, val isConflict: Boolean)

/** One game of [board]. Words are named by their index in [CrosswordBoard.entries]. Every action gives a new state. */
data class CrosswordGame(
    val board: CrosswordBoard,
    /** By word, the last one put in at the end. Each word keeps its own text, also where it disagrees with another. */
    val fills: Map<Int, CrosswordFill> = emptyMap(),
    /** Cells whose right letter a hint has shown. */
    val shownCells: Set<CellPos> = emptySet(),
    /** By form ID, the worst one of each form. */
    val mistakes: Map<String, CrosswordMistake> = emptyMap(),
) {
    val isFinished: Boolean get() = board.entries.indices.all(::isSolved)
    val hasEmptyWords: Boolean get() = board.entries.indices.any { it !in fills }

    /** Forms for a round of practice, the most serious mistakes first and never more than a round takes. */
    val practiceIds: List<String>
        get() = mistakes.entries.sortedBy { it.value }.map { it.key }.take(SessionPlanner.MAX_QUESTIONS)

    fun isSolved(word: Int): Boolean = fills[word]?.mark?.isSolved == true

    /** Whether [text] is one word that takes exactly the cells of [word]. It says nothing about being right. */
    fun fits(word: Int, text: String): Boolean =
        answerKey(text).let { key -> key.length == board.entries[word].word.length && key.all(Char::isLetter) }

    /** Changes nothing unless [text] [fits]. */
    fun put(word: Int, text: String): CrosswordGame =
        if (isSolved(word) || !fits(word, text)) this else copy(fills = fills - word + (word to CrosswordFill(CrosswordMark.TYPED, answerKey(text))))

    /** Grades the words put in since the last check. */
    fun check(): CrosswordGame {
        var found = mistakes
        val checked = fills.mapValues { (word, fill) ->
            if (fill.mark != CrosswordMark.TYPED) return@mapValues fill
            val form = board.entries[word].form
            // On a board *hablo* for *habló* lacks only its accent, even though it is a form as well.
            val mark = when (val check = AnswerGrader.check(fill.text, listOf(form.word), emptyList())) {
                is AnswerCheck.Graded -> when (val grade = check.grade) {
                    Grade.Hit -> CrosswordMark.RIGHT
                    is Grade.Miss -> if (grade.mistake == Mistake.ACCENT) CrosswordMark.ACCENT else CrosswordMark.WRONG
                }
                AnswerCheck.Blank, AnswerCheck.AccentRetry -> fill.mark
            }
            if (mark == CrosswordMark.ACCENT) found = found.with(form.formId, CrosswordMistake.ACCENT)
            if (mark == CrosswordMark.WRONG) found = found.with(form.formId, CrosswordMistake.WRONG)
            fill.copy(mark = mark)
        }
        return copy(fills = checked, mistakes = found)
    }

    /**
     * Shows the first letter that [word] still lacks. One that is already there and right, also thanks to a crossing word, is
     * passed over. A text that was put in gets the letter in place of the wrong one.
     */
    fun showLetter(word: Int): CrosswordGame {
        if (isSolved(word)) return this
        val entry = board.entries[word]
        val index = firstMissing(word)
            // Nothing to help with: the word that was put in is right.
            ?: return if (word in fills) solve(word, CrosswordMark.RIGHT) else solve(word, CrosswordMark.SHOWN).blame(word)
        var game = copy(shownCells = shownCells + entry.cells[index]).blame(word)
        val fill = fills[word]
        if (fill != null) {
            val text = fill.text.replaceRange(index, index + 1, entry.word[index].toString())
            game = game.copy(fills = fills + (word to CrosswordFill(CrosswordMark.TYPED, text)))
        } else if (game.firstMissing(word) == null) {
            game = game.solve(word, CrosswordMark.SHOWN)
        }
        return game
    }

    fun showForm(word: Int): CrosswordGame = if (isSolved(word)) this else solve(word, CrosswordMark.SHOWN).blame(word)

    /** The letter of the [active] word goes first, then the one put in last. */
    fun letter(cell: CellPos, active: Int?): CrosswordLetter {
        val words = board.byCell[cell].orEmpty()
        val own = active?.takeIf { it in words }?.let { letterOf(it, cell) }
        val typed = fills.keys.filter { it in words }.map { checkNotNull(letterOf(it, cell)) }
        val shown = board.letter(cell).takeIf { cell in shownCells }
        return CrosswordLetter(own ?: typed.lastOrNull() ?: shown, isConflict = (typed + listOfNotNull(shown)).distinct().size > 1)
    }

    /** Crossing words that disagree with the text put in as [word]. */
    fun conflicts(word: Int): List<Int> = crossings(word).filter { (cell, other) ->
        val letter = letterOf(word, cell)
        word in fills && other in fills && letter != letterOf(other, cell)
    }.map { it.second }

    /** Whether the text put in as [word] has another letter where a hint has shown the right one. */
    fun contradictsHint(word: Int): Boolean =
        word in fills && board.entries[word].cells.any { it in shownCells && letterOf(word, it) != board.letter(it) }

    private fun crossings(word: Int): List<Pair<CellPos, Int>> =
        board.entries[word].cells.flatMap { cell -> board.byCell.getValue(cell).filter { it != word }.map { cell to it } }

    private fun letterOf(word: Int, cell: CellPos): Char? =
        fills[word]?.let { it.text[board.entries[word].cells.indexOf(cell)] } ?: board.letter(cell).takeIf { cell in shownCells }

    private fun firstMissing(word: Int): Int? {
        val entry = board.entries[word]
        return entry.word.indices.firstOrNull { index -> letter(entry.cells[index], word).letter != entry.word[index] }
    }

    /** The word goes to the end, as if it had just been put in. */
    private fun solve(word: Int, mark: CrosswordMark) =
        copy(fills = fills - word + (word to CrosswordFill(mark, board.entries[word].word)))

    private fun blame(word: Int) = copy(mistakes = mistakes.with(board.entries[word].form.formId, CrosswordMistake.SHOWN))

    private fun Map<String, CrosswordMistake>.with(formId: String, mistake: CrosswordMistake) =
        this + (formId to minOf(mistake, this[formId] ?: mistake))
}

/**
 * What is kept of the board of the day. The board depends on the history of learning, so its whole layout is kept: by the
 * afternoon the same day would give another one. A wrong text never gets here, not even as a mark.
 */
data class DailyCrossword(
    val epochDay: Long,
    val layout: List<CrosswordSlot>,
    /** Words put in that are right, by index: [CrosswordMark.TYPED] before a check, then RIGHT or SHOWN. */
    val rightWords: Map<Int, CrosswordMark> = emptyMap(),
    val shownCells: Set<CellPos> = emptySet(),
    val mistakes: Map<String, CrosswordMistake> = emptyMap(),
) {
    /** Something is right, uncovered or was wrong at a check. A board that was only looked at is not started. */
    val isStarted: Boolean get() = rightWords.isNotEmpty() || shownCells.isNotEmpty() || mistakes.isNotEmpty()

    /** As in [CrosswordGame.isFinished]: a word that is right but was not checked yet does not count. */
    val isFinished: Boolean get() = layout.isNotEmpty() && layout.indices.all { rightWords[it]?.isSolved == true }

    /** Null when it belongs to another day, or when a form of it is gone from [library]. */
    fun resume(day: Long, library: List<CrosswordForm>): CrosswordGame? {
        if (day != epochDay || layout.size < CROSSWORD_FEWEST_WORDS) return null
        val board = CrosswordBoard.restore(layout, library) ?: return null
        val fills = rightWords.filterKeys { it in board.entries.indices }.mapValues { (word, mark) -> CrosswordFill(mark, board.entries[word].word) }
        return CrosswordGame(board, fills, shownCells.filterTo(mutableSetOf()) { it in board.byCell }, mistakes)
    }

    companion object {
        fun of(day: Long, game: CrosswordGame) = DailyCrossword(
            day, game.board.layout,
            game.fills.filter { (word, fill) -> fill.text == game.board.entries[word].word }.mapValues { it.value.mark },
            game.shownCells, game.mistakes,
        )
    }
}

/** Keeps only the board of one day. It stays out of the private backup. */
interface CrosswordRepository {
    /** What [load] gives, again after every change. */
    val daily: Flow<DailyCrossword?>

    /** Null when nothing is kept, or when it cannot be read. */
    suspend fun load(): DailyCrossword?

    /** Throws an [java.io.IOException] when the phone cannot store it. */
    suspend fun save(daily: DailyCrossword)
}
