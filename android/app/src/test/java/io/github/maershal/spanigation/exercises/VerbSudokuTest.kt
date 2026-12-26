package io.github.maershal.spanigation.exercises

import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.valid
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.domain.exercises.DailySudokuProgress
import io.github.maershal.spanigation.domain.exercises.SUDOKU_PERSONS
import io.github.maershal.spanigation.domain.exercises.SUDOKU_SIZES
import io.github.maershal.spanigation.domain.exercises.SUDOKU_TENSES
import io.github.maershal.spanigation.domain.exercises.SUDOKU_TOP
import io.github.maershal.spanigation.domain.exercises.SudokuBoard
import io.github.maershal.spanigation.domain.exercises.SudokuColumnSource
import io.github.maershal.spanigation.domain.exercises.SudokuDifficulty
import io.github.maershal.spanigation.domain.exercises.SudokuForm
import io.github.maershal.spanigation.domain.exercises.SudokuGame
import io.github.maershal.spanigation.domain.exercises.SudokuGenerator
import io.github.maershal.spanigation.domain.exercises.SudokuMark
import io.github.maershal.spanigation.domain.exercises.SudokuMistake
import io.github.maershal.spanigation.domain.exercises.SudokuMode
import io.github.maershal.spanigation.domain.exercises.SudokuOptions
import io.github.maershal.spanigation.domain.exercises.SudokuSolver
import io.github.maershal.spanigation.domain.library.APPROVED_LIBRARY
import io.github.maershal.spanigation.domain.library.PackJoiner
import io.github.maershal.spanigation.ui.sudoku.boardOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Boards are made of the content that the app really has. */
class VerbSudokuTest {
    @Test
    fun everyKindOfBoardHasOneSolutionAndTheRightNumberOfClues() {
        for (size in SUDOKU_SIZES) for (mode in SudokuMode.entries) for (difficulty in SudokuDifficulty.entries) for (topOnly in listOf(true, false)) {
            val options = SudokuOptions(mode, size, difficulty, topOnly)
            for (seed in 1L..SEEDS) {
                val board = checkNotNull(generator.create(options, seed)) { "$options, $seed" }
                assertSolvable(board)
                assertEquals("$options, $seed", difficulty.clues(size), board.clues.size)
                assertEquals(size, board.columns.size)
                if (topOnly) assertTrue(board.columns.all { checkNotNull(it.rank) <= SUDOKU_TOP })
                val verbs = board.columns.map { it.verbId }.distinct()
                val tenses = board.columns.map { it.category }.distinct()
                assertEquals(if (mode == SudokuMode.SINGLE_VERB) 1 else size, verbs.size)
                if (mode == SudokuMode.SINGLE_VERB) assertEquals(size, tenses.size)
                if (mode == SudokuMode.SINGLE_TENSE) assertEquals(1, tenses.size)
                if (mode == SudokuMode.MIXED) assertTrue(tenses.size > 1)
            }
        }
    }

    @Test
    fun shareOfCluesMatchesTheNamesOfDifficulty() {
        assertEquals(listOf(10, 7, 5), SudokuDifficulty.entries.map { it.clues(3) })
        assertEquals(listOf(13, 10, 6), SudokuDifficulty.entries.map { it.clues(4) })
        for (size in SUDOKU_SIZES) {
            fun share(difficulty: SudokuDifficulty) = difficulty.clues(size) / (6.0 * size)
            assertTrue(share(SudokuDifficulty.EASY) > 0.5)
            assertTrue(share(SudokuDifficulty.MEDIUM) in 0.3..0.5)
            assertTrue(share(SudokuDifficulty.HARD) < 0.3)
        }
    }

    @Test
    fun aDayAlwaysHasTheSameBoardOfFrequentVerbs() {
        // Another order of the content must not change the board.
        val other = SudokuGenerator(library.shuffled(java.util.Random(5)))
        val days = (TODAY until TODAY + 36).map { day ->
            val board = checkNotNull(generator.daily(day))
            assertEquals(board, other.daily(day))
            assertSolvable(board)
            assertEquals(if (day % 2 == 0L) 3 else 4, board.columns.size)
            assertEquals(SudokuMode.entries[(day % 3).toInt()], board.mode)
            assertEquals(board.difficulty.clues(board.columns.size), board.clues.size)
            assertTrue(board.columns.all { checkNotNull(it.rank) <= SUDOKU_TOP })
            board
        }
        assertEquals("Every kind comes within 18 days", 18, days.take(18).distinctBy { Triple(it.mode, it.difficulty, it.columns.size) }.size)
        assertEquals(36, days.map { it.id }.distinct().size)
        assertNotNull("Before 1970", generator.daily(-1))
    }

