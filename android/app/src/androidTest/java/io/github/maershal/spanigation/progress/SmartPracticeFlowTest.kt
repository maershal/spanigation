package io.github.maershal.spanigation.progress

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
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
import io.github.maershal.spanigation.MemorySettings
import io.github.maershal.spanigation.data.learning.RoomProgressRepository
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.db.MovableClock
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.Session
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.ui.library.FocusStart
import io.github.maershal.spanigation.ui.progress.ProgressActions
import io.github.maershal.spanigation.ui.progress.ProgressScreen
import io.github.maershal.spanigation.ui.progress.ProgressViewModel
import io.github.maershal.spanigation.ui.progress.SmartPracticeActions
import io.github.maershal.spanigation.ui.progress.SmartPracticeScreen
import io.github.maershal.spanigation.ui.progress.SmartPracticeViewModel
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real screen, view model and repositories on the starter deck and a few forms of the present. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SmartPracticeFlowTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val clock = MovableClock("2026-12-20T10:00", ZoneOffset.UTC)
    private val settings = MemorySettings()
    private val sessions by lazy { RoomSessionRepository(db.database, db.repository, clock, { ZoneOffset.UTC }) { 7 } }
    private val progress by lazy { RoomProgressRepository(db.database, clock, { ZoneOffset.UTC }) }
    private var started = 0

    @Before
    fun addContent() = runBlocking {
        db.loadStarterDeck()
        db.import(PRESENT_PACK)
        Unit
    }

    @Test
    fun withoutMistakesAndFadingTensesThereIsNoButtonForThem() {
        show()
        waitFor("Brak zaległych błędów — dobra robota.")
        waitFor("Żaden ćwiczony czas nie wymaga odświeżenia.")
        for (text in listOf("Ćwicz teraz", "Odśwież wszystkie wygasające", "Top 100 czasowników", "o → ue", "-car / -gar / -zar")) {
            compose.onNodeWithText(text).assertDoesNotExist()
        }
        // The only pattern of the few forms.
        waitFor("e → ie")
    }

    @Test
    fun mistakesAreCountedInThreePartsAndPractised() {
        answer("hablar.pret.1sg", false)
        answer("hacer.pret.1sg", false)
        answer("hacer.pret.1sg", true)
        // Missed, corrected, and remembered once more on its day.
        answer("salir.pret.1sg", false)
        answer("salir.pret.1sg", true)
        clock.moveTo("2026-12-21T10:00")
        answer("salir.pret.1sg", true)
        show()
        waitFor("1 do wyczyszczenia · 2 wyczyszczone w 7 dni")
        val bar = compose.onNode(hasContentDescription("Do poprawy: 1, świeżo poprawione: 1, utrwalone: 1"))
        bar.performScrollTo().assertIsDisplayed()
        tap("Ćwicz teraz")
        waitForStart(1)
        assertEquals(listOf("hablar.pret.1sg"), openRound().questions.map { it.item.id })
        assertTrue(openRound().correctionsOnly)

        // The row of the tense asks for another round, although its form is the same.
        compose.onNode(hasText(PRETERITE) and hasText("Do poprawy: 1") and hasClickAction()).performScrollTo().performClick()
        waitFor("Zakończyć otwartą rundę?")
        compose.onNodeWithText("Zakończ i ćwicz").performClick()
        waitForStart(2)
        assertEquals(setOf(VerbCategory.PRETERITE), openRound().filter.forms.categories)
    }

    @Test
    fun tenseLeftForAWeekIsPractisedAlone() {
        answer("hablar.pret.1sg", true)
        clock.moveTo("2026-12-28T10:00")
        show()
        waitFor("Ostatnio: 8 dni temu · zaległe: 1")
        compose.onNodeWithText("Odśwież wszystkie wygasające").assertDoesNotExist()
        compose.onNode(hasText("Ostatnio: 8 dni temu · zaległe: 1") and hasClickAction()).performScrollTo().performClick()
        waitForStart(1)
        assertTrue(openRound().questions.all { ".pret." in it.item.id })
    }

    @Test
    fun allFadingTensesMakeOneRound() {
        answer("hablar.pret.1sg", true)
        answer("querer.pres.1sg", true)
        clock.moveTo("2026-12-28T10:00")
        show()
        tap("Odśwież wszystkie wygasające")
        waitForStart(1)
        assertEquals(setOf(VerbCategory.PRESENT, VerbCategory.PRETERITE), openRound().filter.forms.categories)
    }

    @Test
    fun patternOpenedFromTheProgressAsksOnlyForItsForms() {
        answer("hablar.pret.1sg", true)
        show(fromProgress = true)
        tap("Otwórz mądre powtórki")
        waitFor("Czasowniki: 2 · formy: 2")
        tap("e → ie")
        waitForStart(1)
        assertEquals(setOf("querer.pres.1sg", "pensar.pres.1sg"), openRound().questions.map { it.item.id }.toSet())
        assertFalse(openRound().filter.isSniper)
    }

    @Test
    fun switchedOffFormsAreInNoPattern() {
        runBlocking {
            db.repository.setInPractice(PracticeTarget.VERB, "querer", false)
            db.repository.setInPractice(PracticeTarget.FORM, "pensar.pres.1sg", false)
        }
        show()
        waitFor("Brak zaległych błędów — dobra robota.")
        waitFor("+g")
        compose.onNodeWithText("e → ie").assertDoesNotExist()
    }

    @Test
    fun everythingIsReachableWithLargeTextOnASmallScreen() {
        answer("hablar.pret.1sg", false)
        show(isSmall = true)
        for (title in listOf("Popraw błędy", "Odśwież wygasające", "Dopracuj wzorce")) {
            waitFor(title)
            compose.onNodeWithText(title).performScrollTo().assertIsDisplayed()
        }
        waitFor("e → ie")
        for (button in listOf("Ćwicz teraz", "e → ie", "+g")) {
            compose.onNode(hasText(button) and hasClickAction()).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
    }

    private fun answer(formId: String, knewIt: Boolean) = runBlocking {
        val reviews = RoomReviewRepository(db.database, clock) { ZoneOffset.UTC }
        val session = (sessions.startSniper(listOf(formId), AnswerMethod.IN_MIND) as StartResult.Started).session
        val question = checkNotNull(session.current).key
        sessions.reveal(question)
        reviews.grade(question, Answer.SelfAssessed(knewIt))
        sessions.close(session.id)
        Unit
    }

    private fun openRound(): Session = checkNotNull(runBlocking { sessions.resume(ItemKind.FORM) })

    private fun show(isSmall: Boolean = false, fromProgress: Boolean = false) = compose.setContent {
        SpanigationTheme(darkTheme = isSmall) {
            if (isSmall) {
                DeviceConfigurationOverride(
                    DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(2f),
                ) { Smart() }
            } else if (fromProgress && !isSmartOpen) {
                val model = viewModel { ProgressViewModel(progress, sessions, settings, SavedStateHandle()) }
                val state by model.state.collectAsStateWithLifecycle()
                ProgressScreen(state, ProgressActions(onSmart = { isSmartOpen = true }))
            } else {
                Smart()
            }
        }
    }

    private var isSmartOpen by mutableStateOf(false)

    @Composable
    private fun Smart() {
        val model = viewModel { SmartPracticeViewModel(progress, db.repository, sessions, settings) }
        val state by model.state.collectAsStateWithLifecycle()
        LaunchedEffect(state.start.state) {
            if (state.start.state == FocusStart.Opened) {
                model.settle()
                started++
            }
        }
        SmartPracticeScreen(
            state,
            SmartPracticeActions(onPractise = model::practise, onReplaceRound = model::replaceOpenRound, onSettled = model::settle),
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
        const val TIMEOUT = 10_000L
        val PRETERITE = VerbCategory.PRETERITE.nameEs

        /** Two verbs with one pattern and a third with another. */
        val PRESENT_PACK = """
            {
              "schemaVersion": 1, "packId": "present-01", "titlePl": "Presente", "locale": "es-ES", "source": "test",
              "verbs": [
                {"id": "querer", "lemma": "querer", "pl": "chcieć"}, {"id": "pensar", "lemma": "pensar", "pl": "myśleć"},
                {"id": "poner", "lemma": "poner", "pl": "kłaść"}
              ],
              "exercises": [],
              "forms": [
                {"id": "querer.pres.1sg", "verbId": "querer", "category": "ind.pres", "person": "1sg", "answers": ["quiero"]},
                {"id": "pensar.pres.1sg", "verbId": "pensar", "category": "ind.pres", "person": "1sg", "answers": ["pienso"]},
                {"id": "poner.pres.1sg", "verbId": "poner", "category": "ind.pres", "person": "1sg", "answers": ["pongo"]}
              ],
              "builds": [
                {"formId": "querer.pres.1sg", "answer": "quiero", "rulePl": "Test", "blocks": [
                  {"op": "keep", "text": "qu"}, {"op": "replace", "from": "e", "to": "ie"}, {"op": "keep", "text": "r"},
                  {"op": "remove", "text": "er"}, {"op": "add", "text": "o"}]},
                {"formId": "pensar.pres.1sg", "answer": "pienso", "rulePl": "Test", "blocks": [
                  {"op": "keep", "text": "p"}, {"op": "replace", "from": "e", "to": "ie"}, {"op": "keep", "text": "ns"},
                  {"op": "remove", "text": "ar"}, {"op": "add", "text": "o"}]},
                {"formId": "poner.pres.1sg", "answer": "pongo", "rulePl": "Test", "blocks": [
                  {"op": "keep", "text": "pon"}, {"op": "add", "text": "g"}, {"op": "remove", "text": "er"}, {"op": "add", "text": "o"}]}
              ]
            }
        """.trimIndent()
    }
}
