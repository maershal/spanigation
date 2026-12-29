package io.github.maershal.spanigation.domain.exercises

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** Short exercises besides conjugation, in the order in which the days propose them. Add one only once its screen works. */
enum class GrammarExercise { GAPS, DOMINO, ALLY, SUDOKU }

/** Chooses the one exercise that "Dzisiaj" proposes. The same day and the same board always give the same exercise. */
object DailyGrammarPick {
    /**
     * [epochDay] is the local day. A board of that day that has been started comes first, and a finished one gives way to the
     * next exercise. [sudoku] may still belong to another day, and then it says nothing.
     */
    fun of(
        epochDay: Long,
        sudoku: DailySudokuProgress?,
        exercises: List<GrammarExercise> = GrammarExercise.entries,
    ): GrammarExercise {
        val board = sudoku?.takeIf { it.epochDay == epochDay && GrammarExercise.SUDOKU in exercises }
        if (board != null && board.isStarted && !board.isFinished) return GrammarExercise.SUDOKU
        val turn = epochDay.mod(exercises.size)
        val pick = exercises[turn]
        return if (pick == GrammarExercise.SUDOKU && board?.isFinished == true) exercises[(turn + 1) % exercises.size] else pick
    }

    /** Emits again when another day or another state of the board changes the choice. */
    fun of(epochDays: Flow<Long>, sudoku: Flow<DailySudokuProgress?>): Flow<GrammarExercise> =
        combine(epochDays, sudoku) { day, progress -> of(day, progress) }.distinctUntilChanged()
}
