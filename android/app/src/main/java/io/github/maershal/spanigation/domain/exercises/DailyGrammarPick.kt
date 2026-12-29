package io.github.maershal.spanigation.domain.exercises

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** Short exercises besides conjugation, in the order in which the days propose them. Add one only once its screen works. */
enum class GrammarExercise { GAPS, DOMINO, ALLY, SUDOKU, CROSSWORD }

/** Chooses the one exercise that "Dzisiaj" proposes. The same day and the same boards always give the same exercise. */
object DailyGrammarPick {
    /**
     * [epochDay] is the local day. A board of that day that has been started comes first, and a finished one gives way to the
     * next exercise. [sudoku] and [crossword] may still belong to another day, and then they say nothing.
     */
    fun of(
        epochDay: Long,
        sudoku: DailySudokuProgress?,
        crossword: DailyCrossword?,
        exercises: List<GrammarExercise> = GrammarExercise.entries,
    ): GrammarExercise {
        val boards = listOfNotNull(
            sudoku?.let { Board(GrammarExercise.SUDOKU, it.epochDay, it.isStarted, it.isFinished) },
            crossword?.let { Board(GrammarExercise.CROSSWORD, it.epochDay, it.isStarted, it.isFinished) },
        ).filter { it.epochDay == epochDay && it.exercise in exercises }
        boards.firstOrNull { it.isStarted && !it.isFinished }?.let { return it.exercise }
        val finished = boards.filter { it.isFinished }.map { it.exercise }
        val turn = epochDay.mod(exercises.size)
        val fromToday = exercises.drop(turn) + exercises.take(turn)
        return fromToday.firstOrNull { it !in finished } ?: fromToday.first()
    }

    /** Emits again when another day or another state of a board changes the choice. */
    fun of(epochDays: Flow<Long>, sudoku: Flow<DailySudokuProgress?>, crossword: Flow<DailyCrossword?>): Flow<GrammarExercise> =
        combine(epochDays, sudoku, crossword) { day, numbers, words -> of(day, numbers, words) }.distinctUntilChanged()

    private data class Board(val exercise: GrammarExercise, val epochDay: Long, val isStarted: Boolean, val isFinished: Boolean)
}
