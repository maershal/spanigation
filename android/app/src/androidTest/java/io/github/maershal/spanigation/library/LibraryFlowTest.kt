package io.github.maershal.spanigation.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.content.JsonContentPackReader
import io.github.maershal.spanigation.data.library.RoomPackImport
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.library.ApprovalResult
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.library.VerbOrder
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.settings.Settings
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.domain.settings.ThemeChoice
import io.github.maershal.spanigation.ui.SpanishLocale
import io.github.maershal.spanigation.ui.library.LibraryScreen
import io.github.maershal.spanigation.ui.library.LibraryViewModel
import io.github.maershal.spanigation.ui.library.VerbResults
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real list, view model and database. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class LibraryFlowTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private class MemorySettings : SettingsRepository {
        override val settings = MutableStateFlow(Settings())
        override suspend fun setTheme(theme: ThemeChoice) = Unit
        override suspend fun setAnswerMethod(method: AnswerMethod) = Unit
        override suspend fun setPracticeSet(set: FormFilter) = Unit
        override suspend fun setVerbOrder(order: VerbOrder) = settings.update { it.copy(verbOrder = order) }
    }

    private val settings = MemorySettings()
    private val restoration by lazy { StateRestorationTester(compose) }
    private val saved = SavedStateHandle()
    private val deck = MutableStateFlow<StarterDeckState>(StarterDeckState.Ready(loadedNow = true))
    private lateinit var viewModel: LibraryViewModel
    private var imports = 0
    private val opened = mutableListOf<String>()

    private fun open(width: Int? = null, fontScale: Float = 1f, darkTheme: Boolean = false) {
        viewModel = LibraryViewModel(db.repository, settings, deck, saved)
        restoration.setContent {
            val content = @Composable {
                SpanigationTheme(darkTheme) {
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    LibraryScreen(state, viewModel, onImport = { imports++ }, onOpenVerb = { opened += it })
                }
            }
            if (width == null) {
                content()
            } else {
                DeviceConfigurationOverride(
                    DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, 640.dp)) then
                        DeviceConfigurationOverride.FontScale(fontScale),
                ) { content() }
            }
        }
    }

    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), TIMEOUT)

    private fun scrollTo(matcher: SemanticsMatcher) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(matcher)
    }

    private fun type(text: String) = compose.onNode(hasSetTextAction()).performTextReplacement(text)

    private fun importSynthetic(count: Int) = runBlocking {
        val ids = (1..count).map { "v${it.toString().padStart(4, '0')}" }
        val verbs = ids.joinToString { """{"id": "$it", "lemma": "$it", "pl": "próba $it"}""" }
        db.import(
            """{"schemaVersion": 1, "packId": "synthetic", "titlePl": "Test", "locale": "es-ES", "source": "test",
               "verbs": [$verbs], "forms": [], "exercises": [], "notes": [], "builds": [], "notApplicable": []}""",
        )
    }

    /** The process ends and the app starts again: only the saved state and the database are left. */
    private fun restart() {
        val left = SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) })
        viewModel = LibraryViewModel(db.repository, settings, deck, left)
        restoration.emulateSavedInstanceStateRestore()
    }

    @Test
    fun starterDeckIsListedFromAToZ() {
        runBlocking { db.loadStarterDeck() }
        open()
        waitFor("12 haseł")
        compose.onNodeWithText("Kolejność: A–Z").assertIsDisplayed()
        val deck = listOf(
            "aprender", "beber", "comer", "comprar", "conseguir", "escribir",
            "hablar", "hacer", "salir", "tener", "trabajar", "vivir",
        )
        assertEquals(deck, (viewModel.state.value.results as VerbResults.Ready).matches.map { it.verb.lemma })
        for (lemma in deck) {
            scrollTo(hasText(lemma))
            compose.onNodeWithText(lemma).assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        }
        assertEquals(deck, opened)
        compose.onNodeWithText("Wczytuję kolejne…").assertDoesNotExist()
        scrollTo(hasText("Importuj paczkę"))
        compose.onNodeWithText("Importuj paczkę").performClick()
        assertEquals(1, imports)
    }

    private fun importRanked() = runBlocking {
        val ranks = listOf("ser" to 1, "tener" to 3, "abrir" to 100, "coser" to 101, "zurcir" to null, "asar" to null)
        val verbs = ranks.joinToString { (lemma, rank) ->
            """{"id": "$lemma", "lemma": "$lemma", "pl": "próba"${if (rank == null) "" else ", \"rank\": $rank"}}"""
        }
        db.import(
            """{"schemaVersion": 1, "packId": "ranked", "titlePl": "Test", "locale": "es-ES", "source": "test",
               "verbs": [$verbs], "forms": [], "exercises": [], "notes": [], "builds": [], "notApplicable": []}""",
        )
    }

    private fun listed() = (viewModel.state.value.results as VerbResults.Ready).matches.map { it.verb.lemma }

    @Test
    fun listCanBeSortedByFrequencyAndRemembersIt() {
        importRanked()
        open()
        waitFor("6 haseł")
        assertEquals(listOf("abrir", "asar", "coser", "ser", "tener", "zurcir"), listed())
        compose.onNodeWithText("A–Z").assertIsSelected().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText("Miejsca 1–100").assertDoesNotExist()

        compose.onNodeWithText("Częstość użycia").assertIsNotSelected().assertHeightIsAtLeast(48.dp).performClick()
        waitFor("Miejsca 1–100")
        assertEquals(listOf("ser", "tener", "abrir", "coser", "asar", "zurcir"), listed())
        compose.onNodeWithText("Częstość użycia").assertIsSelected()
        for (heading in listOf("Miejsca 101–200", "Bez miejsca w rankingu")) {
            scrollTo(hasText(heading))
            compose.onNodeWithText(heading).assertIsDisplayed()
        }
        compose.onNode(hasText("tener") and hasContentDescription("Miejsce 3")).assertExists()

        restart()
        waitFor("Miejsca 1–100")
        type("ser")
        waitFor("1 hasło")
        compose.onNodeWithText("Miejsca 1–100").assertDoesNotExist()
        compose.onNodeWithText("A–Z").performClick()
        type("")
        waitFor("6 haseł")
        assertEquals("abrir", listed().first())
    }

    @Test
    fun orderFitsANarrowScreenWithLargeText() {
        importRanked()
        open(width = 320, fontScale = 2f)
        waitFor("6 haseł")
        scrollTo(hasText("Częstość użycia"))
        compose.onNodeWithText("Częstość użycia").performClick()
        waitFor("Miejsca 1–100")
        scrollTo(hasText("tener"))
        compose.onNodeWithText("tener").assertIsDisplayed()
    }

    @Test
    fun polishMeaningAndFormLeadToTheVerb() {
        runBlocking { db.loadStarterDeck() }
        open()
        waitFor("12 haseł")
        type("zyc")
        waitFor("1 hasło")
        compose.onNode(hasText("vivir") and hasText("mieszkać, żyć")).assertIsDisplayed()
        compose.onNodeWithText("Forma:", substring = true).assertDoesNotExist()

        type("salio")
        val form = "Forma: salió · él/ella/usted · Pretérito perfecto simple (indefinido)"
        waitFor(form)
        compose.onNode(hasText("salir") and hasText("wychodzić") and hasText(form)).assertIsDisplayed()
        assertEquals("The verb and the form", 2, spanishSpans(hasText("salir")))

        type("xyz")
        waitFor("Nic nie pasuje do „xyz”.")
        compose.onNodeWithText("0 haseł").assertIsDisplayed()
        compose.onNodeWithContentDescription("Wyczyść wyszukiwanie").performClick()
        waitFor("12 haseł")
        compose.onNodeWithContentDescription("Wyczyść wyszukiwanie").assertDoesNotExist()
    }

    private fun spanishSpans(matcher: SemanticsMatcher): Int =
        compose.onNode(matcher).fetchSemanticsNode().config[SemanticsProperties.Text]
            .sumOf { text -> text.spanStyles.count { it.item.localeList == SpanishLocale } }

    @Test
    fun onlyTheLastOfQuicklyTypedQueriesCounts() {
        runBlocking { db.loadStarterDeck() }
        open()
        waitFor("12 haseł")
        for (query in listOf("s", "sa", "x", "v", "vi", "viv")) type(query)
        waitFor("1 hasło")
        compose.waitForIdle()
        compose.onNodeWithText("vivir").assertIsDisplayed()
        compose.onNodeWithText("salir").assertDoesNotExist()
    }

    @Test
    fun manyPagesKeepTheirPlaceAlsoAfterARestart() {
        importSynthetic(230)
        open()
        waitFor("230 haseł")
        for (row in 40..220 step 30) {
            val verb = hasText("v" + row.toString().padStart(4, '0'))
            compose.waitUntil(TIMEOUT) { runCatching { scrollTo(verb) }.isSuccess }
        }
        compose.onNodeWithText("v0220").assertIsDisplayed()
        restart()
        waitFor("v0220")
        compose.onNodeWithText("v0220").assertIsDisplayed()

        type("proba v00")
        waitFor("99 haseł")
        waitFor("v0001")
        compose.onNodeWithText("v0001").assertIsDisplayed()
        restart()
        waitFor("99 haseł")
        compose.onNode(hasSetTextAction() and hasText("proba v00")).assertIsDisplayed()
    }

    @Test
    fun importRefreshesAnOpenSearch() {
        runBlocking { db.loadStarterDeck() }
        open()
        type("wracać")
        waitFor("Nic nie pasuje do „wracać”.")
        runBlocking {
            val packs = RoomPackImport(db.database, db.repository, JsonContentPackReader(), TestDatabase.clock)
            val pack = TestDatabase.accepted(packs.check(TestDatabase.sample("madryt-demo.json")))
            assertTrue(packs.approve(packs.save(pack).id, pack, emptyMap()) is ApprovalResult.Approved)
        }
        waitFor("volver")
        compose.onNodeWithText("1 hasło").assertIsDisplayed()
    }

    @Test
    fun emptyLibrarySaysWhy() {
        deck.value = StarterDeckState.Preparing
        open()
        waitFor("Przygotowuję talię startową…")
        deck.value = StarterDeckState.AwaitingApproval
        waitFor("Talia startowa czeka na sprawdzenie językowe.")
        deck.value = StarterDeckState.Ready(loadedNow = false)
        waitFor("Biblioteka jest pusta.")
    }

    @Test
    fun failedReadCanBeRepeated() {
        runBlocking { db.loadStarterDeck() }
        db.execute("ALTER TABLE verbs RENAME TO hidden")
        open()
        waitFor("Nie udało się wczytać listy.")
        db.execute("ALTER TABLE hidden RENAME TO verbs")
        compose.onNodeWithText("Spróbuj ponownie").assertHeightIsAtLeast(48.dp).performClick()
        waitFor("12 haseł")
    }

    @Test
    fun narrowDarkScreenWithLargeTextReachesEverything() = narrowScreen(darkTheme = true)

    @Test
    fun narrowLightScreenWithLargeTextReachesEverything() = narrowScreen(darkTheme = false)

    /** 320 dp with text at 200%. */
    private fun narrowScreen(darkTheme: Boolean) {
        runBlocking { db.loadStarterDeck() }
        open(width = 320, fontScale = 2f, darkTheme = darkTheme)
        waitFor("12 haseł")
        compose.onNodeWithText("Importuj paczkę").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        scrollTo(hasText("vivir"))
        compose.onNodeWithText("vivir").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).assertIsDisplayed()
        type("consiguio")
        waitFor("Forma: consiguió")
        compose.onNodeWithContentDescription("Wyczyść wyszukiwanie")
            .assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        scrollTo(hasText("conseguir"))
        compose.onNodeWithText("conseguir").assertIsDisplayed()
    }

    private companion object {
        const val TIMEOUT = 15_000L
    }
}
