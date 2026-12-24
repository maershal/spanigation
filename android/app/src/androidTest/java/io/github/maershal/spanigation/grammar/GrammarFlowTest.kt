package io.github.maershal.spanigation.grammar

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
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.data.grammar.AssetGrammarRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.db.MovableClock
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.grammar.GrammarBlock
import io.github.maershal.spanigation.domain.grammar.GrammarGuide
import io.github.maershal.spanigation.domain.grammar.GrammarRepository
import io.github.maershal.spanigation.domain.grammar.TextSpan
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.ui.grammar.GrammarGuideScreen
import io.github.maershal.spanigation.ui.grammar.GrammarNavigation
import io.github.maershal.spanigation.ui.grammar.GrammarViewModel
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** One guide with its real text, view model and database. The way through the whole app is in [GrammarNavigationTest]. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class GrammarFlowTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private object Silent : Speaker {
        override val isAvailable = MutableStateFlow(true)
        override val isSearching = MutableStateFlow(false)
        override fun prepare() = Unit
        override fun setRate(rate: Float) = Unit
        override fun toggle(text: String) = Unit
        override fun stop() = Unit
    }

    private val time = MovableClock("2026-12-20T10:00", ZoneId.of("UTC"))
    private val sessions get() = RoomSessionRepository(db.database, db.repository, time, { time.zone }) { 7 }
    private val grammar = AssetGrammarRepository(
        list = { db.context.assets.list(AssetGrammarRepository.FOLDER).orEmpty().toList() },
        open = { db.appAsset("${AssetGrammarRepository.FOLDER}/$it") },
    )
    private val guide: GrammarGuide by lazy { runBlocking { grammar.guides().single { it.id == "ser-vs-estar" } } }
    private lateinit var viewModel: GrammarViewModel
    private val opened = mutableListOf<String>()

    private fun open(
        isInRound: Boolean = false,
        darkTheme: Boolean = false,
        width: Int = 411,
        fontScale: Float = 1f,
        source: GrammarRepository = grammar,
    ) {
        viewModel = GrammarViewModel(guide.id, isInRound, source, db.repository, sessions, Silent)
        val navigation = GrammarNavigation(
            onOpenVerb = { opened += it },
            onOpenTense = { opened += it.code },
            onImport = { opened += "import" },
            onResumeQuiz = { opened += "quiz" },
        )
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(fontScale),
            ) {
                SpanigationTheme(darkTheme) {
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    GrammarGuideScreen(state, viewModel, navigation, emptyList(), R.string.grammar_back)
                }
            }
        }
        waitFor(guide.summaryPl)
    }

    @Test
    fun largeTextInTheLightThemeShowsTablesAndTraps() = everythingIsReachable(darkTheme = false)

    @Test
    fun largeTextInTheDarkThemeShowsTablesAndTraps() = everythingIsReachable(darkTheme = true)

    /** 320 dp with text at 200%. A row of a table is read as one text with the names of its columns. */
    private fun everythingIsReachable(darkTheme: Boolean) {
        open(darkTheme = darkTheme, width = 320, fontScale = 2f)
        compose.onNodeWithText("Szkic do sprawdzenia").assertDoesNotExist()
        for (block in guide.blocks) {
            when (block) {
                is GrammarBlock.ComparisonTable -> for (row in block.rows) {
                    val spoken = block.headers.zip(row).joinToString(". ") { (header, cell) -> "${header.whole()}: ${cell.whole()}" }
                    compose.onNodeWithText(spoken).performScrollTo().assertIsDisplayed()
                }
                is GrammarBlock.Callout -> compose.onNode(hasText(block.titlePl)).performScrollTo().assertIsDisplayed()
                else -> Unit
            }
        }
        assertTrue("Pułapka" in texts())
        assertFalse("No markup", texts().any { text -> text.any { it in "<>*" } })
    }

    @Test
    fun guideThatNobodyHasApprovedIsLabelled() {
        open(source = object : GrammarRepository {
            override suspend fun guides() = listOf(guide.copy(trust = ContentTrust.EXAMPLE))
        })
        compose.onNodeWithText("Szkic do sprawdzenia").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun withoutItsSentencesTheQuizOffersOnlyTheImport() {
        runBlocking { db.loadStarterDeck() }
        open()
        waitFor("nie ma jeszcze w bibliotece")
        assertNoQuizButton()
        compose.onNodeWithText("Importuj paczkę").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf("import"), opened)
    }

    @Test
    fun oneImportedSentenceIsEnoughForAQuiz() {
        importSentence()
        open()
        waitFor(START)
        compose.onNodeWithText(START).performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        waitFor("Masz rozpoczęty quiz")
        assertTrue(viewModel.state.value.opensQuiz)
        val quiz = runBlocking { sessions.resume(ItemKind.EXERCISE) }
        assertEquals(listOf(SENTENCE), quiz?.questions?.map { it.item.id })
        assertEquals(setOf("ser", "estar"), quiz?.filter?.verbChoice)
        assertNoQuizButton()
        assertEquals("Reading and starting grade nothing", 0L, db.long("SELECT COUNT(*) FROM attempts"))
    }

    @Test
    fun switchedOffVerbLeavesNoDeadButton() {
        importSentence()
        runBlocking { db.repository.setInPractice(PracticeTarget.VERB, "ser", false) }
        open()
        waitFor("są wyłączone z ćwiczeń")
        assertNoQuizButton()
        compose.onNodeWithText("Importuj paczkę").assertDoesNotExist()
    }

    @Test
    fun aboveARoundThereIsNoQuiz() {
        importSentence()
        open(isInRound = true)
        waitFor("po zakończeniu rundy")
        assertNoQuizButton()
        compose.onNodeWithText("Importuj paczkę").assertDoesNotExist()
    }

    @Test
    fun onlyVerbsOfTheLibraryAreLinked() {
        importSentence()
        open()
        waitFor("Powiązane czasowniki")
        compose.onNodeWithText("Otwórz odmianę: ser").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("Otwórz odmianę: estar").assertDoesNotExist()
        val tense = VerbCategory.IMPERFECT
        compose.onNodeWithText("Otwórz przewodnik po czasie: ${tense.nameEs}").performScrollTo().performClick()
        assertEquals(listOf("ser", tense.code), opened)
    }

    private fun assertNoQuizButton() = assertFalse(texts().any { it.startsWith("Sprawdź się ·") })

    private fun importSentence() {
        runBlocking {
            db.import(
                """{"schemaVersion": 1, "packId": "guide-test", "titlePl": "Test", "locale": "es-ES", "source": "test",
                   "verbs": [{"id": "ser", "lemma": "ser", "pl": "być"}],
                   "forms": [{"id": "ser.pres.3pl", "verbId": "ser", "category": "ind.pres", "person": "3pl", "answers": ["son"]}],
                   "exercises": [{"id": "$SENTENCE", "level": "A2", "topic": "Ser vs estar", "formIds": ["ser.pres.3pl"],
                     "es": "Mis padres ___ de Sevilla.", "pl": "Moi rodzice są z Sewilli.", "whyPl": "Pochodzenie."}],
                   "notes": [], "builds": [], "notApplicable": []}""",
            )
        }
    }

    private fun List<TextSpan>.whole() = joinToString("") { it.text }

    private fun texts(): List<String> {
        fun all(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::all)
        return all(compose.onNode(isRoot()).fetchSemanticsNode())
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }
    }

    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), TIMEOUT)

    private companion object {
        const val TIMEOUT = 30_000L
        const val SENTENCE = "grammar-quiz-01.01"
        const val START = "Sprawdź się · 1 zdanie"
    }
}
