package io.github.maershal.spanigation.crossword

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.learning.RoomProgressRepository
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.exercises.CROSSWORD_SIZE
import io.github.maershal.spanigation.domain.exercises.CROSSWORD_TENSES
import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.domain.exercises.CrosswordBoard
import io.github.maershal.spanigation.domain.exercises.CrosswordDirection
import io.github.maershal.spanigation.domain.exercises.CrosswordGenerator
import io.github.maershal.spanigation.domain.exercises.CrosswordMark
import io.github.maershal.spanigation.domain.exercises.CrosswordPool
import io.github.maershal.spanigation.domain.exercises.CrosswordRepository
import io.github.maershal.spanigation.domain.exercises.DailyCrossword
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.ui.confusion.SniperStart
import io.github.maershal.spanigation.ui.crossword.CrosswordContent
import io.github.maershal.spanigation.ui.crossword.CrosswordScreen
import io.github.maershal.spanigation.ui.crossword.CrosswordViewModel
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real screen and view model over 70 verbs. The way through the whole app is in [CrosswordNavigationTest]. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(AndroidJUnit4::class)
class CrosswordFlowTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private class MemoryCrossword : CrosswordRepository {
        @Volatile var kept: DailyCrossword? = null
        @Volatile var isBroken = false
        override val daily = flow { emit(kept) }
        override suspend fun load() = kept
        override suspend fun save(daily: DailyCrossword) {
            if (isBroken) throw IOException("Full")
            kept = daily
        }
    }

    private val sessions by lazy { RoomSessionRepository(db.database, db.repository, TestDatabase.clock, { ZoneOffset.UTC }) { 7 } }
    private val progress by lazy { RoomProgressRepository(db.database, TestDatabase.clock, { ZoneOffset.UTC }) }
    private val repository = MemoryCrossword()
    private val signals = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var today = DAY
    private var seeds = 100L
    private var imports = 0
    private var resumed = 0
    private var shown by mutableStateOf<CrosswordViewModel?>(null)
    private var viewModel
        get() = checkNotNull(shown)
        set(value) { shown = value }

    private fun viewModel(saved: SavedStateHandle = SavedStateHandle()): CrosswordViewModel {
        val clock = object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC
            override fun withZone(zone: ZoneId) = this
            override fun instant(): Instant = today.atTime(12, 0).toInstant(ZoneOffset.UTC)
        }
        return CrosswordViewModel(
            db.repository, progress, repository, sessions, MutableStateFlow(StarterDeckState.AwaitingApproval), signals, clock,
            { ZoneOffset.UTC }, saved, CoroutineScope(Dispatchers.IO), { seeds++ },
        )
    }

    private fun open(opened: CrosswordViewModel = viewModel(), darkTheme: Boolean = false, width: Int = 411, height: Int = 640, fontScale: Float = 1f, keyboard: Int = 0) {
        viewModel = opened
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, (keyboard * compose.density.density).roundToInt()))
            .build()
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, height.dp)) then DeviceConfigurationOverride.FontScale(fontScale) then
                    DeviceConfigurationOverride.WindowInsets(insets),
            ) {
                // The keyboard of the device opens after a random delay and moves buttons away from taps.
                InterceptPlatformTextInput(interceptor = { _, _ -> awaitCancellation() }) {
                    SpanigationTheme(darkTheme) {
                        val state by viewModel.state.collectAsStateWithLifecycle()
                        CrosswordScreen(state, viewModel, onBack = {}, onImport = { imports++ }, onResumeRound = { resumed++ })
                    }
                }
            }
        }
        waitFor(hasText("Krzyżówka"))
    }

    @Test
    fun wordsStillToBeFoundAreNowhereInTheTree() {
        val board = openedBoard()
        for (index in board.entries.indices) {
            pick(board, index)
            val texts = texts()
            for (entry in board.entries) assertFalse(entry.word, texts.any { entry.word in it.split(Regex("[^\\p{L}]+")) })
        }
        waitFor(hasText("Dzienna · wpisane 0 z ${board.entries.size}"))
        val entry = board.entries.first()
        waitFor(row(board, 0) and hasText("${entry.word.length} liter", substring = true) and hasText("niewpisane", substring = true))
    }

    @Test
    fun cheatSheetLeavesTheBoardAsItIs() {
        val board = openedBoard()
        compose.onNodeWithContentDescription("Otwórz ściągę").performClick()
        waitFor(hasText("Ściąga"))
        tap("Zamknij")
        compose.waitUntilDoesNotExist(hasText("Ściąga"), TIMEOUT)
        waitFor(hasText("Dzienna · wpisane 0 z ${board.entries.size}"))
    }

    @Test
    fun checkHasThreeResultsAndNoWrongTextIsKept() {
        // A day whose board has an accent to forget.
        import()
        today = generateSequence(DAY) { it.plusDays(1) }.first { day -> board(day).entries.any { entry -> entry.word.any { it in ACCENTED } } }
        val board = openedBoard(today)
        val accented = board.entries.indexOfFirst { entry -> entry.word.any { it in ACCENTED } }
        val (right, wrong) = board.entries.indices.filter { it != accented }
        type(board, right, board.entries[right].word.uppercase())
        type(board, accented, board.entries[accented].word.map { "aeiou".getOrElse(ACCENTED.indexOf(it)) { _ -> it } }.joinToString(""))
        type(board, wrong, wrongText(board, wrong))
        waitFor(hasText("Dzienna · wpisane 3 z ${board.entries.size}"))
        tap("Sprawdź planszę")
        waitFor(row(board, right) and hasText(", dobrze", substring = true))
        waitFor(row(board, accented) and hasText(", popraw tylko akcent", substring = true))
        waitFor(row(board, wrong) and hasText(", źle", substring = true))
        waitFor(hasText("Dobrze: 1. Tylko akcent: 1. Źle: 1."))
        waitForCall { repository.kept?.rightWords == mapOf(right to CrosswordMark.RIGHT) && repository.kept?.mistakes?.size == 2 }
        assertFalse("${repository.kept}".contains(wrongText(board, wrong)))
        tap("Sprawdź planszę")
        waitFor(hasText("Nie ma nowych haseł do sprawdzenia."))
        assertEquals(0L, db.long("SELECT COUNT(*) FROM attempts"))
        assertEquals(0L, db.long("SELECT COUNT(*) FROM review_states"))
    }

    @Test
    fun textOfAnotherLengthIsNotTaken() {
        val board = openedBoard()
        pick(board, 0)
        field().performTextReplacement(board.entries[0].word + "s")
        tap("Wstaw")
        waitFor(hasText("To hasło to jedno słowo i ma ${letters(board.entries[0].word.length)}."))
        field().performTextReplacement("")
        tap("Wstaw")
        waitFor(hasText("Wpisz formę."))
        waitFor(hasText("Dzienna · wpisane 0 z ${board.entries.size}"))
    }

    @Test
    fun crossingWordsKeepTheirTextsAndNameTheConflict() {
        val board = openedBoard()
        val (cell, words) = board.byCell.entries.first { it.value.size == 2 }
        val (first, second) = words
        type(board, first, board.entries[first].word)
        val place = board.entries[second].cells.indexOf(cell)
        val other = board.entries[second].word.replaceRange(place, place + 1, "x")
        type(board, second, other)
        waitFor(hasText("Nie pasuje do ${name(board, first)}"))
        pick(board, first)
        waitFor(hasText("Nie pasuje do ${name(board, second)}"))
        compose.onNode(hasSetTextAction() and hasText(board.entries[first].word)).assertExists()
        waitFor(row(board, second) and hasText(other, substring = true))
        type(board, second, board.entries[second].word)
        waitUntilGone("Nie pasuje do")
    }

    @Test
    fun tapOnTheGridPicksAWordAndThenTheOneThatCrossesIt() {
        val board = openedBoard()
        val (cell, words) = board.byCell.entries.first { it.value.size == 2 && 0 !in it.value }
        tapCell(cell)
        waitForCall { selected() in words }
        val first = selected()
        tapCell(cell)
        waitForCall { selected() == words.single { it != first } }
        compose.onNode(row(board, selected())).performScrollTo().assertIsSelected()
    }

    @Test
    fun hintsShowALetterOrTheWholeForm() {
        val board = openedBoard()
        pick(board, 0)
        tap("Pokaż literę")
        waitFor(hasText("Znane litery: 1. ${board.entries[0].word.first()}", substring = true))
        waitForCall { repository.kept?.shownCells == setOf(board.entries[0].cells.first()) }
        tap("Pokaż formę")
        waitFor(row(board, 0) and hasText("odkryte: ${board.entries[0].word}", substring = true))
        compose.onNodeWithText("Pokaż formę").assertDoesNotExist()
        waitForCall { repository.kept?.mistakes?.keys == setOf(board.entries[0].form.formId) }

        // A wrong text gets the letter, also in the field.
        pick(board, 1)
        val word = board.entries[1].word
        type(board, 1, "x" + word.drop(1))
        tap("Pokaż literę")
        waitFor(hasSetTextAction() and hasText(word))
    }

    @Test
    fun boardOfTheDayStaysAfterTheHistoryChangesAndRemembersWhatIsRight() {
        val board = openedBoard()
        type(board, 0, board.entries[0].word)
        type(board, 1, wrongText(board, 1))
        waitForCall { repository.kept?.rightWords == mapOf(0 to CrosswordMark.TYPED) }

        // In the afternoon other forms are weak and one of the board is switched off.
        val missed = runBlocking { forms() }.filter { form -> board.entries.none { it.form.verbId == form.verbId } }.take(8)
        runBlocking {
            val round = (sessions.startSniper(missed.map { it.formId }, AnswerMethod.IN_MIND) as StartResult.Started).session
            val reviews = RoomReviewRepository(db.database, TestDatabase.clock) { ZoneOffset.UTC }
            for (question in round.questions) {
                assertTrue(sessions.reveal(question.key))
                reviews.grade(question.key, Answer.SelfAssessed(knewIt = false))
            }
            sessions.close(round.id)
            assertEquals(8, progress.weakForms(DAY).size)
        }
        assertNotEquals("It would be another one now", board.layout, board(DAY).layout)
        runBlocking { db.repository.setInPractice(PracticeTarget.VERB, board.entries[2].form.verbId, isIn = false) }
        compose.runOnUiThread { viewModel = viewModel() }
        waitFor(hasText("Dzienna · wpisane 1 z ${board.entries.size}"))
        waitFor(row(board, 0) and hasText(", wpisane: ${board.entries[0].word}", substring = true))
        for (index in 1 until board.entries.size) waitFor(row(board, index) and hasText("niewpisane", substring = true))
        assertEquals(board.layout, repository.kept?.layout)
    }

    @Test
    fun boardIsLaidAgainOnlyWhenAFormIsGoneOrTheDayEnds() {
        val board = openedBoard()
        db.execute("UPDATE forms SET active = 0 WHERE id = '${board.entries[0].form.formId}'")
        compose.runOnUiThread { viewModel = viewModel() }
        waitForCall { repository.kept?.layout.let { it != null && it != board.layout } }
        assertFalse(checkNotNull(repository.kept).layout.any { it.formId == board.entries[0].form.formId })

        val layout = repository.kept?.layout
        today = DAY.plusDays(1)
        signals.tryEmit(Unit)
        waitForCall { repository.kept?.epochDay == today.toEpochDay() }
        assertNotEquals(layout, repository.kept?.layout)
    }

    /** What the system keeps for a process that it ends: the view model is new. */
    @Test
    fun wrongTextsReturnFromTheSavedState() {
        import()
        val saved = SavedStateHandle()
        open(viewModel(saved))
        waitForBoard()
        val board = board(DAY)
        type(board, 0, wrongText(board, 0))
        tap("Sprawdź planszę")
        waitFor(row(board, 0) and hasText(", źle", substring = true))
        tap("Dowolna")
        waitFor(hasText("Dowolna · wpisane 0 z", substring = true))
        val own = board(DAY, seed = 100)
        type(own, 0, wrongText(own, 0))

        compose.runOnUiThread { viewModel = viewModel(saved) }
        waitFor(row(own, 0) and hasText(", wpisane: ${wrongText(own, 0)}", substring = true))
        tap("Dzienna")
        waitFor(row(board, 0) and hasText(", źle: ${wrongText(board, 0)}", substring = true))
        assertTrue(repository.kept?.rightWords.orEmpty().isEmpty())
    }

    @Test
    fun ownBoardIsNewEveryTimeAndAsksBeforeItIsLost() {
        openedBoard()
        tap("Dowolna")
        waitFor(hasText("Dowolna · wpisane 0 z", substring = true))
        val first = board(DAY, seed = 100)
        waitFor(row(first, 0))
        tap("Nowa krzyżówka")
        val second = board(DAY, seed = 101)
        assertNotEquals(first, second)
        waitFor(row(second, 0))
        type(second, 0, second.entries[0].word)
        tap("Nowa krzyżówka")
        waitFor(hasText("Zacząć nową krzyżówkę?"))
        tap("Zostań")
        waitFor(row(second, 0))
        tap("Nowa krzyżówka")
        tap("Zacznij nową")
        waitFor(row(board(DAY, seed = 102), 0))
        waitFor(hasText("Dowolna · wpisane 0 z", substring = true))
    }

    @Test
    fun finishedBoardStartsARoundWithMistakes() {
        val board = openedBoard()
        for (index in board.entries.indices.drop(1)) compose.runOnUiThread {
            viewModel.select(index)
            viewModel.put(board.entries[index].word)
        }
        pick(board, 0)
        tap("Pokaż literę")
        field().performTextReplacement(board.entries[0].word)
        // The key of the keyboard checks a full board at once.
        field().performImeAction()
        waitFor(hasText("Krzyżówka rozwiązana"))
        waitFor(hasText("Formy z błędem lub podpowiedzią: 1"))
        compose.onNodeWithText("Sprawdź planszę").assertDoesNotExist()
        assertEquals(0L, db.long("SELECT COUNT(*) FROM sessions"))

        tap("Poćwicz błędy")
        waitForCall { viewModel.state.value.start == SniperStart.OPENED }
        val round = checkNotNull(runBlocking { sessions.resume(ItemKind.FORM) })
        assertEquals(listOf(board.entries[0].form.formId), round.questions.map { it.item.id })

        // That round is still open, so another one has to wait.
        compose.runOnUiThread { viewModel.settle() }
        tap("Poćwicz błędy")
        waitFor(hasText("Masz otwartą rundę"))
        compose.onNodeWithText("Wznów otwartą rundę").performClick()
        waitForCall { resumed == 1 && viewModel.state.value.start == SniperStart.READY }
    }

    @Test
    fun failedWriteCanBeRepeated() {
        val board = openedBoard()
        repository.isBroken = true
        type(board, 0, board.entries[0].word)
        waitFor(hasText("Nie udało się zapisać. Spróbuj ponownie."))
        repository.isBroken = false
        tap("Spróbuj ponownie")
        waitUntilGone("Nie udało się zapisać. Spróbuj ponownie.")
        assertEquals(setOf(0), repository.kept?.rightWords?.keys)
    }

    @Test
    fun emptyLibraryLeadsToTheImport() {
        open()
        waitFor(hasText("Za mało form"))
        tap("Importuj paczkę")
        assertEquals(1, imports)
        tap("Dowolna")
        waitFor(hasText("Za mało form"))
        // The board comes by itself once there are verbs.
        import()
        waitForBoard()
    }

    @Test
    fun smallScreenWithLargeTextKeepsTargets() = checkTargets(darkTheme = false)

    @Test
    fun smallDarkScreenWithLargeTextKeepsTargets() = checkTargets(darkTheme = true)

    /** The grid may be out of sight then, so the cells of the word stand between its clue and the field. */
    @Test
    fun everyWordIsInSightAboveTheKeyboard() = checkKeyboard(width = 411, height = 860, fontScale = 1f, cell = 30)

    @Test
    fun everyWordIsInSightAboveTheKeyboardWithLargeText() = checkKeyboard(width = 320, height = 660, fontScale = 2f, cell = 20)

    private fun checkKeyboard(width: Int, height: Int, fontScale: Float, cell: Int) {
        import()
        open(width = width, height = height, fontScale = fontScale, keyboard = 320)
        waitForBoard()
        val board = board(DAY)
        for (index in board.entries.indices) {
            pick(board, index)
            val clue = hasText("${name(board, index)}, ", substring = true) and isHeading()
            compose.waitUntil("${name(board, index)} and the field are in sight", TIMEOUT) {
                val top = compose.onNode(clue).fetchSemanticsNode()
                val bottom = field().fetchSemanticsNode()
                val gap = (bottom.positionInRoot.y - top.positionInRoot.y - top.size.height) / compose.density.density
                isWhole(top) && isWhole(bottom) && gap >= cell
            }
        }
    }

    /** Not cut off by the edge of the scrolled area, which ends above the keyboard. */
    private fun isWhole(node: SemanticsNode) = node.boundsInRoot.height >= node.size.height - 1f

    private fun checkTargets(darkTheme: Boolean) {
        import()
        open(darkTheme = darkTheme, width = 320, fontScale = 2f)
        waitForBoard()
        val board = board(DAY)
        for (index in board.entries.indices) compose.onNode(row(board, index)).performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNode(hasContentDescription(GRID)).performScrollTo().assertIsDisplayed()
        type(board, 0, board.entries[0].word)
        for (button in listOf("Wstaw", "Pokaż literę", "Pokaż formę", "Sprawdź planszę")) {
            compose.onNodeWithText(button).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
    }

    private fun import() {
        runBlocking { db.import(TestDatabase.sample("czasowniki-36-105-presente.json")) }
    }

    private suspend fun forms() = db.repository.crosswordForms(CROSSWORD_TENSES.toSet())

    private fun board(day: LocalDate, seed: Long = day.toEpochDay()): CrosswordBoard = runBlocking {
        checkNotNull(CrosswordGenerator.create(CrosswordPool.draw(forms(), progress.weakForms(day), seed), seed)) { "$seed" }
    }

    /** The screen with the board of [day] and nothing in it. */
    private fun openedBoard(day: LocalDate = DAY): CrosswordBoard {
        if (db.long("SELECT COUNT(*) FROM forms") == 0L) import()
        open()
        waitForBoard()
        return board(day).also { board -> waitForCall { repository.kept?.layout == board.layout } }
    }

    private fun selected() = (viewModel.state.value.content as CrosswordContent.Board).selected

    private fun wrongText(board: CrosswordBoard, index: Int) = "x".repeat(board.entries[index].word.length)

    private fun letters(count: Int) = if (count in 2..4) "$count litery" else "$count liter"

    private fun name(board: CrosswordBoard, index: Int) = board.entries[index].run {
        "$number ${if (direction == CrosswordDirection.ACROSS) "poziomo" else "pionowo"}"
    }

    private fun row(board: CrosswordBoard, index: Int) =
        hasText("${name(board, index)}, ${letters(board.entries[index].word.length)}, ${board.entries[index].form.lemma}, ", substring = true) and hasClickAction()

    private fun pick(board: CrosswordBoard, index: Int) {
        compose.onNode(row(board, index)).performScrollTo().performClick()
        waitForCall { selected() == index }
        compose.waitForIdle()
    }

    private fun tapCell(cell: CellPos) {
        compose.onNode(hasContentDescription(GRID)).performScrollTo().performTouchInput {
            click(Offset(width * (cell.column + 0.5f) / CROSSWORD_SIZE, height * (cell.row + 0.5f) / CROSSWORD_SIZE))
        }
        compose.waitForIdle()
    }

    private fun field() = compose.onNode(hasSetTextAction())

    private fun type(board: CrosswordBoard, index: Int, text: String) {
        pick(board, index)
        field().performTextReplacement(text)
        tap("Wstaw")
        waitFor(row(board, index) and hasText(", wpisane: ${text.lowercase()}", substring = true))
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

    /** Reads on the main thread, so what is posted there gets its turn also where the test itself runs on it. */
    private fun waitForCall(isDone: () -> Boolean) = compose.waitUntil(TIMEOUT) { compose.runOnIdle(isDone) }

    private fun tap(text: String) {
        val button = hasText(text) and hasClickAction()
        waitFor(button)
        compose.waitForIdle()
        compose.onNode(button).let { node ->
            // Buttons of dialogs do not stand in anything that scrolls.
            runCatching { node.performScrollTo() }
            node.performClick()
        }
        compose.waitForIdle()
    }

    private companion object {
        const val TIMEOUT = 15_000L
        const val ACCENTED = "áéíóú"
        const val GRID = "Plansza 9 × 9. Hasła wybierzesz z listy pod planszą."
        val DAY: LocalDate = LocalDate.of(2026, 12, 20)
    }
}
