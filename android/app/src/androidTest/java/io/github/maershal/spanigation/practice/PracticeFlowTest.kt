package io.github.maershal.spanigation.practice

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.db.MIXED_PACK
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.AppInfo
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.SessionQuestion
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.settings.Settings
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.domain.settings.ThemeChoice
import io.github.maershal.spanigation.ui.home.HomeActions
import io.github.maershal.spanigation.ui.home.HomeScreen
import io.github.maershal.spanigation.ui.home.HomeViewModel
import io.github.maershal.spanigation.ui.practice.PracticeScreen
import io.github.maershal.spanigation.ui.practice.PracticeViewModel
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The real screens, view models and repositories on a real database file. With seed 7 the starter deck gives
 * *conseguir · yo*, *aprender · él*, *hacer · yo* and seven more cards.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class PracticeFlowTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private class Owner : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    private class MemorySettings : SettingsRepository {
        override val settings = MutableStateFlow(Settings())
        override suspend fun setTheme(theme: ThemeChoice) = settings.update { it.copy(theme = theme) }
        override suspend fun setAnswerMethod(method: AnswerMethod) = settings.update { it.copy(answerMethod = method) }
    }

    private val settings = MemorySettings()
    private val storage = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var owner by mutableStateOf<Owner?>(null)

    private val sessions
        get() = RoomSessionRepository(db.database, db.repository, TestDatabase.clock, { ZoneId.of("UTC") }) { 7 }
    private val reviews get() = RoomReviewRepository(db.database, TestDatabase.clock) { ZoneId.of("UTC") }

    // Self-assessment

    @Test
    fun tenMixedCardsGiveExactlyTenAttempts() {
        openRound()
        for (number in 1..10) {
            waitFor("Karta $number z 10")
            waitFor("Oceniono: ${number - 1}")
            val answer = question().answers.first()
            assertFalse("The answer must not be readable yet", allTexts().any { answer in it })
            compose.onNode(hasSetTextAction()).assertDoesNotExist()

            tap(REVEAL)
            waitFor("Umiem")
            assertTrue(allTexts().any { answer in it })
            assertEquals("Revealing is not a grade", number - 1L, attempts())
            compose.onNodeWithText("Wpisuję").assertIsNotEnabled()
            tap(if (number == 3) "Powtórz" else "Umiem")
        }
        waitFor("Koniec sesji")
        waitFor("Samodzielnie poprawne: 9 z 10")
        assertEquals(10, attempts())
        waitFor("hacer · yo · Pretérito perfecto simple (indefinido)")

        tap("Powtórz błędy · 1 forma")
        waitFor("Karta 1 z 1")
        waitFor("Powtórka trudnych form")
        assertEquals("hacer.pret.1sg" to "yo", question().let { it.item.id to it.pronoun })
        tap(REVEAL)
        tap("Umiem")
        waitFor("Samodzielnie poprawne: 1 z 1")
        waitFor("Brak błędów do powtórki")
        assertEquals(11, attempts())

        tap("Nowa runda")
        waitFor("Karta 1 z 10")
        waitFor("Oceniono: 0")
    }

    @Test
    fun doubleTapsNeitherRevealNorGradeTheNextThing() {
        openRound()
        waitFor(REVEAL)
        pause()
        compose.onNodeWithText(REVEAL).performTouchInput { doubleClick() }
        waitFor("Umiem")
        assertEquals("The second tap landed on the rating buttons", 0, attempts())

        pause()
        compose.onNodeWithText("Umiem").performTouchInput { doubleClick() }
        waitFor("Karta 2 z 10")
        waitFor(REVEAL)
        assertEquals(1, attempts())
        assertEquals("QUESTION", question().phase.name)
    }

    @Test
    fun revealedCardSurvivesRestartUngraded() {
        openRound()
        tap(REVEAL)
        waitFor("conseguí")
        restart()
        waitFor("conseguí")
        waitFor("Oceniono: 0")
        assertEquals(0, attempts())
        tap("Umiem")
        waitFor("Karta 2 z 10")
        assertEquals(1, attempts())
    }

    // Typing

    @Test
    fun typedAnswersAreCheckedOnceAndExplained() {
        openRound(AnswerMethod.TYPED)
        waitFor("Wpisz formę bez yo")
        tap("Sprawdź")
        waitFor(BLANK)
        type("   ")
        waitUntilGone(BLANK)
        field().performImeAction()
        waitFor(BLANK)
        assertEquals("A blank text is not an answer", 0, attempts())

        // An accent mistake, sent with Enter.
        type("consegui")
        pause()
        field().performImeAction()
        waitFor("Sprawdź akcent")
        waitFor("consegui → conseguí")
        waitFor("Oceniono: 1")
        compose.onNodeWithText("W myślach").assertIsNotEnabled()
        restart()
        waitFor("consegui → conseguí")
        assertEquals(1, attempts())
        tap("Dalej")

        // Another form of the same verb.
        waitFor("Karta 2 z 10")
        type("aprendiste")
        tap("Sprawdź")
        waitFor("aprendiste to: tú · Pretérito perfecto simple (indefinido).")
        tap("Dalej")

        waitFor("Karta 3 z 10")
        type("hi ce")
        tap("Sprawdź")
        waitFor("Twoja odpowiedź: hi ce")
        waitFor("Zbędna spacja.")
        tap("Dalej")

        waitFor("Karta 4 z 10")
        tap("Nie wiem")
        waitFor("compramos")
        assertEquals(4, attempts())
        tap("Dalej")

        // Finish with correct answers, the last one by a double tap.
        for (number in 5..10) {
            waitFor("Karta $number z 10")
            type("  ${question().answers.first().uppercase()} ")
            pause()
            compose.onNodeWithText("Sprawdź").performScrollTo().performTouchInput { doubleClick() }
            waitFor("Dobrze!")
            assertEquals(number.toLong(), attempts())
            tap(if (number == 10) "Podsumowanie" else "Dalej")
        }
        waitFor("Samodzielnie poprawne: 6 z 10")
        waitFor("Odpowiedzi wpisane")
        compose.onNodeWithText("Samoocena").assertDoesNotExist()
        waitFor("Powtórz błędy · 4 formy")
    }

    @Test
    fun draftAndCursorSurviveSwitchingAndRestart() {
        openRound()
        tap("Wpisuję")
        waitFor("Wpisz formę bez yo")
        field().performTextInput("cosegu")
        compose.waitForIdle()
        field().performTextInputSelection(TextRange(2))
        tapKey("ñ")
        waitForField("coñsegu")
        tapKey("í")
        waitForField("coñísegu")

        tap("W myślach")
        waitFor(REVEAL)
        tap("Wpisuję")
        waitForField("coñísegu")
        assertEquals("The choice is remembered", AnswerMethod.TYPED, settings.settings.value.answerMethod)

        restart()
        waitForField("coñísegu")
        compose.onNodeWithText("✓ Wpisuję").assertIsSelected()
        tapKey("á")
        waitForField("coñíásegu")
        assertEquals(0, attempts())
    }

    @Test
    fun failedSaveKeepsTheCardAndRetryGradesOnce() {
        openRound(AnswerMethod.TYPED)
        waitFor("Wpisz formę bez yo")
        type("conseguí")
        db.execute("CREATE TRIGGER fail_grade BEFORE INSERT ON attempts BEGIN SELECT RAISE(ABORT, 'test'); END")
        tap("Sprawdź")
        waitFor(RETRY)
        waitFor("Oceniono: 0")
        waitForField("conseguí")
        tap(RETRY)
        waitFor(RETRY)
        assertEquals(0, attempts())

        db.execute("DROP TRIGGER fail_grade")
        tap(RETRY)
        waitFor("Dobrze!")
        waitUntilGone(RETRY)
        assertEquals(1, attempts())
        assertEquals(1, db.long("SELECT COUNT(*) FROM review_states"))
    }

    @Test
    fun helpIsCountedOnceAndNotAsIndependent() {
        openRound()
        waitFor(REVEAL)
        // The book that sets this flag comes with stage 07.
        db.execute("UPDATE session_occurrences SET helped = 1 WHERE position = 0")
        for (number in 1..10) {
            waitFor("Karta $number z 10")
            tap(REVEAL)
            tap("Umiem")
        }
        waitFor("Samodzielnie poprawne: 9 z 10")
        compose.onNode(hasText("Z pomocą") and hasText("1")).assertExists()
        assertEquals(1, allTexts().count { it.startsWith("conseguir · ") })
        waitFor("Powtórz błędy · 1 forma")
    }

    // Today

    @Test
    fun emptyAndExhaustedPoolsOfferNoRound() {
        showHome()
        waitFor("Brak materiałów do ćwiczeń.")
        compose.onNodeWithText("Ćwicz").assertDoesNotExist()

        runBlocking { db.loadStarterDeck() }
        waitFor("Ćwicz")
        db.execute("UPDATE verbs SET active = 0 WHERE id NOT IN ('hacer')")
        db.execute("UPDATE forms SET active = 0 WHERE person NOT IN ('1sg', '2sg', '2pl')")
        // Raw SQL bypasses Room, so it has to be told that tables have changed.
        db.database.invalidationTracker.refreshAsync()
        waitFor("Ćwicz 3")
        waitFor("3 karty · Różne czasowniki i osoby")
        tap("Ćwicz 3")
        waitFor("Wznów · karta 1/3")

        show(AnswerMethod.IN_MIND)
        repeat(3) {
            waitFor("Karta ${it + 1} z 3")
            tap(REVEAL)
            tap("Umiem")
        }
        waitFor("Na dziś wszystko. Najbliższa powtórka: 21 grudnia.")
        compose.onNodeWithText("Nowa runda").assertDoesNotExist()
    }

    @Test
    fun openRoundIsResumedOrEnded() {
        openRound()
        tap(REVEAL)
        tap("Powtórz")
        waitFor("Karta 2 z 10")
        showHome()
        waitFor("Wznów · karta 2/10")
        compose.onNodeWithText("Ćwicz").assertDoesNotExist()
        tap("Zakończ rundę")
        waitFor("Ćwicz")
        waitFor("Powtórz błędy · 1 forma")
        assertEquals("Grades are kept", 1, attempts())
    }

    // Layout

    /** The keyboard of the device opens as well and takes its part of this height. */
    @Test
    fun everythingIsReachableOnSmallScreenWithLargeText() {
        forcedSize = DpSize(320.dp, 560.dp)
        openRound(AnswerMethod.TYPED)
        waitFor("Wpisz formę bez yo")
        field().performScrollTo().assertIsDisplayed()
        for (key in "áéíóúüñ") {
            compose.onNodeWithText("$key").performScrollTo().assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
        for (button in listOf("Sprawdź", "Nie wiem", "W myślach")) {
            compose.onNodeWithText(button).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        tap("W myślach")
        tap(REVEAL)
        for (button in listOf("Powtórz", "Umiem")) {
            compose.onNodeWithText(button).performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(56.dp)
        }
    }

    @Test
    fun nonFiniteFormsHaveNoPronounAndVariantsAreShown() {
        runBlocking { db.import(MIXED_PACK) }
        show(AnswerMethod.TYPED)
        var seen = 0
        for (number in 1..6) {
            waitFor("Karta $number z 6")
            when (question().item.id) {
                "oir.nf.ger.none" -> {
                    waitFor("Wpisz formę")
                    waitFor("Gerundio")
                    seen++
                }
                "levantarse.pres.2pl" -> {
                    waitFor("Zachowaj me, te, se, nos, os, jeśli należą do odpowiedzi.")
                    seen++
                }
            }
            val hasVariants = question().answers.size > 1
            tap("Nie wiem")
            if (hasVariants) {
                waitFor("Poprawne też: fuese")
                seen++
            }
            tap(if (number == 6) "Podsumowanie" else "Dalej")
        }
        assertEquals(3, seen)
    }

    // Harness

    private var isHome by mutableStateOf(false)
    private var forcedSize: DpSize? = null
    private var hasContent = false

    private fun openRound(method: AnswerMethod = AnswerMethod.IN_MIND) {
        runBlocking { db.loadStarterDeck() }
        show(method)
        waitFor("Karta 1 z 10")
    }

    /** Shows the open practice round, or a new one. */
    private fun show(method: AnswerMethod) {
        settings.settings.update { it.copy(answerMethod = method) }
        val result = runBlocking { sessions.start(SessionRequest(ItemKind.FORM, answerMethod = method)) }
        assertFalse(result is StartResult.NothingToAsk)
        display(home = false)
    }

    private fun showHome() = display(home = true)

    private fun display(home: Boolean) {
        leaveScreen()
        isHome = home
        owner = Owner()
        if (hasContent) return
        hasContent = true
        compose.setContent {
            val current = owner ?: return@setContent
            val size = forcedSize
            CompositionLocalProvider(LocalViewModelStoreOwner provides current) {
                if (size == null) {
                    Screen()
                } else {
                    DeviceConfigurationOverride(
                        DeviceConfigurationOverride.ForcedSize(size) then DeviceConfigurationOverride.FontScale(2f),
                    ) { Screen() }
                }
            }
        }
    }

    @Composable
    private fun Screen() = SpanigationTheme(darkTheme = false) {
        if (isHome) {
            val model = viewModel {
                val deck = MutableStateFlow<StarterDeckState>(StarterDeckState.Ready(loadedNow = false))
                HomeViewModel(AppInfo("test", isTrialBuild = true), db.repository, deck, sessions, settings)
            }
            val state by model.state.collectAsStateWithLifecycle()
            HomeScreen(state, HomeActions(onStart = model::start, onEndRound = model::endRound))
        } else {
            val model = viewModel { PracticeViewModel(sessions, reviews, db.repository, settings, storage) }
            val state by model.state.collectAsStateWithLifecycle()
            PracticeScreen(state, model, onBack = {})
        }
    }

    /** What is left after the process has been killed: only the database file. */
    private fun restart() {
        leaveScreen()
        db.reopen()
        owner = Owner()
    }

    private fun leaveScreen() {
        compose.waitForIdle()
        val old = owner ?: return
        owner = null
        compose.waitForIdle()
        compose.runOnUiThread { old.viewModelStore.clear() }
        runBlocking { storage.coroutineContext.job.children.forEach { it.join() } }
    }

    private fun question(): SessionQuestion =
        checkNotNull(runBlocking { sessions.resume(ItemKind.FORM) }?.current)

    private fun attempts(): Long = db.long("SELECT COUNT(*) FROM attempts")

    private fun field() = compose.onNode(hasSetTextAction())

    private fun type(text: String) {
        field().performTextReplacement(text)
        compose.waitForIdle()
    }

    private fun tap(text: String) {
        waitFor(text)
        pause()
        compose.onNodeWithText(text).performScrollTo().performClick()
    }

    private fun tapKey(key: String) {
        compose.onNodeWithText(key).performScrollTo().performClick()
    }

    /** A person needs longer than a double tap to react to a new screen, and the app relies on it. */
    private fun pause() = Thread.sleep(350)

    private fun waitFor(text: String) = compose.waitUntilExactlyOneExists(hasText(text), TIMEOUT)

    private fun waitForField(text: String) =
        compose.waitUntilExactlyOneExists(hasSetTextAction() and hasText(text), TIMEOUT)

    private fun waitUntilGone(text: String) = compose.waitUntilDoesNotExist(hasText(text), TIMEOUT)

    /** Every text and description that an accessibility service could read, from the unmerged tree. */
    private fun allTexts(): List<String> {
        fun collect(node: SemanticsNode): List<String> =
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                listOfNotNull(node.config.getOrNull(SemanticsProperties.EditableText)?.text) +
                node.children.flatMap { collect(it) }
        return collect(compose.onNode(isRoot(), useUnmergedTree = true).fetchSemanticsNode())
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val REVEAL = "Stuknij, aby pokazać odpowiedź"
        const val BLANK = "Wpisz formę albo wybierz „Nie wiem”."
        const val RETRY = "Spróbuj ponownie"
    }
}
