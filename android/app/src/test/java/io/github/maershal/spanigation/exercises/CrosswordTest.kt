package io.github.maershal.spanigation.exercises

import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.valid
import io.github.maershal.spanigation.domain.content.ContentPack
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.exercises.CROSSWORD_FEWEST_WORDS
import io.github.maershal.spanigation.domain.exercises.CROSSWORD_SIZE
import io.github.maershal.spanigation.domain.exercises.CROSSWORD_TENSES
import io.github.maershal.spanigation.domain.exercises.CROSSWORD_WORDS
import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.domain.exercises.CrosswordBoard
import io.github.maershal.spanigation.domain.exercises.CrosswordDirection.ACROSS
import io.github.maershal.spanigation.domain.exercises.CrosswordDirection.DOWN
import io.github.maershal.spanigation.domain.exercises.CrosswordForm
import io.github.maershal.spanigation.domain.exercises.CrosswordGenerator
import io.github.maershal.spanigation.domain.exercises.CrosswordPlace
import io.github.maershal.spanigation.domain.exercises.CrosswordPool
import io.github.maershal.spanigation.domain.exercises.CrosswordSlot
import io.github.maershal.spanigation.domain.exercises.PoolForm
import io.github.maershal.spanigation.domain.exercises.crosswordWord
import io.github.maershal.spanigation.domain.library.APPROVED_LIBRARY
import io.github.maershal.spanigation.domain.library.PackJoiner
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Boards are made of the content that the app really has. */
class CrosswordTest {
    @Test
    fun libraryHasThousandsOfFormsThatFit() {
        assertEquals(13_228, library.size)
        assertEquals(522, library.map { it.verbId }.distinct().size)
        assertTrue(library.all { it.word.length in 3..CROSSWORD_SIZE && it.word == it.word.lowercase() })
        assertNull("Two answers", crosswordWord(listOf("hablara", "hablase")))
        assertNull("Two words", crosswordWord(listOf("me voy")))
        assertNull(crosswordWord(listOf("va")))
        assertNull(crosswordWord(listOf("hablaremos")))
        assertEquals("oís", crosswordWord(listOf("oís")))
    }

    @Test
    fun everyBoardReadsAsItsWords() {
        var full = 0
        for (seed in 1L..200L) {
            val board = checkNotNull(CrosswordGenerator.create(pool(seed), seed)) { "$seed" }
            assertSound(board)
            if (board.entries.size == CROSSWORD_WORDS) full++
        }
        assertTrue("$full of 200 are full", full >= 190)
    }

    @Test
    fun sameSeedGivesTheSameBoardWhateverTheOrder() {
        for (seed in listOf(-3L, 0L, 1L, 20_815L, Long.MAX_VALUE)) {
            val weak = weakIds(seed)
            val pool = CrosswordPool.draw(library, weak, seed)
            assertEquals(pool, CrosswordPool.draw(library.shuffled(Random(5)), weak, seed))
            val board = checkNotNull(CrosswordGenerator.create(pool, seed))
            assertEquals(board, CrosswordGenerator.create(pool.shuffled(Random(6)), seed))
            assertNotEquals(board, CrosswordGenerator.create(pool, seed + 1))
        }
    }

    @Test
    fun poolTakesFifteenWeakFormsAndFrequentVerbs() {
        val weak = weakIds(1)
        val pool = CrosswordPool.draw(library, weak, 1)
        assertEquals(CrosswordPool.SIZE, pool.size)
        assertEquals(CrosswordPool.SIZE, pool.map { it.form.verbId }.distinct().size)
        assertEquals(CrosswordPool.SIZE, pool.map { it.form.word }.distinct().size)
        assertEquals(CrosswordPool.MOST_WEAK, pool.count { it.isWeak })
        assertTrue(pool.filterNot { it.isWeak }.all { checkNotNull(it.form.rank) <= CrosswordPool.LAST_RANK })
        // The most urgent of a verb wins, and a form that does not fit takes no place.
        val order = CrosswordPool.draw(library, listOf("hablar.perf.1sg", "comer.pret.3sg", "comer.pret.1sg", "ser.pret.1sg", "ir.pret.1sg"), 1)
        assertEquals(listOf("comer.pret.3sg", "ser.pret.1sg"), order.filter { it.isWeak }.map { it.form.formId })
    }

