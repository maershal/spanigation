package io.github.maershal.spanigation.exercises

import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.domain.exercises.CrosswordDirection
import io.github.maershal.spanigation.domain.exercises.CrosswordMark
import io.github.maershal.spanigation.domain.exercises.CrosswordPlace
import io.github.maershal.spanigation.domain.exercises.CrosswordSlot
import io.github.maershal.spanigation.domain.exercises.DailyCrossword
import io.github.maershal.spanigation.domain.exercises.DailyGrammarPick
import io.github.maershal.spanigation.domain.exercises.DailySudokuProgress
import io.github.maershal.spanigation.domain.exercises.GrammarExercise
import io.github.maershal.spanigation.domain.exercises.GrammarExercise.ALLY
import io.github.maershal.spanigation.domain.exercises.GrammarExercise.CROSSWORD
import io.github.maershal.spanigation.domain.exercises.GrammarExercise.DOMINO
import io.github.maershal.spanigation.domain.exercises.GrammarExercise.GAPS
import io.github.maershal.spanigation.domain.exercises.GrammarExercise.SUDOKU
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyGrammarPickTest {
    private val day = 20_816L
    private val rotation = GrammarExercise.entries.size
    private val sudokuDay = (day until day + rotation).single { pick(it) == SUDOKU }
    private val crosswordDay = sudokuDay + 1

    private fun pick(day: Long, sudoku: DailySudokuProgress? = null, crossword: DailyCrossword? = null) =
        DailyGrammarPick.of(day, sudoku, crossword)

    private fun board(day: Long, isFinished: Boolean = false, solved: Set<CellPos> = setOf(CellPos(0, 0))) =
        DailySudokuProgress(day, "board", solvedCells = solved, isFinished = isFinished)

    private fun crossword(day: Long, vararg marks: CrosswordMark) = DailyCrossword(
        day, List(2) { CrosswordSlot("form$it", CrosswordPlace(it * 2, 0, CrosswordDirection.ACROSS)) },
        rightWords = marks.withIndex().associate { it.index to it.value },
    )

    private fun finishedCrossword(day: Long) = crossword(day, CrosswordMark.RIGHT, CrosswordMark.SHOWN)

    @Test
    fun daysInARowGoThroughAllExercises() {
        for (start in listOf(0L, day, -3L)) {
            assertEquals("From $start", GrammarExercise.entries.toSet(), List(rotation) { pick(start + it) }.toSet())
        }
        assertEquals(listOf(GAPS, DOMINO, ALLY, SUDOKU, CROSSWORD, GAPS), (0L..5L).map { pick(it) })
    }

    @Test
    fun boardsOfAnotherDaySayNothing() {
        for (day in day until day + 30) {
            assertEquals(pick(day), pick(day, board(day - 1), crossword(day - 1, CrosswordMark.RIGHT)))
            assertEquals(pick(day), pick(day, board(day - 1, isFinished = true), finishedCrossword(day - 1)))
        }
    }

    @Test
    fun finishedBoardGivesWayToTheNextExercise() {
        assertEquals(CROSSWORD, pick(sudokuDay, board(sudokuDay, isFinished = true)))
        assertEquals("Both boards", GAPS, pick(sudokuDay, board(sudokuDay, isFinished = true), finishedCrossword(sudokuDay)))
        assertEquals(GAPS, pick(crosswordDay, crossword = finishedCrossword(crosswordDay)))
        assertEquals("On other days nothing changes", DOMINO, pick(1, board(1, isFinished = true), finishedCrossword(1)))
        val onlySudoku = DailyGrammarPick.of(1, board(1, isFinished = true), null, listOf(SUDOKU))
        assertEquals("Nothing else to propose", SUDOKU, onlySudoku)
    }

    @Test
    fun startedBoardOfTheDayComesFirst() {
        for (day in day until day + rotation) {
            assertEquals(SUDOKU, pick(day, board(day)))
            assertEquals(CROSSWORD, pick(day, crossword = crossword(day, CrosswordMark.RIGHT)))
            assertEquals(SUDOKU, pick(day, board(day), crossword(day, CrosswordMark.RIGHT)))
            assertEquals(CROSSWORD, pick(day, board(day, isFinished = true), crossword(day, CrosswordMark.RIGHT)))
        }
        val opened = board(1, solved = emptySet()).copy(elapsedSeconds = 40)
        assertFalse(opened.isStarted)
        assertEquals("Only looked at", DOMINO, pick(1, opened, crossword(1)))
        val two = listOf(GAPS, DOMINO)
        assertEquals("Not offered at all", DOMINO, DailyGrammarPick.of(1, board(1), crossword(1, CrosswordMark.RIGHT), two))
    }

    @Test
    fun crosswordIsFinishedOnlyOnceEveryWordHasBeenChecked() {
        assertFalse(crossword(1).isStarted)
        assertTrue(crossword(1).copy(shownCells = setOf(CellPos(0, 0))).isStarted)
        assertFalse(crossword(1, CrosswordMark.RIGHT).isFinished)
        assertFalse(crossword(1, CrosswordMark.RIGHT, CrosswordMark.TYPED).isFinished)
        assertTrue(finishedCrossword(1).isFinished)
    }

    @Test
    fun waitingGrammarComesBeforeEverythingElse() = runBlocking {
        for (day in day until day + rotation) {
            assertEquals(GAPS, DailyGrammarPick.of(day, board(day), crossword(day, CrosswordMark.RIGHT), hasWaitingGrammar = true))
        }
        assertEquals("Not offered at all", DOMINO, DailyGrammarPick.of(0, null, null, listOf(DOMINO), hasWaitingGrammar = true))
        assertEquals(GAPS, DailyGrammarPick.of(flowOf(1L), flowOf(board(1)), flowOf(null), flowOf(false, true)).last())
    }

    @Test
    fun choiceFollowsTheBoards() = runBlocking {
        val sudoku = flowOf(null, board(1), board(1, solved = setOf(CellPos(0, 0), CellPos(1, 0))))
        val picks = DailyGrammarPick.of(flowOf(1L), sudoku, flowOf(null), flowOf(false)).toList()
        assertEquals("Told once", picks.distinct(), picks)
        assertEquals(SUDOKU, picks.last())
        assertEquals(CROSSWORD, DailyGrammarPick.of(flowOf(1L), flowOf(null), flowOf(null, crossword(1, CrosswordMark.RIGHT)), flowOf(false)).last())
    }
}
