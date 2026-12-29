package io.github.maershal.spanigation.ui.crossword

import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.domain.exercises.CrosswordDirection
import io.github.maershal.spanigation.domain.exercises.CrosswordGame
import io.github.maershal.spanigation.domain.exercises.CrosswordMark
import io.github.maershal.spanigation.ui.confusion.SniperStart
import java.time.LocalDate

enum class CrosswordTab { DAILY, CUSTOM }

data class CrosswordState(
    val tab: CrosswordTab = CrosswordTab.DAILY,
    val content: CrosswordContent = CrosswordContent.Loading,
    /** The board of the day could not be stored. */
    val saveFailed: Boolean = false,
    /** Where the start of a round with the mistakes has got to. */
    val start: SniperStart = SniperStart.READY,
)

sealed interface CrosswordContent {
    data object Loading : CrosswordContent

    data object Failed : CrosswordContent

    /** The library has too few forms that cross. */
    data object Unavailable : CrosswordContent

    /** What may be seen of a game. No word that is still to be found is in it, so nothing that draws or reads it can tell. */
    data class Board(
        /** Tells apart two games. It says nothing about the board itself. */
        val number: Int,
        /** Null for a board of one's own. */
        val day: LocalDate?,
        val cells: Map<CellPos, CellState>,
        /** In the order of [CrosswordGame.board], whose indices the actions take. */
        val clues: List<Clue>,
        val selected: Int,
        /** Grows whenever the player picks a word, also the same one again. */
        val picks: Int,
        val check: CrosswordCheck?,
        /** Only once the board is finished. */
        val result: CrosswordResult?,
    ) : CrosswordContent {
        val filled: Int get() = clues.count { it.status != ClueStatus.EMPTY }
    }
}

data class CellState(
    val letter: Char?,
    /** Of the word that begins here. */
    val number: Int?,
    val isActive: Boolean,
    /** The first empty cell of the active word. */
    val isNext: Boolean,
    val isConflict: Boolean,
)

/** Never told by colour alone: every status but an empty one has a text, and every result an icon too. */
enum class ClueStatus { EMPTY, TYPED, RIGHT, SHOWN, ACCENT, WRONG }

data class ClueName(val number: Int, val direction: CrosswordDirection)

data class Clue(
    val name: ClueName,
    val cells: List<CellPos>,
    val lemma: String,
    /** The meaning of the infinitive. */
    val pl: String,
    val tense: VerbCategory,
    val pronouns: List<String>,
    val status: ClueStatus,
    /** What was put in, or the form that is right or shown. */
    val text: String,
    /** Letters that can be seen while nothing is put in, by their places. */
    val known: Map<Int, Char>,
    /** Words that disagree with [text] where they cross. */
    val conflicts: List<ClueName>,
    /** [text] has another letter where a hint has shown the right one. */
    val contradictsHint: Boolean,
) {
    val length: Int get() = cells.size
    val canBeTyped: Boolean get() = status != ClueStatus.RIGHT && status != ClueStatus.SHOWN
}

/** What the last check has found. [number] tells apart two that found the same. All zeros mean that nothing was new. */
data class CrosswordCheck(val right: Int, val accents: Int, val wrong: Int, val number: Int)

data class CrosswordResult(val mistakes: Int)

/** The only way from a game to the screen. It leaves out everything that the player has not found yet. */
internal fun boardOf(
    game: CrosswordGame,
    number: Int,
    day: LocalDate?,
    selected: Int,
    picks: Int = 0,
    check: CrosswordCheck? = null,
): CrosswordContent.Board {
    val board = game.board
    val active = board.entries[selected].cells
    val next = active.find { game.letter(it, selected).letter == null }
    fun name(word: Int) = board.entries[word].run { ClueName(this.number, direction) }
    return CrosswordContent.Board(
        number = number,
        day = day,
        cells = board.byCell.keys.associateWith { cell ->
            val shown = game.letter(cell, selected)
            CellState(shown.letter, board.number(cell), cell in active, cell == next, shown.isConflict)
        },
        clues = board.entries.mapIndexed { index, entry ->
            val fill = game.fills[index]
            val letters = entry.cells.withIndex().mapNotNull { (place, cell) -> game.letter(cell, index).letter?.let { place to it } }.toMap()
            Clue(
                name = name(index),
                cells = entry.cells,
                lemma = entry.form.lemma,
                pl = entry.form.pl,
                tense = entry.form.category,
                pronouns = entry.form.category.pronouns(entry.form.person),
                status = when (fill?.mark) {
                    null -> ClueStatus.EMPTY
                    CrosswordMark.TYPED -> ClueStatus.TYPED
                    CrosswordMark.RIGHT -> ClueStatus.RIGHT
                    CrosswordMark.SHOWN -> ClueStatus.SHOWN
                    CrosswordMark.ACCENT -> ClueStatus.ACCENT
                    CrosswordMark.WRONG -> ClueStatus.WRONG
                },
                text = fill?.text.orEmpty(),
                known = if (fill == null) letters else emptyMap(),
                conflicts = game.conflicts(index).map(::name),
                contradictsHint = game.contradictsHint(index),
            )
        },
        selected = selected,
        picks = picks,
        check = check,
        result = if (game.isFinished) CrosswordResult(game.practiceIds.size) else null,
    )
}

/** Words are named by their index in [CrosswordContent.Board.clues]. */
interface CrosswordActions {
    fun openTab(tab: CrosswordTab)
    fun select(word: Int)

    /** Picks a word that goes through [cell]. Where two cross, another tap picks the other one. */
    fun tap(cell: CellPos)

    /** Puts [text] in as the active word. Returns false when it is not one word of the right length. With [isLast] a full board is checked at once. */
    fun put(text: String, isLast: Boolean = false): Boolean

    /** Checks the board together with [pending], a text that is still in the field, if it fits. */
    fun check(pending: String)
    fun showLetter()
    fun showForm()

    /** Another board of one's own. */
    fun newBoard()
    fun practise()

    /** The navigation or the notice about a round has been dealt with. */
    fun settle()
    fun save()
    fun retry()
}
