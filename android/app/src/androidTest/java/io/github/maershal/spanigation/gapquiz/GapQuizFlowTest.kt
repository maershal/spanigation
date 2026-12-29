package io.github.maershal.spanigation.gapquiz

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.MemorySettings
import io.github.maershal.spanigation.data.gapquiz.RoomGrammarReviewRepository
import io.github.maershal.spanigation.db.MovableClock
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.gapquiz.GapAnswer
import io.github.maershal.spanigation.domain.gapquiz.GapQuestion
import io.github.maershal.spanigation.domain.gapquiz.GapQuiz
import io.github.maershal.spanigation.domain.gapquiz.GapQuizRepository
import io.github.maershal.spanigation.domain.gapquiz.GrammarReviewRepository
import io.github.maershal.spanigation.domain.grammar.GrammarGuideRef
import io.github.maershal.spanigation.domain.grammar.TextSpan
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.settings.AccentPolicy
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.ui.gapquiz.GapQuizScreen
import io.github.maershal.spanigation.ui.gapquiz.GapQuizViewModel
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real screen, view model and database with three small quizzes. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(AndroidJUnit4::class)
class GapQuizFlowTest {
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

    private val speaker = FakeSpeaker()
    private val settings = MemorySettings()
    private val clock = MovableClock("2026-12-20T10:00", ZoneOffset.UTC)
    private val reviews get() = reviewsOf(Quizzes())
    private lateinit var viewModel: GapQuizViewModel
    private var visit by mutableIntStateOf(0)
    private lateinit var kept: SavedStateHandle
    private lateinit var restoration: StateRestorationTester
    private val openedGuides = mutableListOf<String>()
    private var finished = 0

    private fun reviewsOf(quizzes: GapQuizRepository) = RoomGrammarReviewRepository(db.database, quizzes, clock, { ZoneOffset.UTC })

    private fun viewModel(saved: SavedStateHandle, repository: GapQuizRepository = Quizzes(), reviews: GrammarReviewRepository = this.reviews) =
        GapQuizViewModel(repository, reviews, settings, speaker, saved) { 7 }

    private fun track(vararg guideIds: String) = runBlocking { for (id in guideIds) reviews.setTracked(id, true) }

