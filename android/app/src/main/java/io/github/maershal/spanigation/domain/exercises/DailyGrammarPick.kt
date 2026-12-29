package io.github.maershal.spanigation.domain.exercises

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** Short exercises besides conjugation, in the order in which the days propose them. Add one only once its screen works. */
enum class GrammarExercise { GAPS, DOMINO, ALLY, SUDOKU }

/** Chooses the one exercise that "Dzisiaj" proposes. The same day and the same board always give the same exercise. */
object DailyGrammarPick {
    /**
     * [epochDay] is the local day. Questions of grammar that wait for a repetition come before everything else. A board of that day that has been started comes next, and a finished one gives way to the
     * next exercise. [sudoku] may still belong to another day, and then it says nothing.
     */
    fun of(
        epochDay: Long,
        sudoku: DailySudokuProgress?,
        exercises: List<GrammarExercise> = GrammarExercise.entries,
        hasWaitingGrammar: Boolean = false,
    ): GrammarExercise {
        if (hasWaitingGrammar && GrammarExercise.GAPS in exercises) return GrammarExercise.GAPS
        val board = sudoku?.takeIf { it.epochDay == epochDay && GrammarExercise.SUDOKU in exercises }
        if (board != null && board.isStarted && !board.isFinished) return GrammarExercise.SUDOKU
        val turn = epochDay.mod(exercises.size)
        val pick = exercises[turn]
        return if (pick == GrammarExercise.SUDOKU && board?.isFinished == true) exercises[(turn + 1) % exercises.size] else pick
    }

    /** Emits again when another day, another state of the board or a waiting question changes the choice. */
    fun of(epochDays: Flow<Long>, sudoku: Flow<DailySudokuProgress?>, hasWaitingGrammar: Flow<Boolean>): Flow<GrammarExercise> =
        combine(epochDays, sudoku, hasWaitingGrammar) { day, progress, waiting -> of(day, progress, hasWaitingGrammar = waiting) }
            .distinctUntilChanged()
}
