package io.github.maershal.spanigation.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.MemorySettings
import io.github.maershal.spanigation.data.content.JsonContentPackReader
import io.github.maershal.spanigation.data.library.RoomPackImport
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.library.ApprovalResult
import io.github.maershal.spanigation.domain.library.PracticeExclusions
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.library.VerbOrder
import io.github.maershal.spanigation.domain.settings.VerbLayout
import io.github.maershal.spanigation.ui.SpanishLocale
import io.github.maershal.spanigation.ui.library.LibraryScreen
import io.github.maershal.spanigation.ui.library.LibraryViewModel
import io.github.maershal.spanigation.ui.library.VerbResults
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import kotlinx.coroutines.flow.MutableStateFlow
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

    private val settings = MemorySettings()
    private val restoration by lazy { StateRestorationTester(compose) }
    private val saved = SavedStateHandle()
    private val deck = MutableStateFlow<StarterDeckState>(StarterDeckState.Ready(loadedNow = true))
    private lateinit var viewModel: LibraryViewModel
    private var imports = 0
    private var guides = 0
    private var grammar = 0
    private val opened = mutableListOf<String>()
    private var windowHeight by mutableStateOf<Int?>(null)

    /** With a [height] of its own the screen ignores the real keyboard, which that height already leaves out. */
    private fun open(width: Int? = null, height: Int? = null, fontScale: Float = 1f, darkTheme: Boolean = false) {
        viewModel = LibraryViewModel(db.repository, settings, deck, saved)
        windowHeight = height
        restoration.setContent {
            val content = @Composable {
                SpanigationTheme(darkTheme) {
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    LibraryScreen(
                        state, viewModel,
                        onImport = { imports++ },
                        onTenseGuides = { guides++ },
                        onGrammar = { grammar++ },
                        onOpenVerb = { verbId, tense, formId -> opened += listOfNotNull(verbId, tense?.name, formId).joinToString(" ") },
                    )
                }
            }
            if (width == null) {
                content()
            } else {
                val size = DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, (windowHeight ?: 640).dp)) then
                    DeviceConfigurationOverride.FontScale(fontScale)
                val noInsets = DeviceConfigurationOverride.WindowInsets(WindowInsetsCompat.Builder().build())
                DeviceConfigurationOverride(if (windowHeight == null) size else noInsets then size) { content() }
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
        scrollTo(hasContentDescription(MENU))
        for (item in MENU_ITEMS) {
            compose.onNodeWithText(item).assertDoesNotExist()
            compose.onNodeWithContentDescription(MENU).performClick()
            compose.onNodeWithText(item).assertHeightIsAtLeast(48.dp).performClick()
        }
        assertEquals(listOf(1, 1, 1), listOf(guides, grammar, imports))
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
        waitFor("2 hasła")
        assertEquals("The whole word first", listOf("ser", "coser"), listed())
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
        // The choices above the list may take the whole screen.
        compose.waitUntil(TIMEOUT) { runCatching { scrollTo(hasText("Miejsca 1–100")) }.isSuccess }
        scrollTo(hasText("tener"))
        compose.onNodeWithText("tener").assertIsDisplayed()
    }

    @Test
    fun polishMeaningAndFormLeadToTheVerb() {
        runBlocking { db.loadStarterDeck() }
        open()
        waitFor("12 haseł")
        type("zyc")
        waitFor("2 hasła")
        compose.onNode(hasText("vivir") and hasText("mieszkać, żyć")).assertIsDisplayed()
        compose.onNodeWithText("Forma:", substring = true).assertDoesNotExist()

        type("salio")
        val form = "Forma: salió · él/ella/usted · Pretérito perfecto simple (indefinido)"
        waitFor(form)
        compose.onNode(hasText("salir") and hasText("wychodzić") and hasText(form)).assertIsDisplayed()
        assertEquals("The verb and the form", 2, spanishSpans(hasText("salir")))
        compose.onNodeWithText("salir").performClick()
        assertEquals("Right at the only form", listOf("salir PRETERITE salir.pret.3sg"), opened)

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
    fun formOfSeveralTensesLetsChooseTheTense() {
        runBlocking {
            db.loadStarterDeck()
            db.import(TENSES_PACK)
        }
        open()
        waitFor("12 haseł")
        type("salimos")
        waitFor("Forma: salimos")
        val present = hasText("Presente", substring = true) and hasClickAction()
        compose.onNode(present).assertHeightIsAtLeast(48.dp).performClick()
        compose.onNode(hasText("Indefinido", substring = true, ignoreCase = true) and hasClickAction()).performClick()
        // Above the forms, which are buttons of their own.
        compose.onNode(hasText("salir") and hasText("wychodzić")).performTouchInput { click(Offset(centerX, top + 1f)) }
        assertEquals(listOf("salir PRESENT salir.pres.1pl", "salir PRETERITE salir.pret.1pl", "salir"), opened)
    }

    @Test
    fun gridIsRememberedAndShowsTheSameVerbs() {
        runBlocking { db.loadStarterDeck() }
        open(width = 360)
        waitFor("12 haseł")
        compose.onNodeWithContentDescription("Pokaż siatkę")
            .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick()
        waitForDescription("Pokaż listę")
        assertEquals(VerbLayout.GRID, settings.settings.value.verbLayout)
        assertEquals("Side by side", top("aprender"), top("beber"), 0.5f)
        restart()
        waitForDescription("Pokaż listę")
        scrollTo(hasText("vivir"))
        compose.onNodeWithText("vivir").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf("vivir"), opened)

        scrollTo(hasContentDescription("Pokaż listę"))
        compose.onNodeWithContentDescription("Pokaż listę").performClick()
        waitForDescription("Pokaż siatkę")
        assertTrue("One under another", top("aprender") < top("beber"))
    }

    @Test
    fun largeTextHasOneColumnAndNoButtonWithoutAnEffect() {
        runBlocking {
            db.loadStarterDeck()
            settings.setVerbLayout(VerbLayout.GRID)
        }
        open(width = 360, fontScale = 1.5f)
        waitFor("12 haseł")
        scrollTo(hasText("beber"))
        assertTrue(top("aprender") < top("beber"))
        for (name in listOf("Pokaż siatkę", "Pokaż listę")) compose.onNodeWithContentDescription(name).assertDoesNotExist()
    }

    @Test
    fun choiceThatCannotBeSavedChangesNothingAndSaysSo() {
        importRanked()
        open()
        waitFor("6 haseł")
        settings.failWrites = true
        compose.onNodeWithText("Częstość użycia").performClick()
        waitFor(NOT_SAVED)
        compose.onNodeWithText("A–Z").assertIsSelected()
        assertEquals("abrir", listed().first())
        settings.failWrites = false
        compose.onNodeWithText("Częstość użycia").performClick()
        waitFor("Miejsca 1–100")
        compose.onNodeWithText(NOT_SAVED).assertDoesNotExist()
    }

    @Test
    fun jumpLeadsToTheFirstVerbOfALetter() {
        runBlocking { db.loadStarterDeck() }
        importSynthetic(230)
        open()
        waitFor("242 hasła")
        compose.onNodeWithContentDescription("Przejdź do litery").assertHeightIsAtLeast(48.dp).performClick()
        waitFor("V (231)")
        compose.onNodeWithText("H (2)").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText("B (1)").assertExists()
        compose.onNodeWithText("Z (", substring = true).assertDoesNotExist()
        compose.onNodeWithText("T (2)").performClick()
        waitFor("tener")
        compose.waitUntil(TIMEOUT) { runCatching { compose.onNodeWithText("tener").assertIsDisplayed() }.isSuccess }
        compose.onNodeWithText("H (2)").assertDoesNotExist()
        compose.onNodeWithText("aprender").assertIsNotDisplayed()

        type("v0")
        waitFor("230 haseł")
        compose.onNodeWithContentDescription("Przejdź do litery").assertDoesNotExist()
    }

    @Test
    fun badgesSayWhatTheLibraryKnows() {
        runBlocking {
            db.import(
                """{"schemaVersion": 1, "packId": "kinds", "titlePl": "Test", "locale": "es-ES", "source": "test",
                   "verbs": [{"id": "hablar", "lemma": "hablar", "pl": "mówić", "regularity": "regular", "pronominal": false},
                       {"id": "irse", "lemma": "irse", "pl": "odchodzić", "regularity": "irregular", "pronominal": true},
                       {"id": "oir", "lemma": "oír", "pl": "słyszeć"}],
                   "forms": [], "exercises": [], "notes": [], "builds": [], "notApplicable": []}""",
            )
        }
        open()
        waitFor("3 hasła")
        compose.onNode(hasText("hablar") and hasText("Regularny")).assertIsDisplayed()
        compose.onNode(hasText("irse") and hasText("Nieregularny") and hasText("Zwrotny")).assertIsDisplayed()
        compose.onNode(hasText("oír") and !hasText("Regularny") and !hasText("Nieregularny") and !hasText("Zwrotny")).assertIsDisplayed()
        compose.onNode(hasText("hablar") and hasText("Zwrotny")).assertDoesNotExist()
    }

    private fun waitForDescription(text: String) = compose.waitUntilExactlyOneExists(hasContentDescription(text), TIMEOUT)

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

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
    fun switchedOffVerbsHaveTheirOwnListAndComeBackTogether() {
        runBlocking { db.loadStarterDeck() }
        open()
        waitFor("12 haseł")
        compose.onNodeWithText("Wszystkie").assertIsSelected().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText("Wyłączone").performClick()
        waitFor("Nic nie jest wyłączone z ćwiczeń.")
        compose.onNodeWithText("Włącz wszystko").assertDoesNotExist()
        runBlocking {
            db.repository.setInPractice(PracticeTarget.VERB, "hacer", false)
            db.repository.setInPractice(PracticeTarget.FORM, "tener.pret.1sg", false)
        }
        waitFor("1 hasło")
        compose.onNode(hasText("hacer") and hasText("Wyłączone z ćwiczeń")).assertExists()
        restart()
        waitFor("1 hasło")
        compose.onNodeWithText("Wyłączone").assertIsSelected()

        compose.onNodeWithText("W ćwiczeniach").performClick()
        waitFor("11 haseł")
        scrollTo(hasText("tener"))
        compose.onNode(hasText("tener") and hasText("W ćwiczeniach: 5 z 6")).assertIsDisplayed()
        scrollTo(hasText("Wszystkie"))
        compose.onNodeWithText("Wszystkie").performClick()
        waitFor("12 haseł")

        compose.onNodeWithText("Wyłączone").performClick()
        waitFor("Formy wyłączone osobno: 1")
        compose.onNodeWithText("Włącz wszystko").performClick()
        waitFor("Włączyć wszystko?")
        compose.onNodeWithText("Anuluj").performClick()
        assertEquals("Nothing before the answer", setOf("hacer"), runBlocking { db.repository.practiceExclusions() }.verbIds)
        compose.onNodeWithText("Włącz wszystko").performClick()
        waitFor("Włączyć wszystko?")
        compose.onNodeWithText("Włącz").performClick()
        waitFor("Nic nie jest wyłączone z ćwiczeń.")
        assertEquals(PracticeExclusions(), runBlocking { db.repository.practiceExclusions() })
    }

    @Test
    fun favouritesHaveTheirOwnList() {
        runBlocking { db.loadStarterDeck() }
        open()
        waitFor("12 haseł")
        compose.onNodeWithText("Ulubione").performClick()
        waitFor("Nie masz jeszcze ulubionych.")
        runBlocking { db.repository.setFavorite("vivir", true) }
        waitFor("1 hasło")
        compose.onNode(hasText("vivir") and hasContentDescription("Ulubiony")).assertIsDisplayed()
        type("salir")
        waitFor("W tej grupie nic nie pasuje do „salir”.")
        compose.onNodeWithText("Wszystkie").performClick()
        waitFor("1 hasło")
        compose.onNode(hasText("salir") and hasText("wychodzić")).assertIsDisplayed()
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

    /** What a keyboard leaves of a small phone with text at 200%. */
    @Test
    fun resultIsVisibleAboveTheKeyboard() {
        importRanked()
        open(width = 320, height = 300, fontScale = 2f)
        // The title and the field fill the screen, so the number of verbs is still below it.
        compose.waitUntil(TIMEOUT) { runCatching { scrollTo(hasText("6 haseł")) }.isSuccess }
        scrollTo(hasContentDescription(MENU))
        type("zurc")
        waitFor("1 hasło")
        waitFor("zurcir")
        compose.onNodeWithText("zurcir").assertIsDisplayed()
        // The row may still be on its way to the place below the field.
        compose.waitUntil(TIMEOUT) { runCatching { compose.onNodeWithText("Ulubione").performScrollTo() }.isSuccess }
        compose.onNodeWithText("Ulubione").assertHeightIsAtLeast(48.dp).performClick()
        waitFor("W tej grupie nic nie pasuje do „zurc”.")
        compose.onNodeWithText("Częstość użycia").performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) {
            compose.waitForIdle()
            viewModel.state.value.order == VerbOrder.FREQUENCY
        }
        type("")
        compose.waitUntil(TIMEOUT) { runCatching { scrollTo(hasText("Wszystkie")) }.isSuccess }
        compose.onNodeWithText("Wszystkie").assertIsNotSelected()
    }

    /** Everything fits at first, so the title is still there when the keyboard slides in after the first letters. */
    @Test
    fun keyboardThatComesLateDoesNotCoverTheResult() {
        importRanked()
        open(width = 320, height = 640, fontScale = 2f)
        waitFor("6 haseł")
        type("zurc")
        waitFor("1 hasło")
        compose.onNodeWithText("Biblioteka").assertIsDisplayed()
        for (height in listOf(500, 400, 300)) {
            compose.runOnIdle { windowHeight = height }
            compose.waitForIdle()
        }
        compose.onNodeWithText("zurcir").assertIsDisplayed()
        compose.onNodeWithText("Wszystkie").assertIsDisplayed()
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
        compose.onNodeWithContentDescription(MENU).assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        for (item in MENU_ITEMS) compose.onNodeWithText(item).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText(MENU_ITEMS.last()).performClick()
        compose.onNodeWithText("Ulubione").performScrollTo().assertIsDisplayed()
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
        const val MENU = "Przewodniki i import"
        val MENU_ITEMS = listOf("Przewodnik po czasach", "Gramatyka", "Importuj paczkę")
        const val NOT_SAVED = "Nie udało się zapisać. Spróbuj ponownie."
    }
}
