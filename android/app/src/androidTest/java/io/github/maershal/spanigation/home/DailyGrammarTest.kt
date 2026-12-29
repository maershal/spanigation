package io.github.maershal.spanigation.home

import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.exercises.GrammarExercise
import io.github.maershal.spanigation.domain.learning.AccentChange
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.PracticeOverview
import io.github.maershal.spanigation.domain.learning.Session
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.learning.WeeklyInsight
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.ui.home.HomeActions
import io.github.maershal.spanigation.ui.home.HomeScreen
import io.github.maershal.spanigation.ui.home.HomeState
import io.github.maershal.spanigation.ui.home.PracticeInfo
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The start screen with the exercise of the day and the best news of the week, both given. */
@RunWith(AndroidJUnit4::class)
class DailyGrammarTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val done = mutableListOf<String>()

    @Test
    fun bothLeadWhereTheySay() = check(width = 411, height = 914, fontScale = 1f, isDark = false)

    @Test
    fun bothFitASmallScreenInTheLightTheme() = check(width = 320, height = 640, fontScale = 2f, isDark = false)

    @Test
    fun bothFitASmallScreenInTheDarkTheme() = check(width = 320, height = 640, fontScale = 2f, isDark = true)

    private fun check(width: Int, height: Int, fontScale: Float, isDark: Boolean) {
        show(
            state(WeeklyInsight(forMonth = 9, newForMonth = 3)), width, height, fontScale, isDark,
        )
        val main = compose.onNode(hasText("Ćwicz") and hasClickAction())
        main.assertIsDisplayed()
        val news = compose.onNode(hasText("3 formy przekroczyły w tym tygodniu 30 dni w pamięci") and hasClickAction())
        assertTrue("The main action stays above", main.getUnclippedBoundsInRoot().bottom <= news.getUnclippedBoundsInRoot().top)
        news.performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("2 minuty gramatyki").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Domino").performScrollTo().assertIsDisplayed()
        for (text in listOf("Zacznij", "Inne ćwiczenie")) {
            compose.onNode(hasText(text) and hasClickAction()).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        }
        assertEquals(listOf("progress", "DOMINO", "quizzes"), done)
    }

    @Test
    fun openRoundHidesTheExercise() {
        val open = runBlocking {
            db.loadStarterDeck()
            val sessions = RoomSessionRepository(db.database, db.repository, TestDatabase.clock, { ZoneOffset.UTC }) { 7 }
            (sessions.start(SessionRequest(ItemKind.FORM)) as StartResult.Started).session
        }
        show(state(insight = null, open = open))
        compose.onNodeWithText("Wznów · karta 1/10").assertIsDisplayed()
        compose.onNodeWithText("2 minuty gramatyki").assertDoesNotExist()
    }

    @Test
    fun onlyGoodNewsAreShown() {
        show(state(WeeklyInsight(forMonth = 40, forWeek = 60, activeDays = 7, accents = AccentChange(now = 13, before = 6))))
        compose.onNodeWithText("2 minuty gramatyki").assertExists()
        compose.onNodeWithText("Błędy akcentu", substring = true).assertDoesNotExist()
        compose.onNodeWithText("w pamięci", substring = true).assertDoesNotExist()
    }

    private fun state(insight: WeeklyInsight?, open: Session? = null) = HomeState(
        deck = StarterDeckState.Ready(loadedNow = false),
        practice = PracticeInfo.Ready(
            PracticeOverview(
                open = open, toFix = 2, due = 6, newCount = 64, nextDueDay = null, categories = listOf(VerbCategory.PRETERITE),
            ),
        ),
        grammar = GrammarExercise.DOMINO,
        insight = insight,
    )

    private fun show(state: HomeState, width: Int = 411, height: Int = 914, fontScale: Float = 1f, isDark: Boolean = false) {
        val actions = HomeActions(
            onQuizzes = { done += "quizzes" }, onGrammar = { done += it.name }, onProgress = { done += "progress" },
        )
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, height.dp)) then DeviceConfigurationOverride.FontScale(fontScale),
            ) { SpanigationTheme(darkTheme = isDark) { HomeScreen(state, actions) } }
        }
    }
}