    @Test
    fun everyTenseOfTheChoiceGivesABoard() {
        for (topOnly in listOf(true, false)) for (size in SUDOKU_SIZES) {
            assertEquals(SUDOKU_TENSES, generator.tenses(topOnly, size))
            for (tense in SUDOKU_TENSES) {
                val board = generator.create(SudokuOptions(SudokuMode.SINGLE_TENSE, size, topOnly = topOnly, tense = tense), 3)
                assertEquals(setOf(tense), checkNotNull(board).columns.map { it.category }.toSet())
            }
        }
    }

    /** New content may bring a verb that shares a form with another one. The list of pairs then needs it. */
    @Test
    fun verbsThatShareAFormNeverMeet() {
        val found = library.flatMap { column -> column.forms.values.flatMap { it.answers }.map { answerKey(it) to column.verbId } }
            .groupBy({ it.first }, { it.second }).values.map { it.toSet() }.filter { it.size > 1 }.toSet()
        assertEquals(setOf(setOf("crear", "creer"), setOf("ir", "ser"), setOf("sentarse", "sentirse")), found)

        val pairs = PAIRS.map { it.split('/') }
        for (pair in pairs) {
            // Only four verbs, so that the two would soon meet.
            val few = SudokuGenerator(library.filter { it.verbId in pair + listOf("hablar", "levantarse") })
            for (seed in 1L..40) for (mode in listOf(SudokuMode.MIXED, SudokuMode.SINGLE_TENSE)) {
                val board = few.create(SudokuOptions(mode, topOnly = false), seed) ?: continue
                assertFalse("$pair", board.columns.map { it.verbId }.containsAll(pair))
            }
        }
    }

    @Test
    fun verbsWithoutAllPersonsNeverCome() {
        assertTrue(library.none { it.verbId in setOf("doler", "ocurrir", "suceder", "llover", "nevar") })
        assertTrue(library.all { it.forms.keys == SUDOKU_PERSONS.toSet() })
        assertTrue("The deck and the packs together", library.map { it.verbId }.distinct().size > 500)
    }

    @Test
    fun boardWhereFirstPersonEqualsThirdIsRefused() {
        val same = listOf("hablar", "comer", "vivir").map { column(it, VerbCategory.IMPERFECT) }
        assertFalse(isUnique(full(same, SudokuMode.SINGLE_TENSE)))
        assertTrue(isUnique(full(same.dropLast(1) + column("levantarse", VerbCategory.IMPERFECT), SudokuMode.SINGLE_TENSE)))
        assertNull(SudokuGenerator(same).create(SudokuOptions(SudokuMode.SINGLE_TENSE, topOnly = false), 1))
        assertTrue(SudokuGenerator(same).tenses(topOnly = false, columns = 3).isEmpty())
    }

    @Test
    fun formOfTwoTensesDoesNotTellAColumn() {
        val columns = listOf(VerbCategory.PRESENT, VerbCategory.FUTURE, VerbCategory.IMPERFECT).map { column("hablar", it) }
        val board = full(columns, SudokuMode.SINGLE_VERB)
        val we = board.rows.indexOf(Person.FIRST_PLURAL)
        val onlyWe = board.copy(clues = board.clues.filter { it.column != 0 || it.row == we }.toSet())
        assertEquals("hablamos", onlyWe.form(CellPos(we, 0)).answers.single())
        assertFalse(isUnique(onlyWe))
        val another = CellPos(board.rows.indexOf(Person.FIRST_SINGULAR), 0)
        assertTrue(isUnique(onlyWe.copy(clues = onlyWe.clues + another)))
    }

    /** *Fue* belongs to *ser* and *ir*. That *ir* never meets *ver* is a secret of the app, so it must not decide. */
    @Test
    fun secretRulesDoNotMakeASolutionUnique() {
        val columns = listOf(column("ser", VerbCategory.PRETERITE), column("ver", VerbCategory.PRESENT), column("hablar", VerbCategory.PRESENT))
        assertFalse(isUnique(full(columns, SudokuMode.MIXED)))
    }

    @Test
    fun oneEmptyRowFollowsFromTheOthersAndTwoDoNot() {
        val board = full(listOf(VerbCategory.PRESENT, VerbCategory.PRETERITE, VerbCategory.FUTURE).map { column("comer", it) }, SudokuMode.SINGLE_VERB)
        assertTrue(isUnique(board.copy(clues = board.clues.filter { it.row != 0 }.toSet())))
        assertFalse(isUnique(board.copy(clues = board.clues.filter { it.row > 1 }.toSet())))
        assertFalse("A column without clues", isUnique(board.copy(clues = board.clues.filter { it.column != 2 }.toSet())))
    }

