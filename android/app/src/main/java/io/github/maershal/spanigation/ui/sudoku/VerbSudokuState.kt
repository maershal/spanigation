package io.github.maershal.spanigation.ui.sudoku

import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.domain.exercises.SudokuDifficulty
import io.github.maershal.spanigation.domain.exercises.SudokuGame
import io.github.maershal.spanigation.domain.exercises.SudokuMark
import io.github.maershal.spanigation.domain.exercises.SudokuMode
import io.github.maershal.spanigation.domain.exercises.SudokuOptions
import io.github.maershal.spanigation.domain.library.ExplainedAnswer
import io.github.maershal.spanigation.ui.confusion.SniperStart
import java.time.LocalDate

enum class SudokuTab { DAILY, CUSTOM }

data class VerbSudokuState(
    val tab: SudokuTab = SudokuTab.DAILY,
    val content: SudokuContent = SudokuContent.Loading,
    /** Apart from the board, so that a second that passes changes nothing else. */
    val seconds: Int = 0,
    val canListen: Boolean = false,
    /** The board of the day could not be stored. */
    val saveFailed: Boolean = false,
    /** Where the start of a round with the mistakes has got to. */
    val start: SniperStart = SniperStart.READY,
)

sealed interface SudokuContent {
    data object Loading : SudokuContent

    data object Failed : SudokuContent

    /** The library has too few complete verbs for any board. */
    data object Unavailable : SudokuContent

    /** Choosing a board of one's own. */
    data class Setup(
        val options: SudokuOptions,
        /** Tenses that can fill a board of the chosen size. */
        val tenses: List<VerbCategory>,
        val isTooSmall: Boolean = false,
        /** A board is still open below. */
        val canReturn: Boolean = false,
    ) : SudokuContent

    /**
     * What may be seen of a game. A hidden name is null and an empty cell has no text, so nothing that draws or reads this
     * can give the solution away.
     */
    data class Board(
        /** Tells apart two games. It says nothing about the board itself. */
        val number: Int,
        /** Null for a board of one's own. */
        val day: LocalDate?,
        val mode: SudokuMode,
        val difficulty: SudokuDifficulty,
        val rows: List<Person?>,
        val columns: List<ColumnName?>,
        val cells: List<List<CellState>>,
        val selected: CellPos?,
        val check: SudokuCheck?,
        val explanation: SudokuExplanation?,
        /** Only once the board is finished. */
        val result: SudokuResult?,
    ) : SudokuContent
}

data class ColumnName(val lemma: String, val tense: VerbCategory)

/** Never told by colour alone: every status has an icon or a description too. */
enum class CellStatus { CLUE, EMPTY, TYPED, RIGHT, SHOWN, ACCENT, WRONG }

/** [text] is a clue, what was typed, or a form that is right or shown already. */
data class CellState(val status: CellStatus, val text: String = "") {
    val canBeTyped: Boolean get() = status in EDITABLE

    /** Its explanation costs no time, because the form is known. */
    val isKnown: Boolean get() = !canBeTyped

    /** An explanation of an empty cell would be its solution, and an unchecked one may be right. */
    val canBeExplained: Boolean get() = status != CellStatus.EMPTY && status != CellStatus.TYPED

    private companion object {
        val EDITABLE = setOf(CellStatus.EMPTY, CellStatus.TYPED, CellStatus.ACCENT, CellStatus.WRONG)
    }
}

/** What the last check has found. [number] tells apart two that found the same. All zeros mean that nothing was typed. */
data class SudokuCheck(val right: Int, val accents: Int, val wrong: Int, val number: Int)

data class SudokuExplanation(val answers: List<ExplainedAnswer>, val step: ExplanationStep = ExplanationStep.LOADING)

enum class ExplanationStep { LOADING, READY, FAILED }

/** [practice] of all [mistakes] fit in one round. */
data class SudokuResult(val hints: Int, val mistakes: Int, val practice: Int)

internal fun boardOf(
    game: SudokuGame,
    number: Int,
    day: LocalDate?,
    selected: CellPos? = null,
    check: SudokuCheck? = null,
    explanation: SudokuExplanation? = null,
): SudokuContent.Board {
    val board = game.board
    return SudokuContent.Board(
        number = number,
        day = day,
        mode = board.mode,
        difficulty = board.difficulty,
        rows = board.rows.mapIndexed { row, person -> person.takeIf { game.isRowKnown(row) } },
        columns = board.columns.mapIndexed { index, column ->
            if (game.isColumnKnown(index)) ColumnName(column.lemma, column.category) else null
        },
        cells = board.rows.indices.map { row -> board.columns.indices.map { game.cellState(CellPos(row, it)) } },
        selected = selected,
        check = check,
        explanation = explanation,
        result = if (game.isFinished) SudokuResult(game.hints, game.mistakes.size, game.practiceIds.size) else null,
    )
}

private fun SudokuGame.cellState(cell: CellPos): CellState {
    if (cell in board.clues) return CellState(CellStatus.CLUE, board.form(cell).answers.first())
    val entry = entries[cell] ?: return CellState(CellStatus.EMPTY)
    val status = when (entry.mark) {
        SudokuMark.TYPED -> CellStatus.TYPED
        SudokuMark.RIGHT -> CellStatus.RIGHT
        SudokuMark.SHOWN -> CellStatus.SHOWN
        SudokuMark.ACCENT -> CellStatus.ACCENT
        SudokuMark.WRONG -> CellStatus.WRONG
    }
    return CellState(status, entry.text)
}

interface VerbSudokuActions {
    fun openTab(tab: SudokuTab)
    fun choose(options: SudokuOptions)

    /** Makes a board with the chosen options. */
    fun create()

    /** Back to the choice, while the open board waits. */
    fun changeOptions()
    fun returnToBoard()
    fun select(cell: CellPos)

    /** Puts [text] in the chosen cell. With [isLast] a full board is checked at once. */
    fun put(text: String, isLast: Boolean = false)

    /** Checks the board together with [pending], a text that is still in the field. */
    fun check(pending: String)
    fun showRow(row: Int)
    fun showColumn(column: Int)

    /** The person of the chosen cell, or its verb and tense when the person is known. */
    fun showLabel()
    fun showForm()
    fun explain()
    fun closeExplanation()
    fun listen(text: String)
    fun newBoard()
    fun practise()

    /** The navigation or the notice about a round has been dealt with. */
    fun settle()
    fun save()
    fun retry()

    /** Time passes only between these two. */
    fun resume()
    fun pause()
}