    private fun open(
        guideId: String? = null,
        repository: GapQuizRepository = Quizzes(),
        reviews: GrammarReviewRepository = reviewsOf(repository),
        darkTheme: Boolean = false,
        width: Int = 411,
        fontScale: Float = 1f,
    ) {
        kept = SavedStateHandle(mapOf("guideId" to guideId))
        viewModel = viewModel(kept, repository, reviews)
        restoration = StateRestorationTester(compose)
        restoration.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(fontScale),
            ) {
                // The keyboard of the device opens after a random delay and moves buttons away from taps.
                InterceptPlatformTextInput(interceptor = { _, _ -> awaitCancellation() }) {
                    SpanigationTheme(darkTheme) {
                        // The old view model stays until the state of its screen has been saved.
                        key(visit) {
                            val shown = remember { viewModel }
                            val state by shown.state.collectAsStateWithLifecycle()
                            GapQuizScreen(state, shown, { finished++ }, GUIDES, { openedGuides += it })
                        }
                    }
                }
            }
        }
    }

    /** The process ends and the app starts again: only the saved state and the database are left. */
    private fun restart() {
        kept = SavedStateHandle(kept.keys().associateWith { kept.get<Any>(it) })
        viewModel = viewModel(kept)
        restoration.emulateSavedInstanceStateRestore()
    }

    /** The screen is left and opened again on [day], at noon. */
    private fun openAgain(day: String, guideId: String? = null) {
        clock.moveTo("${day}T12:00")
        compose.runOnIdle {
            kept = SavedStateHandle(mapOf("guideId" to guideId))
            viewModel = viewModel(kept)
            visit++
        }
        compose.waitForIdle()
    }

    @Test
    fun mistakeIsExplainedAndRepeated() {
        open(guideId = "g1")
        val first = current(1, 2)
        compose.onNodeWithText(first.sentence).assertDoesNotExist()
        compose.onNodeWithText("Powód ${first.id}.").assertDoesNotExist()
        compose.runOnIdle { viewModel.listen(first.sentence) }
        assertEquals("Silent before the answer", emptyList<String>(), speaker.heard)
        tap(first.distractors[0])
        waitFor("Do powtórki")
        waitFor(first.sentence)
        waitFor("Powód ${first.id}.")
        tap("Posłuchaj: ${first.sentence}")
        assertEquals(listOf(first.sentence), speaker.heard)
        // The guide lies below the quiz, so nothing leads to it.
        compose.onNodeWithText("Powiązana gramatyka").assertDoesNotExist()
        tap("Dalej")

        val second = current(2, 2)
        tap(second.answer)
        waitFor("Dobrze!")
        tap("Dalej")
        waitFor("Poprawne: 1 z 2")
        tap("Powtórz błędy · 1 zdanie")
        assertEquals(first, current(1, 1))
        tap(first.answer)
        tap("Dalej")
        waitFor("Poprawne: 1 z 1")
        compose.onNode(hasText("Powtórz błędy", substring = true)).assertDoesNotExist()
        tap("Nowa runda")
        waitFor("Na dziś to wszystko")
    }

    @Test
    fun mixedRoundLeadsToTheGuideOfEveryAnswer() {
        track("g1", "g2")
        open()
        for (number in 1..3) {
            val question = current(number, 3)
            compose.onNodeWithText("Powiązana gramatyka").assertDoesNotExist()
            tap(question.answer)
            tap("Zobacz przewodnik gramatyczny: ${GUIDES.single { it.id == question.guideId }.titlePl}")
            compose.runOnIdle { assertEquals(question.guideId, openedGuides.last()) }
            tap("Dalej")
        }
        waitFor("Poprawne: 3 z 3")
        tap("Zakończ")
        compose.runOnIdle { assertEquals(1, finished) }
    }

    @Test
    fun cheatSheetIsHelpBeforeTheAnswerAndFreeAfterIt() {
        open(guideId = "g1")
        val helped = current(1, 2)
        cheatSheet()
        waitFor("Ściąga otwarta przed odpowiedzią", substring = true)
        restart()
        waitFor("Ściąga otwarta przed odpowiedzią", substring = true)
        closeCheatSheet()
        waitFor("Z pomocą · wróci do powtórki")
        assertEquals("Only an answer is stored", 0L, rows())
        tap(helped.answer)
        waitFor("Dobrze!")
        assertEquals(listOf(0L, 1L, 0L), listOf("step", "answers", "hits").map { db.long("SELECT $it FROM grammar_reviews") })
        tap("Dalej")

        val alone = current(2, 2)
        compose.onNodeWithText("Z pomocą · wróci do powtórki").assertDoesNotExist()
        tap(alone.answer)
        waitFor("Dobrze!")
        cheatSheet()
        compose.onNode(hasText("Ściąga otwarta przed odpowiedzią", substring = true)).assertDoesNotExist()
        closeCheatSheet()
        compose.onNodeWithText("Z pomocą · wróci do powtórki").assertDoesNotExist()
        assertEquals(1L, db.long("SELECT hits FROM grammar_reviews WHERE questionId = '${alone.id}'"))
        tap("Dalej")
        waitFor("Poprawne: 2 z 2")
        compose.onNodeWithContentDescription("Otwórz ściągę").assertDoesNotExist()
    }

    private fun cheatSheet() {
        Thread.sleep(DOUBLE_TAP)
        compose.onNodeWithContentDescription("Otwórz ściągę").performClick()
        waitFor("Ściąga")
    }

    private fun closeCheatSheet() {
        compose.onNode(hasText("Zamknij") and hasClickAction()).performClick()
        compose.waitUntilDoesNotExist(hasText("Ściąga"), TIMEOUT)
    }

    @Test
    fun answeredQuestionReturnsFromTheSavedState() {
        track("g1", "g2")
        open()
        val question = current(1, 3)
        tap(question.distractors[1])
        waitFor("Do powtórki")
        restart()
        waitFor("Zdanie 1 z 3")
        waitFor(question.sentence)
        waitFor("Do powtórki")
        tap("Dalej")
        current(2, 3)
        assertEquals("One answer, one record", 1L, db.long("SELECT SUM(answers) FROM grammar_reviews"))
    }

    /** The second tap of a double one falls where the next question has its options. */
    @Test
    fun quickSecondTapIsIgnored() {
        track("g1", "g2")
        open()
        val question = current(1, 3)
        Thread.sleep(DOUBLE_TAP)
        compose.runOnUiThread {
            viewModel.choose(question.id, question.answer)
            viewModel.next(question.id)
        }
        waitFor("Dobrze!")
        waitFor("Zdanie 1 z 3")
    }

    @Test
    fun onlyRoundsWithUnapprovedSentencesAreDrafts() {
        open(guideId = "g2")
        waitFor("Zdanie 1 z 1")
        compose.onNodeWithText("Szkic do sprawdzenia").assertDoesNotExist()
    }

    @Test
    fun unapprovedSentencesAreMarkedAsADraft() {
        open(guideId = "g1")
        waitFor("Szkic do sprawdzenia")
    }

    @Test
    fun unreadableFileCanBeReadAgain() {
        track("g1", "g2")
        var isBroken = true
        open(repository = object : GapQuizRepository {
            override suspend fun quizzes() = if (isBroken) throw IOException() else Quizzes().quizzes()
        })
        waitFor("Nie udało się wczytać zdań.")
        isBroken = false
        tap("Spróbuj ponownie")
        waitFor("Zdanie 1 z 3")
    }

    @Test
    fun largeTextInTheLightThemeKeepsEverythingReachable() = everythingIsReachable(darkTheme = false)

    @Test
    fun largeTextInTheDarkThemeKeepsEverythingReachable() = everythingIsReachable(darkTheme = true)

    /** 320 dp with text at 200%. */
    private fun everythingIsReachable(darkTheme: Boolean) {
        track("g1", "g2")
        open(darkTheme = darkTheme, width = 320, fontScale = 2f)
        for (number in 1..3) {
            val question = current(number, 3)
            for (option in question.distractors + question.answer) assertButton(option)
            choose("Wpisz słowo")
            compose.onNode(isSelectable() and hasText("Wybór")).assertHeightIsAtLeast(48.dp)
            type("mucha")
            compose.onNodeWithText("a, postaw akcent: á, litera 5 z 5").performScrollTo().assertHeightIsAtLeast(48.dp)
            for (label in listOf("Sprawdź", "Nie wiem")) assertButton(label)
            choose("Wybór")
            tap(question.distractors[0])
            waitFor(question.sentence)
            compose.onNodeWithText("Powód ${question.id}.").performScrollTo().assertIsDisplayed()
            assertButton("Posłuchaj: ${question.sentence}")
            assertButton("Dalej")
            tap("Dalej")
        }
        for (label in listOf("Powtórz błędy · 3 zdania", "Nowa runda", "Zakończ")) assertButton(label)
    }

    // Repetitions

    @Test
    fun mistakeComesFirstInTheNextRoundAlsoAfterTheAppWasClosed() {
        open(guideId = "g1")
        tap(current(1, 2).answer)
        tap("Dalej")
        val mistaken = current(2, 2)
        tap(mistaken.distractors[0])
        waitFor("Do powtórki")
        db.reopen()
        openAgain("2026-12-20", guideId = "g1")
        assertEquals("The other one waits for tomorrow", mistaken, current(1, 1))
        tap(mistaken.answer)
        tap("Dalej")
        waitFor("Poprawne: 1 z 1")
        assertEquals(2L, rows())
        assertEquals("Verbs do not know about it", 0L, db.long("SELECT COUNT(*) FROM attempts") + db.long("SELECT COUNT(*) FROM review_states"))
    }

    @Test
    fun withNothingForTodayAnExtraRoundIsOnlyOffered() {
        open(guideId = "g2")
        tap(current(1, 1).answer)
        openAgain("2026-12-20", guideId = "g2")
        waitFor("Na dziś to wszystko")
        waitFor("Najbliższa powtórka: ", substring = true)
        compose.onNodeWithText("Runda ze wszystkich tematów").assertDoesNotExist()
        tap("Dodatkowa runda")
        tap(current(1, 1).answer)
        waitFor("Dobrze!")
        assertEquals(1L, rows())
        openAgain("2027-02-20", guideId = "g2")
        current(1, 1)
    }

    @Test
    fun topicsAreChosenBeforeTheFirstMixedRound() {
        open()
        waitFor("Powtórki gramatyki")
        compose.onNodeWithText("Rozpocznij powtórki").assertDoesNotExist()
        assertButton("Runda ze wszystkich tematów")
        val topic = isToggleable() and hasText("Muy i mucho")
        compose.waitUntilExactlyOneExists(topic, TIMEOUT)
        compose.onNode(topic).performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        tap("Rozpocznij powtórki")
        tap(current(1, 1).answer)
        openAgain("2026-12-20")
        waitFor("Na dziś to wszystko")
        tap("Runda ze wszystkich tematów")
        current(1, 3)
    }

    @Test
    fun allTopicsNeedNoChoice() {
        open()
        tap("Runda ze wszystkich tematów")
        tap(current(1, 4).answer)
        assertEquals(0L, db.long("SELECT COUNT(*) FROM grammar_tracked_guides"))
    }

    @Test
    fun guideCanBeAddedAfterItsRound() {
        open(guideId = "g2")
        tap(current(1, 1).answer)
        tap("Dalej")
        waitFor("Dodawać ten temat do powtórek?")
        tap("Dodaj do powtórek")
        waitFor("Temat jest w powtórkach.")
        assertEquals(1L, db.long("SELECT COUNT(*) FROM grammar_tracked_guides WHERE guideId = 'g2'"))
        tap("Nowa runda")
        waitFor("Na dziś to wszystko")
    }

    @Test
    fun chosenGuideIsNotOfferedAgain() {
        track("g2")
        open(guideId = "g2")
        tap(current(1, 1).answer)
        tap("Dalej")
        waitFor("Poprawne: 1 z 1")
        compose.onNodeWithText("Dodawać ten temat do powtórek?").assertDoesNotExist()
        compose.onNodeWithText("Temat jest w powtórkach.").assertDoesNotExist()
    }

    // Typing

    @Test
    fun typedWordCountsMoreThanAChosenOne() {
        open(guideId = "g2")
        val question = current(1, 1)
        choose("Wpisz słowo")
        waitFor("Uzupełnij lukę")
        for (option in question.distractors + question.answer) compose.onNodeWithText(option).assertDoesNotExist()
        compose.onNodeWithText(question.sentence).assertDoesNotExist()
        tap("Sprawdź")
        waitFor("Wpisz słowo albo wybierz „Nie wiem”.")
        assertEquals("Nothing typed is no answer", 0L, rows())
        type(" Mucho")
        tap("Sprawdź")
        waitFor("Dobrze!")
        waitFor(question.sentence)
        assertEquals(DAY + 2, db.long("SELECT dueDay FROM grammar_reviews"))
        assertEquals(1L, db.long("SELECT answers FROM grammar_reviews"))
    }

    @Test
    fun textAndChosenWaySurviveARestart() {
        open(guideId = "g2")
        current(1, 1)
        choose("Wpisz słowo")
        type("much")
        restart()
        current(1, 1)
        compose.onNode(isSelectable() and hasText("Wpisz słowo")).assertIsSelected()
        field().assertTextContains("much")
        choose("Wybór")
        choose("Wpisz słowo")
        field().assertTextContains("much")
        type("muchos")
        tap("Sprawdź")
        waitFor("Do powtórki")
        waitFor("Twój wpis: muchos")
        assertEquals(0L, db.long("SELECT step FROM grammar_reviews"))
        restart()
        waitFor("Twój wpis: muchos")
        assertEquals(1L, db.long("SELECT answers FROM grammar_reviews"))
    }

    @Test
    fun missingAccentIsNamedAndCountsAsAMistakeInTheStrictMode() {
        settings.settings.update { it.copy(accentPolicy = AccentPolicy.STRICT) }
        typeQue()
        waitFor("Do powtórki")
        waitFor("Brakuje akcentu")
        waitFor("Poprawny zapis: Qué")
        waitFor("Twój wpis: que")
        assertEquals(0L, db.long("SELECT hits FROM grammar_reviews"))
    }

    @Test
    fun missingAccentMayBeCorrectedOnceWithTheBar() {
        settings.settings.update { it.copy(accentPolicy = AccentPolicy.RETRY_ONCE) }
        typeQue()
        waitFor("Brakuje akcentu. Popraw wpis i sprawdź jeszcze raz.")
        compose.onNodeWithText("Qué", substring = true).assertDoesNotExist()
        assertEquals(0L, rows())
        compose.onNodeWithText("e, postaw akcent: é, litera 3 z 3").performScrollTo().performClick()
        field().assertTextContains("qué")
        tap("Sprawdź")
        waitFor("Dobrze!")
        assertEquals(1L, db.long("SELECT hits FROM grammar_reviews"))
    }

    @Test
    fun secondMissingAccentIsAMistake() {
        settings.settings.update { it.copy(accentPolicy = AccentPolicy.RETRY_ONCE) }
        typeQue()
        waitFor("Brakuje akcentu. Popraw wpis i sprawdź jeszcze raz.")
        tap("Sprawdź")
        waitFor("Do powtórki")
        assertEquals(0L, db.long("SELECT hits FROM grammar_reviews"))
    }

    @Test
    fun lenientModeAcceptsAMissingAccentAndNamesIt() {
        settings.settings.update { it.copy(accentPolicy = AccentPolicy.LENIENT) }
        typeQue()
        waitFor("Dobrze!")
        waitFor("Brakuje akcentu")
        waitFor("Poprawny zapis: Qué")
    }

    @Test
    fun anotherRightAnswerIsAcceptedButNeverOffered() {
        open(guideId = "g2")
        val question = current(1, 1)
        for (other in question.alsoRight) compose.onNodeWithText(other).assertDoesNotExist()
        choose("Wpisz słowo")
        type("Muchísimo")
        tap("Sprawdź")
        waitFor("Dobrze!")
        waitFor(question.sentence)
        waitFor("muchísimo też tu pasuje.")
        assertEquals(1L, db.long("SELECT hits FROM grammar_reviews"))
        restart()
        waitFor("muchísimo też tu pasuje.")
        assertEquals(1L, db.long("SELECT answers FROM grammar_reviews"))
    }

    @Test
    fun accentOfAnotherRightAnswerIsNamed() {
        settings.settings.update { it.copy(accentPolicy = AccentPolicy.STRICT) }
        open(guideId = "g2")
        current(1, 1)
        choose("Wpisz słowo")
        type("un monton")
        tap("Sprawdź")
        waitFor("Do powtórki")
        waitFor("Brakuje akcentu")
        waitFor("Poprawny zapis: un montón")
        compose.onNodeWithText("też tu pasuje", substring = true).assertDoesNotExist()
    }

    private fun typeQue() {
        open(guideId = "g3")
        current(1, 1)
        choose("Wpisz słowo")
        type("que")
        tap("Sprawdź")
    }

    @Test
    fun rememberedQuestionIsTypedAndDontKnowIsAMistake() {
        db.execute("INSERT INTO grammar_reviews VALUES ('c', 'g2', 2, $DAY, 4000, 5000, ${DAY - 4}, 3, 3)")
        open(guideId = "g2")
        current(1, 1)
        compose.onNode(isSelectable() and hasText("Wpisz słowo")).assertIsSelected()
        tap("Nie wiem")
        waitFor("Do powtórki")
        waitFor("Trabajo mucho.")
        compose.onNode(hasText("Twój wpis", substring = true)).assertDoesNotExist()
        assertEquals(listOf(0L, 4L, 3L), listOf("step", "answers", "hits").map { db.long("SELECT $it FROM grammar_reviews") })
    }

    @Test
    fun answerThatWasNotStoredCanBeGivenAgain() {
        val whole = reviews
        var isFull = true
        open(
            guideId = "g2",
            reviews = object : GrammarReviewRepository by whole {
                override suspend fun record(question: GapQuestion, answer: GapAnswer, isHelped: Boolean) =
                    if (isFull) throw IOException() else whole.record(question, answer, isHelped)
            },
        )
        val question = current(1, 1)
        tap(question.answer)
        waitFor("Nie udało się zapisać", substring = true)
        compose.onNodeWithText("Dobrze!").assertDoesNotExist()
        isFull = false
        tap(question.answer)
        waitFor("Dobrze!")
        assertEquals(1L, rows())
    }

    private fun rows() = db.long("SELECT COUNT(*) FROM grammar_reviews")

    private fun field() = compose.onNode(hasSetTextAction())

    private fun type(text: String) {
        field().performScrollTo().performTextReplacement(text)
        compose.waitForIdle()
    }

    /** One of both ways of answering. */
    private fun choose(name: String) {
        // Longer than a double tap, which the app ignores on purpose.
        Thread.sleep(DOUBLE_TAP)
        compose.onNode(isSelectable() and hasText(name)).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun assertButton(label: String) {
        waitFor(label)
        compose.onNode(hasText(label) and hasClickAction()).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    }

    /** The question on the screen, known by its meaning. */
    private fun current(number: Int, total: Int): GapQuestion {
        waitFor("Zdanie $number z $total")
        return QUESTIONS.single { compose.onAllNodes(hasText(it.pl)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitFor(text: String, substring: Boolean = false) =
        compose.waitUntilExactlyOneExists(hasText(text, substring = substring), TIMEOUT)

    private fun tap(text: String) {
        val button = hasText(text) and hasClickAction()
        compose.waitUntilExactlyOneExists(button, TIMEOUT)
        // Longer than a double tap, which the app ignores on purpose.
        Thread.sleep(DOUBLE_TAP)
        compose.onNode(button).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private class Quizzes : GapQuizRepository {
        override suspend fun quizzes() = listOf(
            GapQuiz("q1", "g1", QUESTIONS.take(2), ContentTrust.EXAMPLE),
            GapQuiz("q2", "g2", QUESTIONS.subList(2, 3), ContentTrust.APPROVED),
            GapQuiz("q3", "g3", QUESTIONS.drop(3), ContentTrust.APPROVED),
        )
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val DOUBLE_TAP = 350L

        /** 2026-12-20, when the clock starts. */
        val DAY = LocalDate.parse("2026-12-20").toEpochDay()
        val GUIDES = listOf(GrammarGuideRef("g1", "Przyimki"), GrammarGuideRef("g2", "Muy i mucho"), GrammarGuideRef("g3", "Pytania"))

        fun question(id: String, guideId: String, es: String, answer: String, pl: String, vararg distractors: String) =
            GapQuestion(id, guideId, es, answer, distractors.toList(), pl, listOf(TextSpan("Powód $id.")))

        val QUESTIONS = listOf(
            question("a", "g1", "Voy ___ casa.", "a", "Idę do domu.", "en", "de", "con"),
            question("b", "g1", "Es un secreto. ___ a nadie.", "No se lo digas", "To tajemnica.", "Se lo no digas", "No le lo digas"),
            question("c", "g2", "Trabajo ___.", "mucho", "Dużo pracuję.", "muy", "mucha").copy(alsoRight = listOf("muchísimo", "un montón")),
            question("d", "g3", "¿___ hora es?", "Qué", "Która godzina?", "Cuál", "Cómo"),
        )
    }
}
