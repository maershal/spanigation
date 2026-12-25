package io.github.maershal.spanigation.ally

import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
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
import io.github.maershal.spanigation.domain.ally.AllyCard
import io.github.maershal.spanigation.domain.ally.AllyDeck
import io.github.maershal.spanigation.domain.ally.AllyRepository
import io.github.maershal.spanigation.domain.ally.AllyVerdict
import io.github.maershal.spanigation.domain.grammar.TextSpan
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.ui.ally.AllyScreen
import io.github.maershal.spanigation.ui.ally.AllyViewModel
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real screen and view model with three cards, two of which share a hint. The way there is in [AllyNavigationTest]. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AllyFlowTest {
    @get:Rule
    val compose = createComposeRule()

    private class FakeSpeaker : Speaker {
        override val isAvailable = MutableStateFlow(true)
        override val isSearching = MutableStateFlow(false)
        val heard = mutableListOf<String>()
        var stops = 0
        override fun prepare() = Unit
        override fun setRate(rate: Float) = Unit
        override fun toggle(text: String) { heard += text }
        override fun stop() { stops++ }
    }

    private val speaker = FakeSpeaker()
    private lateinit var viewModel: AllyViewModel
    private var finished = 0

    private fun open(
        trust: ContentTrust = ContentTrust.EXAMPLE,
        darkTheme: Boolean = false,
        width: Int = 411,
        fontScale: Float = 1f,
        saved: SavedStateHandle = SavedStateHandle(),
        repository: AllyRepository = DeckOf(CARDS, trust),
    ) {
        viewModel = AllyViewModel(repository, speaker, saved) { 7 }
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(fontScale),
            ) {
                SpanigationTheme(darkTheme) {
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    AllyScreen(state, viewModel, onBack = { finished++ })
                }
            }
        }
    }

    @Test
    fun solutionAppearsOnlyAfterTheChoiceAndTheSentence() {
        open()
        for (number in 1..3) {
            waitFor("Karta $number z 3")
            val card = current()
            assertNothingIsGivenAway()
            compose.runOnIdle { viewModel.listen(card.answerEs) }
            tap("Ufam")
            waitFor("Twój wybór: Ufam")
            assertNothingIsGivenAway()
            compose.runOnIdle { viewModel.listen(card.answerEs) }
            assertEquals("Silent before the solution", number - 1, speaker.heard.size)

            tap("Pokaż odpowiedź")
            waitFor(card.answerEs)
            waitFor(if (card.verdict == AllyVerdict.ALLY) "Trafny wybór" else "Nietrafny wybór")
            compose.runOnIdle { viewModel.listen("Otra frase.") }
            tap("Posłuchaj: ${card.answerEs}")
            compose.runOnIdle { assertEquals(card.answerEs, speaker.heard.last()) }
            assertEquals(number, speaker.heard.size)
            // The two cards with one hint are kept apart, so they are the first and the last one.
            val comparison = compose.onNodeWithText("Ta sama podpowiedź na karcie 1")
            if (number == 3) comparison.performScrollTo().assertIsDisplayed() else comparison.assertDoesNotExist()
            val stops = speaker.stops
            tap("Umiem")
            compose.runOnIdle { assertTrue("The next card is silent", speaker.stops > stops) }
        }
        waitFor("Rozpoznane: 2 z 3")
        waitFor("Zdania samodzielnie: 3 z 3")
        waitFor("Powtórz trudne · 1 karta")
        tap("Zakończ")
        compose.runOnIdle { assertEquals(1, finished) }
    }

    @Test
    fun onlyHardCardsAreRepeated() {
        open()
        for (number in 1..3) {
            waitFor("Karta $number z 3")
            answer(trusts = current().verdict == AllyVerdict.ALLY, knewIt = number != 2)
        }
        waitFor("Rozpoznane: 3 z 3")
        tap("Powtórz trudne · 1 karta")
        waitFor("Karta 1 z 1")
        assertEquals("b1", current().id)
        answer(trusts = true, knewIt = true)
        waitFor("Zdania samodzielnie: 1 z 1")
        compose.onNode(hasText("Powtórz trudne", substring = true)).assertDoesNotExist()
        tap("Nowa runda")
        waitFor("Karta 1 z 3")
    }

    /** What a turned phone keeps is the saved state: the view model is new. */
    @Test
    fun roundReturnsFromTheSavedState() {
        val saved = SavedStateHandle()
        val first = AllyViewModel(DeckOf(CARDS, ContentTrust.EXAMPLE), speaker, saved) { 7 }
        val store = ViewModelStore().apply { put("first", first) }
        compose.waitUntil(TIMEOUT) { saved.get<ArrayList<String>>("allyCards") != null }
        val order = checkNotNull(saved.get<ArrayList<String>>("allyCards")).toList()
        Thread.sleep(DOUBLE_TAP)
        compose.runOnUiThread { first.choose(order[0], trusts = false) }
        Thread.sleep(DOUBLE_TAP)
        compose.runOnUiThread { first.reveal(order[0]) }
        compose.runOnUiThread { store.clear() }

        open(saved = saved)
        waitFor(CARDS.single { it.id == order[0] }.answerEs)
        waitFor("Twój wybór: Nie ufam")
        tap("Powtórz")
        waitFor("Karta 2 z 3")
        assertEquals(order[1], current().id)
    }

    /** The second tap of a double one falls where the next screen has its own button. */
    @Test
    fun quickSecondTapIsIgnored() {
        open()
        waitFor("Karta 1 z 3")
        val card = current()
        Thread.sleep(DOUBLE_TAP)
        compose.runOnUiThread {
            viewModel.choose(card.id, trusts = true)
            viewModel.reveal(card.id)
        }
        waitFor("Pokaż odpowiedź")
        assertNothingIsGivenAway()
    }

    @Test
    fun unapprovedCardsAreMarkedAsADraft() {
        open(ContentTrust.EXAMPLE)
        waitFor("Karta 1 z 3")
        waitFor("Szkic do sprawdzenia")
    }

    @Test
    fun approvedCardsAreNotMarked() {
        open(ContentTrust.APPROVED)
        waitFor("Karta 1 z 3")
        compose.onNodeWithText("Szkic do sprawdzenia").assertDoesNotExist()
    }

    @Test
    fun unreadableFileCanBeReadAgain() {
        var isBroken = true
        open(repository = object : AllyRepository {
            override suspend fun deck() = if (isBroken) throw IOException() else DeckOf(CARDS, ContentTrust.EXAMPLE).deck()
        })
        waitFor("Nie udało się wczytać kart.")
        isBroken = false
        tap("Spróbuj ponownie")
        waitFor("Karta 1 z 3")
    }

    @Test
    fun withoutAVoiceThereIsNothingToListenTo() {
        speaker.isAvailable.value = false
        open()
        waitFor("Karta 1 z 3")
        tap("Nie ufam")
        tap("Pokaż odpowiedź")
        waitFor(current().answerEs)
        compose.onNode(hasText("Posłuchaj", substring = true)).assertDoesNotExist()
    }

    @Test
    fun largeTextInTheLightThemeKeepsEverythingReachable() = everythingIsReachable(darkTheme = false)

    @Test
    fun largeTextInTheDarkThemeKeepsEverythingReachable() = everythingIsReachable(darkTheme = true)

    /** 320 dp with text at 200%. */
    private fun everythingIsReachable(darkTheme: Boolean) {
        open(darkTheme = darkTheme, width = 320, fontScale = 2f)
        for (number in 1..3) {
            waitFor("Karta $number z 3")
            val card = current()
            assertButtons("Ufam", "Nie ufam")
            tap("Nie ufam")
            assertButtons("Pokaż odpowiedź")
            tap("Pokaż odpowiedź")
            waitFor(card.answerEs)
            for (text in listOf(card.answerEs, "Twój wybór: Nie ufam")) compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
            if (number == 3) compose.onNodeWithText("Ta sama podpowiedź na karcie 1").performScrollTo().assertIsDisplayed()
            assertButtons("Posłuchaj: ${card.answerEs}", "Powtórz", "Umiem")
            tap("Powtórz")
        }
        waitFor("Zdania samodzielnie: 0 z 3")
        assertButtons("Powtórz trudne · 3 karty", "Nowa runda", "Zakończ")
    }

    private fun assertButtons(vararg labels: String) {
        for (label in labels) {
            waitFor(label)
            compose.onNode(hasText(label) and hasClickAction()).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
    }

    private fun answer(trusts: Boolean, knewIt: Boolean) {
        tap(if (trusts) "Ufam" else "Nie ufam")
        tap("Pokaż odpowiedź")
        tap(if (knewIt) "Umiem" else "Powtórz")
    }

    /** The card on the screen, known by its Polish sentence. A comparison would show a second one. */
    private fun current(): AllyCard {
        val texts = texts()
        return CARDS.single { card -> card.promptPl.single().text in texts }
    }

    /** No text of any card's solution, no verdict, no comparison and nothing to listen to. */
    private fun assertNothingIsGivenAway() {
        val texts = texts()
        val secrets = CARDS.flatMap { listOf(it.answerEs, it.whyPl.single().text) }
        assertEquals(emptyList<String>(), texts.filter { text -> secrets.any { it in text } })
        assertEquals(
            emptyList<String>(),
            (texts - "Sojusznik czy zdrajca?").filter { text -> HIDDEN.any { text.contains(it, ignoreCase = true) } },
        )
    }

    /** Every text and description that an accessibility service could read, from the unmerged tree. */
    private fun texts(): List<String> {
        fun collect(node: SemanticsNode): List<String> = node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + node.children.flatMap { collect(it) }
        return collect(compose.onNode(isRoot(), useUnmergedTree = true).fetchSemanticsNode())
    }

    private fun waitFor(text: String) = compose.waitUntilExactlyOneExists(hasText(text), TIMEOUT)

    private fun tap(text: String) {
        waitFor(text)
        // Longer than a double tap, which the app ignores on purpose.
        Thread.sleep(DOUBLE_TAP)
        compose.onNodeWithText(text).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private class DeckOf(private val cards: List<AllyCard>, private val trust: ContentTrust) : AllyRepository {
        override suspend fun deck() = AllyDeck(1, "ally-or-traitor", cards, trust)
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val DOUBLE_TAP = 350L
        val HIDDEN = listOf("Sojusznik", "Zdrajca", "Ta sama podpowiedź", "Trafny", "Posłuchaj")

        fun card(id: String, cue: String, prompt: String, verdict: AllyVerdict, answer: String, highlight: String, why: String): AllyCard {
            val start = answer.indexOf(highlight)
            return AllyCard(
                id, cue, listOf(TextSpan("podpowiedź $cue")), listOf(TextSpan(prompt)), verdict, answer, start, start + highlight.length,
                listOf(TextSpan(why)),
            )
        }

        val CARDS = listOf(
            card("a1", "od", "Mieszkam tu od 2019 roku.", AllyVerdict.ALLY, "Vivo aquí desde 2019.", "desde", "Przy dacie."),
            card(
                "a2", "od", "Mieszkam tu od pięciu lat.", AllyVerdict.TRAITOR, "Vivo aquí desde hace cinco años.", "desde hace",
                "Przy długości czasu.",
            ),
            card("b1", "za", "Dziękuję za pomoc.", AllyVerdict.ALLY, "Gracias por la ayuda.", "por", "Powód podziękowania."),
        )
    }
}
