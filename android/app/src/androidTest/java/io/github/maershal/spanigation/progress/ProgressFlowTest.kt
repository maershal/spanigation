package io.github.maershal.spanigation.progress

import androidx.compose.runtime.Composable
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
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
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
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.ui.progress.ProgressActions
import io.github.maershal.spanigation.ui.progress.ProgressScreen
import io.github.maershal.spanigation.ui.progress.ProgressViewModel
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.ZoneOffset
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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

    @Test
    fun withoutAnswersTheScreenOnlyLeadsToToday() {
        show()
        waitFor("Jeszcze bez odpowiedzi")
        compose.onNodeWithText("%", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Aktywność").assertDoesNotExist()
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
        for (text in listOf("Aktywność", "30 dni", "Skuteczność według czasu", "Trudne formy", "Krok 7 · 120 dni")) {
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

    private fun show(isSmall: Boolean = false) = compose.setContent {
        SpanigationTheme(darkTheme = isSmall) {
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
        ProgressScreen(
            state,
            ProgressActions(
                onPeriod = model::choosePeriod, onGoal = model::setGoal, onRepeat = model::repeatMistakes,
                onOpenForm = { opened += it }, onToday = { visitsToday++ },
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

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
