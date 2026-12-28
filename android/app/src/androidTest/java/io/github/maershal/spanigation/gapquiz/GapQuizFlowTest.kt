package io.github.maershal.spanigation.gapquiz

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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.domain.gapquiz.GapQuestion
import io.github.maershal.spanigation.domain.gapquiz.GapQuiz
import io.github.maershal.spanigation.domain.gapquiz.GapQuizRepository
import io.github.maershal.spanigation.domain.grammar.GrammarGuideRef
import io.github.maershal.spanigation.domain.grammar.TextSpan
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.ui.gapquiz.GapQuizScreen
import io.github.maershal.spanigation.ui.gapquiz.GapQuizViewModel
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real screen and view model with two small quizzes. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class GapQuizFlowTest {
    @get:Rule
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
    private lateinit var viewModel: GapQuizViewModel
    private val openedGuides = mutableListOf<String>()
    private var finished = 0

    private fun open(
        guideId: String? = null,
        saved: SavedStateHandle = SavedStateHandle(mapOf("guideId" to guideId)),
        repository: GapQuizRepository = Quizzes(),
        darkTheme: Boolean = false,
        width: Int = 411,
        fontScale: Float = 1f,
    ) {
        viewModel = GapQuizViewModel(repository, speaker, saved) { 7 }
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(fontScale),
            ) {
                SpanigationTheme(darkTheme) {
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    GapQuizScreen(state, viewModel, { finished++ }, GUIDES, { openedGuides += it })
                }
            }
        }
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
        current(1, 2)
    }

    @Test
    fun mixedRoundLeadsToTheGuideOfEveryAnswer() {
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
    fun cheatSheetIsThereOnlyWhileAQuestionIs() {
        open(guideId = "g2")
        val question = current(1, 1)
        Thread.sleep(DOUBLE_TAP)
        compose.onNodeWithContentDescription("Otwórz ściągę").performClick()
        waitFor("Ściąga")
        tap("Zamknij")
        compose.waitUntilDoesNotExist(hasText("Ściąga"), TIMEOUT)
        tap(question.answer)
        tap("Dalej")
        waitFor("Poprawne: 1 z 1")
        compose.onNodeWithContentDescription("Otwórz ściągę").assertDoesNotExist()
    }

    /** What a turned phone keeps is the saved state: the view model is new. */
    @Test
    fun answeredQuestionReturnsFromTheSavedState() {
        val saved = SavedStateHandle()
        val first = GapQuizViewModel(Quizzes(), speaker, saved) { 7 }
        val store = ViewModelStore().apply { put("first", first) }
        compose.waitUntil(TIMEOUT) { saved.get<ArrayList<String>>("gapQuestions") != null }
        val question = QUESTIONS.single { it.id == saved.get<ArrayList<String>>("gapQuestions")?.first() }
        Thread.sleep(DOUBLE_TAP)
        compose.runOnUiThread { first.choose(question.id, question.distractors[1]) }
        compose.runOnUiThread { store.clear() }

        open(saved = saved)
        waitFor("Zdanie 1 z 3")
        waitFor(question.sentence)
        waitFor("Do powtórki")
        tap("Dalej")
        current(2, 3)
    }

    /** The second tap of a double one falls where the next question has its options. */
    @Test
    fun quickSecondTapIsIgnored() {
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
        open(darkTheme = darkTheme, width = 320, fontScale = 2f)
        for (number in 1..3) {
            val question = current(number, 3)
            for (option in question.distractors + question.answer) assertButton(option)
            tap(question.distractors[0])
            waitFor(question.sentence)
            compose.onNodeWithText("Powód ${question.id}.").performScrollTo().assertIsDisplayed()
            assertButton("Posłuchaj: ${question.sentence}")
            assertButton("Dalej")
            tap("Dalej")
        }
        for (label in listOf("Powtórz błędy · 3 zdania", "Nowa runda", "Zakończ")) assertButton(label)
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

    private fun waitFor(text: String) = compose.waitUntilExactlyOneExists(hasText(text), TIMEOUT)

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
            GapQuiz("q2", "g2", QUESTIONS.drop(2), ContentTrust.APPROVED),
        )
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val DOUBLE_TAP = 350L
        val GUIDES = listOf(GrammarGuideRef("g1", "Przyimki"), GrammarGuideRef("g2", "Muy i mucho"))

        fun question(id: String, guideId: String, es: String, answer: String, pl: String, vararg distractors: String) =
            GapQuestion(id, guideId, es, answer, distractors.toList(), pl, listOf(TextSpan("Powód $id.")))

        val QUESTIONS = listOf(
            question("a", "g1", "Voy ___ casa.", "a", "Idę do domu.", "en", "de", "con"),
            question("b", "g1", "Es un secreto. ___ a nadie.", "No se lo digas", "To tajemnica.", "Se lo no digas", "No le lo digas"),
            question("c", "g2", "Trabajo ___.", "mucho", "Dużo pracuję.", "muy", "mucha"),
        )
    }
}