    @Test
    fun smallLibraryFallsBackOrGivesNothing() {
        val deck = columns(listOf(valid(Packs.starter)).flatMap { it.forms }, valid(Packs.starter).verbs.associate { it.id to null })
        assertEquals(setOf(VerbCategory.PRETERITE), deck.map { it.category }.toSet())
        for (day in TODAY until TODAY + 18) {
            val board = checkNotNull(SudokuGenerator(deck).daily(day))
            assertEquals(SudokuMode.SINGLE_TENSE, board.mode)
            assertTrue(SudokuSolver(deck).hasUniqueSolution(keys(board), board.columns.size, board.mode))
        }
        val two = deck.filter { it.verbId in deck.map { column -> column.verbId }.distinct().take(2) }
        assertNull(SudokuGenerator(two).daily(TODAY))
        assertNull(SudokuGenerator(emptyList()).daily(TODAY))
    }

    @Test
    fun checkTellsAWrongFormFromAMissingAccent() {
        val game = game()
        val (right, accent, other, wrong) = listOf(Person.FIRST_SINGULAR, Person.THIRD_SINGULAR, Person.SECOND_SINGULAR, Person.THIRD_PLURAL)
            .map { CellPos(game.board.rows.indexOf(it), 1) }
        val checked = game.put(right, " Comí ").put(accent, "comio").put(other, "comes").put(wrong, "xyz").check(forms("comer"))
        assertEquals(
            listOf(SudokuMark.RIGHT, SudokuMark.ACCENT, SudokuMark.WRONG, SudokuMark.WRONG),
            listOf(right, accent, other, wrong).map { checked.entries.getValue(it).mark },
        )
        assertEquals("comí", checked.entries.getValue(right).text)
        assertEquals(
            mapOf("comer.pret.3sg" to SudokuMistake.ACCENT, "comer.pret.2sg" to SudokuMistake.WRONG, "comer.pret.3pl" to SudokuMistake.WRONG),
            checked.mistakes,
        )
        assertSame("A right form stays", checked, checked.put(right, "comes"))
        val corrected = checked.put(accent, "comió")
        assertEquals(SudokuMark.TYPED, corrected.entries.getValue(accent).mark)
        assertEquals(SudokuMark.RIGHT, corrected.check(forms("comer")).entries.getValue(accent).mark)
        assertEquals("The mistake is remembered", 3, corrected.check(forms("comer")).mistakes.size)
    }

    @Test
    fun bothAnswersOfAFormAreRight() {
        val board = full(listOf("freir", "imprimir", "hablar").map { column(it, VerbCategory.PERFECT) }, SudokuMode.SINGLE_TENSE).copy(clues = emptySet())
        val cell = CellPos(0, 1)
        val answers = board.form(cell).answers
        assertEquals(2, answers.size)
        for (answer in answers) {
            assertEquals(SudokuMark.RIGHT, SudokuGame(board).put(cell, answer).check(forms("imprimir")).entries.getValue(cell).mark)
        }
    }

    @Test
    fun hintsCostTimeOnceAndTheEndShowsEverything() {
        var game = game()
        game = game.showRow(2).showRow(2).showColumn(1)
        assertEquals(60, game.penaltySeconds)
        val cell = game.board.cells.first { it.column == 1 }
        game = game.showForm(cell).showForm(cell).tick()
        assertEquals(90, game.penaltySeconds)
        assertEquals(91, game.totalSeconds)
        assertEquals(3, game.hints)
        assertEquals(mapOf(game.board.form(cell).formId to SudokuMistake.SHOWN), game.mistakes)
        assertFalse(game.isRowKnown(0))
        game = game.board.cells.fold(game) { old, next -> old.showForm(next) }
        assertTrue(game.isFinished && game.isRowKnown(0) && game.isColumnKnown(0))
        assertSame(game, game.tick())
        assertSame(game, game.showRow(0))
    }

    @Test
    fun roundTakesTenDifferentFormsTheWorstFirst() {
        val board = checkNotNull(generator.create(SudokuOptions(difficulty = SudokuDifficulty.HARD, columns = 4), 1))
        val cells = board.cells - board.clues
        var game = SudokuGame(board)
        for (cell in cells.take(12)) game = game.put(cell, "xyz")
        game = game.check(emptyMap())
        for (cell in cells.subList(12, 14)) game = game.showForm(cell)
        assertEquals(14, game.mistakes.size)
        assertEquals(10, game.practiceIds.distinct().size)
        assertEquals(cells.subList(12, 14).map { board.form(it).formId }, game.practiceIds.take(2))
    }