    @Test
    fun emptyHistoryGivesABoardToo() {
        val pool = CrosswordPool.draw(library, emptyList(), 7)
        assertEquals(CrosswordPool.SIZE, pool.size)
        assertTrue(pool.none { it.isWeak })
        assertSound(checkNotNull(CrosswordGenerator.create(pool, 7)))
    }

    @Test
    fun whatIsSwitchedOffStaysOut() {
        val off = library.filter { it.rank != null && it.rank <= 250 }.map { it.verbId }.toSet()
        val mixed = library.map { if (it.verbId in off) it.copy(isInPractice = false) else it }
        val pool = CrosswordPool.draw(mixed, weakIds(3), 3)
        assertTrue(pool.isNotEmpty() && pool.none { it.form.verbId in off })
    }

    @Test
    fun starterDeckAloneHasNoRankingButStillFillsAPool() {
        val deck = forms(listOf(valid(Packs.starter)), valid(Packs.starter).verbs.associateBy { it.id })
        assertTrue(deck.isNotEmpty() && deck.all { it.rank == null })
        val pool = CrosswordPool.draw(deck, emptyList(), 1)
        assertEquals(deck.map { it.verbId }.distinct().size, pool.size)
        var boards = 0
        for (seed in 1L..100L) CrosswordGenerator.create(CrosswordPool.draw(deck, emptyList(), seed), seed)?.let {
            assertSound(it)
            boards++
        }
        println("Starter deck: $boards of 100 from ${pool.size} forms")
    }

    @Test
    fun tooFewFormsGiveNothing() {
        assertNull(CrosswordGenerator.create(emptyList(), 1))
        assertNull(CrosswordGenerator.create(pool(1).take(CROSSWORD_FEWEST_WORDS - 1), 1))
        // Nothing here can cross.
        assertNull(CrosswordGenerator.create(listOf("aaa", "bbb", "ccc", "ddd", "eee", "fff", "ggg", "hhh").map { PoolForm(form(it), false) }, 1))
    }

    /** Without the rule about directions *decidías* would lie on *decid* and hide it. */
    @Test
    fun wordNeverLiesOnAnother() {
        assertNull(restored("decid" to CrosswordPlace(4, 0, ACROSS), "decidías" to CrosswordPlace(4, 0, ACROSS)))
        val others = listOf("dice", "iba", "cedes", "iré", "das", "sed", "ardía").map { PoolForm(form(it), true) }
        val pool = listOf("decid", "decidías").map { PoolForm(form(it), true) } + others
        var both = 0
        for (seed in 1L..200L) {
            val board = CrosswordGenerator.create(pool, seed) ?: continue
            assertSound(board)
            if (board.entries.map { it.word }.containsAll(listOf("decid", "decidías"))) both++
        }
        assertTrue("They meet, but only crosswise", both > 0)
    }

    @Test
    fun accentedLetterCrossesOnlyItsEqual() {
        val vertical = CrosswordPlace(0, 3, DOWN)
        // The fourth letter of the word across is under the first of the word down.
        assertNull(restored("comía" to CrosswordPlace(0, 0, ACROSS), "iba" to vertical))
        assertNotNull(restored("comió" to CrosswordPlace(0, 0, ACROSS), "iba" to vertical))
        assertNull(restored("soñé" to CrosswordPlace(0, 1, ACROSS), "nada" to vertical))
        val pool = listOf("salís", "vivía", "iba", "sido", "oís", "caía", "lía", "vais", "dais").map { PoolForm(form(it), false) }
        for (seed in 1L..50L) CrosswordGenerator.create(pool, seed)?.let(::assertSound)
    }

    @Test
    fun wordsMayNotTouchOrLeaveTheGrid() {
        val first = "hablo" to CrosswordPlace(4, 0, ACROSS)
        assertNull("Side by side", restored(first, "come" to CrosswordPlace(5, 0, ACROSS)))
        assertNull("One after another", restored(first, "come" to CrosswordPlace(4, 5, ACROSS)))
        assertNull("Out of the grid", restored(first, "come" to CrosswordPlace(0, 6, ACROSS)))
        assertNotNull(restored(first, "come" to CrosswordPlace(6, 0, ACROSS)))
    }

