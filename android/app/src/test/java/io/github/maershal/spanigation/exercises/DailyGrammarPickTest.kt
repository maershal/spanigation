package io.github.maershal.spanigation.exercises

import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.domain.exercises.DailyGrammarPick
import io.github.maershal.spanigation.domain.exercises.DailySudokuProgress
import io.github.maershal.spanigation.domain.exercises.GrammarExercise
import io.github.maershal.spanigation.domain.exercises.GrammarExercise.ALLY
import io.github.maershal.spanigation.domain.exercises.GrammarExercise.DOMINO
import io.github.maershal.spanigation.domain.exercises.GrammarExercise.GAPS
import io.github.maershal.spanigation.domain.exercises.GrammarExercise.SUDOKU
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DailyGrammarPickTest {
    /** The first of the days of one rotation. */
    private val monday = 20_816L
    private val sudokuDay = (monday until monday + 4).single { DailyGrammarPick.of(it, null) == SUDOKU }

    private fun board(day: Long, isFinished: Boolean = false, solved: Set<CellPos> = setOf(CellPos(0, 0))) =
        DailySudokuProgress(day, "board", solvedCells = solved, isFinished = isFinished)

    @Test
    fun daysInARowGoThroughAllExercises() {
        for (start in listOf(0L, monday, -3L)) {
            val picks = List(GrammarExercise.entries.size) { DailyGrammarPick.of(start + it, null) }
            assertEquals("From $start", GrammarExercise.entries.toSet(), picks.toSet())
        }
        assertEquals(listOf(GAPS, DOMINO, ALLY, SUDOKU, GAPS), (0L..4L).map { DailyGrammarPick.of(it, null) })
    }

    @Test
    fun oneDayAlwaysHasTheSameExercise() {
        for (day in monday until monday + 30) {
            assertEquals(DailyGrammarPick.of(day, null), DailyGrammarPick.of(day, null))
            assertEquals("An old board says nothing", DailyGrammarPick.of(day, null), DailyGrammarPick.of(day, board(day - 1)))
            assertEquals(DailyGrammarPick.of(day, null), DailyGrammarPick.of(day, board(day - 1, isFinished = true)))
        }
    }

    @Test
    fun finishedBoardGivesWayToTheNextExercise() {
        assertEquals(GAPS, DailyGrammarPick.of(sudokuDay, board(sudokuDay, isFinished = true)))
        assertEquals("On other days nothing changes", DOMINO, DailyGrammarPick.of(1, board(1, isFinished = true)))
        val fewer = listOf(SUDOKU, DOMINO)
        assertEquals(DOMINO, DailyGrammarPick.of(0, board(0, isFinished = true), fewer))
    }

    @Test
    fun startedBoardOfTheDayComesFirst() {
        for (day in monday until monday + 4) assertEquals(SUDOKU, DailyGrammarPick.of(day, board(day)))
        val opened = board(1, solved = emptySet()).copy(elapsedSeconds = 40)
        assertFalse(opened.isStarted)
        assertEquals("Only looked at", DOMINO, DailyGrammarPick.of(1, opened))
        assertEquals("Not offered at all", DOMINO, DailyGrammarPick.of(1, board(1), listOf(GAPS, DOMINO)))
    }

    @Test
    fun waitingGrammarComesBeforeEverythingElse() = runBlocking {
        for (day in monday until monday + 4) assertEquals(GAPS, DailyGrammarPick.of(day, board(day), hasWaitingGrammar = true))
        assertEquals("Not offered at all", DOMINO, DailyGrammarPick.of(0, null, listOf(DOMINO), hasWaitingGrammar = true))
        assertEquals(GAPS, DailyGrammarPick.of(flowOf(1L), flowOf(board(1)), flowOf(false, true)).toList().last())
    }

    @Test
    fun choiceFollowsTheBoard() = runBlocking {
        val sudoku = flowOf(null, board(1), board(1, solved = setOf(CellPos(0, 0), CellPos(1, 0))))
        val picks = DailyGrammarPick.of(flowOf(1L), sudoku, flowOf(false)).toList()
        assertEquals("Told once", picks.distinct(), picks)
        assertEquals(SUDOKU, picks.last())
    }
}
