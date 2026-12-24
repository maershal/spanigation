package io.github.maershal.spanigation.confusion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.learning.RoomProgressRepository
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.ui.confusion.ConfusionActions
import io.github.maershal.spanigation.ui.confusion.ConfusionScreen
import io.github.maershal.spanigation.ui.confusion.ConfusionViewModel
import io.github.maershal.spanigation.ui.confusion.SniperStart
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real screen, view model and repositories on two tenses of the library. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ConfusionFlowTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val sessions by lazy {
        RoomSessionRepository(db.database, db.repository, TestDatabase.clock, { ZoneOffset.UTC }) { 7 }
    }
    private var opened = 0
    private var resumed = 0

    @Test
    fun withoutMistakesThereIsNoRound() {
        runBlocking { db.loadStarterDeck() }
        show()
        waitFor("Brak pomyłek między formami")
        compose.onNodeWithText("Runda snajperska", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Ostatnie 30 dni").assertDoesNotExist()
    }

    @Test
    fun mistakesBecomeARoundOfTheirPairs() {
        loadTwoTenses()
        mistake("hablar.pret.3sg", "hablé")
        mistake("hablar.pret.1sg", "hablaba")
        show()
        waitFor("Pretérito perfecto simple (indefinido) → Pretérito imperfecto")
        waitFor("Podano: hablaba (pasujące formy: 2)")
        waitFor("Oczekiwano: habló (él/ella/usted · Pretérito perfecto simple (indefinido))")
        // The first person of the past is in both pairs.
        tap("Runda snajperska · 3 karty")
        waitForCall { opened == 1 }
        val round = checkNotNull(runBlocking { sessions.resume(ItemKind.FORM) })
        assertEquals(setOf("hablar.pret.3sg", "hablar.pret.1sg", "hablar.impf.1sg"), round.questions.map { it.item.id }.toSet())
        assertTrue(round.filter.isSniper)
        assertEquals(AnswerMethod.TYPED, round.answerMethod)

        // It stays open, so the next one has to wait.
        tap("Runda snajperska · 3 karty")
        waitFor("Masz otwartą rundę")
        compose.onNodeWithText("Wznów otwartą rundę").performClick()
        waitForCall { resumed == 1 }
        waitUntilGone("Masz otwartą rundę")
        assertEquals(1, opened)
    }

    @Test
    fun switchedOffPairIsAskedOnlyOnItsOwn() {
        loadTwoTenses()
        mistake("hablar.pret.3sg", "hablé")
        runBlocking { db.repository.setInPractice(PracticeTarget.VERB, "hablar", false) }
        show()
        waitFor("Mylone pary są wyłączone z ćwiczeń", isPart = true)
        compose.onNodeWithText("Runda snajperska", substring = true).assertDoesNotExist()
        tap("Ćwicz tę parę")
        waitForCall { opened == 1 }
        assertEquals(2, runBlocking { sessions.resume(ItemKind.FORM) }?.questions?.size)
    }

    @Test
    fun withdrawnFormHasNoButton() {
        loadTwoTenses()
        mistake("hablar.pret.3sg", "hablé")
        db.execute("UPDATE forms SET active = 0 WHERE id = 'hablar.pret.1sg'")
        show()
        waitFor("Podano: hablé", isPart = true)
        compose.onNodeWithText("Ćwicz tę parę").assertDoesNotExist()
        compose.onNodeWithText("Runda snajperska", substring = true).assertDoesNotExist()
    }

    @Test
    fun olderGradesAreShownAsHistoryAndThePeriodCanBeChanged() {
        loadTwoTenses()
        mistake("hablar.pret.3sg", "hablé")
        db.execute("UPDATE attempts SET matchedFormIds = NULL, localDay = localDay - 40")
        show()
        waitFor("W ciągu ostatnich 30 dni żadna forma nie została pomylona z inną.")
        tap("Wszystkie")
        waitFor("Najczęściej mylone formy (historia)")
        waitFor("hablar · él/ella/usted · Pretérito perfecto simple (indefinido)")
        waitFor("Starsze pomyłki: 1.", isPart = true)
        compose.onNodeWithText("Runda snajperska", substring = true).assertDoesNotExist()
    }

    @Test
    fun everythingIsReachableWithLargeTextOnASmallScreen() {
        loadTwoTenses()
        mistake("hablar.pret.1sg", "hablaba")
        mistake("hablar.pret.3sg", "hablé")
        db.execute("UPDATE attempts SET matchedFormIds = NULL WHERE seq = 2")
        show(isSmall = true)
        for (text in listOf("Czasy", "Osoby", "Konkretne pary form", "Najczęściej mylone formy (historia)")) {
            waitFor(text)
            compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        }
        val pair = compose.onNode(hasText("Ćwicz tę parę") and hasClickAction()).performScrollTo()
        pair.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    }

    private fun loadTwoTenses() = runBlocking {
        db.loadStarterDeck()
        db.import(IMPERFECT_PACK)
    }

    private fun mistake(formId: String, typed: String) = runBlocking {
        val reviews = RoomReviewRepository(db.database, TestDatabase.clock) { ZoneOffset.UTC }
        val session = (sessions.startSniper(listOf(formId), AnswerMethod.TYPED) as StartResult.Started).session
        reviews.grade(checkNotNull(session.current).key, Answer.Typed(typed))
        sessions.close(session.id)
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
            ConfusionViewModel(progress, sessions, SavedStateHandle())
        }
        val state by model.state.collectAsStateWithLifecycle()
        LaunchedEffect(state.start) {
            if (state.start == SniperStart.OPENED) {
                model.settle()
                opened++
            }
        }
        ConfusionScreen(
            state,
            ConfusionActions(
                onPeriod = model::choosePeriod, onPractise = model::practise, onResume = { resumed++ }, onSettled = model::settle,
            ),
        )
    }

    private fun tap(text: String) {
        val button = hasText(text) and hasClickAction()
        compose.waitUntilExactlyOneExists(button, TIMEOUT)
        compose.onNode(button).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun waitFor(text: String, isPart: Boolean = false) =
        compose.waitUntilExactlyOneExists(hasText(text, substring = isPart), TIMEOUT)

    /** A plain variable does not make the test wait for the work that the screen still has to do. */
    private fun waitForCall(isDone: () -> Boolean) = compose.waitUntil(TIMEOUT) {
        compose.waitForIdle()
        isDone()
    }

    private fun waitUntilGone(text: String) = compose.waitUntilDoesNotExist(hasText(text), TIMEOUT)

    private companion object {
        const val TIMEOUT = 10_000L

        /** Two forms spelled alike, for a verb of the starter deck. */
        val IMPERFECT_PACK = """
            {
              "schemaVersion": 1, "packId": "imperfect-01", "titlePl": "Imperfecto", "locale": "es-ES", "source": "test",
              "verbs": [], "exercises": [],
              "forms": [
                {"id": "hablar.impf.1sg", "verbId": "hablar", "category": "ind.impf", "person": "1sg", "answers": ["hablaba"]},
                {"id": "hablar.impf.3sg", "verbId": "hablar", "category": "ind.impf", "person": "3sg", "answers": ["hablaba"]}
              ]
            }
        """.trimIndent()
    }
}
