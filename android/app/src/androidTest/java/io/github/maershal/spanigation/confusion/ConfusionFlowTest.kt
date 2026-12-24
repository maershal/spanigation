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
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onFirst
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
import io.github.maershal.spanigation.data.grammar.AssetGrammarRepository
import io.github.maershal.spanigation.data.learning.RoomProgressRepository
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.grammar.GrammarLinks
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.ui.confusion.ConfusionActions
import io.github.maershal.spanigation.ui.confusion.ConfusionScreen
import io.github.maershal.spanigation.ui.confusion.ConfusionViewModel
import io.github.maershal.spanigation.ui.confusion.SniperStart
import io.github.maershal.spanigation.ui.grammar.GuideLinks
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real screen, view model and repositories on three tenses of the library. */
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
    private val guides = mutableListOf<String>()
    private val links by lazy {
        val repository = AssetGrammarRepository(
            list = { db.context.assets.list(AssetGrammarRepository.FOLDER).orEmpty().toList() },
            open = { db.appAsset("${AssetGrammarRepository.FOLDER}/$it") },
        )
        GrammarLinks(runBlocking { repository.guides() })
    }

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
        loadTenses()
        mistake("hablar.pret.3sg", "hablé")
        mistake("hablar.pret.1sg", "hablaba")
        show()
        waitFor(cell(PRETERITE, IMPERFECT, "1"))
        waitFor("$IMPERFECT zamiast $PRETERITE")
        waitFor("hablar · yo. Podano: hablaba, oczekiwano: hablé")
        waitFor("Ćwicz tę parę · 2 karty")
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
        loadTenses()
        mistake("hablar.pret.3sg", "hablé")
        runBlocking { db.repository.setInPractice(PracticeTarget.VERB, "hablar", false) }
        show()
        waitFor("Mylone pary są wyłączone z ćwiczeń", isPart = true)
        compose.onNodeWithText("Runda snajperska", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Czasy").assertDoesNotExist()
        tap("Ćwicz tę parę")
        waitForCall { opened == 1 }
        assertEquals(2, runBlocking { sessions.resume(ItemKind.FORM) }?.questions?.size)
    }

    @Test
    fun anotherCellShowsItsFormsRoundAndGuide() {
        loadTenses()
        repeat(2) { mistake("hablar.pret.1sg", "hablaba") }
        mistake("hablar.pret.3sg", "hablo")
        show()
        waitFor(cell(PRETERITE, IMPERFECT, "2"))
        compose.onNode(hasText(cell(PRETERITE, IMPERFECT, "2")) and hasClickAction()).assertIsSelected()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        tap("Kiedy który? Otwórz przewodnik")
        assertEquals(listOf("indefinido-vs-imperfecto"), guides)

        tap(cell(PRETERITE, PRESENT, "1"))
        waitFor("$PRESENT zamiast $PRETERITE")
        waitUntilGone("$IMPERFECT zamiast $PRETERITE")
        waitFor("hablar · él / ella / usted. Podano: hablo, oczekiwano: habló")
        compose.onNodeWithText("Kiedy który? Otwórz przewodnik").assertDoesNotExist()
        tap("Ćwicz tę parę · 2 karty")
        waitForCall { opened == 1 }
        val round = checkNotNull(runBlocking { sessions.resume(ItemKind.FORM) })
        assertEquals(setOf("hablar.pret.3sg", "hablar.pres.1sg"), round.questions.map { it.item.id }.toSet())
    }

    @Test
    fun switchedOffTensesAreAskedFromTheirCell() {
        loadTenses()
        mistake("hablar.pret.1sg", "hablaba")
        runBlocking { db.repository.setInPractice(PracticeTarget.VERB, "hablar", false) }
        show()
        waitFor("Mylone pary są wyłączone z ćwiczeń", isPart = true)
        tap("Ćwicz tę parę · 2 karty")
        waitForCall { opened == 1 }
    }

    @Test
    fun withdrawnTensesHaveNoButton() {
        loadTenses()
        mistake("hablar.pret.1sg", "hablaba")
        db.execute("UPDATE forms SET active = 0 WHERE id = 'hablar.pret.1sg'")
        show()
        waitFor("$IMPERFECT zamiast $PRETERITE")
        compose.onNodeWithText("Ćwicz tę parę", substring = true).assertDoesNotExist()
    }

    @Test
    fun withdrawnFormHasNoButton() {
        loadTenses()
        mistake("hablar.pret.3sg", "hablé")
        db.execute("UPDATE forms SET active = 0 WHERE id = 'hablar.pret.1sg'")
        show()
        waitFor("Podano: hablé", isPart = true)
        compose.onNodeWithText("Ćwicz tę parę").assertDoesNotExist()
        compose.onNodeWithText("Runda snajperska", substring = true).assertDoesNotExist()
    }

    @Test
    fun olderGradesAreShownAsHistoryAndThePeriodCanBeChanged() {
        loadTenses()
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
    fun everythingIsReachableWithLargeTextOnASmallScreen() = checkSmallScreen(isDark = true)

    @Test
    fun everythingIsReachableInTheLightThemeToo() = checkSmallScreen(isDark = false)

    private fun checkSmallScreen(isDark: Boolean) {
        loadTenses()
        mistake("hablar.pret.3sg", "hablo")
        mistake("hablar.pret.1sg", "hablaba")
        mistake("hablar.pret.3sg", "hablé")
        db.execute("UPDATE attempts SET matchedFormIds = NULL WHERE seq = 3")
        show(isSmall = true, isDark = isDark)
        for (text in listOf("Czasy", "Osoby", "Konkretne pary form", "Najczęściej mylone formy (historia)")) {
            waitFor(text)
            compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        }
        // A list takes the place of the grid, with the details right under the chosen pair.
        for (row in listOf(cell(PRETERITE, IMPERFECT, "1"), cell(PRETERITE, PRESENT, "1"))) {
            tap(row)
            compose.onNode(hasText(row) and hasClickAction()).assertIsSelected().assertHeightIsAtLeast(48.dp)
            compose.onNodeWithText("Ćwicz tę parę · 2 karty").performScrollTo().assertIsDisplayed()
        }
        val pair = compose.onAllNodes(hasText("Ćwicz tę parę") and hasClickAction()).onFirst().performScrollTo()
        pair.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    }

    private fun loadTenses() = runBlocking {
        db.loadStarterDeck()
        db.import(IMPERFECT_PACK)
    }

    private fun mistake(formId: String, typed: String) = runBlocking {
        val reviews = RoomReviewRepository(db.database, TestDatabase.clock) { ZoneOffset.UTC }
        val session = (sessions.startSniper(listOf(formId), AnswerMethod.TYPED) as StartResult.Started).session
        reviews.grade(checkNotNull(session.current).key, Answer.Typed(typed))
        sessions.close(session.id)
    }

    private fun show(isSmall: Boolean = false, isDark: Boolean = false) = compose.setContent {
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
            guides = GuideLinks(links) { guides += it },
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
        val PRETERITE = VerbCategory.PRETERITE.nameEs
        val IMPERFECT = VerbCategory.IMPERFECT.nameEs
        val PRESENT = VerbCategory.PRESENT.nameEs

        fun cell(expected: String, typed: String, count: String) = "Oczekiwano: $expected, podano: $typed, pomyłki: $count"

        /** Two forms spelled alike and a present, for a verb of the starter deck. */
        val IMPERFECT_PACK = """
            {
              "schemaVersion": 1, "packId": "imperfect-01", "titlePl": "Imperfecto", "locale": "es-ES", "source": "test",
              "verbs": [], "exercises": [],
              "forms": [
                {"id": "hablar.impf.1sg", "verbId": "hablar", "category": "ind.impf", "person": "1sg", "answers": ["hablaba"]},
                {"id": "hablar.impf.3sg", "verbId": "hablar", "category": "ind.impf", "person": "3sg", "answers": ["hablaba"]},
                {"id": "hablar.pres.1sg", "verbId": "hablar", "category": "ind.pres", "person": "1sg", "answers": ["hablo"]}
              ]
            }
        """.trimIndent()
    }
}
