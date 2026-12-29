package io.github.maershal.spanigation.domain.exercises

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** Short exercises besides conjugation, in the order in which the days propose them. Add one only once its screen works. */
enum class GrammarExercise { GAPS, DOMINO, ALLY, SUDOKU, CROSSWORD }

/** Chooses the one exercise that "Dzisiaj" proposes. The same day and the same boards always give the same exercise. */
object DailyGrammarPick {
    /**
     * [epochDay] is the local day. Questions of grammar that wait for a repetition come before everything else, then a board
     * of that day that has been started. A finished one gives way to the next exercise. [sudoku] and [crossword] may still
     * belong to another day, and then they say nothing.
     */
    fun of(
        epochDay: Long,
        sudoku: DailySudokuProgress?,
        crossword: DailyCrossword?,
        exercises: List<GrammarExercise> = GrammarExercise.entries,
        hasWaitingGrammar: Boolean = false,
    ): GrammarExercise {
        if (hasWaitingGrammar && GrammarExercise.GAPS in exercises) return GrammarExercise.GAPS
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

    /** Emits again when another day, another state of a board or a waiting question changes the choice. */
    fun of(
        epochDays: Flow<Long>,
        sudoku: Flow<DailySudokuProgress?>,
        crossword: Flow<DailyCrossword?>,
        hasWaitingGrammar: Flow<Boolean>,
    ): Flow<GrammarExercise> = combine(epochDays, sudoku, crossword, hasWaitingGrammar) { day, numbers, words, waiting ->
        of(day, numbers, words, hasWaitingGrammar = waiting)
    }.distinctUntilChanged()

    private data class Board(val exercise: GrammarExercise, val epochDay: Long, val isStarted: Boolean, val isFinished: Boolean)
}
