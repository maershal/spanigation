package io.github.maershal.spanigation.progress

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.MemorySettings
import io.github.maershal.spanigation.data.learning.RoomProgressRepository
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.ui.library.FocusStart
import io.github.maershal.spanigation.ui.progress.ProgressActions
import io.github.maershal.spanigation.ui.progress.ProgressScreen
import io.github.maershal.spanigation.ui.progress.ProgressViewModel
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.ZoneOffset
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real screen, view model and repositories on the starter deck. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ProgressFlowTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val settings = MemorySettings()
    private val sessions by lazy {
        RoomSessionRepository(db.database, db.repository, TestDatabase.clock, { ZoneOffset.UTC }) { 7 }
    }
    private val opened = mutableListOf<FormSlot>()
    private var visitsToday = 0
    private var visitsSmart = 0
    private var started = 0

    @Test
    fun withoutAnswersTheScreenOnlyLeadsToToday() {
        show()
        waitFor("Jeszcze bez odpowiedzi")
        compose.onNodeWithText("%", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Aktywność").assertDoesNotExist()
        for (text in listOf("Seria dni", "Mądre powtórki", "Pokrycie A1–C2")) compose.onNodeWithText(text).assertDoesNotExist()
        tap("Przejdź do „Dzisiaj”")
        assertEquals(1, visitsToday)
    }

    @Test
    fun resultsOfARoundAndTheWayToItsMistakes() {
        playRound(mistakes = 1)
        show()
        waitFor("Dzisiaj: 10 z 20 odpowiedzi")
        // The whole, the only way of answering and the only tense of the deck.
        assertEquals(3, compose.onAllNodes(hasText("90% · 9 z 10")).fetchSemanticsNodes().size)
        waitFor("Dni z ćwiczeniami: 1 z ostatnich 84. Odpowiedzi: 10.")
        tap("Samodzielnie 0 z 1")
        assertEquals(1, opened.size)

        tap("Powtórz błędy · 1 forma")
        compose.waitUntil(TIMEOUT) { db.long("SELECT COUNT(*) FROM sessions WHERE correctionsOnly AND openKind IS NOT NULL") == 1L }
        waitFor("Wznów · karta 1/1")
    }

    @Test
    fun keyNumbersCoverageAndLastDaysAreShown() {
        playRound(mistakes = 1)
        // The places in the ranking come in another pack.
        db.execute("UPDATE verbs SET rank = 1")
        show()
        waitFor("Seria dni")
        compose.onNode(hasText("1") and hasText("Seria dni") and hasText("najlepsza: 1")).performScrollTo().assertIsDisplayed()
        compose.onNode(hasText("90%") and hasText("Skuteczność") and hasText("7 dni")).assertIsDisplayed()
        compose.onNode(hasText("1") and hasText("Rundy") and hasContentDescription("Ukończone rundy: 1. Odpowiedzi: 10.")).assertIsDisplayed()
        waitFor("Orientacyjny szacunek pokrycia — nie egzamin CEFR.")
        compose.onNode(hasContentDescription("Pokrycie materiału: A1 ", substring = true)).performScrollTo().assertIsDisplayed()
        // Nothing but the preterite is in this library, so nine forms on their way count for a part of A2.
        waitFor("Szacunek: A1")
        waitFor("Błędy do poprawy: 1 · wygasające czasy: 0")
        waitFor("Ostatnio: dzisiaj")
        tap("Otwórz mądre powtórki")
        assertEquals(1, visitsSmart)

        tap("Najsłabsze")
        compose.onNode(hasText("Najsłabsze") and hasClickAction()).assertIsSelected()
        waitFor("Ostatnio: dzisiaj")
    }

    @Test
    fun tenseStartsItsRoundAndAsksBeforeEndingAnother() {
        playRound()
        val open = runBlocking { (sessions.start(SessionRequest(ItemKind.FORM)) as StartResult.Started).session.id }
        show()
        tap(PRETERITE)
        waitFor("Zakończyć otwartą rundę?")
        compose.onNodeWithText("Anuluj").performClick()
        compose.waitUntilDoesNotExist(hasText("Zakończyć otwartą rundę?"), TIMEOUT)
        assertEquals(open, runBlocking { sessions.resume(ItemKind.FORM) }?.id)
        assertEquals(0, started)

        tap(PRETERITE)
        waitFor("Zakończ i ćwicz")
        compose.onNodeWithText("Zakończ i ćwicz").performClick()
        waitForStart(1)
        val round = checkNotNull(runBlocking { sessions.resume(ItemKind.FORM) })
        assertNotEquals(open, round.id)
        assertEquals(setOf(VerbCategory.PRETERITE), round.filter.forms.categories)
        // The same tense goes on with its round.
        tap(PRETERITE)
        waitForStart(2)
        assertEquals(round.id, runBlocking { sessions.resume(ItemKind.FORM) }?.id)
    }

    /** The open round stays, because there is nothing to ask instead of it. */
    @Test
    fun tenseWithoutAnyFormLeftSaysSo() {
        playRound()
        db.execute("UPDATE forms SET active = 0")
        show()
        tap(PRETERITE)
        waitFor("Nie ma tu teraz form do ćwiczenia.")
        assertEquals(0, started)
    }

    /** The first day has nothing to be compared with, and never a change of 0%. */
    @Test
    fun firstDayShowsWhatThereIsWithoutAnyComparison() {
        playRound()
        show()
        waitFor("Co pamiętasz dłużej")
        compose.onNodeWithText("Dni z ćwiczeniami: 1 z ostatnich 7").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ostatnie 7 dni w porównaniu z poprzednimi 7.").assertDoesNotExist()
        compose.onNodeWithText("p.p.", substring = true).assertDoesNotExist()
    }

    @Test
    fun formsKeptForAMonthComeFromTheGrades() = checkFormsForAMonth(isSmall = false, isDark = false)

    @Test
    fun formsKeptForAMonthFitASmallScreenInTheLightTheme() = checkFormsForAMonth(isSmall = true, isDark = false)

    @Test
    fun formsKeptForAMonthFitASmallScreenInTheDarkTheme() = checkFormsForAMonth(isSmall = true, isDark = true)

    /** The same ten forms on three days with longer and longer breaks. */
    private fun checkFormsForAMonth(isSmall: Boolean, isDark: Boolean) {
        playRound()
        val today = TestDatabase.clock.instant().atZone(ZoneOffset.UTC).toLocalDate()
        runBlocking {
            val reviews = RoomReviewRepository(db.database, TestDatabase.clock) { ZoneOffset.UTC }
            db.execute("UPDATE attempts SET localDay = ${today.minusDays(12).toEpochDay()}")
            for (daysAgo in listOf(10L, 0L)) copyRound(today.minusDays(daysAgo).toEpochDay())
            reviews.rebuildStates()
        }
        assertEquals(10L, db.long("SELECT COUNT(*) FROM review_states WHERE stability >= 30000"))
        show(isSmall, isDark)
        waitFor("10 form przekroczyło w tym tygodniu 30 dni w pamięci")
        for (text in listOf("Co pamiętasz dłużej", "10 form przekroczyło w tym tygodniu 30 dni w pamięci")) {
            compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        }
    }

    /** Every grade of the first round once more, on another day. */
    private fun copyRound(day: Long) {
        val (from, to) = db.database.openHelper.readableDatabase.query("SELECT sessionId FROM attempts LIMIT 1").use {
            it.moveToFirst()
            it.getString(0) to "copy-$day"
        }
        for ((table, key) in listOf("sessions" to "id", "session_occurrences" to "sessionId", "attempts" to "sessionId")) {
            val columns = db.database.openHelper.readableDatabase.query("SELECT * FROM $table LIMIT 0").use { it.columnNames.toList() } - "seq"
            val values = columns.joinToString { if (it == key) "'$to'" else if (it == "localDay") "$day" else it }
            db.execute("INSERT INTO $table (${columns.joinToString()}) SELECT $values FROM $table WHERE $key = '$from'")
        }
    }

    @Test
    fun numbersAndTensesFitASmallScreenInTheLightTheme() = checkSmallScreen(isDark = false)

    @Test
    fun numbersAndTensesFitASmallScreenInTheDarkTheme() = checkSmallScreen(isDark = true)

    private fun checkSmallScreen(isDark: Boolean) {
        playRound(mistakes = 1)
        show(isSmall = true, isDark = isDark)
        waitFor("Seria dni")
        val tiles = listOf("Seria dni", "Skuteczność", "Rundy").map { compose.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
        val tops = tiles.map { it.getUnclippedBoundsInRoot().top }
        assertEquals("One under another", 3, tops.distinct().size)
        for (choice in listOf("Kolejność", "Najsłabsze", "Najdawniej ćwiczone")) {
            compose.onNode(hasText(choice) and hasClickAction()).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        compose.onNode(hasText(PRETERITE) and hasClickAction()).performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNode(hasText("Otwórz mądre powtórki") and hasClickAction()).performScrollTo().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText("Orientacyjny szacunek pokrycia — nie egzamin CEFR.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun goalIsKeptAndAFailedChangeIsReported() {
        playRound()
        show()
        waitFor("Dzisiaj: 10 z 20 odpowiedzi")
        tap("10")
        waitFor("Dzisiaj: 10 z 10 odpowiedzi. Cel osiągnięty.")
        assertEquals(10, settings.settings.value.dailyGoal)
        settings.failWrites = true
        tap("100")
        waitFor("Nie udało się zapisać. Spróbuj ponownie.")
        waitFor("Dzisiaj: 10 z 10 odpowiedzi. Cel osiągnięty.")
    }

    @Test
    fun mistakesOutsideTheChosenSetHaveNoButton() {
        playRound(mistakes = 1)
        val missed = db.database.openHelper.readableDatabase.query("SELECT itemId FROM review_states WHERE step = 0").use {
            it.moveToFirst()
            it.getString(0)
        }
        val others = Person.entries.filter { it != Person.NONE && !missed.endsWith(it.code) }.toSet()
        settings.settings.update { it.copy(practiceSet = FormFilter(persons = others)) }
        show()
        waitFor("Błędy do poprawy są poza zestawem wybranym na ekranie „Dzisiaj”.")
        compose.onNodeWithText("Powtórz błędy", substring = true).assertDoesNotExist()
    }

    @Test
    fun everythingIsReachableWithLargeTextOnASmallScreen() {
        playRound(mistakes = 2)
        show(isSmall = true)
        for (text in listOf("Aktywność", "30 dni", "Skuteczność według czasu", "Trudne formy", "Krok 1 · od 1 dnia", "Krok 7 · od 120 dni")) {
            compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        }
        val goals = compose.onNode(hasText("100") and hasClickAction()).performScrollTo()
        goals.assertHeightIsAtLeast(48.dp)
        val row = compose.onAllNodes(hasText("Samodzielnie 0 z 1") and hasClickAction())
        assertEquals(2, row.fetchSemanticsNodes().size)
        row[0].performScrollTo().assertHeightIsAtLeast(48.dp)
    }

    /** The days of the map are too small for some fingers and silent for a screen reader, so the buttons lead everywhere. */
    @Test
    fun dayOfTheMapIsCheckedWithButtons() = checkDays(isSmall = false)

    /** 320 dp with text at 200%. */
    @Test
    fun dayOfTheMapIsCheckedWithLargeTextOnASmallScreen() = checkDays(isSmall = true)

    private fun checkDays(isSmall: Boolean) {
        playRound()
        show(isSmall)
        val inspect = compose.onNode(hasText("Sprawdź dzień") and hasClickAction())
        compose.waitUntilExactlyOneExists(hasText("Sprawdź dzień"), TIMEOUT)
        inspect.performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        waitFor("20 grudnia: 10 odpowiedzi")
        val live = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        compose.onNode(hasText("20 grudnia: 10 odpowiedzi")).performScrollTo().assertIsDisplayed().assert(live)
        inspect.assertDoesNotExist()
        compose.onNodeWithContentDescription("Następny dzień").assertDoesNotExist()
        dayButton("Poprzedni dzień").performClick()
        waitFor("19 grudnia: 0 odpowiedzi")
        dayButton("Następny dzień").performClick()
        waitFor("20 grudnia: 10 odpowiedzi")
    }

    private fun dayButton(name: String) =
        compose.onNodeWithContentDescription(name).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)

    /** The grid is right above the button. Today, a Sunday, is the last day of its last week. */
    @Test
    fun tapOnADayOfTheMapShowsItAndTheSecondTapHidesIt() {
        playRound()
        show()
        compose.waitUntilExactlyOneExists(hasText("Sprawdź dzień"), TIMEOUT)
        compose.onNodeWithText("Sprawdź dzień").performScrollTo()
        val summary = compose.onNodeWithText("Dni z ćwiczeniami", substring = true).fetchSemanticsNode().boundsInRoot
        val (inset, step) = with(compose.density) { 3.dp.toPx() to 27.dp.toPx() }
        val top = summary.bottom + with(compose.density) { 8.dp.toPx() }
        // The first Monday of the map, 84 days back from a Sunday, and the Wednesday below it.
        val monday = Offset(summary.left + inset + step / 3, top + inset + step / 3)
        fun tapAt(place: Offset) {
            compose.onNode(isRoot()).performTouchInput { click(place) }
            compose.waitForIdle()
        }
        tapAt(monday)
        waitFor("28 września: 0 odpowiedzi")
        compose.onNodeWithContentDescription("Poprzedni dzień").assertDoesNotExist()
        tapAt(monday + Offset(0f, step * 2))
        waitFor("30 września: 0 odpowiedzi")
        tapAt(monday + Offset(0f, step * 2))
        waitFor("Sprawdź dzień")
    }

    private fun playRound(mistakes: Int = 0) = runBlocking {
        db.loadStarterDeck()
        val reviews = RoomReviewRepository(db.database, TestDatabase.clock) { ZoneOffset.UTC }
        sessions.start(SessionRequest(ItemKind.FORM))
        var number = 0
        while (true) {
            val session = checkNotNull(sessions.resume(ItemKind.FORM))
            val current = session.current ?: break
            assertTrue(sessions.reveal(current.key))
            reviews.grade(current.key, Answer.SelfAssessed(knewIt = number++ >= mistakes))
        }
        assertEquals(10, number)
        sessions.close(checkNotNull(sessions.resume(ItemKind.FORM)).id)
    }

    private fun show(isSmall: Boolean = false, isDark: Boolean = isSmall) = compose.setContent {
        SpanigationTheme(darkTheme = isDark) {
            if (isSmall) {
                DeviceConfigurationOverride(
                    DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(2f),
                ) { Screen() }
            } else {
                Screen()
            }
        }
    }

    @Composable
    private fun Screen() {
        val model = viewModel {
            val progress = RoomProgressRepository(db.database, TestDatabase.clock, { ZoneOffset.UTC })
            ProgressViewModel(progress, sessions, settings, SavedStateHandle())
        }
        val state by model.state.collectAsStateWithLifecycle()
        LaunchedEffect(state.start.state) {
            if (state.start.state == FocusStart.Opened) {
                model.settle()
                started++
            }
        }
        ProgressScreen(
            state,
            ProgressActions(
                onPeriod = model::choosePeriod, onGoal = model::setGoal, onRepeat = model::repeatMistakes,
                onOpenForm = { opened += it }, onToday = { visitsToday++ }, onSmart = { visitsSmart++ },
                onSort = model::chooseSort, onPractiseTense = model::practiseTense, onReplaceRound = model::replaceOpenRound,
                onSettled = model::settle,
            ),
        )
    }

    private fun tap(text: String) {
        val button = hasText(text) and hasClickAction()
        compose.waitUntilExactlyOneExists(button, TIMEOUT)
        compose.onNode(button).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun waitFor(text: String) = compose.waitUntilExactlyOneExists(hasText(text), TIMEOUT)

    /** A plain variable does not make the test wait for the work that the screen still has to do. */
    private fun waitForStart(count: Int) = compose.waitUntil(TIMEOUT) {
        compose.waitForIdle()
        started == count
    }

    private companion object {
        val PRETERITE = VerbCategory.PRETERITE.nameEs
        const val TIMEOUT = 10_000L
    }
}