    @Test
    fun numbersGoFromLeftToRightAndDownAndMayBeShared() {
        val board = checkNotNull(
            restored(
                "oís" to CrosswordPlace(2, 4, ACROSS), "hablo" to CrosswordPlace(0, 0, ACROSS), "hace" to CrosswordPlace(0, 0, DOWN),
                "oro" to CrosswordPlace(0, 4, DOWN),
            ),
        )
        assertEquals(listOf(1 to ACROSS, 1 to DOWN, 2 to DOWN, 3 to ACROSS), board.entries.map { it.number to it.direction })
        assertEquals(1, board.number(CellPos(0, 0)))
        assertNull(board.number(CellPos(0, 1)))
        assertEquals('o', board.letter(CellPos(0, 4)))
    }

    @Test
    fun storedLayoutGivesTheSameBoardUntilAFormIsGone() {
        for (seed in 1L..200L) {
            val board = checkNotNull(CrosswordGenerator.create(pool(seed), seed))
            assertEquals("$seed", board, CrosswordBoard.restore(board.layout, library))
        }
        val board = checkNotNull(CrosswordGenerator.create(pool(1), 1))
        val used = board.entries.first().form
        assertNull(CrosswordBoard.restore(board.layout, library - used))
        assertNull("Another spelling", CrosswordBoard.restore(board.layout, library - used + used.copy(word = "xyz")))
        assertNotNull("Switched off since then", CrosswordBoard.restore(board.layout, library - used + used.copy(isInPractice = false)))
    }

    /** Reads the grid by itself, without asking the board which words are where. */
    private fun assertSound(board: CrosswordBoard) {
        assertTrue(board.entries.size in CROSSWORD_FEWEST_WORDS..CROSSWORD_WORDS)
        val letters = mutableMapOf<CellPos, Char>()
        val seen = mutableSetOf<Any>()
        for (entry in board.entries) entry.cells.forEachIndexed { index, cell ->
            assertTrue(cell.row in 0 until CROSSWORD_SIZE && cell.column in 0 until CROSSWORD_SIZE)
            assertTrue("Two words one way in $cell", seen.add(cell to entry.direction))
            val letter = letters.getOrPut(cell) { entry.word[index] }
            assertEquals(letter, entry.word[index])
        }
        // Every run of at least two cells is a word, so no two words touch and none is hidden.
        val range = 0 until CROSSWORD_SIZE
        fun runs(cells: List<CellPos>): List<String> =
            cells.joinToString("") { letters[it]?.toString() ?: " " }.split(' ').filter { it.length > 1 }
        assertEquals(
            board.entries.filter { it.direction == ACROSS }.map { it.word }.sorted(),
            range.flatMap { row -> runs(range.map { CellPos(row, it) }) }.sorted(),
        )
        assertEquals(
            board.entries.filter { it.direction == DOWN }.map { it.word }.sorted(),
            range.flatMap { column -> runs(range.map { CellPos(it, column) }) }.sorted(),
        )
    }

    private fun weakIds(seed: Long) = library.shuffled(Random(seed)).take(40).map { it.formId }

    private fun pool(seed: Long) = CrosswordPool.draw(library, weakIds(seed), seed)

    private fun restored(vararg words: Pair<String, CrosswordPlace>): CrosswordBoard? =
        CrosswordBoard.restore(words.map { (word, place) -> CrosswordSlot(word, place) }, words.map { form(it.first) })

    companion object {
        fun form(word: String, category: VerbCategory = VerbCategory.PRESENT) =
            CrosswordForm(word, word, "$word-inf", "znaczenie", null, category, Person.THIRD_SINGULAR, word)

        /** What the database gives the app, see `RoomLibraryRepository.crosswordForms`. */
        val library: List<CrosswordForm> by lazy {
            val joiner = PackJoiner()
            val packs = listOf(valid(Packs.starter).also { joiner.add(it) }) +
                APPROVED_LIBRARY.map { joiner.add(valid(Packs.bundled(it.packId), joiner.known)).content }
            forms(packs, joiner.known.verbs)
        }

        private fun forms(packs: List<ContentPack>, verbs: Map<String, Verb>): List<CrosswordForm> =
            packs.flatMap { it.forms }.filter { it.slot.category in CROSSWORD_TENSES }.mapNotNull { form ->
                val verb = verbs.getValue(form.slot.verbId)
                crosswordWord(form.answers)?.let {
                    CrosswordForm(form.id, verb.id, verb.lemma, verb.pl, verb.rank, form.slot.category, form.slot.person, it)
                }
            }
    }
}
