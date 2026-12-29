package io.github.maershal.spanigation.sudoku

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.domain.exercises.DailySudokuProgress
import io.github.maershal.spanigation.domain.exercises.SUDOKU_PERSONS
import io.github.maershal.spanigation.domain.exercises.SUDOKU_TENSES
import io.github.maershal.spanigation.domain.exercises.SudokuBoard
import io.github.maershal.spanigation.domain.exercises.SudokuGenerator
import io.github.maershal.spanigation.domain.exercises.VerbSudokuRepository
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.ui.confusion.SniperStart
import io.github.maershal.spanigation.ui.pronounsLabel
import io.github.maershal.spanigation.ui.sudoku.VerbSudokuScreen
import io.github.maershal.spanigation.ui.sudoku.VerbSudokuViewModel
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real screen and view model over a small library. The way through the whole app is in [VerbSudokuNavigationTest]. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(AndroidJUnit4::class)
class VerbSudokuFlowTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private class FakeSpeaker : Speaker {
        override val isAvailable = MutableStateFlow(true)
        override val isSearching = MutableStateFlow(false)
        val heard = mutableListOf<String>()
        override fun prepare() = Unit
        override fun setRate(rate: Float) = Unit
        override fun toggle(text: String) { heard += text }
        override fun stop() = Unit
    }

    private class MemorySudoku : VerbSudokuRepository {
        @Volatile var kept: DailySudokuProgress? = null
        @Volatile var isBroken = false
        override val progress = flow { emit(kept) }
        override suspend fun load() = kept
        override suspend fun save(progress: DailySudokuProgress) {
            if (isBroken) throw IOException("Full")
            kept = progress
        }
    }

    private class CountingBuilds(library: LibraryRepository) : LibraryRepository by library {
        private val library = library
        val asked = mutableListOf<String>()
        override suspend fun builds(formId: String): List<FormBuild> {
            asked += formId
            return library.builds(formId)
        }
    }

    private val sessions by lazy { RoomSessionRepository(db.database, db.repository, TestDatabase.clock, { ZoneOffset.UTC }) { 7 } }
    private val library by lazy { CountingBuilds(db.repository) }
    private val speaker = FakeSpeaker()
    private val repository = MemorySudoku()
    private val signals = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var today = DAY
    private var imports = 0
    private var resumed = 0
    private var shown by mutableStateOf<VerbSudokuViewModel?>(null)
    private var viewModel
        get() = checkNotNull(shown)
        set(value) { shown = value }

    private fun viewModel(saved: SavedStateHandle = SavedStateHandle()): VerbSudokuViewModel {
        val clock = object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC
            override fun withZone(zone: ZoneId) = this
            override fun instant(): Instant = today.atTime(12, 0).toInstant(ZoneOffset.UTC)
        }
        return VerbSudokuViewModel(
            library, repository, sessions, speaker, MutableStateFlow(StarterDeckState.AwaitingApproval), signals, clock,
            { ZoneOffset.UTC }, saved, CoroutineScope(Dispatchers.IO), { 7 },
        )
    }

    private fun open(opened: VerbSudokuViewModel = viewModel(), darkTheme: Boolean = false, width: Int = 411, fontScale: Float = 1f) {
        viewModel = opened
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(fontScale),
            ) {
                // The keyboard of the device opens after a random delay and moves buttons away from taps.
                InterceptPlatformTextInput(interceptor = { _, _ -> awaitCancellation() }) {
                    SpanigationTheme(darkTheme) {
                        val state by viewModel.state.collectAsStateWithLifecycle()
                        VerbSudokuScreen(state, viewModel, onBack = {}, onImport = { imports++ }, onResumeRound = { resumed++ })
                    }
                }
            }
        }
        waitFor(hasText("Sudoku czasowników"))
    }

    @Test
    fun nothingHiddenIsInTheTree() {
        val board = loadedBoard()
        open()
        waitForBoard()
        val hidden = (board.cells - board.clues).map { board.form(it).answers.first() }.toSet() -
            board.clues.map { board.form(it).answers.first() }.toSet()
        // The rules at the bottom are folded, so names of tenses may not be anywhere either.
        val texts = texts()
        for (form in hidden) assertFalse(form, texts.any { form in it.split(Regex("[^\\p{L}]+")) })
        for (column in board.columns) assertFalse(column.lemma, texts.any { column.lemma in it.split(Regex("[^\\p{L}]+")) || column.category.nameEs in it })
        for (person in SUDOKU_PERSONS) assertFalse("$person", texts.any { pronounsLabel(person.pronouns) in it })
        assertTrue("Explanations wait for a tap", library.asked.isEmpty())
        // An empty cell offers no explanation.
        tapCell((board.cells - board.clues).first())
        waitFor(hasText("Odkryj formę (+0:30)"))
        compose.onNodeWithText("Wyjaśnij", substring = true).assertDoesNotExist()
    }

    @Test
    fun hintsCostHalfAMinuteEach() {
        val board = loadedBoard()
        open()
        waitForBoard()
        waitFor(hasContentDescriptionText("Czas: 00:00"))
        val cell = (board.cells - board.clues).first()
        tapCell(cell)
        tap("Pokaż etykietę (+0:30)")
        waitFor(hasContentDescriptionText("Czas: 00:30"))
        waitFor(hasText("Wiersz ${cell.row + 1}: ${pronounsLabel(board.rows[cell.row].pronouns)}"))
        tap("Pokaż etykietę (+0:30)")
        waitFor(hasContentDescriptionText("Czas: 01:00"))
        waitFor(hasText("Kolumna ${cell.column + 1}: ${board.columns[cell.column].lemma}", substring = true))
        compose.onNodeWithText("Pokaż etykietę (+0:30)").assertDoesNotExist()
        tap("Odkryj formę (+0:30)")
        waitFor(hasContentDescriptionText("Czas: 01:30"))
        waitFor(hasStateDescription("poprawnie, z podpowiedzią"))
        // A question mark can be uncovered by itself.
        val row = board.rows.indices.first { it != cell.row }
        tap("Wiersz ${row + 1}, ukryta osoba. Odkryj (+0:30)")
        waitFor(hasContentDescriptionText("Czas: 02:00"))
        waitForCall { repository.kept?.penaltySeconds == 120 }
        assertEquals(setOf(cell), repository.kept?.revealedCells)
    }

    @Test
    fun checkShowsThreeResultsAndKeepsNoWrongText() {
        val board = loadedBoard()
        open()
        waitForBoard()
        val free = board.cells - board.clues
        val accented = free.first { "comió|comí|comeré|comerá|comerás|comerán|comeréis|coméis|hablé|habló|habláis|hablaré".split('|').contains(answer(board, it)) }
        val (right, wrong) = free - accented
        type(right, answer(board, right))
        type(accented, answer(board, accented).map { "aeiou".getOrElse("áéíóú".indexOf(it)) { _ -> it } }.joinToString(""))
        type(wrong, "tajnytekst")
        tap("Sprawdź planszę")
        waitFor(cell(right, "poprawnie"))
        waitFor(cell(accented, "brak akcentu — popraw"))
        waitFor(cell(wrong, "błędna odpowiedź"))
        waitFor(hasText("Dobrze: 1. Brak akcentu: 1. Źle: 1."))
        waitForCall { repository.kept?.solvedCells == setOf(right) }
        assertFalse("${repository.kept}".contains("tajnytekst"))
        assertEquals(2, repository.kept?.mistakes?.size)

        type(accented, answer(board, accented))
        tap("Sprawdź planszę")
        waitFor(cell(accented, "poprawnie"))
        tap("Sprawdź planszę")
        waitFor(hasText("Nie ma nowych form do sprawdzenia."))

        // The explanation of a wrong form gives the right one, for the price of a hint.
        tapCell(wrong)
        tap("Wyjaśnij (+0:30)")
        waitFor(hasText("Zamknij"))
        waitForCall { library.asked == listOf(board.form(wrong).formId) }
        tap("Zamknij")
        waitFor(cell(wrong, "poprawnie, z podpowiedzią"))
        waitFor(hasContentDescriptionText("Czas: 00:30"))
    }

    @Test
    fun formWithoutAnExplanationSaysSo() {
        import()
        // The first day whose board asks about this very form.
        val (day, board, cell) = generateSequence(DAY) { it.plusDays(1) }.take(400).firstNotNullOf { day ->
            val board = board(day)
            val cell = (board.cells - board.clues).find { board.form(it).formId == "ser.subj.pres.1sg" }
            cell?.let { Triple(day, board, it) }
        }
        today = day
        open()
        waitForBoard()
        type(cell, answer(board, cell))
        tap("Sprawdź planszę")
        waitFor(cell(cell, "poprawnie"))
        tap("Wyjaśnij")
        waitFor(hasText("Brak objaśnienia budowy"))
        tap("Posłuchaj: sea")
        assertEquals(listOf("sea"), speaker.heard)
        assertEquals("It was free", 0, repository.kept?.penaltySeconds)
    }

    @Test
    fun finishedBoardStopsTheClockAndStartsARoundWithMistakes() {
        val board = loadedBoard()
        open()
        waitForBoard()
        compose.runOnUiThread { viewModel.resume() }
        waitForCall { viewModel.state.value.seconds >= 2 }
        val free = board.cells - board.clues
        for (cell in free.dropLast(1)) compose.runOnUiThread {
            viewModel.select(cell)
            viewModel.put(answer(board, cell))
        }
        tapCell(free.last())
        tap("Odkryj formę (+0:30)")
        tap("Sprawdź planszę")
        waitFor(hasText("Plansza ułożona"))
        waitFor(hasText("Formy z błędem lub odkryte: 1"))
        compose.onNodeWithText("Sprawdź planszę").assertDoesNotExist()
        waitUntilGone("ukryta osoba")
        val seconds = viewModel.state.value.seconds
        Thread.sleep(2_200)
        assertEquals(seconds, viewModel.state.value.seconds)
        waitForCall { repository.kept?.isFinished == true }
        assertEquals(0L, db.long("SELECT COUNT(*) FROM attempts"))
        assertEquals(0L, db.long("SELECT COUNT(*) FROM review_states"))

        tap("Poćwicz błędy")
        waitForCall { viewModel.state.value.start == SniperStart.OPENED }
        val round = checkNotNull(runBlocking { sessions.resume(ItemKind.FORM) })
        assertEquals(listOf(board.form(free.last()).formId), round.questions.map { it.item.id })

        // That round is still open, so another one has to wait.
        compose.runOnUiThread { viewModel.settle() }
        tap("Poćwicz błędy")
        waitFor(hasText("Masz otwartą rundę"))
        compose.onNodeWithText("Wznów otwartą rundę").performClick()
        waitForCall { resumed == 1 && viewModel.state.value.start == SniperStart.READY }

        tap("Nowa plansza")
        waitFor(hasText("Ułóż planszę"))
    }

    @Test
    fun moreThanTenMistakesGiveARoundOfTen() {
        import()
        val day = generateSequence(DAY) { it.plusDays(1) }.first { board(it).run { cells.size - clues.size } > 11 }
        today = day
        open()
        waitForBoard()
        for (cell in board(day).run { cells - clues }) compose.runOnUiThread {
            viewModel.select(cell)
            viewModel.showForm()
        }
        val mistakes = board(day).run { cells.size - clues.size }
        tap("Poćwicz błędy (10 z $mistakes)")
        waitForCall { viewModel.state.value.start == SniperStart.OPENED }
        assertEquals(10, runBlocking { sessions.resume(ItemKind.FORM) }?.questions?.size)
    }

    @Test
    fun lastCellIsCheckedWithTheKeyOfTheKeyboard() {
        val board = loadedBoard()
        open()
        waitForBoard()
        val free = board.cells - board.clues
        for (cell in free.dropLast(1)) compose.runOnUiThread {
            viewModel.select(cell)
            viewModel.put(answer(board, cell))
        }
        tapCell(free.last())
        compose.onNode(hasSetTextAction()).performTextReplacement(answer(board, free.last()))
        compose.onNode(hasSetTextAction()).performImeAction()
        waitFor(hasText("Plansza ułożona"))
        waitFor(hasText("Formy z błędem lub odkryte: 0"))
        compose.onNodeWithText("Poćwicz błędy", substring = true).assertDoesNotExist()
    }

    @Test
    fun timePassesOnlyBetweenResumeAndPause() {
        loadedBoard()
        open()
        waitForBoard()
        compose.runOnUiThread { viewModel.resume() }
        waitForCall { viewModel.state.value.seconds >= 1 }
        compose.runOnUiThread { viewModel.pause() }
        val seconds = viewModel.state.value.seconds
        Thread.sleep(1_500)
        assertEquals(seconds, viewModel.state.value.seconds)
        waitForCall { repository.kept?.elapsedSeconds == seconds }
    }

    @Test
    fun progressReturnsUntilTheDayEnds() {
        val board = loadedBoard()
        val cell = (board.cells - board.clues).first()
        repository.kept = DailySudokuProgress(DAY.toEpochDay(), board.id, solvedCells = setOf(cell), elapsedSeconds = 65)
        open()
        waitFor(cell(cell, "poprawnie"))
        waitFor(hasContentDescriptionText("Czas: 01:05"))

        val next = DAY.plusDays(1)
        assertNotEquals(board.id, board(next).id)
        today = next
        signals.tryEmit(Unit)
        waitFor(hasContentDescriptionText("Czas: 00:00"))
        waitFor(hasText("Dzienne, 21 grudnia", substring = true))
        compose.onNode(hasStateDescription("poprawnie")).assertDoesNotExist()
    }

    @Test
    fun progressOfAnotherBoardIsLeft() {
        val board = loadedBoard()
        repository.kept = DailySudokuProgress(DAY.toEpochDay(), board.id + "x", solvedCells = (board.cells - board.clues).toSet(), elapsedSeconds = 65)
        open()
        waitForBoard()
        waitFor(hasContentDescriptionText("Czas: 00:00"))
        compose.onNode(hasStateDescription("poprawnie")).assertDoesNotExist()
    }

    @Test
    fun failedWriteCanBeRepeated() {
        loadedBoard()
        repository.isBroken = true
        open()
        waitForBoard()
        tap("Wiersz 1, ukryta osoba. Odkryj (+0:30)")
        waitFor(hasText("Nie udało się zapisać. Spróbuj ponownie."))
        repository.isBroken = false
        tap("Spróbuj ponownie")
        waitUntilGone("Nie udało się zapisać. Spróbuj ponownie.")
        assertEquals(setOf(0), repository.kept?.revealedRows)
    }

    /** What the system keeps for a process that it ends: the view model is new. */
    @Test
    fun ownBoardReturnsFromTheSavedStateAndLeavesTheDailyOneAlone() {
        loadedBoard()
        val saved = SavedStateHandle()
        val first = viewModel(saved)
        open(first)
        waitForBoard()
        tap("Dowolne")
        waitFor(hasText("We wszystkich kolumnach jest ten sam czasownik, w każdej w innym czasie."))
        tap("1 czas")
        waitFor(hasText("Presente"))
        tap("Ułóż planszę")
        waitFor(hasText("Dowolne · 6 × 3 · Łatwy · 1 czas"))
        val empty = compose.onAllNodes(hasStateDescription("puste")).fetchSemanticsNodes().size
        assertEquals(8, empty)
        compose.onAllNodes(hasStateDescription("puste"))[0].performScrollTo().performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("tekst")
        tap("Wstaw")
        waitFor(hasStateDescription("niesprawdzone"))
        assertNull("Only the board of the day is stored", repository.kept?.takeIf { it.penaltySeconds > 0 || it.solvedCells.isNotEmpty() })

        compose.runOnUiThread { viewModel = viewModel(saved) }
        waitFor(hasText("Dowolne · 6 × 3 · Łatwy · 1 czas"))
        waitFor(hasText("tekst", substring = true) and hasStateDescription("niesprawdzone"))
    }

    @Test
    fun emptyLibraryLeadsToTheImport() {
        open()
        waitFor(hasText("Za mało czasowników"))
        tap("Importuj paczkę")
        assertEquals(1, imports)
        tap("Dowolne")
        waitFor(hasText("Za mało czasowników"))
        // The board comes by itself once there are verbs.
        import()
        waitFor(hasText("Ułóż planszę"))
    }

    @Test
    fun smallScreenWithLargeTextKeepsTargets() = checkTargets(darkTheme = false)

    @Test
    fun smallDarkScreenWithLargeTextKeepsTargets() = checkTargets(darkTheme = true)

    private fun checkTargets(darkTheme: Boolean) {
        val board = loadedBoard()
        open(darkTheme = darkTheme, width = 320, fontScale = 2f)
        waitForBoard()
        for (row in 1..6) {
            compose.onNode(hasText("Wiersz $row, ukryta osoba. Odkryj (+0:30)")).performScrollTo()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
        for (cell in board.cells) {
            compose.onNode(place(cell)).performScrollTo().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
        // Rows of both parts stay level also once a person takes more lines.
        tap("Wiersz 1, ukryta osoba. Odkryj (+0:30)")
        tap("Wiersz 4, ukryta osoba. Odkryj (+0:30)")
        waitFor(hasText("Wiersz 4: ", substring = true))
        compose.waitForIdle()
        for (row in 0..5) {
            val person = compose.onNode(hasText("Wiersz ${row + 1}", substring = true) and !hasStateDescriptionAny()).fetchSemanticsNode()
            val label = if (row == 0 || row == 3) pronounsLabel(board.rows[row].pronouns) else "Wiersz ${row + 1}"
            val form = compose.onNode(hasText("$label · kolumna 1", substring = true) and hasStateDescriptionAny()).fetchSemanticsNode()
            assertEquals("Row $row", middle(person), middle(form), 1.5f)
        }
        tapCell((board.cells - board.clues).first { it.row != 0 && it.row != 3 })
        compose.onNode(hasSetTextAction()).performScrollTo()
    }

    /** Also of a node that is scrolled away. */
    private fun middle(node: SemanticsNode) = node.positionInRoot.y + node.size.height / 2f

    private fun import() = runBlocking { db.import(PACK) }

    private fun board(day: LocalDate): SudokuBoard = runBlocking {
        checkNotNull(SudokuGenerator(db.repository.sudokuColumns(SUDOKU_TENSES.toSet())).daily(day.toEpochDay()))
    }

    private fun loadedBoard(): SudokuBoard {
        import()
        return board(DAY)
    }

    private fun answer(board: SudokuBoard, cell: CellPos) = board.form(cell).answers.first()

    private fun place(cell: CellPos) =
        hasText("Wiersz ${cell.row + 1} · kolumna ${cell.column + 1}", substring = true) and hasClickAction()

    private fun cell(cell: CellPos, status: String) = place(cell) and hasStateDescription(status)

    private fun hasStateDescriptionAny() = SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription)

    private fun hasContentDescriptionText(text: String) =
        SemanticsMatcher("described as $text") { text in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }

    private fun tapCell(cell: CellPos) {
        compose.onNode(place(cell)).performScrollTo().performClick()
        waitFor(hasText("Wiersz ${cell.row + 1} · kolumna ${cell.column + 1}") and !hasClickAction())
    }

    private fun type(cell: CellPos, text: String) {
        tapCell(cell)
        compose.onNode(hasSetTextAction()).performTextReplacement(text)
        tap("Wstaw")
        waitFor(cell(cell, "niesprawdzone"))
    }

    private fun waitForBoard() = waitFor(hasText("Sprawdź planszę"))

    private fun texts(): List<String> {
        fun all(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::all)
        return compose.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes().flatMap(::all).flatMap { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                listOfNotNull(node.config.getOrNull(SemanticsProperties.StateDescription))
        }
    }

    private fun waitFor(matcher: SemanticsMatcher) =
        compose.waitUntil("${matcher.description} exists", TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun waitUntilGone(text: String) = compose.waitUntilDoesNotExist(hasText(text, substring = true), TIMEOUT)

    private fun waitForCall(isDone: () -> Boolean) = compose.waitUntil(TIMEOUT, isDone)

    private fun tap(text: String) {
        val button = hasText(text) and hasClickAction()
        waitFor(button)
        compose.onNode(button).let { node ->
            // Buttons of sheets and dialogs do not stand in anything that scrolls.
            runCatching { node.performScrollTo() }
            node.performClick()
        }
        compose.waitForIdle()
    }

    private companion object {
        const val TIMEOUT = 15_000L
        val DAY: LocalDate = LocalDate.of(2026, 12, 20)

        private val FORMS = mapOf(
            "ser" to mapOf(
                VerbCategory.PRESENT to "soy eres es somos sois son",
                VerbCategory.IMPERFECT to "era eras era éramos erais eran",
                VerbCategory.SUBJUNCTIVE_PRESENT to "sea seas sea seamos seáis sean",
            ),
            "hablar" to mapOf(
                VerbCategory.PRESENT to "hablo hablas habla hablamos habláis hablan",
                VerbCategory.PRETERITE to "hablé hablaste habló hablamos hablasteis hablaron",
                VerbCategory.FUTURE to "hablaré hablarás hablará hablaremos hablaréis hablarán",
            ),
            "comer" to mapOf(
                VerbCategory.PRESENT to "como comes come comemos coméis comen",
                VerbCategory.PRETERITE to "comí comiste comió comimos comisteis comieron",
                VerbCategory.FUTURE to "comeré comerás comerá comeremos comeréis comerán",
            ),
        )

        /** Three verbs with all persons and no explanations. */
        val PACK = run {
            val verbs = FORMS.keys.joinToString { """{"id": "$it", "lemma": "$it", "pl": "$it", "rank": 1}""" }
            val forms = FORMS.flatMap { (verb, tenses) ->
                tenses.flatMap { (tense, words) ->
                    SUDOKU_PERSONS.zip(words.split(' ')) { person: Person, word ->
                        val id = FormSlot(verb, tense, person).formId
                        """{"id": "$id", "verbId": "$verb", "category": "${tense.code}", "person": "${person.code}", "answers": ["$word"]}"""
                    }
                }
            }.joinToString()
            """{"schemaVersion": 1, "packId": "sudoku-01", "titlePl": "Sudoku", "locale": "es-ES", "source": "test",
                "verbs": [$verbs], "forms": [$forms], "exercises": []}"""
        }
    }
}