    @Test
    fun keptProgressHasNoTypedTextAndFitsOnlyItsBoard() {
        val board = checkNotNull(generator.daily(TODAY))
        val cells = board.cells - board.clues
        var game = SudokuGame(board).put(cells[0], board.form(cells[0]).answers.first()).put(cells[1], "xyz").check(emptyMap())
        game = game.put(cells[2], "tajne").showForm(cells[3]).showRow(1).showColumn(0).tick(75)
        val kept = DailySudokuProgress.of(TODAY, game)
        assertFalse("$kept".contains("xyz") || "$kept".contains("tajne"))
        val resumed = checkNotNull(kept.resume(TODAY, board))
        assertEquals(game.copy(entries = game.entries - cells[1] - cells[2]), resumed)
        assertNull(kept.resume(TODAY + 1, board))
        assertNull(kept.resume(TODAY, checkNotNull(generator.daily(TODAY + 18))))
        val corrected = board.columns.first().let { it.copy(forms = it.forms + (Person.FIRST_SINGULAR to SudokuForm("x", listOf("x")))) }
        assertNotEquals("Another answer", board.id, board.copy(columns = listOf(corrected) + board.columns.drop(1)).id)
    }

    @Test
    fun screenKnowsNothingHidden() {
        for (day in TODAY until TODAY + 18) {
            val game = SudokuGame(checkNotNull(generator.daily(day)))
            val board = game.board
            val shown = boardOf(game, number = 1, day = null)
            assertTrue(shown.rows.all { it == null } && shown.columns.all { it == null } && shown.result == null)
            for (cell in board.cells) {
                val expected = if (cell in board.clues) board.form(cell).answers.first() else ""
                assertEquals(expected, shown.cells[cell.row][cell.column].text)
            }
            val wrong = (board.cells - board.clues).first()
            val checked = boardOf(game.put(wrong, "xyz").check(emptyMap()).showRow(1), number = 1, day = null)
            assertEquals("xyz", checked.cells[wrong.row][wrong.column].text)
            assertEquals(listOf(1), checked.rows.indices.filter { checked.rows[it] != null })
        }
    }

    private fun assertSolvable(board: SudokuBoard) = assertTrue(board.id, isUnique(board))

    private fun isUnique(board: SudokuBoard) = solver.hasUniqueSolution(keys(board), board.columns.size, board.mode)

    private fun keys(board: SudokuBoard) = board.clues.associateWith { answerKey(board.form(it).answers.first()) }

    private fun full(columns: List<SudokuColumnSource>, mode: SudokuMode) =
        SudokuBoard(mode, SudokuDifficulty.EASY, SUDOKU_PERSONS, columns, emptySet()).let { it.copy(clues = it.cells.toSet()) }

    private fun game() = SudokuGame(
        full(listOf(VerbCategory.PRESENT, VerbCategory.PRETERITE, VerbCategory.FUTURE).map { column("comer", it) }, SudokuMode.SINGLE_VERB)
            .let { board -> board.copy(clues = board.clues.filter { it.column != 1 }.toSet()) },
    )

    private fun column(verbId: String, tense: VerbCategory) = library.single { it.verbId == verbId && it.category == tense }

    private fun forms(verbId: String) = mapOf(verbId to allForms.filter { it.slot.verbId == verbId })

    private companion object {
        const val SEEDS = 12L
        const val TODAY = 20_813L
        val PAIRS = listOf("crear/creer", "dar/decir", "ir/ser", "ir/ver", "saber/ser", "sentarse/sentirse", "venir/ver")

        val joined = PackJoiner().let { joiner ->
            val starter = valid(Packs.starter)
            joiner.add(starter)
            val rest = APPROVED_LIBRARY.map { joiner.add(valid(Packs.bundled(it.packId), joiner.known)).content }
            (listOf(starter) + rest).flatMap { it.forms } to joiner.known.verbs.mapValues { it.value.rank }
        }
        val allForms: List<VerbForm> = joined.first
        val library = columns(allForms, joined.second)
        val solver = SudokuSolver(library)
        val generator = SudokuGenerator(library)

        fun columns(forms: List<VerbForm>, ranks: Map<String, Int?>): List<SudokuColumnSource> =
            forms.filter { it.slot.category in SUDOKU_TENSES }.groupBy { it.slot.verbId to it.slot.category }
                .filterValues { it.size == SUDOKU_PERSONS.size }
                .map { (key, all) ->
                    val byPerson = all.associate { it.slot.person to SudokuForm(it.id, it.answers) }
                    SudokuColumnSource(key.first, key.second, key.first, ranks[key.first], key.first.endsWith("se"), byPerson)
                }
    }
}
