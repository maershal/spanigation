package io.github.maershal.spanigation.domain.exercises

import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.learning.AnswerCheck
import io.github.maershal.spanigation.domain.learning.AnswerGrader
import io.github.maershal.spanigation.domain.learning.Grade
import io.github.maershal.spanigation.domain.learning.Mistake
import io.github.maershal.spanigation.domain.learning.SessionPlanner
import kotlinx.coroutines.flow.Flow

/** What each hint adds to the time. */
const val SUDOKU_PENALTY_SECONDS = 30

/** What the player has put in a cell. Only [TYPED], [ACCENT] and [WRONG] may still be changed. */
enum class SudokuMark { TYPED, RIGHT, SHOWN, ACCENT, WRONG }

/** [text] is what was typed, or the form itself once it is right or shown. */
data class SudokuEntry(val mark: SudokuMark, val text: String) {
    val isSolved: Boolean get() = mark == SudokuMark.RIGHT || mark == SudokuMark.SHOWN
}

/** The most serious first, because a round takes only so many forms. */
enum class SudokuMistake { SHOWN, WRONG, ACCENT }

/** One game of [board]. Every action gives a new state and none works once the game [isFinished]. */
data class SudokuGame(
    val board: SudokuBoard,
    val entries: Map<CellPos, SudokuEntry> = emptyMap(),
    val shownRows: Set<Int> = emptySet(),
    val shownColumns: Set<Int> = emptySet(),
    /** By form ID, the worst one of each form. */
    val mistakes: Map<String, SudokuMistake> = emptyMap(),
    val elapsedSeconds: Int = 0,
    val penaltySeconds: Int = 0,
) {
    val isFinished: Boolean get() = board.cells.all(::isSettled)
    val totalSeconds: Int get() = elapsedSeconds + penaltySeconds
    val hints: Int get() = penaltySeconds / SUDOKU_PENALTY_SECONDS
    val hasEmptyCells: Boolean get() = board.cells.any { it !in board.clues && it !in entries }

    /** Forms for a round of practice, the most serious mistakes first and never more than a round takes. */
    val practiceIds: List<String>
        get() = mistakes.entries.sortedBy { it.value }.map { it.key }.take(SessionPlanner.MAX_QUESTIONS)

    /** Nothing more can be done with it: it was given, is right or has been shown. */
    fun isSettled(cell: CellPos): Boolean = cell in board.clues || entries[cell]?.isSolved == true

    fun isRowKnown(row: Int): Boolean = isFinished || row in shownRows

    fun isColumnKnown(column: Int): Boolean = isFinished || column in shownColumns

    fun put(cell: CellPos, text: String): SudokuGame = when {
        isSettled(cell) -> this
        text.isBlank() -> copy(entries = entries - cell)
        else -> copy(entries = entries + (cell to SudokuEntry(SudokuMark.TYPED, text.trim())))
    }

    /** Grades what has been typed since the last check. [verbForms] are all forms of a verb, by its ID. */
    fun check(verbForms: Map<String, List<VerbForm>>): SudokuGame {
        val checked = entries.toMutableMap()
        var found = mistakes
        for ((cell, entry) in entries) {
            if (entry.mark != SudokuMark.TYPED) continue
            val form = board.form(cell)
            val others = verbForms[board.columns[cell.column].verbId].orEmpty().filter { it.id != form.formId }
            val grade = (AnswerGrader.check(entry.text, form.answers, others) as? AnswerCheck.Graded)?.grade ?: continue
            checked[cell] = when (grade) {
                // Keeps the player's choice of two right forms, but not their capitals or spaces.
                Grade.Hit -> SudokuEntry(SudokuMark.RIGHT, form.matching(entry.text))
                is Grade.Miss -> {
                    val isAccent = grade.mistake == Mistake.ACCENT
                    found = found.with(form.formId, if (isAccent) SudokuMistake.ACCENT else SudokuMistake.WRONG)
                    entry.copy(mark = if (isAccent) SudokuMark.ACCENT else SudokuMark.WRONG)
                }
            }
        }
        return copy(entries = checked, mistakes = found)
    }

    fun showRow(row: Int): SudokuGame = if (isRowKnown(row)) this else copy(shownRows = shownRows + row).withPenalty()

    fun showColumn(column: Int): SudokuGame =
        if (isColumnKnown(column)) this else copy(shownColumns = shownColumns + column).withPenalty()

    fun showForm(cell: CellPos): SudokuGame {
        if (isSettled(cell)) return this
        val form = board.form(cell)
        return copy(
            entries = entries + (cell to SudokuEntry(SudokuMark.SHOWN, form.answers.first())),
            mistakes = mistakes.with(form.formId, SudokuMistake.SHOWN),
        ).withPenalty()
    }

    fun tick(seconds: Int = 1): SudokuGame = if (isFinished) this else copy(elapsedSeconds = elapsedSeconds + seconds)

    private fun withPenalty() = copy(penaltySeconds = penaltySeconds + SUDOKU_PENALTY_SECONDS)

    private fun SudokuForm.matching(text: String): String =
        answers.find { AnswerGrader.check(text, listOf(it), emptyList()) == AnswerCheck.Graded(Grade.Hit) } ?: answers.first()

    private fun Map<String, SudokuMistake>.with(formId: String, mistake: SudokuMistake) =
        this + (formId to minOf(mistake, this[formId] ?: mistake))
}

