package io.github.maershal.spanigation.practice

import android.content.ClipData
import android.content.ClipboardManager
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.then
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.MemorySettings
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.data.content.JsonContentPackReader
import io.github.maershal.spanigation.data.learning.RoomProgressRepository
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.data.library.RoomChangeHistory
import io.github.maershal.spanigation.data.library.RoomPackImport
import io.github.maershal.spanigation.db.CountingLibrary
import io.github.maershal.spanigation.db.EXAMPLES_PACK
import io.github.maershal.spanigation.db.MIXED_PACK
import io.github.maershal.spanigation.db.MovableClock
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.AppInfo
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.DraftKeeper
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionQuestion
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.ApprovalResult
import io.github.maershal.spanigation.domain.library.ChangeKind
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.PracticeExclusions
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.library.UndoResult
import io.github.maershal.spanigation.domain.settings.AccentPolicy
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.settings.Settings
import io.github.maershal.spanigation.domain.settings.ThemeChoice
import io.github.maershal.spanigation.domain.speech.Heard
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.domain.speech.SpeechInput
import io.github.maershal.spanigation.domain.speech.SpeechSupport
import io.github.maershal.spanigation.ui.SpanishLocale
import io.github.maershal.spanigation.ui.home.HomeActions
import io.github.maershal.spanigation.ui.home.HomeScreen
import io.github.maershal.spanigation.ui.home.HomeViewModel
import io.github.maershal.spanigation.ui.library.VerbScreen
import io.github.maershal.spanigation.ui.library.VerbViewModel
import io.github.maershal.spanigation.ui.practice.ListeningWhileResumed
import io.github.maershal.spanigation.ui.practice.PracticeScreen
import io.github.maershal.spanigation.ui.practice.PracticeViewModel
import io.github.maershal.spanigation.ui.practice.SpeakingWhileResumed
import io.github.maershal.spanigation.ui.settings.SettingsActions
import io.github.maershal.spanigation.ui.settings.SettingsScreen
import io.github.maershal.spanigation.ui.settings.SettingsViewModel
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.ZoneId
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import kotlin.time.TimeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The real screens, view models and repositories on a real database file. [openRound] narrows its set to [FIRST_ROUND],
 * so that with seed 6931 the round is *conseguir · yo*, *aprender · él*, *hacer · yo*, *comprar · nosotros* and six more cards.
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

    /** Follows the contract of [Speaker] without any sound. Nothing it reads ever ends by itself. */
    private class FakeSpeaker : Speaker {
        override val isAvailable = MutableStateFlow(true)
        override val isSearching = MutableStateFlow(false)
        val heard = mutableListOf<String>()
        var reading: String? = null
        var searches = 0
        override fun prepare() { searches++ }
        override fun setRate(rate: Float) = Unit
        override fun toggle(text: String) {
            if (text == reading) return stop()
            heard += text
            reading = text
        }
        override fun stop() { reading = null }
    }

    /** Follows the contract of [SpeechInput] without a microphone. The test says what has been heard. */
    private class FakeSpeechInput : SpeechInput {
        override val support = MutableStateFlow(SpeechSupport.UNAVAILABLE)
        var onEnd: ((Heard) -> Unit)? = null
        var downloads = 0
        var releases = 0
        override fun warmUp() = Unit
        override fun prepare() = Unit
        override fun download() { downloads++ }
        override fun listen(onEnd: (Heard) -> Unit) { this.onEnd = onEnd }
        override fun finish() = end(Heard.Nothing)
        override fun cancel() { onEnd = null }
        override fun release() { onEnd = null; releases++ }
        fun end(heard: Heard) { onEnd.also { onEnd = null }?.invoke(heard) }
    }

    private class ScreenLifecycle : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    }

    private val speaker = FakeSpeaker()
    private val speech = FakeSpeechInput()
    private var isMicrophoneAllowed = true
    private val lifecycle = ScreenLifecycle()
    private val settings = MemorySettings()
    private val storage = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var beforeDraftWrite: suspend () -> Unit = {}
    private var drafts = newDraftKeeper()
    private var owner by mutableStateOf<Owner?>(null)

    private val time = MovableClock("2026-12-20T10:00", ZoneId.of("UTC"))
    private val timeSignals = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private val sessions
        get() = RoomSessionRepository(db.database, db.repository, time, { time.zone }, timeSignals) { 6931 }
    private val reviews get() = RoomReviewRepository(db.database, time) { time.zone }

    /** Takes the place of the plain repository under the practice screen. */
    private var library: LibraryRepository? = null

    private fun progress() = RoomProgressRepository(db.database, time, { time.zone }, timeSignals)

    private fun newDraftKeeper() = DraftKeeper(
        store = { question, draft ->
            beforeDraftWrite()
            sessions.saveDraft(question, draft)
        },
        scope = storage,
    )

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
            methodButton().assertIsNotEnabled()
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
    fun wholeCardIsTheOnlyRevealButtonAndKeepsItsPlace() {
        openRound()
        waitFor(REVEAL)
        // One button with everything a screen reader needs, and no solution.
        val card = compose.onNode(hasText(REVEAL) and hasClickAction())
        card.assert(hasText("yo")).assert(hasText("Indicativo · Pretérito indefinido"))
        assertFalse(allTexts().any { "conseguí" in it })
        val bottom = card.fetchSemanticsNode().boundsInRoot.bottom
        val hintGap = top("Najpierw odpowiedz w myślach lub na głos.") - bottom
        val person = top("yo", unmerged = true)
        val book = top("Książka")
        // The place of the rating buttons is kept, but a screen reader does not find them yet.
        for (button in listOf("Powtórz", "Umiem")) compose.onNodeWithText(button).assertDoesNotExist()

        pause()
        card.performTouchInput { click(Offset(width - 8f, height / 2f)) }
        waitFor("Umiem")
        waitUntilGone(REVEAL)
        assertEquals(person, top("yo", unmerged = true), 0.5f)
        assertEquals("The card has kept its height", bottom + hintGap, top("Czy Twoja odpowiedź była poprawna?"), 0.5f)
        assertEquals("Nothing below the card has moved", book, top("Książka"), 0.5f)
        for (button in listOf("Powtórz", "Umiem")) assertTrue("$button lies outside the card", top(button) > bottom)
        assertEquals(0, attempts())
    }

    /** Taps repeated in one place, slowly enough to be accepted, reach nothing that has come there since. */
    @Test
    fun tapsInTheOldPlaceDoNothing() {
        openRound()
        waitFor(REVEAL)
        val prompt = centre(REVEAL)
        pause()
        tapAt(prompt)
        waitFor("Umiem")
        pause()
        tapAt(prompt)
        settle()
        assertEquals("REVEALED", question().phase.name)
        assertEquals(0, attempts())

        val rating = centre("Umiem")
        tapAt(rating)
        waitFor("Karta 2 z 10")
        pause()
        tapAt(rating)
        settle()
        assertEquals("QUESTION", question().phase.name)
        assertEquals(1, attempts())
    }

    @Test
    fun lateCommandsForAnEarlierCardAreIgnored() {
        openRound()
        waitFor(REVEAL)
        val first = question().key
        tap(REVEAL)
        tap("Umiem")
        waitFor("Karta 2 z 10")
        val second = question()
        for (late in listOf<PracticeViewModel.() -> Unit>({ rate(first, false) }, { reveal(first) }, { next(first) }, { dontKnow(first) },
            { openBook(first) }, { setUnfolded(first, "conseguir.pret.3pl", true) }, { closeBook(first) })) {
            pause()
            compose.runOnUiThread { model.late() }
            settle()
        }
        assertEquals(second, question())
        assertEquals(1, attempts())
        assertEquals(0, db.long("SELECT COUNT(*) FROM attempts WHERE result <> (SELECT result FROM attempts LIMIT 1)"))
    }

    /** New buttons are visible at once, but accept a tap only after 300 ms. The same goes for leaving the book. */
    @Test
    fun visibleActionsAreAcceptedAfterTheTimeOfADoubleTap() {
        val clock = TestTimeSource()
        this.clock = clock
        openRound()
        waitFor(REVEAL)
        clock += 1.seconds
        tap(REVEAL)
        waitFor("Umiem")
        clock += 299.milliseconds
        tap("Umiem")
        settle()
        assertEquals(0, attempts())
        clock += 1.milliseconds
        tap("Umiem")
        waitFor("Karta 2 z 10")
        assertEquals(1, attempts())

        clock += 1.seconds
        tap("Książka")
        waitFor("Budowa formy")
        clock += 299.milliseconds
        Espresso.pressBack()
        settle()
        compose.onNodeWithText("Budowa formy").assertExists()
        clock += 1.milliseconds
        Espresso.pressBack()
        waitFor(REVEAL)

        // Typing is never held back.
        clock += 1.seconds
        switchMethod("Wpisuję")
        waitFor("Sprawdź")
        field().performTextInput("ab")
        waitForField("ab")
        tapKey("ñ")
        waitForField("abñ")
    }

    @Test
    fun cardFillsTheFreeHeightAndStaysCompactForTyping() {
        fontScale = 1f
        forcedSize = DpSize(411.dp, 800.dp)
        openRound()
        waitFor(REVEAL)
        val density = compose.density.density
        fun cardHeight() = compose.onNode(hasText(REVEAL) and hasClickAction()).fetchSemanticsNode().size.height / density
        assertTrue("Card of ${cardHeight()} dp", cardHeight() >= 240)
        val last = compose.onNodeWithText("Mieszane czasowniki i osoby").assertIsDisplayed()
        val root = compose.onNode(isRoot()).fetchSemanticsNode().size.height / density
        val end = last.fetchSemanticsNode().boundsInRoot.bottom / density
        assertTrue("Everything fits and little is left: $end of $root", end <= 800 && end >= 700)

        val person = top("yo", unmerged = true)
        tap(REVEAL)
        waitFor("Umiem")
        assertEquals(person, top("yo", unmerged = true), 0.5f)
        compose.onNodeWithText("Umiem").assertIsDisplayed()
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
        // The badge may be above the keyboard and out of sight.
        waitFor("Czas: Indicativo · Pretérito indefinido")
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
        waitFor("Poprawna forma: conseguí")
        waitFor("Twój wpis: consegui")
        waitFor("Oceniono: 1")
        methodButton().assert(hasText("Wpisuję")).assertIsNotEnabled()
        restart()
        waitFor("Poprawna forma: conseguí")
        waitFor("Twój wpis: consegui")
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
        waitFor("Twój wpis: hi ce")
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

    /** An identical answer is not repeated; one written differently is shown next to the model answer. */
    @Test
    fun typedTextIsShownOnlyWhenItLooksDifferent() {
        runBlocking { db.import(GAPS_PACK) }
        show(AnswerMethod.TYPED)
        for (number in 1..4) {
            waitFor("Karta $number z 4")
            val question = question()
            val different = when (question.item.id) {
                "ser.subj.impf.1sg" -> "fuese"
                "ir.pret.1sg" -> "FUI"
                else -> null
            }
            type(different ?: " ${question.answers.first()} ")
            tap("Sprawdź")
            waitFor("Dobrze!")
            repeat(2) { round ->
                waitFor(question.answers.first())
                assertEquals(listOfNotNull(different?.let { "Twój wpis: $it" }), typedTexts())
                if (round == 0) restart()
            }
            assertEquals(number.toLong(), attempts())
            tap(if (number == 4) "Podsumowanie" else "Dalej")
        }
    }

    @Test
    fun wrongAnswerIsShownNextToTheModelAnswer() {
        openRound(AnswerMethod.TYPED)
        waitFor("Wpisz formę bez yo")
        type("comi")
        tap("Sprawdź")
        waitFor("Do powtórki")
        waitFor("Twój wpis: comi")
        waitFor("conseguí")
        compose.onNodeWithText("Sprawdź akcent").assertDoesNotExist()
    }

    /** The same card twice: a missing accent is named as such, another word is not. Neither asks for a self-assessment. */
    @Test
    fun missingAccentAndAnotherWordAreToldApart() {
        runBlocking { db.loadStarterDeck() }
        db.execute("UPDATE forms SET active = 0 WHERE id <> 'trabajar.pret.1sg'")
        show(AnswerMethod.TYPED)
        waitFor("Karta 1 z 1")
        type("trabaje")
        tap("Sprawdź")
        waitFor("Sprawdź akcent")
        waitFor("Poprawna forma: trabajé")
        waitFor("Twój wpis: trabaje")
        compose.onNodeWithText("Umiem").assertDoesNotExist()
        restart()
        waitFor("Poprawna forma: trabajé")
        waitFor("Twój wpis: trabaje")
        assertEquals(1, attempts())
        tap("Podsumowanie")

        tap("Powtórz błędy · 1 forma")
        waitFor("Karta 1 z 1")
        type("comi")
        tap("Sprawdź")
        waitFor("Do powtórki")
        waitFor("Twój wpis: comi")
        waitFor("trabajé")
        compose.onNodeWithText("Sprawdź akcent").assertDoesNotExist()
        compose.onNodeWithText("Umiem").assertDoesNotExist()
        restart()
        waitFor("Twój wpis: comi")
        assertEquals(2, attempts())
    }

    @Test
    fun causeOfAMistakeIsShownAndLeavesNoTrace() {
        openRound(AnswerMethod.TYPED)
        waitFor("Karta 1 z 10")
        type("consegué")
        tap("Sprawdź")
        waitFor("Poprawna forma: conseguí")
        waitFor("Twój wpis: consegué")
        waitFor("To końcówka czasowników na -ar, a conseguir należy do grupy -ir.")
        assertFalse("Said once", allTexts().any { it.startsWith("Zamiast") })
        tap("Dalej")

        waitFor("Karta 2 z 10")
        type("aprendiste")
        tap("Sprawdź")
        waitFor("aprendiste to: tú · Pretérito perfecto simple (indefinido).")
        waitFor("Dobry czas, inna osoba.")
        tap("Dalej")
        waitFor("Karta 3 z 10")
        assertEquals(0, db.long("SELECT COUNT(*) FROM session_occurrences WHERE draftText <> ''"))
        assertFalse("No typed text is kept", db.dump().toString().contains("consegué"))
    }

    @Test
    fun stepsOpenTheBookWithoutBeingHelp() {
        openRound(AnswerMethod.TYPED)
        waitFor("Karta 1 z 10")
        compose.onNodeWithText(STEPS).assertDoesNotExist()
        type("xyz")
        tap("Sprawdź")
        waitFor("Do powtórki")
        tap(STEPS)
        tap("Wróć do karty")
        waitFor("Twój wpis: xyz")
        assertEquals(0, db.long("SELECT COUNT(*) FROM session_occurrences WHERE helped"))
        tap("Dalej")

        waitFor("Karta 2 z 10")
        type(question().answers.first())
        tap("Sprawdź")
        waitFor("Dobrze!")
        compose.onNodeWithText(STEPS).assertDoesNotExist()
    }

    /** As for *sea*, which nobody has explained: neither a dead button nor a guess about the stem. */
    @Test
    fun formWithoutAnExplanationHasNoSteps() {
        runBlocking { db.loadStarterDeck() }
        db.execute("UPDATE builds SET active = 0")
        show(AnswerMethod.TYPED)
        waitFor("Karta 1 z 10")
        type("xyz")
        tap("Sprawdź")
        waitFor("Do powtórki")
        waitFor("Twój wpis: xyz")
        compose.onNodeWithText(STEPS).assertDoesNotExist()
        tap("Książka")
        waitFor("Brak objaśnienia budowy")
    }

    @Test
    fun causeIsReachableOnSmallScreenWithLargeText() {
        forcedSize = DpSize(320.dp, 560.dp)
        openRound(AnswerMethod.TYPED)
        waitFor("Karta 1 z 10")
        type("consegui")
        tap("Sprawdź")
        waitFor("Sprawdź akcent")
        for (dark in listOf(false, true)) {
            darkTheme = dark
            for (text in listOf("Poprawna forma: conseguí", "Twój wpis: consegui", STEPS, "Dalej")) {
                compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
            }
            compose.onNodeWithText(STEPS).assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun keyboardIsAskedNotToSuggestWords() {
        openRound(AnswerMethod.TYPED)
        waitFor("Wpisz formę bez yo")
        compose.waitUntil(TIMEOUT) { keyboardRequest != null }
        val info = EditorInfo()
        compose.runOnUiThread { checkNotNull(keyboardRequest).createInputConnection(info) }
        assertTrue(info.inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0)
        assertEquals(0, info.inputType and InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        assertEquals(
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, info.inputType and InputType.TYPE_MASK_VARIATION,
        )
    }

    @Test
    fun draftAndCursorSurviveSwitchingAndRestart() {
        openRound()
        switchMethod("Wpisuję")
        waitFor("Wpisz formę bez yo")
        field().performTextInput("cosegu")
        compose.waitForIdle()
        field().performTextInputSelection(TextRange(2))
        tapKey("ñ")
        waitForField("coñsegu")
        tapVowel("o, postaw akcent: ó, litera 2 z 7")
        waitForField("cóñsegu")
        assertField("cóñsegu", TextRange(3))

        switchMethod("W myślach")
        waitFor(REVEAL)
        switchMethod("Wpisuję")
        waitForField("cóñsegu")
        assertEquals("The choice is remembered", AnswerMethod.TYPED, settings.settings.value.answerMethod)

        restart()
        waitForField("cóñsegu")
        methodButton().assert(hasText("Wpisuję")).assertIsEnabled()
        tapKey("ü")
        waitForField("cóñüsegu")
        assertEquals(0, attempts())
    }

    // The longest answers. The texts are made up and only their length matters.

    /** Typed, pasted and sent with Enter or the button: every answer a pack may hold can be given. */
    @Test
    fun everyAnswerAPackMayHoldCanBeGiven() {
        runBlocking { db.import(LONG_PACK) }
        show(AnswerMethod.TYPED)
        for (number in 1..4) {
            waitFor("Karta $number z 4")
            val answer = question().answers.first()
            if (number % 2 == 0) paste(answer) else type(answer)
            waitForField(answer)
            compose.onNodeWithText(TOO_LONG).assertDoesNotExist()
            pause()
            if (number % 2 == 0) {
                field().performImeAction()
            } else {
                compose.onNodeWithText("Sprawdź").performScrollTo().performTouchInput { doubleClick() }
            }
            waitFor("Dobrze!")
            assertEquals("Graded once", number.toLong(), attempts())
            tap(if (number == 4) "Podsumowanie" else "Dalej")
            waitUntilGone("Dobrze!")
            assertEquals("No text stays behind", 0, db.long("SELECT COUNT(*) FROM session_occurrences WHERE draftText <> ''"))
        }
        waitFor("Samodzielnie poprawne: 4 z 4")
    }

    @Test
    fun textOverTheLimitIsRefusedWholeWithANotice() {
        openRound(AnswerMethod.TYPED)
        waitFor("Wpisz formę bez yo")
        val almost = "a".repeat(119)
        type(almost)
        tapKey("ñ")
        waitForField(almost + "ñ")
        compose.onNodeWithText(TOO_LONG).assertDoesNotExist()

        // Every way in is refused, and the cursor stays where it was.
        field().performTextInputSelection(TextRange(2))
        val ways = listOf({ tapKey("ü") }, { field().performTextInput("x") }, { paste("xyz") })
        for (way in ways) {
            way()
            waitFor(TOO_LONG)
            assertField(almost + "ñ", TextRange(2))
            // A shorter text takes the notice away.
            field().performTextInputSelection(TextRange(0, 2))
            tapKey("ñ")
            waitUntilGone(TOO_LONG)
            assertField("ñ" + "a".repeat(117) + "ñ", TextRange(1))
            type(almost + "ñ")
            field().performTextInputSelection(TextRange(2))
        }

        // An accent makes the text no longer, so it is never refused.
        tapVowel("a, postaw akcent: á, litera 1 z 120")
        waitForField("á" + "a".repeat(118) + "ñ")
        compose.onNodeWithText(TOO_LONG).assertDoesNotExist()
        tapVowel("á, usuń akcent: a, litera 1 z 120")
        waitForField(almost + "ñ")

        // A selection makes room for exactly as much as it holds.
        field().performTextInputSelection(TextRange(0, 3))
        paste("wxyz")
        waitFor(TOO_LONG)
        assertField(almost + "ñ", TextRange(0, 3))
        paste("xyz")
        waitUntilGone(TOO_LONG)
        assertField("xyz" + "a".repeat(116) + "ñ", TextRange(3))

        // The notice does not stand in the way of an answer.
        tapKey("ü")
        waitFor(TOO_LONG)
        pause()
        field().performImeAction()
        waitFor("Do powtórki")
        assertEquals(1, attempts())
        compose.onNodeWithText(TOO_LONG).assertDoesNotExist()
    }

    @Test
    fun lengthIsCountedInCharactersAndNotInUnits() {
        openRound(AnswerMethod.TYPED)
        waitFor("Wpisz formę bez yo")
        for (letter in listOf("😀", "e\u0301")) {
            type(letter.repeat(120))
            waitForField(letter.repeat(120))
            compose.onNodeWithText(TOO_LONG).assertDoesNotExist()
            field().performTextInput(letter)
            waitFor(TOO_LONG)
            assertField(letter.repeat(120), TextRange(240))
            type("")
            waitUntilGone(TOO_LONG)
        }
        // An accent added to the last letter does not make the text longer.
        type("e".repeat(120))
        field().performTextInput("\u0301")
        waitForField("e".repeat(120) + "\u0301")
        compose.onNodeWithText(TOO_LONG).assertDoesNotExist()
    }

    @Test
    fun longDraftAndItsCursorSurviveRestartAndTheBook() {
        openRound(AnswerMethod.TYPED)
        waitFor("Wpisz formę bez yo")
        val text = "😀".repeat(60) + "b".repeat(60)
        type(text)
        field().performTextInputSelection(TextRange(122))
        restart()
        waitForField(text)
        assertField(text, TextRange(122))

        tap("Książka")
        waitFor("Budowa formy")
        restart()
        waitFor("Budowa formy")
        tap("Wróć do karty")
        waitForField(text)
        assertField(text, TextRange(122))
        tapKey("ñ")
        waitFor(TOO_LONG)
        assertField(text, TextRange(122))
        assertEquals(0, attempts())

        pause()
        compose.onNodeWithText("Sprawdź").performScrollTo().performTouchInput { doubleClick() }
        waitFor("Do powtórki")
        assertEquals(text, question().draft.text)
        assertEquals(1, attempts())
        tap("Dalej")
        waitFor("Karta 2 z 10")
        assertField("", TextRange(0))
        assertEquals(0, db.long("SELECT COUNT(*) FROM session_occurrences WHERE draftText <> ''"))
        assertEquals(1, attempts())
    }

    @Test
    fun unansweredTextIsNeverShownAsAnAnswer() {
        openRound(AnswerMethod.TYPED)
        type("habl")
        tap("Nie wiem")
        waitFor("conseguí")
        assertEquals(emptyList<String>(), typedTexts())
        assertFalse(allTexts().any { "habl" in it })
        assertEquals("", question().draft.text)
        restart()
        waitFor("Do powtórki")
        assertEquals(emptyList<String>(), typedTexts())
        tap("Dalej")

        waitFor("Karta 2 z 10")
        type("apre")
        switchMethod("W myślach")
        tap(REVEAL)
        waitFor("Umiem")
        assertEquals("", question().draft.text)
        assertEquals(1, attempts())
    }

    /** The screen is opened again while the last write is still on its way. */
    @Test
    fun quickReturnWaitsForTheTextOnItsWay() {
        openRound(AnswerMethod.TYPED)
        waitFor("Wpisz formę bez yo")
        val gate = CompletableDeferred<Unit>()
        beforeDraftWrite = { gate.await() }
        type("cosegu")
        field().performTextInputSelection(TextRange(2))
        leaveScreen(waitForWrites = false)
        owner = Owner()
        compose.waitForIdle()
        assertEquals("Nothing is stored yet", "", question().draft.text)
        compose.onNode(hasSetTextAction()).assertDoesNotExist()

        gate.complete(Unit)
        waitForField("cosegu")
        tapKey("ñ")
        waitForField("coñsegu")
        restart()
        waitForField("coñsegu")
        assertEquals(0, attempts())
    }

    @Test
    fun textThatCouldNotBeStoredWaitsForTheNextScreen() {
        openRound(AnswerMethod.TYPED)
        waitFor("Wpisz formę bez yo")
        failDraftWrites()
        type("cosegu")
        waitFor(DRAFT_FAILED)
        leaveScreen()
        owner = Owner()
        waitForField("cosegu")
        waitFor(DRAFT_FAILED)
        db.execute("DROP TRIGGER fail_draft")
        tap(RETRY)
        waitUntilGone(DRAFT_FAILED)
        restart()
        waitForField("cosegu")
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
        tap("Książka")
        tap("Wróć do karty")
        waitFor(HELPED)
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

    // Taking a grade back

    @Test
    fun lastSelfAssessmentCanBeUndoneFromTheNextCard() {
        openRound()
        waitFor(REVEAL)
        compose.onNodeWithText(UNDO).assertDoesNotExist()
        tap(REVEAL)
        waitFor("Umiem")
        compose.onNodeWithText(UNDO).assertDoesNotExist()
        tap("Umiem")
        waitFor("Karta 2 z 10")
        compose.onNodeWithText(UNDO).performScrollTo().assertHeightIsAtLeast(48.dp)
        tap(UNDO)
        waitFor("Karta 1 z 10")
        waitFor("conseguí")
        waitFor("Oceniono: 0")
        compose.onNodeWithText(UNDO).assertDoesNotExist()
        assertEquals(0, db.long("SELECT COUNT(*) FROM review_states"))

        tap("Powtórz")
        waitFor("Karta 2 z 10")
        waitFor("Oceniono: 1")
        assertEquals("The first one stays in the history", 2, attempts())
        assertEquals(0, db.long("SELECT step FROM review_states"))
        restart()
        waitFor(UNDO)
    }

    @Test
    fun lastCardCanBeUndoneFromTheSummary() {
        runBlocking { db.loadStarterDeck() }
        db.execute("UPDATE forms SET active = 0 WHERE id <> 'trabajar.pret.1sg'")
        show(AnswerMethod.IN_MIND)
        tap(REVEAL)
        tap("Umiem")
        waitFor("Samodzielnie poprawne: 1 z 1")
        tap(UNDO)
        waitFor("Karta 1 z 1")
        tap("Powtórz")
        waitFor("Samodzielnie poprawne: 0 z 1")
        waitFor("Powtórz błędy · 1 forma")
    }

    @Test
    fun typedAnswerCanBeUndoneUntilTheNextCard() {
        openRound(AnswerMethod.TYPED)
        waitFor("Wpisz formę bez yo")
        type("conseguo")
        tap("Sprawdź")
        waitFor("Do powtórki")
        tap(UNDO)
        waitForField("conseguo")
        assertFalse(allTexts().any { "conseguí" in it })
        waitFor("Oceniono: 0")
        type("conseguí")
        tap("Sprawdź")
        waitFor("Dobrze!")
        assertEquals(1, db.long("SELECT step FROM review_states"))
        waitFor(UNDO)
        tap("Dalej")
        waitFor("Karta 2 z 10")
        waitUntilGone(UNDO)
    }

    // Hints

    @Test
    fun firstHintIsFreeAndTheSecondIsHelp() {
        openRound()
        tap(HINT)
        waitFor("Regularna")
        waitFor("Czasownik na -ir")
        assertFalse(question().helped)
        assertFalse(allTexts().any { "conseguí" in it || "co…" in it })
        compose.onNodeWithText(HELPED).assertDoesNotExist()

        tap(HINT)
        waitFor("Początek: co…")
        waitFor(HELPED)
        assertTrue("Stored before anything is shown", question().helped)
        assertFalse(allTexts().any { "conseguí" in it })
        compose.onNodeWithText(HINT).assertDoesNotExist()
        assertEquals(0, attempts())

        tap(REVEAL)
        tap("Umiem")
        waitFor("Karta 2 z 10")
        assertEquals(1, db.long("SELECT COUNT(*) FROM attempts WHERE helped"))
        assertEquals("The next card starts without a hint", 0, allTexts().count { it.startsWith("Czasownik na") })
        compose.onNodeWithText(HELPED).assertDoesNotExist()
    }

    // Cheat sheet

    @Test
    fun cheatSheetIsHelpBeforeTheAnswerAndFreeAfterIt() {
        openRound()
        switchMethod("Wpisuję")
        waitFor("Sprawdź")
        type("cons")
        openCheatSheet()
        waitFor("Typowe nieregularności")
        waitFor("Ściąga otwarta przed odpowiedzią liczy się jako pomoc, więc to pytanie wróci do powtórki.")
        assertTrue("Stored before anything is shown", question().helped)
        closeCheatSheet()
        waitFor(HELPED)
        assertEquals("The text waits in the field", 1, compose.onAllNodes(hasSetTextAction() and hasText("cons")).fetchSemanticsNodes().size)
        assertEquals(0, attempts())

        tap("Nie wiem")
        tap("Dalej")
        waitFor("Karta 2 z 10")
        assertFalse(question().helped)
        tap("Nie wiem")
        waitFor("Dalej")
        openCheatSheet()
        waitFor("Typowe nieregularności")
        compose.onNode(hasText("liczy się jako pomoc", substring = true)).assertDoesNotExist()
        closeCheatSheet()
        assertEquals("Only the first card was helped", 1, db.long("SELECT COUNT(*) FROM attempts WHERE helped"))
    }

    @Test
    fun cheatSheetFitsASmallScreenWithLargeText() {
        ordinaryScreen(320, 760)
        openRound()
        waitFor(REVEAL)
        openCheatSheet()
        compose.onNodeWithText("Wszystkie tematy").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        waitFor("Czasy")
        compose.onNode(hasText("Futuro simple", substring = true) and hasClickAction()).performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(hasText("Do całego bezokolicznika dodaj końcówkę.", substring = true), TIMEOUT)
    }

    private fun openCheatSheet() {
        pause()
        compose.onNodeWithContentDescription("Otwórz ściągę").performScrollTo().performClick()
        waitFor("Ściąga")
    }

    private fun closeCheatSheet() {
        compose.onNodeWithText("Zamknij").performScrollTo().performClick()
        compose.waitUntilDoesNotExist(hasText("Ściąga"), TIMEOUT)
    }

    @Test
    fun formWithoutAnExplanationSaysSo() {
        runBlocking { db.import(CONSEGUIR_PACK) }
        show(AnswerMethod.TYPED)
        tap(HINT)
        waitFor("Nie mamy jeszcze objaśnienia budowy tej formy.")
        waitFor("Czasownik na -ir")
        assertFalse(question().helped)
        tap(HINT)
        waitFor("Początek: co…")
        assertTrue(question().helped)
        assertEquals(0, attempts())
    }

    // Options

    @Test
    fun hiddenMeaningIsShownOnRequestAndWithTheSolution() {
        settings.settings.update { it.copy(hideTranslation = true) }
        openRound()
        val meaning = "zdobyć, uzyskać"
        waitFor(SHOW_MEANING)
        assertFalse(allTexts().any { meaning in it })
        val lemma = top("conseguir", unmerged = true)
        tap(SHOW_MEANING)
        waitFor(meaning)
        assertEquals("Nothing moves", lemma, top("conseguir", unmerged = true), 0.5f)
        assertFalse("This is not help", question().helped)
        tap(REVEAL)
        waitFor(meaning)
        tap("Umiem")

        waitFor("Karta 2 z 10")
        waitFor(SHOW_MEANING)
        assertFalse("Only that one card", allTexts().any { "uczyć się" in it })
        tap(REVEAL)
        waitFor("uczyć się")
        compose.onNodeWithText(SHOW_MEANING).assertDoesNotExist()
        assertEquals(1, attempts())
    }

    @Test
    fun accentCanBeCorrectedOnce() {
        settings.settings.update { it.copy(accentPolicy = AccentPolicy.RETRY_ONCE) }
        openRound(AnswerMethod.TYPED)
        type("consegui")
        tap("Sprawdź")
        waitFor(ACCENT_RETRY)
        assertField("consegui", TextRange(8))
        assertFalse(allTexts().any { "conseguí" in it })
        assertEquals(0, attempts())
        type("conseguí")
        waitUntilGone(ACCENT_RETRY)
        tap("Sprawdź")
        waitFor("Dobrze!")
        assertEquals(1, attempts())
        tap("Dalej")

        waitFor("Karta 2 z 10")
        type("aprendio")
        tap("Sprawdź")
        waitFor(ACCENT_RETRY)
        assertFalse("The rule would point at the place", allTexts().any { "Dlaczego akcent" in it || "Poprawna forma" in it })
        settle()
        tap("Sprawdź")
        waitFor("Poprawna forma: aprendió")
        waitFor(LAST_SYLLABLE)
        waitFor("Twój wpis: aprendio")
        assertEquals(2, attempts())
        assertEquals(1, db.long("SELECT COUNT(*) FROM attempts WHERE result = 'ACCENT'"))
    }

    @Test
    fun forgivenAccentIsRightWithAReminder() {
        settings.settings.update { it.copy(accentPolicy = AccentPolicy.LENIENT) }
        openRound(AnswerMethod.TYPED)
        type("consegui")
        tap("Sprawdź")
        repeat(2) { round ->
            waitFor("Dobrze!")
            waitFor("Uwaga na akcent. Poprawny zapis: conseguí")
            if (round == 0) restart()
        }
        tap("Dalej")
        waitFor("Karta 2 z 10")
        type("aprendió")
        tap("Sprawdź")
        waitFor("Dobrze!")
        assertFalse(allTexts().any { "Uwaga na akcent" in it })
    }

    @Test
    fun solutionIsReadOnceWhenItAppears() {
        settings.settings.update { it.copy(autoPlayTts = true) }
        openRound()
        waitFor(REVEAL)
        assertEquals(emptyList<String>(), speaker.heard)
        tap(REVEAL)
        waitFor("Umiem")
        assertEquals(listOf("conseguí"), speaker.heard)
        tap("Książka")
        tap("Wróć do karty")
        waitFor("Umiem")
        restart()
        waitFor("Umiem")
        settle()
        assertEquals("Neither after the book nor after a restart", listOf("conseguí"), speaker.heard)
        tap("Umiem")
        waitFor("Karta 2 z 10")
        switchMethod("Wpisuję")
        waitFor("Sprawdź")
        type("x")
        tap("Sprawdź")
        waitFor("Do powtórki")
        assertEquals(listOf("conseguí", "aprendió"), speaker.heard)

        speaker.isAvailable.value = false
        tap("Dalej")
        tap("Nie wiem")
        waitFor("Do powtórki")
        assertEquals(2, speaker.heard.size)
    }

    @Test
    fun optionsAreChangedInTheSheetAndStored() {
        openRound()
        openOptions()
        tapOption("Ukrywaj polskie znaczenie do czasu odpowiedzi")
        tapOption("Daj drugą próbę")
        tapOption("Czytaj odpowiedź od razu po jej pokazaniu")
        tapOption("Wolniej")
        tapOption("15 kart")
        tapOption("Do 20")
        val chosen = Settings(
            hideTranslation = true, accentPolicy = AccentPolicy.RETRY_ONCE, speechRate = 0.75f, autoPlayTts = true, roundSize = 15,
            newPerDay = 20,
        )
        compose.waitUntil(TIMEOUT) { settings.settings.value == chosen }
        compose.onNodeWithText("15 kart").assertIsSelected()

        settings.failWrites = true
        tapOption("30 kart")
        waitFor("Nie udało się zapisać zmiany. Spróbuj ponownie.")
        compose.onNodeWithText("15 kart").assertIsSelected()
        settings.failWrites = false
        tapOption("30 kart")
        waitUntilGone("Nie udało się zapisać zmiany. Spróbuj ponownie.")
        Espresso.pressBack()
        waitUntilGone("Długość rundy")
        waitFor(SHOW_MEANING)
        waitFor("Karta 1 z 10")
        assertEquals("Only looked at", 0, attempts())
    }

    @Test
    fun sheetWithoutAVoiceOnlyAdvises() {
        speaker.isAvailable.value = false
        forcedSize = DpSize(320.dp, 560.dp)
        openRound()
        openOptions()
        compose.onNodeWithText("Telefon nie ma głosu", substring = true).performScrollTo().assertIsDisplayed()
        for (dead in listOf("Czytaj odpowiedź od razu po jej pokazaniu", "Wolniej", "Szybciej")) {
            compose.onNodeWithText(dead).assertDoesNotExist()
        }
        compose.onNodeWithText("30 kart").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun newRoundAndRepeatedMistakesFollowTheChosenLength() {
        settings.settings.update { it.copy(roundSize = 5) }
        runBlocking {
            db.loadStarterDeck()
            answerRound(wrong = 8)
        }
        openFinishedRound()
        tap("Powtórz błędy · 5 z 8 form")
        waitFor("Karta 1 z 5")
    }

    // The book

    /** Acceptance test of stage 07: the question, the text and the cursor wait behind the book. */
    @Test
    fun bookKeepsQuestionDraftAndCursor() {
        openRound(AnswerMethod.TYPED)
        waitFor("Wpisz formę bez yo")
        field().performTextInput("cosegu")
        compose.waitForIdle()
        field().performTextInputSelection(TextRange(2))
        val asked = question()
        tap("Książka")
        waitFor("Budowa formy")
        waitFor("O czasie")
        waitFor("Indicativo · Pretérito perfecto simple (indefinido)")
        assertTrue("Help is stored before the solution is shown", question().helped)
        waitFor("Tutaj e zostaje. W tym czasie conseguir zmienia e na i tylko w trzeciej osobie. Odrzuć -ir, do consegu- dodaj -í.")

        tapRow("consiguió")
        waitFor("W tym czasie conseguir zmienia e na i tylko w trzeciej osobie obu liczb. Odrzuć -ir, do consigu- dodaj -ió.")
        assertOnlyVisible("· e → i")
        waitFor("Zmiana w temacie")
        tapRow("conseguisteis")
        waitFor("Tutaj e zostaje. W tym czasie conseguir zmienia e na i tylko w trzeciej osobie. Odrzuć -ir, do consegu- dodaj -isteis.")
        assertRows("conseguí" to true, "consiguió" to true, "conseguisteis" to true, "conseguiste" to false)
        compose.onNode(rowOf("conseguí")).assert(hasContentDescription("Osoba z karty"))

        restart()
        waitFor("Tutaj e zostaje. W tym czasie conseguir zmienia e na i tylko w trzeciej osobie. Odrzuć -ir, do consegu- dodaj -isteis.")
        assertRows("conseguí" to true, "consiguió" to true, "conseguisteis" to true, "conseguiste" to false)
        tap("Wróć do karty")
        waitForField("cosegu")
        waitFor(HELPED)
        compose.onNodeWithText("Książka").assertIsFocused()
        assertEquals(asked.item to asked.pronoun, question().let { it.item to it.pronoun })
        tapKey("ñ")
        waitForField("coñsegu")
        assertEquals(0, attempts())

        type("conseguí")
        tap("Sprawdź")
        waitFor("Poprawnie z pomocą. Wróci do powtórki.")
        assertEquals(1, db.long("SELECT COUNT(*) FROM attempts WHERE helped"))
        assertEquals(1, attempts())
        assertEquals("One correction", 1, db.long("SELECT COUNT(*) FROM review_states"))
        assertEquals(0, db.long("SELECT step FROM review_states"))
    }

    /** The mark belongs to the person of the card, not to the one looked at last. */
    @Test
    fun twoPersonsAreComparedAndTheMarkStaysWithTheCard() {
        openRound()
        val rule = "W tym czasie conseguir zmienia e na i tylko w trzeciej osobie obu liczb. Odrzuć -ir, do consigu- dodaj -ieron."
        fun assertOnlyTargetIsMarked() {
            compose.onNode(hasContentDescription("Osoba z karty")).assert(hasText("conseguí"))
        }
        tap("Książka")
        waitFor("Budowa formy")
        assertRows(
            "conseguí" to true, "conseguiste" to false, "consiguió" to false,
            "conseguimos" to false, "conseguisteis" to false, "consiguieron" to false,
        )
        tapRow("consiguieron")
        waitFor(rule)
        compose.waitForIdle()
        compose.onNodeWithText(rule).assertIsDisplayed()
        assertEquals("The rule is read out once", 1, allTexts().count { it == rule })
        assertOnlyTargetIsMarked()

        tapRow("conseguí")
        waitForRow("conseguí", isOpen = false)
        assertRows("conseguí" to false, "consiguieron" to true)
        assertOnlyTargetIsMarked()
        restart()
        waitFor(rule)
        assertRows("conseguí" to false, "consiguieron" to true)
        assertOnlyTargetIsMarked()

        tapRow("consiguieron")
        waitUntilGone(rule)
        compose.onNodeWithText("Budowa formy").assertExists()
        compose.onNodeWithText("←", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Wróć do karty").performScrollTo().performClick()
        waitFor(HELPED)
        waitFor(REVEAL)
        compose.onNodeWithText("Książka").assertIsFocused()

        tap("Książka")
        waitForRow("conseguí", isOpen = true)
        assertRows("conseguí" to true, "consiguieron" to false)
    }

    @Test
    fun pageOfTheBookIsReadAgainOnlyAfterAChange() {
        val counting = CountingLibrary(db.repository)
        library = counting
        openRound()
        tap("Książka")
        waitFor("Budowa formy")
        tapRow("consiguieron")
        waitForRow("consiguieron", isOpen = true)
        tapRow("conseguí")
        waitForRow("conseguí", isOpen = false)
        assertRows("conseguí" to false, "consiguieron" to true)
        assertEquals(listOf(VerbCategory.PRETERITE), counting.pages)
        assertEquals(setOf("conseguir.pret.3pl"), question().openBookForms)

        runBlocking { db.repository.setInPractice(PracticeTarget.FORM, "conseguir.pret.2sg", false) }
        // The news travels on its own, so the first tap may still come before it.
        repeat(10) { if (counting.pages.size == 1) tapRow("consiguió") }
        compose.waitUntil(TIMEOUT) { counting.pages.size == 2 }
    }

    /** Back right after a tap on a row may win or lose the race, but it must leave a consistent screen. */
    @Test
    fun quickBackAfterUnfoldingLosesNothing() {
        openRound(AnswerMethod.TYPED)
        waitFor("Wpisz formę bez yo")
        type("cosegu")
        field().performTextInputSelection(TextRange(2))
        tap("Książka")
        waitFor("Budowa formy")
        val key = question().key
        pause()
        compose.runOnUiThread {
            model.setUnfolded(key, "conseguir.pret.3pl", true)
            model.closeBook(key)
        }
        settle()
        if (question().openBookForms != null) Espresso.pressBack()
        waitForField("cosegu")
        compose.onNodeWithText("Książka").assertIsFocused()
        assertEquals(key to null, question().let { it.key to it.openBookForms })
        assertEquals("cosegu" to 2, question().draft.let { it.text to it.cursor })

        // Too late: the book is closed and must not open again.
        pause()
        compose.runOnUiThread { model.setUnfolded(key, "conseguir.pret.3pl", true) }
        settle()
        waitForField("cosegu")
        assertEquals(null, question().openBookForms)
        assertEquals(0, attempts())
    }

    @Test
    fun bookWithEveryPersonFoldedStaysOpen() {
        openRound()
        tap("Książka")
        waitForRow("conseguí", isOpen = true)
        tapRow("conseguí")
        waitForRow("conseguí", isOpen = false)
        assertRows("conseguí" to false, "consiguió" to false)

        restart()
        waitFor("Budowa formy")
        assertRows("conseguí" to false, "consiguió" to false)
        compose.onNode(rowOf("conseguí")).assert(hasContentDescription("Osoba z karty"))
        tap("Wróć do karty")
        waitFor(HELPED)
        tap("Książka")
        waitForRow("conseguí", isOpen = true)
    }

    @Test
    fun bookAfterRevealingChangesNothing() {
        openRound()
        tap(REVEAL)
        waitFor("Umiem")
        tap("Książka")
        tapRow("consiguieron")
        // Until this is stored, the screen takes no other command.
        waitForRow("consiguieron", isOpen = true)
        Espresso.pressBack()
        waitFor("Umiem")
        compose.onNodeWithText(HELPED).assertDoesNotExist()
        tap("Umiem")
        waitFor("Karta 2 z 10")
        assertEquals(0, db.long("SELECT COUNT(*) FROM attempts WHERE helped"))
        assertEquals(1, attempts())
    }

    @Test
    fun bookDoesNotOpenUntilHelpIsStored() {
        openRound()
        waitFor(REVEAL)
        db.execute("CREATE TRIGGER fail_help BEFORE UPDATE ON session_occurrences BEGIN SELECT RAISE(ABORT, 'test'); END")
        tap("Książka")
        waitFor(RETRY)
        assertFalse(allTexts().any { "conseguí" in it })
        db.execute("DROP TRIGGER fail_help")
        tap(RETRY)
        waitFor("Budowa formy")
        assertTrue(question().helped)
    }

    /** No further key is pressed after the failure, so nothing but the retry can store the text. */
    @Test
    fun bookDoesNotOpenAtTheCostOfTheDraft() {
        openRound(AnswerMethod.TYPED)
        waitFor("Wpisz formę bez yo")
        type("coseg")
        failDraftWrites()
        type("cosegu")
        field().performTextInputSelection(TextRange(2))
        waitFor(DRAFT_FAILED)
        tap("Książka")
        pause()
        waitFor(DRAFT_FAILED)
        waitForField("cosegu")
        compose.onNodeWithText("Budowa formy").assertDoesNotExist()
        assertFalse(question().helped)
        assertEquals("coseg", question().draft.text)

        db.execute("DROP TRIGGER fail_draft")
        tap(RETRY)
        waitUntilGone(DRAFT_FAILED)
        assertEquals("cosegu" to 2, question().draft.let { it.text to it.cursor })
        assertFalse(question().helped)
        tap("Książka")
        waitFor("Budowa formy")
        restart()
        tap("Wróć do karty")
        waitForField("cosegu")
        waitFor(HELPED)
        compose.onNodeWithText("Książka").assertIsFocused()
        tapKey("ñ")
        waitForField("coñsegu")
        assertEquals(0, attempts())
    }

    @Test
    fun listeningNeverGivesTheAnswerAway() {
        openRound()
        waitFor("Posłuchaj: conseguir")
        assertFalse("Not even in the name of the button", allTexts().any { "conseguí" in it })
        tap("Posłuchaj: conseguir")
        compose.runOnUiThread { model.listen("conseguí") }
        assertEquals(listOf("conseguir"), speaker.heard)
        assertEquals("conseguir", speaker.reading)
        tap(REVEAL)
        waitFor("Umiem")
        assertNull("A new stage is silent", speaker.reading)
        tap("Posłuchaj: conseguí")
        assertEquals(listOf("conseguir", "conseguí"), speaker.heard)
        assertListeningChangedNothing()

        tap("Umiem")
        waitFor("Karta 2 z 10")
        assertNull("The next card is silent", speaker.reading)
        compose.runOnUiThread { model.listen("conseguí") }
        assertNull("A late tap must not read the card before", speaker.reading)
        assertEquals(1, attempts())

        speaker.isAvailable.value = false
        compose.waitUntilDoesNotExist(hasText("Posłuchaj", substring = true), TIMEOUT)
        tap("Książka")
        waitFor("Budowa formy")
        compose.onNodeWithText("Posłuchaj", substring = true).assertDoesNotExist()
        tap("Wróć do karty")
        tap(REVEAL)
        tap("Umiem")
        waitFor("Karta 3 z 10")
    }

    private fun openRoundWithExamples(method: AnswerMethod = AnswerMethod.IN_MIND) {
        runBlocking {
            db.loadStarterDeck()
            db.import(EXAMPLES_PACK)
        }
        openRound(method)
    }

    /** With seed 7 the first card begins with the second of two sentences. */
    @Test
    fun exampleStandsNextToTheSolutionAndNeverBefore() {
        openRoundWithExamples()
        assertFalse(allTexts().any { "conseguí" in it.lowercase() })
        assertEquals(setOf("conseguir"), model.state.value.step.audible)
        compose.runOnUiThread { model.listen(TICKETS) }
        assertEquals("Not even by its text", emptyList<String>(), speaker.heard)
        compose.runOnUiThread { model.nextExample(question().key) }

        tap(REVEAL)
        waitFor("Posłuchaj: $TICKETS")
        waitFor("Zdobyłem dwa bilety.")
        assertEquals(setOf("conseguí", TICKETS), model.state.value.step.audible)
        tap("Posłuchaj: $TICKETS")
        assertEquals(TICKETS, speaker.reading)
        tap("Kolejny przykład")
        waitFor("Posłuchaj: $TABLE")
        assertNull("Another sentence is silent", speaker.reading)
        assertEquals(setOf("conseguí", TABLE), model.state.value.step.audible)
        assertListeningChangedNothing()
        tap("Kolejny przykład")
        waitFor("Posłuchaj: $TICKETS")

        restart()
        display(home = false)
        waitFor("Posłuchaj: $TICKETS")
        tap("Umiem")
        waitFor("Karta 2 z 10")
        assertEquals("Nothing is left of the card before", 1, model.state.value.step.audible.size)
        tap(REVEAL)
        waitFor("Umiem")
        compose.onNodeWithText("Kolejny przykład").assertDoesNotExist()
        assertEquals(1, attempts())
    }

    @Test
    fun typedCardShowsItsExampleOnlyWhenChecked() {
        openRoundWithExamples(AnswerMethod.TYPED)
        waitFor("Wpisz formę bez yo")
        type("consegui")
        assertFalse(allTexts().any { "conseguí" in it.lowercase() })
        assertEquals(setOf("conseguir"), model.state.value.step.audible)
        tap("Sprawdź")
        waitFor("Posłuchaj: $TICKETS")
        assertEquals(setOf("conseguí", TICKETS), model.state.value.step.audible)
        tap("Dalej")
        waitFor("Karta 2 z 10")
    }

    /** The same place as on a card without any example, so the thumb finds them without looking. */
    @Test
    fun exampleDoesNotMoveTheRatingButtons() {
        forcedSize = DpSize(411.dp, 860.dp)
        fontScale = 1f
        openRoundWithExamples()
        tap(REVEAL)
        waitFor("Posłuchaj: $TICKETS")
        pause()
        val place = top("Umiem")
        assertTrue(isShownWhole("Umiem"))
        tap("Kolejny przykład")
        waitFor("Posłuchaj: $TABLE")
        assertEquals(place, top("Umiem"), 1f)
        tap("Umiem")
        waitFor("Karta 2 z 10")
        tap(REVEAL)
        waitFor("Umiem")
        pause()
        assertEquals(place, top("Umiem"), 1f)
    }

    @Test
    fun exampleIsReachableOnSmallScreenWithLargeText() {
        forcedSize = DpSize(320.dp, 560.dp)
        openRoundWithExamples()
        tap(REVEAL)
        for (text in listOf("Posłuchaj: $TICKETS", "Kolejny przykład", "Umiem")) {
            waitFor(text)
            compose.onNodeWithText(text).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun typedCardReadsTheInfinitiveAndThenTheModelAnswer() {
        val filter = SessionFilter(FormFilter(persons = setOf(Person.THIRD_SINGULAR)))
        runBlocking {
            db.import(CONSEGUIR_PACK)
            sessions.start(SessionRequest(ItemKind.FORM, filter, answerMethod = AnswerMethod.TYPED))
        }
        show(AnswerMethod.TYPED)
        waitFor("Karta 1 z 1")
        assertEquals("conseguir.pret.3sg", question().item.id)
        type("conseguio")
        assertFalse(allTexts().any { "consiguió" in it })
        tap("Posłuchaj: conseguir")
        assertEquals(listOf("conseguir"), speaker.heard)
        assertListeningChangedNothing()

        tap("Sprawdź")
        waitFor("Posłuchaj: consiguió")
        assertNull(speaker.reading)
        tap("Posłuchaj: consiguió")
        assertEquals("Never what was typed", listOf("conseguir", "consiguió"), speaker.heard)
        assertEquals(1, attempts())
        val stored = db.long("SELECT dueDay FROM review_states")

        tap("Książka")
        waitFor("Budowa formy")
        assertNull("The book is silent", speaker.reading)
        compose.runOnUiThread { model.listen("conseguiste, conseguisteis") }
        assertNull("Only what a button offers", speaker.reading)
        tapRow("conseguisteis")
        // The folded row has a button of the same name.
        waitForRow("conseguisteis", isOpen = true)
        tap("Posłuchaj: conseguisteis, vosotros/as")
        assertEquals(listOf("conseguir", "consiguió", "conseguisteis"), speaker.heard)
        tapRow("conseguimos")
        waitForRow("conseguimos", isOpen = true)
        assertNull("Another person is silent", speaker.reading)
        assertEquals(1, attempts())
        assertEquals(stored, db.long("SELECT dueDay FROM review_states"))
        assertEquals(0, db.long("SELECT COUNT(*) FROM session_occurrences WHERE helped"))
    }

    @Test
    fun readingStopsOnRepeatedTapInTheBackgroundAndOnLeaving() {
        openRound()
        tap("Książka")
        val sentence = "Javier llegó a las ocho."
        tap("Posłuchaj: $sentence")
        assertEquals("The exact Spanish sentence", sentence, speaker.reading)
        tap("Posłuchaj: $sentence")
        assertNull(speaker.reading)
        tap("Posłuchaj: $sentence")
        assertEquals(sentence, speaker.reading)
        tap("Posłuchaj: conseguir")
        assertEquals("conseguir", speaker.reading)

        val searches = speaker.searches
        compose.runOnUiThread { lifecycle.lifecycle.currentState = Lifecycle.State.STARTED }
        assertNull("Silent in the background", speaker.reading)
        compose.runOnUiThread { lifecycle.lifecycle.currentState = Lifecycle.State.RESUMED }
        assertNull("Nothing starts by itself", speaker.reading)
        assertEquals("The voice is looked for again", searches + 1, speaker.searches)

        tap("Posłuchaj: conseguir")
        assertEquals("conseguir", speaker.reading)
        leaveScreen()
        assertNull(speaker.reading)
    }

    @Test
    fun listeningButtonsInTheBookHaveDifferentNames() {
        openRound()
        tap("Książka")
        waitForRow("conseguí", isOpen = true)
        tapRow("consiguió")
        waitForRow("consiguió", isOpen = true)
        val names = allTexts().filter { it.startsWith("Posłuchaj") }
        assertEquals("The infinitive, six forms, the sentence of the tense and its four examples", 12, names.size)
        assertEquals(names.size, names.toSet().size)
        tap("Posłuchaj: consiguió, él / ella / usted")
        tap("Posłuchaj: Ayer comí pizza.")
        assertEquals(listOf("consiguió", "Ayer comí pizza."), speaker.heard)
    }

    /** The note belongs to the tense. Its order is the order of the data and carries the meaning without colours. */
    @Test
    fun noteShowsEverySectionAndExample() {
        openRound()
        val asked = question()
        tap("Książka")
        waitFor("Przykłady")
        val note = checkNotNull(runBlocking { db.repository.note(VerbCategory.PRETERITE) })
        assertEquals(4, note.examples.size)
        val table = allTexts().dropWhile { it != "O czasie" }.takeWhile { it != "Sens" }
        assertEquals("Odrzuć -ar, -er albo -ir i dodaj końcówkę.", table[1])
        assertEquals(listOf("Ayer hablé con mi hermana.", "Posłuchaj: Ayer hablé con mi hermana."), table.filter { "hermana" in it })
        // Drawn in cells, but one sentence for a screen reader.
        assertOnlyVisible("-aron")
        compose.onNodeWithText("yo, -ar: -é, -er: -í, -ir: -í").assertExists()
        val expected = listOf(
            "Sens", note.meaningPl,
            "Wskazówki", note.cuesPl,
            "Kontrast", note.contrastPl,
            "Pułapka", note.pitfallPl,
            "Przykłady",
        ) + note.examples.flatMap { listOf(it.es, it.pl, "Dlaczego? ${it.whyPl}", "Posłuchaj: ${it.es}") } + "Wróć do karty"
        assertEquals(expected, allTexts().dropWhile { it != "Sens" })
        for (title in listOf("O czasie", "Sens", "Wskazówki", "Kontrast", "Pułapka", "Przykłady")) {
            compose.onNodeWithText(title).assert(isHeading())
        }
        for (example in note.examples) {
            val sentence = compose.onNodeWithText(example.es, useUnmergedTree = true).fetchSemanticsNode()
            val span = sentence.config[SemanticsProperties.Text].single().spanStyles.single()
            assertEquals(SpanishLocale, span.item.localeList)
            assertEquals("The whole sentence", 0 to example.es.length, span.start to span.end)
        }

        speaker.isAvailable.value = false
        waitUntilGone("Posłuchaj: ${note.examples.last().es}")
        compose.onNode(hasText(note.examples.last().es)).performScrollTo().assertIsDisplayed()
        tap("Wróć do karty")
        waitFor(HELPED)
        assertEquals(asked.key to true, question().let { it.key to it.helped })
        assertEquals(0, attempts())
    }

    @Test
    fun longNoteIsReadableToTheEndOnSmallScreenInBothThemes() {
        forcedSize = DpSize(320.dp, 560.dp)
        val paragraph = "Bardzo długi akapit o sensie tego czasu. ".repeat(20).trim()
        runBlocking { db.loadStarterDeck() }
        db.execute("UPDATE notes SET meaningPl = '$paragraph'")
        show(AnswerMethod.IN_MIND)
        val note = checkNotNull(runBlocking { db.repository.note(VerbCategory.PRETERITE) })
        tap("Książka")
        waitFor(paragraph)
        for (isDark in listOf(false, true)) {
            darkTheme = isDark
            compose.waitForIdle()
            val width = compose.onNode(isRoot()).fetchSemanticsNode().size.width
            for (text in listOf(paragraph, note.contrastPl) + note.examples.flatMap { listOf(it.es, it.pl, "Dlaczego? ${it.whyPl}") }) {
                val node = compose.onNodeWithText(text, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
                assertTrue(text, node.fetchSemanticsNode().run { positionInRoot.x >= 0 && positionInRoot.x + size.width <= width })
            }
            compose.onNodeWithText("Posłuchaj: ${note.examples.last().es}").performScrollTo().assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp)
            compose.onNodeWithText("Wróć do karty").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        tap("Wróć do karty")
        waitFor(HELPED)
        assertEquals(0, attempts())
    }

    @Test
    fun bookIsHonestAboutCompoundUnexplainedAndMissingForms() {
        runBlocking { db.import(GAPS_PACK) }
        show(AnswerMethod.IN_MIND)
        val seen = mutableSetOf<String>()
        for (number in 1..4) {
            waitFor("Karta $number z 4")
            val item = question().item.id
            seen += item
            tap("Książka")
            waitFor("Brak notki o tym czasie.")
            when (item) {
                "volver.perf.2pl" -> {
                    waitFor("Pomocnicze haber i nieregularny imiesłów.")
                    // In the explanation and in the table of the tense.
                    compose.onAllNodesWithText("habéis", useUnmergedTree = true).assertCountEquals(2)
                    compose.onNodeWithText("habéis").assertDoesNotExist()
                    waitFor("Silnie nieregularna")
                    assertOnlyVisible("+ v")
                    assertOnlyVisible("· olver → uelto")
                    assertEquals(5, allTexts().count { it == "Brak danych" })
                }
                "ir.pret.1sg" -> waitFor("Brak objaśnienia budowy")
                "ser.subj.impf.1sg" -> {
                    waitFor("Pierwsza")
                    waitFor("Brak objaśnienia budowy")
                }
                "volver.imp.aff.2sg" -> waitFor("Nie dotyczy: Przykład")
            }
            tap("Wróć do karty")
            tap(REVEAL)
            tap("Umiem")
        }
        assertEquals(4, seen.size)
    }

    /** The table is offered only in a book, so whoever sees it has already been noted as helped. */
    @Test
    fun allTensesOpenFromTheBookAndReturnToIt() {
        runBlocking { db.import(CONSEGUIR_PACK) }
        show(AnswerMethod.TYPED)
        waitFor("Sprawdź")
        type("cons")
        compose.onNodeWithText(ALL_TENSES).assertDoesNotExist()
        tap("Książka")
        waitFor("Budowa formy")
        settle()
        compose.onNodeWithText(ALL_TENSES).assertDoesNotExist()
        tap("Wróć do karty")

        runBlocking { db.import(SECOND_TENSE_PACK) }
        val asked = question()
        tap("Książka")
        waitFor(ALL_TENSES)
        val other = if (asked.item.id == "conseguir.pret.3pl") "conseguiste" else "consiguieron"
        tapRow(other)
        compose.waitUntilExactlyOneExists(hasText(other) and hasStateDescription("rozwinięta"), TIMEOUT)
        settle()
        val before = question()
        val stored = db.dump()
        compose.onNodeWithText(ALL_TENSES).performScrollTo()
        val place = top(ALL_TENSES)
        tap(ALL_TENSES)
        compose.waitUntilExactlyOneExists(hasContentDescription("Wróć do książki"), TIMEOUT)
        waitFor("consiguió")
        // The other tense is unfolded here only and never becomes a part of the open book.
        compose.onNode(hasText("Presente") and hasClickAction()).performScrollTo().performClick()
        tapRow("consigo")
        settle()
        assertEquals(stored, db.dump())
        // Stays above the list, so there is nothing to scroll.
        compose.onNodeWithContentDescription("Wróć do książki").performClick()

        waitFor("Budowa formy")
        settle()
        compose.onNodeWithText(ALL_TENSES).assertIsFocused()
        assertRows(other to true)
        assertEquals(before, question())
        assertEquals("The book has not moved", place, top(ALL_TENSES), 1f)
        tap("Wróć do karty")
        waitForField("cons")
        waitFor(HELPED)
        assertEquals(0, attempts())
    }

    /** Approved in the app, so unlike [TestDatabase.import] it can be undone. */
    private fun approveGaps() = runBlocking {
        val imports = RoomPackImport(db.database, db.repository, JsonContentPackReader(), time)
        val pack = TestDatabase.accepted(imports.check(GAPS_PACK))
        assertEquals(ApprovalResult.Approved(10, 0), imports.approve(imports.save(pack).id, pack, emptyMap()))
    }

    private fun undoGaps() = runBlocking {
        val history = RoomChangeHistory(db.database, time)
        val preview = checkNotNull(history.preview(history.undoable.first().single().batchId))
        assertTrue(history.undo(preview) is UndoResult.Undone)
    }

    @Test
    fun checkedCardAndItsBookOutliveTheirWithdrawnForm() {
        approveGaps()
        show(AnswerMethod.TYPED)
        waitFor("Karta 1 z 4")
        val answer = question().answers.first()
        type("zzzz")
        tap("Sprawdź")
        waitFor("Do powtórki")
        tap("Książka")
        waitFor("Wróć do karty")
        undoGaps()
        restart()

        waitFor("Wróć do karty")
        assertTrue("Nothing is made up about withdrawn forms", "Brak danych" in allTexts())
        assertFalse(allTexts().any { answer in it })
        tap("Wróć do karty")
        waitFor("Do powtórki")
        waitFor("Twój wpis: zzzz")
        waitFor(answer)
        tap("Dalej")
        waitFor("Koniec sesji")
        waitFor("Pominięte bez oceny")
        assertEquals(1, attempts())
        assertEquals(3, db.long("SELECT COUNT(*) FROM session_occurrences WHERE phase = 'SKIPPED'"))
    }

    @Test
    fun openBookOfAWithdrawnUnansweredCardIsLeftWithoutAGrade() {
        approveGaps()
        show(AnswerMethod.IN_MIND)
        tap("Książka")
        waitFor("Wróć do karty")
        undoGaps()
        restart()
        waitFor("Koniec sesji")
        waitFor("Jeszcze bez odpowiedzi")
        compose.onNodeWithText("Wróć do karty").assertDoesNotExist()
        assertEquals(0, attempts())
        assertEquals(0, db.long("SELECT COUNT(*) FROM review_states"))
    }

    @Test
    fun undoingIsOfferedOnlyWhenThereIsAChange() {
        runBlocking { db.loadStarterDeck() }
        showSettings()
        waitFor("Importuj paczkę")
        compose.onNodeWithText("Cofnij zmianę treści").assertDoesNotExist()
        approveGaps()
        waitFor("Cofnij zmianę treści")
        undoGaps()
        waitUntilGone("Cofnij zmianę treści")
    }

    /** The button stands next to the kind of change, and all five parts of the sum are below them. */
    @Test
    fun breakdownLeavesRoomForTheListeningButton() {
        forcedSize = DpSize(360.dp, 800.dp)
        fontScale = 1f
        openRound()
        tap("Książka")
        tapRow("consiguió")
        val name = "Posłuchaj: consiguió, él / ella / usted"
        waitForRow("consiguió", isOpen = true)
        compose.onNodeWithText("· e → i", useUnmergedTree = true).performScrollTo()
        compose.waitForIdle()
        val button = compose.onNodeWithText(name).assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).fetchSemanticsNode()
        assertTrue("Whole on the screen", button.boundsInRoot.width >= button.size.width - 1f)
        val badge = compose.onNodeWithText("Zmiana w temacie").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("The badge ends before the button", badge.right <= button.boundsInRoot.left)
        // The only parts of this person that the unfolded first person does not have.
        for (part in listOf("· e → i", "+ ió")) {
            val bounds = compose.onNodeWithText(part, useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue("$part is below the button", bounds.top >= button.boundsInRoot.bottom)
        }
        for (part in listOf("cons", "· gu", "− ir")) {
            val both = compose.onAllNodesWithText(part, useUnmergedTree = true).assertCountEquals(2)
            both[1].assertIsDisplayed()
        }
    }

    @Test
    fun buttonsWithIconsBelowTheCardKeepTheirTextsInOneLine() {
        fontScale = 1f
        forcedSize = DpSize(360.dp, 800.dp)
        openRound()
        for ((width, scale) in listOf(360 to 1f, 320 to 1f, 360 to 1.3f)) {
            forcedSize = DpSize(width.dp, 800.dp)
            fontScale = scale
            compose.waitForIdle()
            val book = compose.onNodeWithText("Książka", useUnmergedTree = true)
            val results = mutableListOf<TextLayoutResult>()
            book.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
            assertEquals("$width dp, $scale", 1, results.single().lineCount)
            // Its name for a screen reader hides the text itself, so the height has to tell.
            val listen = compose.onNodeWithText("Posłuchaj: conseguir", useUnmergedTree = true).fetchSemanticsNode()
            assertEquals("$width dp, $scale", book.fetchSemanticsNode().size.height, listen.size.height)
            assertEquals("Side by side", top("Książka"), top("Posłuchaj: conseguir"), 0.5f)
        }
    }

    @Test
    fun bookIsReachableOnSmallScreenWithLargeText() {
        forcedSize = DpSize(320.dp, 560.dp)
        openRound()
        for (text in listOf("Książka", "Posłuchaj: conseguir")) {
            compose.onNodeWithText(text).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        tap("Książka")
        tapRow("consiguieron")
        waitForRow("consiguieron", isOpen = true)
        assertRows("conseguí" to true, "consiguieron" to true)
        for (text in listOf("conseguir", "conseguí, yo", "consiguieron, ellos / ellas / ustedes", "Viví tres años en Madrid.")) {
            compose.onNodeWithText("Posłuchaj: $text").performScrollTo().assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        }
        for (back in listOf(hasContentDescription("Wróć do karty"), hasText("Wróć do karty"))) {
            compose.onNode(back).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
    }

    // Today

    @Test
    fun chosenSetNamesItselfAndGivesTheRound() {
        runBlocking { db.loadStarterDeck() }
        showHome()
        waitFor("Wszystkie osoby")
        settings.settings.update { it.copy(practiceSet = FormFilter(persons = setOf(Person.SECOND_PLURAL))) }
        waitFor("vosotros/as")
        waitFor("10 kart")
        compose.onNodeWithText("10 kart · Różne czasowniki i osoby").assertDoesNotExist()
        tap("Ćwicz")
        waitFor("Wznów · karta 1/10")
        val round = checkNotNull(runBlocking { sessions.resume(ItemKind.FORM) })
        assertTrue(round.questions.all { it.item.id.endsWith(".2pl") })

        // The open round keeps its own set, and says so.
        compose.onNodeWithText("Ta runda ma jeszcze poprzedni zestaw", substring = true).assertDoesNotExist()
        settings.settings.update { it.copy(practiceSet = FormFilter(categories = setOf(VerbCategory.FUTURE))) }
        waitFor("Ta runda ma jeszcze poprzedni zestaw. Nowy zacznie się od następnej.")
        waitFor("Futuro simple")
        display(home = false)
        waitFor("Tylko vosotros/as")

        showHome()
        tap("Zakończ rundę")
        waitFor("Brak pasujących kart.")
        compose.onNodeWithText("Ćwicz").assertDoesNotExist()
    }

    @Test
    fun chosenVerbsAndKindsOfChangesAreNamedOnTheStartScreen() {
        runBlocking { db.loadStarterDeck() }
        val set = FormFilter(verbIds = setOf("hacer", "tener"), changeKinds = setOf(ChangeKind.STEM, ChangeKind.IRREGULAR))
        settings.settings.update { it.copy(practiceSet = set) }
        showHome()
        waitFor("Wszystkie osoby · Zmiana w temacie, Silnie nieregularna · 2 wybrane czasowniki")
    }

    @Test
    fun aSetSwitchedOffWholeSaysSoAndLeadsToTheList() {
        runBlocking {
            db.loadStarterDeck()
            db.repository.setFavorite("hacer", true)
        }
        settings.settings.update { it.copy(practiceSet = FormFilter(regularities = setOf(Regularity.IRREGULAR), favoritesOnly = true)) }
        showHome()
        waitFor("Wszystkie osoby · Tylko nieregularne · Ulubione")
        waitFor("6 kart")
        runBlocking { db.repository.setInPractice(PracticeTarget.VERB, "hacer", false) }
        waitFor("Wszystkie karty z tego zestawu są wyłączone z ćwiczeń.")
        tap("Pokaż wyłączone")
        assertEquals(1, switchedOffOpened)
        // The other reason for an empty set.
        settings.settings.update { it.copy(practiceSet = FormFilter(categories = setOf(VerbCategory.FUTURE))) }
        waitFor("Brak pasujących kart.")
        compose.onNodeWithText("Pokaż wyłączone").assertDoesNotExist()
    }

    /** Neither the switch nor the star touches the open question. */
    @Test
    fun bookSwitchesTheFormOffAndMarksTheVerb() {
        openRound()
        tap("Książka")
        waitFor("Budowa formy")
        val asked = question()
        tap("W ćwiczeniach: conseguí, yo")
        compose.waitUntil(TIMEOUT) {
            runBlocking { db.repository.practiceExclusions() } == PracticeExclusions(formIds = setOf("conseguir.pret.1sg"))
        }
        compose.onNodeWithText("W ćwiczeniach: conseguí, yo").assertIsOff()
        pause()
        compose.onNodeWithContentDescription("Dodaj do ulubionych").performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Usuń z ulubionych"), TIMEOUT)
        assertEquals(setOf("conseguir"), runBlocking { db.repository.favorites() })
        assertEquals(asked, question())
        assertEquals(0, attempts())
    }

    @Test
    fun emptyAndExhaustedPoolsOfferNoRound() {
        showHome()
        waitFor("Brak materiałów do ćwiczeń.")
        compose.onNodeWithText("Ćwicz").assertDoesNotExist()

        runBlocking { db.loadStarterDeck() }
        waitFor("Ćwicz")
        waitFor("10 kart · Różne czasowniki i osoby")
        db.execute("UPDATE verbs SET active = 0 WHERE id NOT IN ('hacer')")
        db.execute("UPDATE forms SET active = 0 WHERE person NOT IN ('1sg', '2sg', '2pl')")
        // Raw SQL bypasses Room, so it has to be told that tables have changed.
        db.database.invalidationTracker.refreshAsync()
        waitFor("Ćwicz 3")
        waitFor("3 karty")
        tap("Ćwicz 3")
        waitFor("Wznów · karta 1/3")

        show(AnswerMethod.IN_MIND)
        repeat(3) {
            waitFor("Karta ${it + 1} z 3")
            tap(REVEAL)
            tap("Umiem")
        }
        waitFor("Na dziś wszystko. Najbliższa powtórka: 22 grudnia.")
        compose.onNodeWithText("Nowa runda").assertDoesNotExist()
    }

    @Test
    fun roundForAFewMinutesLeavesTheUsualLengthAlone() {
        settings.settings.update { it.copy(roundSize = 5) }
        runBlocking { db.loadStarterDeck() }
        showHome()
        waitFor("5 kart · Różne czasowniki i osoby")
        compose.onNodeWithText("Zwykła").assertIsSelected()
        val before = settings.settings.value
        for ((minutes, cards) in listOf("5 min" to "33 karty", "10 min" to "40 kart", "3 min" to "20 kart")) {
            tap(minutes)
            waitFor("$cards · Różne czasowniki i osoby")
            compose.onNodeWithText(minutes).assertIsSelected()
            compose.onNodeWithText("Zwykła").assertIsNotSelected()
        }
        tap("Ćwicz")
        waitFor("Wznów · karta 1/20")
        compose.onNodeWithText("3 min").assertDoesNotExist()
        assertEquals(before, settings.settings.value)

        tap("Zakończ rundę")
        waitFor("5 kart · Różne czasowniki i osoby")
        compose.onNodeWithText("Zwykła").assertIsSelected()
        tap("Ćwicz")
        waitFor("Wznów · karta 1/5")
    }

    @Test
    fun timesWithTheSameNumberOfCardsAreOfferedOnce() {
        settings.settings.update { it.copy(newPerDay = 5) }
        runBlocking { db.loadStarterDeck() }
        showHome()
        waitFor("3 min")
        for (minutes in listOf(5, 10)) compose.onNodeWithText("$minutes min").assertDoesNotExist()
    }

    @Test
    fun timesStandInPairsOnASmallScreenWithLargeText() {
        forcedSize = DpSize(320.dp, 560.dp)
        fontScale = 2f
        runBlocking { db.loadStarterDeck() }
        showHome()
        val times = listOf("Zwykła", "3 min", "5 min", "10 min")
        times.forEach(::waitFor)
        for (time in times) {
            compose.onNodeWithText(time).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).assert(hasClickAction())
        }
        assertEquals(top("Zwykła"), top("3 min"))
        assertEquals(top("5 min"), top("10 min"))
        assertTrue(top("3 min") < top("5 min"))
    }

    @Test
    fun newFormsOfTheDayRunOutAndMoreCanBeAskedFor() {
        settings.settings.update { it.copy(newPerDay = 5) }
        runBlocking { db.loadStarterDeck() }
        showHome()
        waitFor("5 kart · Różne czasowniki i osoby")
        tap("Ćwicz 5")
        waitFor("Wznów · karta 1/5")

        show(AnswerMethod.IN_MIND)
        repeat(5) {
            waitFor("Karta ${it + 1} z 5")
            tap(REVEAL)
            tap("Umiem")
        }
        val done = "Dzisiejsze nowe formy masz już za sobą. Najbliższa powtórka: 22 grudnia."
        waitFor(done)
        compose.onNodeWithText("Nowa runda").assertDoesNotExist()
        tap("Zakończ")

        showHome()
        waitFor(done)
        tap("Ćwicz więcej nowych")
        waitFor("Wznów · karta 1/10")
    }

    @Test
    fun summaryAndTodayFollowTheDayWithoutBeingReopened() {
        runBlocking { db.loadStarterDeck() }
        db.execute("UPDATE forms SET active = 0 WHERE id NOT IN ('hacer.pret.1sg', 'hacer.pret.2sg')")
        show(AnswerMethod.IN_MIND)
        repeat(2) {
            waitFor("Karta ${it + 1} z 2")
            tap(REVEAL)
            tap("Umiem")
        }
        val nothingYet = "Na dziś wszystko. Najbliższa powtórka: 22 grudnia."
        waitFor(nothingYet)

        moveTo("2026-12-22T00:01")
        waitFor("Nowa runda")
        waitUntilGone(nothingYet)
        compose.onNodeWithText("Samodzielnie poprawne: 2 z 2").assertExists()

        showHome()
        waitFor("Ćwicz 2")
        moveTo("2026-12-21T23:59")
        waitFor(nothingYet)
        compose.onNodeWithText("Ćwicz 2").assertDoesNotExist()
    }

    @Test
    fun longQueueOfMistakesIsNotPromisedAtOnce() {
        runBlocking {
            db.loadStarterDeck()
            val first = answerRound(wrong = 10)
            // Hidden for one round, so that other cards can fail too.
            db.execute("UPDATE forms SET active = 0 WHERE id IN (${first.joinToString { "'$it'" }})")
            answerRound(wrong = 2)
            db.execute("UPDATE forms SET active = 1")
        }
        val button = "Powtórz błędy · 10 z 12 form"

        display(home = false)
        waitFor("Samodzielnie poprawne: 8 z 10")
        waitFor("Do powtórki z tej rundy")
        waitFor("Wszystkie zaległe błędy w tym zestawie: 12")
        tap(button)
        waitFor("Karta 1 z 10")
    }

    @Test
    fun themeThatCannotBeStoredKeepsTheOldOneAndCanBeRetried() {
        val message = "Nie udało się zapisać motywu. Został poprzedni."
        runBlocking { db.loadStarterDeck() }
        showSettings()
        waitFor("Ciemny")
        settings.failWrites = true
        tap("Ciemny")
        waitFor(message)
        compose.onNodeWithText("Jak w systemie").assertIsSelected()
        settings.failWrites = false
        tap("Ponów zapis motywu")
        waitUntilGone(message)
        assertEquals(ThemeChoice.DARK, settings.settings.value.theme)
        compose.onNodeWithText("Ciemny").assertIsSelected()
    }

    @Test
    fun summaryShowsTheWallTheTensesAndOpensForms() {
        settings.settings.update { it.copy(dailyGoal = 10) }
        runBlocking {
            db.loadStarterDeck()
            answerRound(wrong = 1)
        }
        display(home = false)
        waitFor("Samodzielnie poprawne: 9 z 10")
        compose.waitUntilExactlyOneExists(hasContentDescription("Cel dzienny osiągnięty: 10 z 10 odpowiedzi. Seria: 1 dzień"), TIMEOUT)
        waitFor("Każda płytka pokazuje, jaki czas ćwiczysz.")
        val tense = VerbCategory.PRETERITE.nameEs
        compose.waitUntilExactlyOneExists(hasText(tense) and hasText("9 z 10"), TIMEOUT)
        waitFor("Z pomocą")
        waitFor("Błędy akcentu")

        val missed = hasText(" · $tense", substring = true) and hasClickAction()
        compose.onNode(missed).performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.waitUntil(TIMEOUT) { shownTense?.second == VerbCategory.PRETERITE }
        compose.waitUntilExactlyOneExists(hasContentDescription("Wróć do książki"), TIMEOUT)
        compose.onNodeWithContentDescription("Wróć do książki").performClick()
        waitFor("Samodzielnie poprawne: 9 z 10")
        compose.onNode(missed).assertIsDisplayed()
    }

    @Test
    fun endOfTheRoundAndTheGoalFitASmallScreenWithLargeText() {
        settings.settings.update { it.copy(dailyGoal = 10) }
        forcedSize = DpSize(320.dp, 640.dp)
        fontScale = 2f
        runBlocking {
            db.loadStarterDeck()
            answerRound(wrong = 1)
        }
        for (isDark in listOf(false, true)) {
            darkTheme = isDark
            display(home = false)
            for (text in listOf("Każda płytka pokazuje, jaki czas ćwiczysz.", "Koniec sesji", "Samodzielnie poprawne: 9 z 10", "Do powtórki z tej rundy")) {
                waitFor(text)
                compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
            }
            for (text in listOf(" · ${VerbCategory.PRETERITE.nameEs}", "Powtórz błędy", "Zakończ")) {
                compose.onNode(hasText(text, substring = true) and hasClickAction()).performScrollTo()
                    .assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            }
            showHome()
            val wall = hasContentDescription("Cel dzienny osiągnięty: 10 z 10", substring = true)
            compose.waitUntilExactlyOneExists(wall, TIMEOUT)
            compose.onNode(wall).performScrollTo().assertIsDisplayed()
        }
    }

    /** The set may change on "Dzisiaj" while a round is open. */
    @Test
    fun afterTheRoundANewOneTakesTheNewSetAndMistakesStay() {
        runBlocking { db.loadStarterDeck() }
        db.execute("UPDATE verbs SET active = 0 WHERE id <> 'hacer'")
        val old = FormFilter(persons = setOf(Person.FIRST_SINGULAR, Person.SECOND_SINGULAR))
        settings.settings.update { it.copy(practiceSet = old) }
        runBlocking { sessions.start(SessionRequest(ItemKind.FORM, SessionFilter(old))) }
        settings.settings.update { it.copy(practiceSet = FormFilter(persons = setOf(Person.SECOND_PLURAL))) }
        display(home = false)
        for (number in 1..2) {
            waitFor("Karta $number z 2")
            tap(REVEAL)
            tap(if (number == 1) "Powtórz" else "Umiem")
        }
        waitFor("Samodzielnie poprawne: 1 z 2")
        waitFor("Powtórz błędy · 1 forma")
        tap("Nowa runda")
        waitFor("Karta 1 z 1")
        assertEquals("hacer.pret.2pl", question().item.id)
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
        assertEquals("Grades are kept", 1, attempts())
    }

    // Multiple choice

    @Test
    fun chosenOptionIsGradedAndMarkedNotOnlyByColour() {
        openRound(AnswerMethod.MULTIPLE_CHOICE)
        waitFor("conseguí")
        val options = options()
        assertEquals("Without repetitions", 4, options.toSet().size)
        methodButton().assert(hasText("Wybieram"))
        restart()
        waitFor("conseguí")
        assertEquals("The same after a restart", options, options())

        val wrong = options.first { it != "conseguí" }
        tap(wrong)
        waitFor("Dalej")
        assertEquals(1, attempts())
        compose.onNode(hasStateDescription("poprawna odpowiedź")).assert(hasText("conseguí"))
        compose.onNode(hasStateDescription("Twój wybór, błędny")).assert(hasText(wrong))
        restart()
        waitFor("Dalej")
        assertEquals("The options keep their places", options, options().filter { it in options }.takeLast(4))

        tap(UNDO)
        waitUntilGone("Dalej")
        assertEquals(options, options())
        tap("conseguí")
        waitFor("Dalej")
        compose.onNode(hasStateDescription("Twój wybór, poprawny")).assert(hasText("conseguí"))
        assertEquals("One of them was taken back", 1, db.long("SELECT COUNT(*) FROM attempts WHERE voidedAt IS NULL"))
        tap("Dalej")
        waitFor("Karta 2 z 10")
    }

    @Test
    fun tooSmallLibraryAsksInMind() {
        runBlocking { db.import(GAPS_PACK) }
        show(AnswerMethod.MULTIPLE_CHOICE)
        waitFor("Karta 1 z 4")
        waitFor(NO_OPTIONS)
        tap(REVEAL)
        tap("Umiem")
        waitFor("Karta 2 z 4")
        waitFor(NO_OPTIONS)
        assertEquals("Reported as what it was", 1, db.long("SELECT COUNT(*) FROM attempts WHERE answerMethod = 'IN_MIND'"))
        assertEquals("The choice of the user stays", AnswerMethod.MULTIPLE_CHOICE, question().answerMethod)
    }

    // Audio only

    @Test
    fun audioCardIsHeardAndKeepsItsText() {
        openRound(AnswerMethod.AUDIO_ONLY)
        waitFor("Posłuchaj ponownie")
        compose.waitUntil(TIMEOUT) { speaker.heard.isNotEmpty() }
        settle()
        assertEquals("Once", listOf("conseguir"), speaker.heard)
        assertFalse("The infinitive is the question", allTexts().any { "conseguir" in it || "zdobyć" in it })
        tap(SHOW_MEANING)
        waitUntilGone(SHOW_MEANING)
        assertFalse(allTexts().any { "conseguir" in it })
        tap("Pokaż tekst bezokolicznika")
        waitFor("conseguir")
        assertFalse("It is no help", question().helped)

        tap("Książka")
        tap("Wróć do karty")
        waitFor("Posłuchaj ponownie")
        settle()
        assertEquals("Coming back does not repeat it", listOf("conseguir"), speaker.heard)

        tap(REVEAL)
        waitFor("Umiem")
        waitFor("conseguí")
        assertEquals("Although reading at once is off", listOf("conseguir", "conseguí"), speaker.heard)
        tap("Umiem")
        waitFor("Karta 2 z 10")
        compose.waitUntil(TIMEOUT) { speaker.heard.size == 3 }
        assertEquals("aprender", speaker.heard.last())
        assertEquals(1, db.long("SELECT COUNT(*) FROM attempts WHERE answerMethod = 'AUDIO_ONLY'"))
    }

    @Test
    fun audioCardWithoutVoiceIsAskedInMind() {
        speaker.isAvailable.value = false
        openRound(AnswerMethod.AUDIO_ONLY)
        waitFor(NO_VOICE)
        waitFor("conseguir")
        assertMethods("W myślach", "Wpisuję", "Wybieram")
        tap(REVEAL)
        tap("Umiem")
        waitFor("Karta 2 z 10")
        assertEquals("Reported as what it was", 1, db.long("SELECT COUNT(*) FROM attempts WHERE answerMethod = 'IN_MIND'"))
        assertEquals(emptyList<String>(), speaker.heard)

        // Installed in the meantime.
        speaker.isAvailable.value = true
        waitUntilGone(NO_VOICE)
        waitFor("Posłuchaj ponownie")
        compose.waitUntil(TIMEOUT) { speaker.heard == listOf("aprender") }
        methodButton().assert(hasText("Ze słuchu"))

        speaker.isAvailable.value = false
        waitFor(NO_VOICE)
        tap("Jak zainstalować głos")
        waitFor("Długość rundy")
    }

    @Test
    fun lookingForVoiceDoesNotGiveTheInfinitiveAway() {
        speaker.isSearching.value = true
        speaker.isAvailable.value = false
        openRound(AnswerMethod.AUDIO_ONLY)
        waitFor("Szukam głosu hiszpańskiego…")
        assertFalse(allTexts().any { "conseguir" in it })
        compose.onNodeWithText(NO_VOICE).assertDoesNotExist()
        speaker.isSearching.value = false
        waitFor(NO_VOICE)
    }

    // Spoken answers

    private fun hear(vararg words: String) {
        compose.waitUntil(TIMEOUT) { speech.onEnd != null }
        compose.runOnUiThread { speech.end(Heard.Words(words.toList())) }
    }

    @Test
    fun spokenAnswerIsGradedOnlyWhenItIsRight() {
        speech.support.value = SpeechSupport.READY
        openRound(AnswerMethod.SPOKEN)
        waitFor(SPEAK)
        assertNull("The microphone waits for a tap", speech.onEnd)
        assertFalse(allTexts().any { "conseguí" in it })
        tap("Posłuchaj: conseguir")
        assertEquals("conseguir", speaker.reading)
        tap(SPEAK)
        waitFor("Słucham…")
        assertNull("The phone must not hear itself", speaker.reading)

        hear("consigue")
        waitFor("Telefon usłyszał: consigue. To nie ta forma albo telefon się pomylił. Powiedz jeszcze raz lub odkryj odpowiedź.")
        assertEquals("It may be a mistake of the phone", 0, attempts())
        tap(SPEAK)
        tap("Zakończ mówienie")
        waitFor("Telefon nic nie usłyszał. Powiedz jeszcze raz lub odkryj odpowiedź.")

        tap(SPEAK)
        hear("yo conseguí")
        waitFor("Dalej")
        waitFor("Oceniono: 1")
        assertEquals(1, db.long("SELECT COUNT(*) FROM attempts WHERE answerMethod = 'SPOKEN' AND result = 'CORRECT'"))
        assertEquals("Nothing heard is kept", 0, db.long("SELECT COUNT(*) FROM session_occurrences WHERE draftText <> ''"))
        tap("Dalej")
        waitFor("Karta 2 z 10")
        waitFor(SPEAK)
        assertFalse("A new question starts afresh", allTexts().any { "usłyszał" in it })
    }

    @Test
    fun unrecognisedAnswerCanBeConfirmedAndTakenBack() {
        speech.support.value = SpeechSupport.READY
        openRound(AnswerMethod.SPOKEN)
        waitFor(SPEAK)
        val key = question().key
        fun confirmIsRefused() {
            compose.onNodeWithText(SAID_IT).assertDoesNotExist()
            pause()
            compose.runOnUiThread { model.confirmSpoken(key) }
            compose.waitForIdle()
            assertEquals(0, attempts())
        }
        confirmIsRefused()
        tap(SPEAK)
        waitFor("Słucham…")
        confirmIsRefused()
        tap("Zakończ mówienie")
        waitFor("Telefon nic nie usłyszał. Powiedz jeszcze raz lub odkryj odpowiedź.")
        confirmIsRefused()

        tap(SPEAK)
        hear("consigue")
        waitFor(SAID_IT)
        assertFalse(allTexts().any { "conseguí" in it })
        settle()
        tap(SAID_IT)
        waitFor("Dobrze!")
        waitFor("conseguí")
        waitFor("Karta 1 z 10")
        assertEquals(1, attempts())
        assertEquals(1, db.long("SELECT COUNT(*) FROM attempts WHERE answerMethod = 'SPOKEN' AND result = 'CORRECT' AND NOT helped"))
        assertEquals(0, db.long("SELECT COUNT(*) FROM session_occurrences WHERE draftText <> ''"))

        tap(UNDO)
        waitFor("Umiem")
        assertEquals(1, db.long("SELECT COUNT(*) FROM attempts WHERE voidedAt IS NOT NULL"))
        assertEquals("REVEALED", question().phase.name)
        tap("Powtórz")
        waitFor("Karta 2 z 10")
        assertEquals(1, db.long("SELECT COUNT(*) FROM attempts WHERE voidedAt IS NULL AND result = 'WRONG'"))
    }

    @Test
    fun spokenCardCanBeRevealedAndJudged() {
        speech.support.value = SpeechSupport.READY
        openRound(AnswerMethod.SPOKEN)
        tap(SPEAK)
        waitFor("Słucham…")
        val book = top("Książka")
        tap(REVEAL)
        waitFor("Umiem")
        assertNull("The microphone is off", speech.onEnd)
        assertEquals("Nothing below the card has moved", book, top("Książka"), 0.5f)
        tap("Powtórz")
        waitFor("Karta 2 z 10")
        assertEquals(1, db.long("SELECT COUNT(*) FROM attempts WHERE answerMethod = 'SPOKEN' AND result = 'WRONG'"))
    }

    @Test
    fun microphoneIsOffInTheBackgroundAndWithoutConsent() {
        speech.support.value = SpeechSupport.READY
        isMicrophoneAllowed = false
        openRound(AnswerMethod.SPOKEN)
        tap(SPEAK)
        waitFor("Otwórz ustawienia aplikacji")
        assertNull(speech.onEnd)

        isMicrophoneAllowed = true
        tap(SPEAK)
        waitFor("Słucham…")
        waitUntilGone("Otwórz ustawienia aplikacji")
        compose.runOnUiThread { lifecycle.lifecycle.currentState = Lifecycle.State.STARTED }
        waitUntilGone("Słucham…")
        assertNull(speech.onEnd)
        assertEquals(1, speech.releases)
        compose.runOnUiThread { lifecycle.lifecycle.currentState = Lifecycle.State.RESUMED }
        waitFor(SPEAK)
    }

    @Test
    fun phoneWithoutRecognitionAsksInMindAndOffersTheLanguage() {
        openRound(AnswerMethod.SPOKEN)
        waitFor(NO_SPEECH)
        assertMethods("W myślach", "Wpisuję", "Wybieram", "Ze słuchu")
        speech.support.value = SpeechSupport.LANGUAGE_MISSING
        tap("Co można zrobić")
        waitFor("Długość rundy")
        pause()
        tapOption("Pobierz hiszpański")
        assertEquals(1, speech.downloads)

        speech.support.value = SpeechSupport.READY
        waitUntilGone(NO_SPEECH)
        waitFor(SPEAK)
        methodButton().assert(hasText("Mówię"))
    }

    @Test
    fun speakingIsReachableOnSmallScreenWithLargeText() {
        speech.support.value = SpeechSupport.READY
        forcedSize = DpSize(320.dp, 560.dp)
        openRound(AnswerMethod.SPOKEN)
        waitFor(SPEAK)
        compose.onNodeWithText(SPEAK).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText("Książka").performScrollTo().assertIsDisplayed()
    }

    // Hardware keyboard

    @Test
    fun keysRevealRateAndTakeBack() {
        openRound()
        waitFor(REVEAL)
        press(Key.Two)
        assertEquals("Not a key of this stage", "QUESTION", question().phase.name)
        press(Key.Spacebar)
        waitFor("Umiem")
        press(Key.Two)
        waitFor("Karta 2 z 10")
        press(Key.Enter)
        waitFor("Umiem")
        press(Key.DirectionLeft)
        waitFor("Karta 3 z 10")
        assertEquals(2, attempts())

        press(Key.U)
        waitFor("Karta 2 z 10")
        waitFor("Umiem")
        assertEquals(1, db.long("SELECT COUNT(*) FROM attempts WHERE voidedAt IS NOT NULL"))
        press(Key.DirectionRight)
        waitFor("Karta 3 z 10")

        press(Key.B)
        waitFor("Budowa formy")
        press(Key.B)
        waitFor(REVEAL)
        press(Key.R)
        assertEquals(listOf("hacer"), speaker.heard)
        press(Key.Spacebar)
        waitFor("Umiem")
    }

    @Test
    fun heldAndModifiedKeysDoNothingMore() {
        openRound()
        waitFor(REVEAL)
        pause()
        compose.onNode(isRoot()).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }
        settle()
        assertEquals(emptyList<String>(), speaker.heard)

        compose.onNode(isRoot()).performKeyInput { keyDown(Key.Spacebar) }
        settle()
        assertEquals("Only when it is released", "QUESTION", question().phase.name)
        compose.onNode(isRoot()).performKeyInput {
            advanceEventTime(2_000)
            keyUp(Key.Spacebar)
        }
        waitFor("Umiem")
        settle()
        assertEquals(0, attempts())
    }

    @Test
    fun digitsChooseOptions() {
        openRound(AnswerMethod.MULTIPLE_CHOICE)
        waitFor("conseguí")
        press(listOf(Key.One, Key.Two, Key.Three, Key.Four)[options().indexOf("conseguí")])
        waitFor("Dalej")
        waitFor("Oceniono: 1")
        press(Key.Enter)
        waitFor("Karta 2 z 10")
    }

    @Test
    fun fieldTakesEveryKeyWhileTyping() {
        openRound(AnswerMethod.TYPED)
        waitFor("Wpisz formę bez yo")
        compose.waitUntil(TIMEOUT) { keyboardRequest != null }
        for (key in listOf(Key.R, Key.B, Key.U, Key.One)) press(key)
        waitForField("rbu1")
        assertEquals(emptyList<String>(), speaker.heard)
        press(Key.Enter)
        waitFor("Dalej")
        settle()
        assertEquals("The same press does not leave the result", 0, question().key.position)
        press(Key.Enter)
        waitFor("Karta 2 z 10")
    }

    // Layout

    @Test
    fun allMethodsAreInOneButtonOfTheHeader() {
        ordinaryScreen(411, 800)
        openRound()
        waitFor(REVEAL)
        methodButton().assertIsDisplayed().assertHeightIsAtLeast(48.dp).assert(hasText("W myślach"))
        val centre = methodButton().fetchSemanticsNode().boundsInRoot.center.y
        val options = compose.onNodeWithContentDescription("Opcje ćwiczeń").fetchSemanticsNode().boundsInRoot.center.y
        assertEquals("In the row of the title", options, centre, 1f)
        val card = top(REVEAL)

        speech.support.value = SpeechSupport.READY
        compose.waitForIdle()
        assertEquals("The fifth method moves nothing", card, top(REVEAL), 0.5f)
        for (method in listOf("Wpisuję", "Wybieram", "Ze słuchu", "Mówię")) compose.onNodeWithText(method).assertDoesNotExist()
        assertMethods("W myślach", "Wpisuję", "Wybieram", "Ze słuchu", "Mówię")

        switchMethod("Wybieram")
        waitFor("conseguí")
        tap("conseguí")
        waitFor("Dalej")
        methodButton().assertIsNotEnabled()
    }

    /** The title would break in the middle of the word if the button stood next to it. */
    @Test
    fun methodsHaveARowOfTheirOwnOnNarrowScreen() {
        ordinaryScreen(320, 760)
        openRound()
        waitFor(REVEAL)
        val title = compose.onNodeWithText("Ćwicz").fetchSemanticsNode().boundsInRoot
        assertTrue(methodButton().fetchSemanticsNode().boundsInRoot.top >= title.bottom)
        switchMethod("Wpisuję")
        waitFor("Sprawdź")
    }

    private fun assertMethods(vararg names: String) {
        pause()
        methodButton().performScrollTo().performClick()
        compose.waitUntilNodeCount(hasAnyAncestor(isPopup()) and hasClickAction(), names.size, TIMEOUT)
        for (name in names) compose.onNode(hasText(name) and hasAnyAncestor(isPopup())).assertExists()
        Espresso.pressBack()
        compose.waitUntilDoesNotExist(isPopup(), TIMEOUT)
    }

    /** Neither the options nor "Dalej" may move under the finger, whatever the result says. */
    private fun assertChoiceMovesNothing(prepare: () -> Unit, option: String) {
        prepare()
        waitFor("conseguí")
        pause()
        val before = options().associateWith { top(it) }
        assertEquals(4, before.size)
        val person = top("yo")
        val book = top("Książka")
        tap(if (option == "WRONG") before.keys.first { it != "conseguí" } else option)
        waitFor("Dalej")
        compose.waitForIdle()
        for ((text, place) in before) assertEquals(text, place, optionTop(text), 1f)
        assertEquals("The person", person, top("yo"), 1f)
        assertEquals("Below the options", book, top("Książka"), 1f)
        assertTrue(isShownWhole("Dalej"))
    }

    /** The solution on the card repeats the text of an option, which stands lower. */
    private fun optionTop(text: String) =
        compose.onAllNodesWithText(text).fetchSemanticsNodes().maxOf { it.positionInRoot.y }

    @Test
    fun rightChoiceMovesNothing() {
        ordinaryScreen(411, 860)
        assertChoiceMovesNothing({ openRound(AnswerMethod.MULTIPLE_CHOICE) }, "conseguí")
    }

    @Test
    fun wrongChoiceMovesNothing() {
        ordinaryScreen(411, 860)
        assertChoiceMovesNothing({ openRound(AnswerMethod.MULTIPLE_CHOICE) }, "WRONG")
    }

    @Test
    fun choiceMovesNothingWithSlightlyLargerText() {
        ordinaryScreen(448, 997)
        fontScale = 1.3f
        assertChoiceMovesNothing({ openRound(AnswerMethod.MULTIPLE_CHOICE) }, "WRONG")
    }

    @Test
    fun choiceWithExamplesMovesNothingOnLargePhone() {
        ordinaryScreen(448, 997)
        assertChoiceMovesNothing({ openRoundWithExamples(AnswerMethod.MULTIPLE_CHOICE) }, "conseguí")
        compose.onNodeWithText("Posłuchaj: $TICKETS").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun longRuleMovesNothingAndIsShownWhole() {
        ordinaryScreen(448, 997)
        val rule = "Bardzo długa reguła o odmianie tego czasownika. ".repeat(12).trim()
        val prepare = {
            runBlocking { db.loadStarterDeck() }
            db.execute("UPDATE builds SET rulePl = '$rule'")
            showFirstRound(AnswerMethod.MULTIPLE_CHOICE)
        }
        assertChoiceMovesNothing(prepare, "conseguí")
        val shown = compose.onNodeWithText(rule).performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        shown.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertFalse(layouts.single().hasVisualOverflow)
    }

    @Test
    fun rightSpokenAnswerKeepsTheButtonAtTheBottom() {
        ordinaryScreen(411, 860)
        speech.support.value = SpeechSupport.READY
        openRound(AnswerMethod.SPOKEN)
        waitFor(SPEAK)
        val book = top("Książka")
        tap(SPEAK)
        hear("conseguí")
        waitFor("Dalej")
        compose.waitForIdle()
        assertEquals(book, top("Książka"), 1f)
        assertTrue(isShownWhole("Dalej"))
    }

    @Test
    fun bothTypingButtonsStandInOneRowAboveTheKeyboard() {
        shownKeyboard = 300.dp
        speech.support.value = SpeechSupport.READY
        for ((width, height) in listOf(411 to 860, 448 to 997)) {
            ordinaryScreen(width, height)
            if (owner == null) openRound(AnswerMethod.TYPED) else restart()
            waitFor("Sprawdź")
            compose.waitUntil(TIMEOUT) { isShownWhole("Sprawdź") && isShownWhole("Nie wiem") }
            assertEquals(top("Sprawdź"), top("Nie wiem"), 1f)
            compose.onNodeWithText("Nie wiem").assertHeightIsAtLeast(56.dp)
            assertEquals("One line", 1, linesOf("Nie wiem"))
            assertTrue("The accents too", isShownWhole("ñ"))
        }
    }

    private fun linesOf(text: String): Int {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().lineCount
    }

    @Test
    fun accentIsPutOnAndTakenOffWithoutMovingTheCursor() {
        ordinaryScreen(411, 860)
        openRound(AnswerMethod.TYPED)
        waitFor("Wpisz słowo, aby postawić akcent")
        type("hablo")
        field().performTextInputSelection(TextRange(5))
        val vowels = compose.onAllNodes(hasText("postaw akcent", substring = true)).fetchSemanticsNodes()
        assertEquals("Both alike, so neither is suggested", 1, vowels.map { it.config[SemanticsProperties.StateDescription] }.toSet().size)
        tapVowel("o, postaw akcent: ó, litera 5 z 5")
        assertField("habló", TextRange(5))
        compose.onNodeWithText("ó, usuń akcent: o, litera 5 z 5").assert(hasStateDescription("z akcentem"))

        restart()
        waitForField("habló")
        assertField("habló", TextRange(5))
        tapVowel("ó, usuń akcent: o, litera 5 z 5")
        assertField("hablo", TextRange(5))
        compose.onNodeWithText("o, postaw akcent: ó, litera 5 z 5")
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).assert(hasStateDescription("bez akcentu"))
    }

    @Test
    fun longWordIsScrolledWhileTheOtherKeysStay() {
        ordinaryScreen(411, 860)
        // The keyboard of the device opens after a random delay, and until the page has followed it may cover the keys.
        shownKeyboard = 300.dp
        openRound(AnswerMethod.TYPED)
        waitFor("Sprawdź")
        type("esforcemonos")
        compose.waitUntil(TIMEOUT) { isShownWhole("ñ") && isShownWhole("ü") }
        assertTrue("The newest letters are in view", isShownWhole("o, postaw akcent: ó, litera 11 z 12"))
        compose.onNodeWithText("e, postaw akcent: é, litera 1 z 12").performScrollTo().assertIsDisplayed()
        for (key in listOf("ñ", "ü")) assertTrue(isShownWhole(key))
        tapVowel("e, postaw akcent: é, litera 7 z 12")
        waitForField("esforcémonos")
        field().performTextInputSelection(TextRange(12))
        tapKey("ü")
        waitForField("esforcémonosü")
    }

    /** What was once found only after scrolling by hand: the field and "Sprawdź" of a new card above the keyboard. */
    @Test
    fun newCardScrollsToTheFieldAboveTheKeyboardWithLargeText() {
        forcedSize = DpSize(320.dp, 760.dp)
        shownKeyboard = 300.dp
        openRound(AnswerMethod.TYPED)
        waitFor("Sprawdź")
        val edge = with(compose.density) { (forcedSize!!.height - shownKeyboard).toPx() }
        for (node in listOf(field(), compose.onNodeWithText("Sprawdź"))) {
            compose.waitUntil(TIMEOUT) {
                val bounds = node.fetchSemanticsNode().boundsInRoot
                bounds.top > 0 && bounds.bottom <= edge + 1 && bounds.height > 0
            }
        }
    }

    /** The menu says how the card is really asked, and choosing it there makes it permanent. */
    @Test
    fun menuOfMethodsWithoutVoiceShowsTheReplacement() {
        speaker.isAvailable.value = false
        forcedSize = DpSize(320.dp, 560.dp)
        openRound(AnswerMethod.AUDIO_ONLY)
        waitFor(NO_VOICE)
        methodButton().assert(hasText("W myślach"))
        assertMethods("W myślach", "Wpisuję", "Wybieram")
        switchMethod("W myślach")
        waitUntilGone(NO_VOICE)
        assertEquals(AnswerMethod.IN_MIND, settings.settings.value.answerMethod)
    }

    @Test
    fun optionsAreReachableOnSmallScreenWithLargeText() {
        forcedSize = DpSize(320.dp, 560.dp)
        openRound(AnswerMethod.MULTIPLE_CHOICE)
        waitFor("conseguí")
        for (option in options()) {
            compose.onNodeWithText(option).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
    }

    /** The keyboard of the device opens as well and takes its part of this height. */
    @Test
    fun everythingIsReachableOnSmallScreenWithLargeText() {
        forcedSize = DpSize(320.dp, 560.dp)
        openRound(AnswerMethod.TYPED)
        waitFor("Wpisz formę bez yo")
        waitForKeyboard()
        field().performScrollTo().assertIsDisplayed()
        type("trabajo")
        val vowels = listOf("a, postaw akcent: á, litera 3 z 7", "a, postaw akcent: á, litera 5 z 7", "o, postaw akcent: ó, litera 7 z 7")
        // Scrolling to a vowel moves only the row of the word, so the page has to show the bar first.
        compose.onNodeWithText("ñ").performScrollTo()
        for (key in vowels + listOf("ñ", "ü")) {
            compose.onNodeWithText(key).performScrollTo().assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
        for (button in listOf("Sprawdź", "Nie wiem", "Wpisuję")) {
            compose.onNodeWithText(button).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        switchMethod("W myślach")
        tap(REVEAL)
        waitFor("Umiem")
        for (button in listOf("Powtórz", "Umiem")) {
            compose.onNodeWithText(button).performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(56.dp)
        }
    }

    /** With the real keyboard open. Nothing is scrolled by the test before the notice is looked for. */
    @Test
    fun noticeIsVisibleOnSmallScreenWithLargeText() {
        forcedSize = DpSize(320.dp, 560.dp)
        refuseWithKeyboardOpen()
        // The notice stays, but may be scrolled away before the next refusal.
        compose.onNodeWithText("conseguir").performScrollTo()
        assertFalse(isShownWhole(TOO_LONG))
        field().performTextInput("m")
        compose.waitUntil(TIMEOUT) { isShownWhole(TOO_LONG) }
        compose.onNodeWithText("Sprawdź").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        tap("Sprawdź")
        waitFor("Do powtórki")
        assertEquals(1, attempts())
    }

    @Test
    fun noticeAndCheckButtonAreVisibleTogetherOnOrdinaryScreen() {
        forcedSize = DpSize(411.dp, 860.dp)
        fontScale = 1f
        refuseWithKeyboardOpen()
        compose.waitUntil(TIMEOUT) { isShownWhole("Sprawdź") }
        assertTrue(isShownWhole(TOO_LONG))
    }

    private fun refuseWithKeyboardOpen() {
        openRound(AnswerMethod.TYPED)
        waitFor("Wpisz formę bez yo")
        waitForKeyboard()
        val full = "m".repeat(120)
        type(full)
        field().performTextInput("m")
        waitFor(TOO_LONG)
        compose.waitUntil(TIMEOUT) { isShownWhole(TOO_LONG) }
        assertField(full, TextRange(120))
    }

    /** Not cut off by the edge of the scrolled area, which ends above the keyboard. */
    private fun isShownWhole(text: String): Boolean {
        val node = compose.onNodeWithText(text).fetchSemanticsNode()
        return node.boundsInRoot.height >= node.size.height - 1f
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
                    tap("Książka")
                    waitFor("Forma nieosobowa")
                    waitFor("Brak objaśnienia budowy")
                    waitFor("Posłuchaj: oyendo")
                    tap("Wróć do karty")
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

    private var keyboardRequest: PlatformTextInputMethodRequest? = null
    private var isHome by mutableStateOf(false)
    private var switchedOffOpened = 0
    private var shownTense by mutableStateOf<Pair<String, VerbCategory>?>(null)
    private var forcedSize by mutableStateOf<DpSize?>(null)
    private var fontScale by mutableStateOf(2f)

    /** The height of a keyboard that is only pretended, so that it is the same on every device. */
    private var shownKeyboard = 0.dp
    private var darkTheme by mutableStateOf(false)
    private var clock: TimeSource = TimeSource.Monotonic
    private lateinit var model: PracticeViewModel
    private var keyboardHeight = 0
    private var hasContent = false

    private fun openRound(method: AnswerMethod = AnswerMethod.IN_MIND) {
        runBlocking { db.loadStarterDeck() }
        showFirstRound(method)
        waitFor("Karta 1 z 10")
    }

    private fun showFirstRound(method: AnswerMethod) {
        // With a tense named it is an ordinary round, and not one of forms picked by hand.
        val filter = SessionFilter(FormFilter(setOf(VerbCategory.PRETERITE)), formIds = FIRST_ROUND)
        runBlocking { sessions.start(SessionRequest(ItemKind.FORM, filter, answerMethod = method)) }
        show(method)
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
            CompositionLocalProvider(LocalViewModelStoreOwner provides current, LocalLifecycleOwner provides lifecycle) {
                if (size == null) {
                    // The keyboard of the device opens after a random delay and moves buttons away from taps.
                    InterceptPlatformTextInput(
                        interceptor = { request, _ ->
                            keyboardRequest = request
                            awaitCancellation()
                        },
                    ) { Screen() }
                } else {
                    val configuration = DeviceConfigurationOverride.ForcedSize(size) then DeviceConfigurationOverride.FontScale(fontScale)
                    if (shownKeyboard == 0.dp) {
                        DeviceConfigurationOverride(configuration) { Screen() }
                    } else {
                        val height = with(LocalDensity.current) { shownKeyboard.roundToPx() }
                        val insets = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, height)).build()
                        InterceptPlatformTextInput(interceptor = { _, _ -> awaitCancellation() }) {
                            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(insets) then configuration) { Screen() }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Screen() = SpanigationTheme(darkTheme = darkTheme) {
        val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
        SideEffect { keyboardHeight = keyboard }
        if (isHome) {
            val model = viewModel {
                val deck = MutableStateFlow<StarterDeckState>(StarterDeckState.Ready(loadedNow = false))
                HomeViewModel(
                    db.repository, deck, flowOf(emptyList()), sessions, settings, progress(),
                )
            }
            val state by model.state.collectAsStateWithLifecycle()
            HomeScreen(
                state,
                HomeActions(
                    onStart = model::start, onStartTimed = model::startTimed, onMoreNew = model::startBeyondLimit, onEndRound = model::endRound,
                    onShowSwitchedOff = { switchedOffOpened++ },
                ),
            )
        } else {
            val model = viewModel { 
                PracticeViewModel(
                    sessions, reviews, library ?: db.repository, settings, progress(), drafts, speaker, speech, clock,
                )
            }
            this.model = model
            // Keeps the state of a covered screen, as the navigation of the app does.
            val screens = rememberSaveableStateHolder()
            val tense = shownTense
            if (tense != null) {
                val verbModel = viewModel(key = "verb $tense") {
                    VerbViewModel(tense.first, tense.second, db.repository, speaker, SavedStateHandle())
                }
                val state by verbModel.state.collectAsStateWithLifecycle()
                VerbScreen(state, verbModel, R.string.tenses_back_to_book, onBack = { shownTense = null })
            } else {
                screens.SaveableStateProvider("practice") {
                    val state by model.state.collectAsStateWithLifecycle()
                    ListeningWhileResumed(speaker)
                    SpeakingWhileResumed(speech, onPause = model::stopMicrophone)
                    PracticeScreen(
                        state, model, onBack = {}, onAllTenses = { verb, tense -> shownTense = verb to tense },
                        onOpenForm = { shownTense = it.verbId to it.category },
                        withMicrophone = { onRefused, onAllowed -> if (isMicrophoneAllowed) onAllowed() else onRefused() },
                    )
                }
            }
        }
    }

    /** What is left after the process has been killed: only the database file. */
    private fun restart() {
        leaveScreen()
        db.reopen()
        drafts = newDraftKeeper()
        owner = Owner()
    }

    private fun leaveScreen(waitForWrites: Boolean = true) {
        compose.waitForIdle()
        val old = owner ?: return
        owner = null
        compose.waitForIdle()
        compose.runOnUiThread { old.viewModelStore.clear() }
        if (waitForWrites) runBlocking { storage.coroutineContext.job.children.forEach { it.join() } }
    }

    private fun showSettings() {
        val deck = MutableStateFlow<StarterDeckState>(StarterDeckState.Ready(loadedNow = false))
        val model = SettingsViewModel(AppInfo("test", isTrialBuild = true), db.repository, deck, flowOf(emptyList()), settings) { true }
        compose.setContent {
            val state by model.state.collectAsStateWithLifecycle()
            SettingsScreen(state, SettingsActions(onThemeChange = model::setTheme), onBack = {})
        }
    }

    private fun openOptions() {
        waitFor("Karta 1 z 10")
        compose.onNodeWithContentDescription("Opcje ćwiczeń").performClick()
        waitFor("Długość rundy")
        pause()
    }

    private fun tapOption(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
        compose.waitForIdle()
    }

    /** The summary of the round that [answerRound] has left open. */
    private fun openFinishedRound() {
        display(home = false)
        waitFor("Koniec sesji")
    }

    private fun failDraftWrites() = db.execute(
        "CREATE TRIGGER fail_draft BEFORE UPDATE OF draftText ON session_occurrences BEGIN SELECT RAISE(ABORT, 'test'); END",
    )

    private fun typedTexts() = allTexts().filter { it.startsWith("Twój wpis") }

    /** As the app hears about a new day: the clock has moved and a signal arrives, nothing is written. */
    private fun moveTo(local: String) {
        time.moveTo(local)
        assertTrue(timeSignals.tryEmit(Unit))
    }

    /** A whole typed round without the screen. Returns what was asked. */
    private suspend fun answerRound(wrong: Int): List<String> {
        val request = SessionRequest(ItemKind.FORM, answerMethod = AnswerMethod.TYPED)
        val questions = (sessions.start(request) as StartResult.Started).session.questions
        questions.forEachIndexed { index, question ->
            reviews.grade(question.key, if (index < wrong) Answer.DontKnow else Answer.Typed(question.answers.first()))
            sessions.advance(question.key)
        }
        return questions.map { it.item.id }
    }

    /** The options of the first card, in their order on the screen. */
    private fun options() = allTexts().filter { it in CONSEGUIR_FORMS }

    /** Like [tap], for a key of a hardware keyboard. */
    private fun press(key: Key) {
        pause()
        compose.onNode(isRoot()).performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    private fun question(): SessionQuestion =
        checkNotNull(runBlocking { sessions.resume(ItemKind.FORM) }?.current)

    private fun attempts(): Long = db.long("SELECT COUNT(*) FROM attempts")

    private fun assertListeningChangedNothing() {
        assertEquals(0, attempts())
        assertEquals(0, db.long("SELECT COUNT(*) FROM review_states"))
        assertEquals(0, db.long("SELECT COUNT(*) FROM session_occurrences WHERE helped"))
        assertEquals(0, question().key.position)
    }

    private fun field() = compose.onNode(hasSetTextAction())

    private fun type(text: String) {
        field().performTextReplacement(text)
        compose.waitForIdle()
    }

    private fun paste(text: String) {
        compose.runOnUiThread {
            db.context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("test", text))
        }
        field().performSemanticsAction(SemanticsActions.PasteText)
        compose.waitForIdle()
    }

    private fun assertField(text: String, selection: TextRange) {
        compose.waitForIdle()
        val config = field().fetchSemanticsNode().config
        assertEquals(text, config[SemanticsProperties.EditableText].text)
        assertEquals(selection, config[SemanticsProperties.TextSelectionRange])
    }

    private fun tap(text: String) {
        waitFor(text)
        // Wait for the layout to settle, or the tap could miss.
        do {
            val before = top(text)
            pause()
        } while (top(text) != before)
        compose.onNodeWithText(text).performScrollTo().performClick()
    }

    /** Drawn, but replaced by one sentence for a screen reader, which uses the merged tree. */
    private fun assertOnlyVisible(block: String) {
        compose.onNodeWithText(block, useUnmergedTree = true).assertExists()
        compose.onNodeWithText(block).assertDoesNotExist()
    }

    private fun rowOf(answer: String) = hasText(answer) and hasClickAction()

    private fun assertRows(vararg unfolded: Pair<String, Boolean>) {
        for ((answer, isOpen) in unfolded) {
            compose.onNode(rowOf(answer)).assert(hasStateDescription(if (isOpen) "rozwinięta" else "zwinięta"))
        }
    }

    private fun waitForRow(answer: String, isOpen: Boolean) = compose.waitUntilExactlyOneExists(
        rowOf(answer) and hasStateDescription(if (isOpen) "rozwinięta" else "zwinięta"), TIMEOUT,
    )

    private fun tapRow(answer: String) {
        compose.waitUntilExactlyOneExists(rowOf(answer), TIMEOUT)
        pause()
        compose.onNode(rowOf(answer)).performScrollTo().performClick()
    }

    private fun top(text: String, unmerged: Boolean = false) =
        compose.onNodeWithText(text, useUnmergedTree = unmerged).fetchSemanticsNode().positionInRoot.y

    /** It opens after a random delay and then takes a part of the screen, so nothing can be measured before. */
    private fun waitForKeyboard() {
        compose.waitUntil(TIMEOUT) { keyboardHeight > 0 }
        do {
            val before = keyboardHeight
            pause()
            compose.waitForIdle()
        } while (keyboardHeight != before)
    }

    private fun centre(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center

    private fun tapAt(place: Offset) = compose.onNode(isRoot()).performTouchInput { click(place) }

    /** Gives a command that should be ignored the time to do harm. */
    private fun settle() {
        pause()
        compose.waitForIdle()
    }

    /** The one button that says how the card is asked, in the header or in a row of its own. */
    private fun methodButton() = compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList))

    private fun switchMethod(label: String) {
        // Longer than a double tap, and the layout has settled.
        pause()
        compose.waitForIdle()
        methodButton().performScrollTo().performClick()
        val item = hasText(label) and hasAnyAncestor(isPopup())
        compose.waitUntilExactlyOneExists(item, TIMEOUT)
        pause()
        compose.onNode(item).performClick()
        compose.waitUntilDoesNotExist(isPopup(), TIMEOUT)
    }

    /** Named as a screen reader hears it, because a word may have the same vowel twice. */
    private fun tapVowel(name: String) = tapKey(name)

    private fun ordinaryScreen(width: Int, height: Int) {
        fontScale = 1f
        forcedSize = DpSize(width.dp, height.dp)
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
        val FIRST_ROUND = setOf(
            "conseguir.pret.1sg", "aprender.pret.3sg", "hacer.pret.1sg", "comprar.pret.1pl", "beber.pret.2pl",
            "vivir.pret.1pl", "trabajar.pret.3sg", "comer.pret.2sg", "escribir.pret.3pl", "hablar.pret.2pl",
        )
        const val TICKETS = "Conseguí dos entradas."
        const val TABLE = "Por fin conseguí una mesa."
        const val REVEAL = "Stuknij, aby pokazać odpowiedź"
        const val SPEAK = "Odpowiedz głosem"
        const val SAID_IT = "Powiedziałem dobrze"
        const val STEPS = "Krok po kroku"
        const val LAST_SYLLABLE =
            "Dlaczego akcent? W aprendió akcent pada na ostatnią sylabę, a słowo kończy się na samogłoskę, „n” lub „s”."
        const val NO_SPEECH = "Telefon nie rozpoznaje teraz hiszpańskiego bez internetu. Odpowiedz w myślach."
        const val NO_VOICE = "Brak głosu hiszpańskiego (es-ES), który działa bez internetu. Przeczytaj bezokolicznik i odpowiedz w myślach."
        const val NO_OPTIONS = "W bibliotece jest za mało podobnych form, żeby ułożyć opcje. Odpowiedz w myślach."
        val CONSEGUIR_FORMS = setOf("conseguí", "conseguiste", "consiguió", "conseguimos", "conseguisteis", "consiguieron")
        const val BLANK = "Wpisz formę albo wybierz „Nie wiem”."
        const val TOO_LONG = "Tekst bez zmian. Limit: 120 znaków."
        const val HELPED = "Z pomocą · wróci do powtórki"
        const val UNDO = "Cofnij ocenę"
        const val HINT = "Podpowiedź"
        const val SHOW_MEANING = "Pokaż znaczenie"
        const val ACCENT_RETRY = "Prawie! Sprawdź akcent i spróbuj jeszcze raz."
        const val ALL_TENSES = "Zobacz wszystkie czasy"
        const val RETRY = "Spróbuj ponownie"
        const val DRAFT_FAILED = "Nie udało się zapisać wpisanego tekstu. Nadal jest w polu, a ponowienie niczego nie ocenia."
    }
}

/** One compound form, one without any explanation, one with a half-explained variant and a confirmed gap. */
private val GAPS_PACK = """
    {
      "schemaVersion": 1, "packId": "gaps-01", "titlePl": "Luki", "locale": "es-ES", "source": "test",
      "verbs": [
        {"id": "volver", "lemma": "volver", "pl": "wracać"},
        {"id": "ir", "lemma": "ir", "pl": "iść"},
        {"id": "ser", "lemma": "ser", "pl": "być"}
      ],
      "forms": [
        {"id": "volver.perf.2pl", "verbId": "volver", "category": "ind.perf", "person": "2pl", "answers": ["habéis vuelto"]},
        {"id": "volver.imp.aff.2sg", "verbId": "volver", "category": "imp.aff", "person": "2sg", "answers": ["vuelve"]},
        {"id": "ir.pret.1sg", "verbId": "ir", "category": "ind.pret", "person": "1sg", "answers": ["fui"]},
        {"id": "ser.subj.impf.1sg", "verbId": "ser", "category": "subj.impf", "person": "1sg", "answers": ["fuera", "fuese"]}
      ],
      "exercises": [],
      "builds": [
        {"formId": "volver.perf.2pl", "answer": "habéis vuelto", "rulePl": "Pomocnicze haber i nieregularny imiesłów.",
         "blocks": [{"op": "add", "text": "habéis "}, {"op": "replace", "from": "volver", "to": "vuelto"}]},
        {"formId": "ser.subj.impf.1sg", "answer": "fuera", "rulePl": "Pierwsza",
         "blocks": [{"op": "replace", "from": "ser", "to": "fuera"}]}
      ],
      "notApplicable": [{"verbId": "volver", "category": "imp.aff", "person": "1pl", "reasonPl": "Przykład"}]
    }
""".trimIndent()

/** One verb in every person, so that a round may ask for one of them and the book still has the others. */
private val CONSEGUIR_PACK = """
    {
      "schemaVersion": 1, "packId": "conseguir-01", "titlePl": "Conseguir", "locale": "es-ES", "source": "test",
      "verbs": [{"id": "conseguir", "lemma": "conseguir", "pl": "zdobyć, uzyskać"}],
      "forms": [
        {"id": "conseguir.pret.1sg", "verbId": "conseguir", "category": "ind.pret", "person": "1sg", "answers": ["conseguí"]},
        {"id": "conseguir.pret.2sg", "verbId": "conseguir", "category": "ind.pret", "person": "2sg", "answers": ["conseguiste"]},
        {"id": "conseguir.pret.3sg", "verbId": "conseguir", "category": "ind.pret", "person": "3sg", "answers": ["consiguió"]},
        {"id": "conseguir.pret.1pl", "verbId": "conseguir", "category": "ind.pret", "person": "1pl", "answers": ["conseguimos"]},
        {"id": "conseguir.pret.2pl", "verbId": "conseguir", "category": "ind.pret", "person": "2pl", "answers": ["conseguisteis"]},
        {"id": "conseguir.pret.3pl", "verbId": "conseguir", "category": "ind.pret", "person": "3pl", "answers": ["consiguieron"]}
      ],
      "exercises": []
    }
""".trimIndent()

private val SECOND_TENSE_PACK = """
    {
      "schemaVersion": 1, "packId": "conseguir-02", "titlePl": "Conseguir 2", "locale": "es-ES", "source": "test",
      "verbs": [],
      "forms": [
        {"id": "conseguir.pres.1sg", "verbId": "conseguir", "category": "ind.pres", "person": "1sg", "answers": ["consigo"]}
      ],
      "exercises": []
    }
""".trimIndent()

/** Made-up answers at the limits: 60, 61 and 120 characters, the last also as 240 units of UTF-16. */
private val LONG_PACK = """
    {
      "schemaVersion": 1, "packId": "long-01", "titlePl": "Długie", "locale": "es-ES", "source": "test",
      "verbs": [{"id": "x", "lemma": "x", "pl": "test"}],
      "forms": [
        {"id": "x.pret.1sg", "verbId": "x", "category": "ind.pret", "person": "1sg", "answers": ["${"a".repeat(60)}"]},
        {"id": "x.pret.2sg", "verbId": "x", "category": "ind.pret", "person": "2sg", "answers": ["${"b".repeat(61)}"]},
        {"id": "x.pret.3sg", "verbId": "x", "category": "ind.pret", "person": "3sg", "answers": ["${"ñ".repeat(120)}"]},
        {"id": "x.pret.1pl", "verbId": "x", "category": "ind.pret", "person": "1pl", "answers": ["${"😀".repeat(120)}"]}
      ],
      "exercises": []
    }
""".trimIndent()
