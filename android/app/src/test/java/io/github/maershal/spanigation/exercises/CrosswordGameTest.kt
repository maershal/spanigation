package io.github.maershal.spanigation.exercises

import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.domain.exercises.CrosswordBoard
import io.github.maershal.spanigation.domain.exercises.CrosswordDirection.ACROSS
import io.github.maershal.spanigation.domain.exercises.CrosswordDirection.DOWN
import io.github.maershal.spanigation.domain.exercises.CrosswordFill
import io.github.maershal.spanigation.domain.exercises.CrosswordForm
import io.github.maershal.spanigation.domain.exercises.CrosswordGame
import io.github.maershal.spanigation.domain.exercises.CrosswordGenerator
import io.github.maershal.spanigation.domain.exercises.CrosswordLetter
import io.github.maershal.spanigation.domain.exercises.CrosswordMark
import io.github.maershal.spanigation.domain.exercises.CrosswordMistake
import io.github.maershal.spanigation.domain.exercises.CrosswordPlace
import io.github.maershal.spanigation.domain.exercises.CrosswordPool
import io.github.maershal.spanigation.domain.exercises.DailyCrossword
import io.github.maershal.spanigation.domain.exercises.PlacedForm
import io.github.maershal.spanigation.ui.crossword.boardOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CrosswordGameTest {
    /** *Habló* and *hace* share the first cell, and *lees* crosses *habló* in its fourth one. */
    private val board = CrosswordBoard.of(
        listOf(
            placed("habló", CrosswordPlace(0, 0, ACROSS)),
            placed("hace", CrosswordPlace(0, 0, DOWN)),
            placed("lees", CrosswordPlace(0, 3, DOWN)),
        ),
    )
    private val game = CrosswordGame(board)

    @Test
    fun everyWordKeepsItsOwnTextWhereTheyDisagree() {
        val corner = CellPos(0, 0)
        val both = game.put(HABLO, " Habló ").put(HACE, "nace")
        assertEquals("habló", both.fills.getValue(HABLO).text)
        assertEquals("nace", both.fills.getValue(HACE).text)
        assertEquals("The active word", CrosswordLetter('h', true), both.letter(corner, HABLO))
        assertEquals("The active word", CrosswordLetter('n', true), both.letter(corner, HACE))
        assertEquals("The last one put in", CrosswordLetter('n', true), both.letter(corner, null))
        assertEquals("The last one put in", CrosswordLetter('h', true), both.put(HABLO, "habló").letter(corner, LEES))
        assertEquals(listOf(HACE), both.conflicts(HABLO))
        assertEquals(listOf(HABLO), both.conflicts(HACE))
        assertEquals(emptyList<Int>(), both.conflicts(LEES))
        assertEquals(CrosswordLetter('h', false), both.put(HACE, "hace").letter(corner, null))
    }

    @Test
    fun anAccentIsAConflictToo() {
        val board = CrosswordBoard.of(listOf(placed("oís", CrosswordPlace(0, 0, ACROSS)), placed("íbamos", CrosswordPlace(0, 1, DOWN))))
        val game = CrosswordGame(board).put(0, "oís").put(1, "ibamos")
        assertEquals(listOf(1), game.conflicts(0))
    }

    @Test
    fun onlyATextOfTheRightLengthIsTaken() {
        for (text in listOf("", "hablo2", "habl", "habláis", "ha lo", "habl1")) {
            assertFalse(text, game.fits(HABLO, text))
            assertSame(text, game, game.put(HABLO, text))
        }
        assertTrue("A wrong one too", game.fits(HABLO, "comes"))
        assertTrue("With a separate accent", game.fits(HABLO, "hablo\u0301"))
        assertEquals("habló", game.put(HABLO, "hablo\u0301").fills.getValue(HABLO).text)
    }

    @Test
    fun checkHasThreeResults() {
        val checked = game.put(HABLO, "hablo").put(HACE, "HACE").put(LEES, "xxxx").check()
        assertEquals(CrosswordMark.ACCENT, checked.fills.getValue(HABLO).mark)
        assertEquals(CrosswordMark.RIGHT, checked.fills.getValue(HACE).mark)
        assertEquals(CrosswordMark.WRONG, checked.fills.getValue(LEES).mark)
        assertEquals(mapOf("habló" to CrosswordMistake.ACCENT, "lees" to CrosswordMistake.WRONG), checked.mistakes)
        assertSame("A right word stays", checked, checked.put(HACE, "nace"))
        val corrected = checked.put(HABLO, "habló").put(LEES, "lees")
        assertEquals(CrosswordMark.TYPED, corrected.fills.getValue(HABLO).mark)
        assertTrue(corrected.check().isFinished)
        assertEquals("Mistakes are remembered, the worst first", listOf("lees", "habló"), corrected.check().practiceIds)
        assertEquals("ñ is another letter", CrosswordMark.WRONG, one("soñé").put(0, "soné").check().fills.getValue(0).mark)
    }

    @Test
    fun letterHintsGoOverTheMissingOnes() {
        var hinted = game.showLetter(HACE)
        assertEquals(setOf(CellPos(0, 0)), hinted.shownCells)
        assertEquals(CrosswordLetter('h', false), hinted.letter(CellPos(0, 0), null))
        assertEquals(mapOf("hace" to CrosswordMistake.SHOWN), hinted.mistakes)
        assertFalse(hinted.isSolved(HACE))
        // The first letter of habló is there already, thanks to the crossing word.
        assertEquals(setOf(CellPos(0, 0), CellPos(0, 1)), hinted.showLetter(HABLO).shownCells)
        repeat(3) { hinted = hinted.showLetter(HACE) }
        assertEquals("The last letter shows the form", CrosswordFill(CrosswordMark.SHOWN, "hace"), hinted.fillOf(HACE))
        assertSame(hinted, hinted.showLetter(HACE))
    }

    @Test
    fun letterHintCorrectsTheTextThatWasPutIn() {
        val hinted = game.put(HABLO, "hable").check().showLetter(HABLO)
        assertEquals(CrosswordFill(CrosswordMark.TYPED, "habló"), hinted.fillOf(HABLO))
        assertEquals(setOf(CellPos(0, 4)), hinted.shownCells)
        assertEquals(CrosswordMistake.SHOWN, hinted.mistakes["habló"])
        // Nothing is missing any more.
        assertEquals(CrosswordMark.RIGHT, hinted.showLetter(HABLO).fillOf(HABLO).mark)
        val right = game.put(HACE, "hace").showLetter(HACE)
        assertEquals(CrosswordMark.RIGHT, right.fillOf(HACE).mark)
        assertTrue(right.mistakes.isEmpty() && right.shownCells.isEmpty())
    }

    @Test
    fun hintIsSeenWhereTheCrossingWordIsWrong() {
        val hinted = game.put(HABLO, "nabló").showLetter(HACE)
        assertEquals(setOf(CellPos(0, 0)), hinted.shownCells)
        assertEquals(CrosswordLetter('h', true), hinted.letter(CellPos(0, 0), HACE))
        assertTrue(hinted.contradictsHint(HABLO))
        assertFalse(hinted.contradictsHint(HACE))
    }

    @Test
    fun shownFormIsSolvedAndGoesToPractice() {
        val shown = game.put(HABLO, "comes").check().showForm(HABLO)
        assertEquals(CrosswordFill(CrosswordMark.SHOWN, "habló"), shown.fillOf(HABLO))
        assertEquals(listOf("habló"), shown.practiceIds)
        assertEquals(CrosswordMistake.SHOWN, shown.mistakes["habló"])
        assertSame(shown, shown.showForm(HABLO))
        assertEquals("Crossing cells fill in", 'h', shown.letter(CellPos(0, 0), HACE).letter)
    }

    @Test
    fun keptBoardHasNoWrongTextAndFitsOnlyItsDay() {
        val library = CrosswordTest.library
        val board = checkNotNull(CrosswordGenerator.create(CrosswordPool.draw(library, emptyList(), DAY), DAY))
        val words = board.entries.map { it.word }
        fun wrong(word: Int) = "x".repeat(words[word].length)
        var game = CrosswordGame(board).put(0, words[0]).put(1, wrong(1)).check()
        game = game.put(2, words[2]).put(3, wrong(3)).showForm(4).showLetter(5)
        val kept = DailyCrossword.of(DAY, game)
        assertFalse("$kept".contains("xxx"))
        assertEquals(mapOf(0 to CrosswordMark.RIGHT, 2 to CrosswordMark.TYPED, 4 to CrosswordMark.SHOWN), kept.rightWords)
        val resumed = checkNotNull(kept.resume(DAY, library.shuffled()))
        assertEquals(game.copy(fills = game.fills - 1 - 3), resumed)
        assertEquals("Mistakes keep only forms", setOf(1, 4, 5).map { board.entries[it].form.formId }.toSet(), resumed.mistakes.keys)
        assertNull(kept.resume(DAY + 1, library))
        assertNull("A form is gone", kept.resume(DAY, library.filter { it.word != words[7 - 1] }))
        assertNull(kept.copy(layout = emptyList()).resume(DAY, library))
    }

    @Test
    fun screenKnowsNothingThatIsStillToBeFound() {
        val library = CrosswordTest.library
        for (seed in 1L..50L) {
            val board = checkNotNull(CrosswordGenerator.create(CrosswordPool.draw(library, emptyList(), seed), seed))
            val game = CrosswordGame(board)
            for (word in board.entries.indices) {
                val shown = boardOf(game, number = 1, day = null, selected = word)
                assertTrue(shown.cells.values.all { it.letter == null } && shown.result == null)
                assertTrue(shown.clues.all { it.text.isEmpty() && it.known.isEmpty() })
                assertEquals(board.entries[word].cells.first(), shown.cells.entries.single { it.value.isNext }.key)
                for (entry in board.entries) assertFalse(entry.word, Regex("(?<!\\p{L})${entry.word}(?!\\p{L})") in "$shown".replace(entry.form.pl, ""))
            }
            val hinted = boardOf(game.showLetter(0), number = 1, day = null, selected = 0)
            assertEquals(mapOf(0 to board.entries[0].word[0]), hinted.clues[0].known)
            assertEquals(1, hinted.cells.values.count { it.letter != null })
        }
    }

    private fun CrosswordGame.fillOf(word: Int) = fills.getValue(word)

    private fun one(word: String) = CrosswordGame(CrosswordBoard.of(listOf(placed(word, CrosswordPlace(0, 0, ACROSS)))))

    private fun placed(word: String, place: CrosswordPlace) =
        PlacedForm(CrosswordForm(word, word, word, word, 1, VerbCategory.PRESENT, Person.THIRD_SINGULAR, word), place)

    private companion object {
        const val DAY = 20_815L

        // Both start in the first cell, and the one across goes first.
        const val HABLO = 0
        const val HACE = 1
        const val LEES = 2
    }
}