/**
 * What is kept of the board of the day. It never holds a text that was typed: a wrong or unchecked one is private and gets
 * lost, and a right one follows from the board.
 */
data class DailySudokuProgress(
    val epochDay: Long,
    val boardId: String,
    val revealedRows: Set<Int> = emptySet(),
    val revealedColumns: Set<Int> = emptySet(),
    val revealedCells: Set<CellPos> = emptySet(),
    val solvedCells: Set<CellPos> = emptySet(),
    val mistakes: Map<String, SudokuMistake> = emptyMap(),
    val elapsedSeconds: Int = 0,
    val penaltySeconds: Int = 0,
    val isFinished: Boolean = false,
) {
    /** Something has been solved, tried or uncovered. A board that was only looked at is not started. */
    val isStarted: Boolean
        get() = listOf(revealedRows, revealedColumns, revealedCells, solvedCells, mistakes.keys).any { it.isNotEmpty() }

    /** Null when it belongs to another day or another board. */
    fun resume(day: Long, board: SudokuBoard): SudokuGame? {
        if (day != epochDay || board.id != boardId) return null
        fun entries(cells: Set<CellPos>, mark: SudokuMark) = cells.filter { it in board.cells && it !in board.clues }
            .associateWith { SudokuEntry(mark, board.form(it).answers.first()) }
        return SudokuGame(
            board, entries(solvedCells, SudokuMark.RIGHT) + entries(revealedCells, SudokuMark.SHOWN),
            revealedRows, revealedColumns, mistakes, elapsedSeconds, penaltySeconds,
        )
    }

    companion object {
        fun of(day: Long, game: SudokuGame): DailySudokuProgress {
            fun cells(mark: SudokuMark) = game.entries.filterValues { it.mark == mark }.keys
            return DailySudokuProgress(
                day, game.board.id, game.shownRows, game.shownColumns, cells(SudokuMark.SHOWN), cells(SudokuMark.RIGHT),
                game.mistakes, game.elapsedSeconds, game.penaltySeconds, game.isFinished,
            )
        }
    }
}

/** Keeps only the board of one day. It stays out of the private backup. */
interface VerbSudokuRepository {
    /** What [load] gives, again after every change. */
    val progress: Flow<DailySudokuProgress?>

    /** Null when nothing is kept, or when it cannot be read. */
    suspend fun load(): DailySudokuProgress?

    /** Throws an [java.io.IOException] when the phone cannot store it. */
    suspend fun save(progress: DailySudokuProgress)
}
