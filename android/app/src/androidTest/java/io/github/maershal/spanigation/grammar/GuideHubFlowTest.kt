package io.github.maershal.spanigation.grammar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.maershal.spanigation.data.grammar.AssetGrammarRepository
import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.gapquiz.GUIDES_WITH_GAPS
import io.github.maershal.spanigation.domain.gapquiz.GrammarOverview
import io.github.maershal.spanigation.domain.gapquiz.GuideReviews
import io.github.maershal.spanigation.domain.grammar.GrammarGuide
import io.github.maershal.spanigation.domain.grammar.GuideCatalog
import io.github.maershal.spanigation.domain.grammar.GuideProgressRepository
import io.github.maershal.spanigation.domain.grammar.GuideTopic
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.gapquiz.MemoryGrammarReviews
import io.github.maershal.spanigation.ui.grammar.GuideHubNavigation
import io.github.maershal.spanigation.ui.grammar.GuideHubScreen
import io.github.maershal.spanigation.ui.grammar.GuideHubViewModel
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** "Poradnik" with the real guides and view model. The way through the whole app is in [GrammarNavigationTest]. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class GuideHubFlowTest {
    @get:Rule
    val compose = createComposeRule()

    private val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
    private val all: List<GrammarGuide> = runBlocking {
        AssetGrammarRepository(
            list = { assets.list(AssetGrammarRepository.FOLDER).orEmpty().toList() },
            open = { assets.open("${AssetGrammarRepository.FOLDER}/$it") },
        ).guides()
    }
    private val titles = all.map { it.titlePl }
    private var progress: GuideProgressRepository = MemoryGuideProgress()
    private val reviews = MemoryGrammarReviews()
    private var saved = SavedStateHandle()
    private val opened = mutableListOf<String>()
    private lateinit var viewModel: GuideHubViewModel
    private val restoration by lazy { StateRestorationTester(compose) }

    private fun open(
        guides: List<GrammarGuide>? = all,
        failed: Boolean = false,
        width: Int = 411,
        fontScale: Float = 1f,
        darkTheme: Boolean = false,
    ) {
        viewModel = GuideHubViewModel(progress, saved, reviews)
        val navigation = GuideHubNavigation(
            onOpenGuide = { opened += it },
            onOpenMap = { opened += "map" },
            onOpenTenses = { opened += "tenses" },
            onOpenTense = { opened += it.code },
            onOpenLibrary = { opened += "library" },
            onRepeatGrammar = { opened += "repeat" },
            onOpenGuideSection = { id, section -> opened += listOfNotNull(id, section).joinToString("#") },
        )
        restoration.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(fontScale),
            ) {
                SpanigationTheme(darkTheme) {
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    // As in the app, every new composition has to wait for the guides.
                    val shelf by produceState<List<GrammarGuide>?>(null) { value = guides }
                    GuideHubScreen(state, viewModel, shelf, failed, navigation)
                }
            }
        }
        compose.waitForIdle()
    }

    /** The process ends and the app starts again: only the saved state is left. */
    private fun restart() {
        saved = SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) })
        viewModel = GuideHubViewModel(progress, saved, reviews)
        restoration.emulateSavedInstanceStateRestore()
    }

    private fun type(text: String) {
        compose.onNode(hasSetTextAction()).performTextReplacement(text)
        compose.waitForIdle()
    }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun choose(name: String) {
        compose.onNode(isSelectable() and hasText(name)).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun tile(title: String) = compose.onNode(hasText(title) and hasClickAction() and hasText(" sekcj", substring = true))

    private fun nodes(): List<SemanticsNode> {
        fun all(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::all)
        return all(compose.onNode(isRoot()).fetchSemanticsNode())
    }

    private fun texts() = nodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }

    private fun headings() = nodes().filter { SemanticsProperties.Heading in it.config }
        .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }

    private fun shownGuides() = titles.filter { it in texts() }.toSet()

    @Test
    fun onlyTopicsAndLevelsWithGuidesAreShown() {
        open()
        assertEquals(
            listOf(
                "Poradnik", "Koniugacje i czasy", "Czasowniki i koniugacja", "Rzeczowniki i rodzajniki", "Zaimki",
                "Przymiotniki i przysłówki", "Przyimki i spójniki", "Zdanie i wymowa",
            ),
            headings(),
        )
        assertEquals(titles.toSet(), shownGuides())
        assertFalse(texts().any { "wkrótce" in it.lowercase() })
        for (band in listOf("Wszystkie", "A1–A2", "B1")) compose.onNode(isSelectable() and hasText(band)).assertExists()
        compose.onNodeWithText("B2").assertDoesNotExist()
        assertTrue("A2 · 5 sekcji · quiz" in texts())
        val drafts = all.filter { it.trust != ContentTrust.APPROVED }.map { it.titlePl }
        assertEquals("Only drafts are labelled", drafts.size, texts().count { it == "Szkic do sprawdzenia" })
        for (title in drafts) compose.onNode(hasText(title) and hasText("Szkic do sprawdzenia")).assertExists()
        for (guide in all) tile(guide.titlePl).performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(all.map { it.id }, opened)
    }

    @Test
    fun topicsWithoutGuidesAreLeftOut() {
        open(guides = all.filter { it.id in setOf("ser-vs-estar", "por-vs-para") })
        assertEquals(listOf("Poradnik", "Koniugacje i czasy", "Czasowniki i koniugacja", "Przyimki i spójniki"), headings())
    }

    @Test
    fun cardWithTensesOpensTheMapTheListAndSingleTenses() {
        open()
        tap("Mapa czasów")
        tap("20 czasów")
        val shortcuts = listOf(
            VerbCategory.PRESENT, VerbCategory.PRETERITE, VerbCategory.IMPERFECT, VerbCategory.SUBJUNCTIVE_PRESENT,
        )
        for (tense in shortcuts) tap("Otwórz przewodnik po czasie: ${tense.nameEs}")
        assertEquals(listOf("map", "tenses") + shortcuts.map { it.code }, opened)
    }

    @Test
    fun groupingAndFilterSurviveARestart() {
        open()
        choose("A1–A2")
        val easy = all.filter { it.level <= Level.A2 }.map { it.titlePl }.toSet()
        assertFalse("Por vs para" in easy)
        assertEquals(easy, shownGuides())
        restart()
        compose.onNode(isSelectable() and hasText("A1–A2")).assertIsSelected()
        assertEquals(easy, shownGuides())

        choose("Według poziomu")
        assertEquals(listOf("Poradnik", "Koniugacje i czasy", "Poziom A1", "Poziom A2", "Poziom B1"), headings())
        assertEquals("The hidden filter does nothing", titles.toSet(), shownGuides())
        compose.onNodeWithText("A1–A2").assertDoesNotExist()
        restart()
        compose.onNode(isSelectable() and hasText("Według poziomu")).assertIsSelected()
        choose("Według działu")
        assertEquals("The filter is back", easy, shownGuides())
    }

    @Test
    fun placeSurvivesARestart() {
        open()
        val last = titles.maxBy { tile(it).fetchSemanticsNode().positionInRoot.y }
        tile(last).performScrollTo()
        val before = tile(last).fetchSemanticsNode().positionInRoot.y
        restart()
        compose.waitForIdle()
        assertEquals(before, tile(last).fetchSemanticsNode().positionInRoot.y, 1f)
    }

    @Test
    fun searchFindsTensesAndGuidesAndClearingBringsEverythingBack() {
        open()
        choose("A1–A2")
        type("przeszly")
        assertTrue("Znaleziono: 8 czasów i 1 przewodnik" in texts())
        assertEquals(listOf("Poradnik", "Czasy", "Przewodniki", "Inne częste tematy"), headings())
        compose.onNodeWithText("Według działu").assertDoesNotExist()
        compose.onNode(hasText(VerbCategory.PLUPERFECT.nameEs) and hasClickAction()).performScrollTo().performClick()
        tile("Indefinido vs imperfecto").performScrollTo().performClick()
        tap("Szukaj czasownika w Bibliotece")
        assertEquals(listOf(VerbCategory.PLUPERFECT.code, "indefinido-vs-imperfecto", "library"), opened)

        restart()
        assertTrue("Znaleziono: 8 czasów i 1 przewodnik" in texts())
        type("por")
        assertTrue("Every level is searched", "Por vs para" in shownGuides())
        compose.onNodeWithContentDescription("Wyczyść wyszukiwanie").performScrollTo().performClick()
        compose.waitForIdle()
        assertTrue("Koniugacje i czasy" in headings())
        compose.onNode(isSelectable() and hasText("A1–A2")).assertIsSelected()
    }

    @Test
    fun hintsLeadOnlyToSomething() {
        open()
        type("qqqq")
        assertTrue(texts().any { it.startsWith("Nic nie pasuje do „qqqq”") })
        for (hint in listOf("por vs para", "subjuntivo", "ser vs estar", "rozkazy", "rodzajniki", "akcent")) {
            type("qqqq")
            tap(hint)
            assertEquals(hint, viewModel.state.value.query)
            compose.onNode(hasSetTextAction() and hasText(hint)).assertExists()
            assertTrue(hint, texts().any { it.startsWith("Znaleziono: ") })
            compose.onNode(hasText(hint) and hasClickAction() and !hasSetTextAction()).assertDoesNotExist()
        }
        type("qqqq")
        tap("Wyczyść wyszukiwanie")
        assertTrue("Koniugacje i czasy" in headings())
    }

    @Test
    fun readGuidesAreMarkedAndCounted() {
        open()
        assertTrue("Przeczytane: 0 z 7" in texts())
        assertFalse("Przeczytane" in texts())
        runBlocking { progress.setRead("subjuntivo", true) }
        compose.waitForIdle()
        assertTrue("Przeczytane: 1 z 7" in texts())
        compose.onNode(hasText("Subjuntivo vs indicativo") and hasText("Przeczytane")).assertExists()
    }

    /** All with a quiz of either kind. */
    private val withQuiz = all.filter { it.quiz != null || it.id in GUIDES_WITH_GAPS }

    private fun showReviews(vararg guides: Pair<String, GuideReviews>, exercises: Set<String> = emptySet(), tracked: Set<String> = emptySet()) {
        reviews.overview.value = GrammarOverview(tracked, guides.toMap(), exercises)
        compose.waitForIdle()
    }

    @Test
    fun masteredGuidesAreMarkedAndCounted() {
        open()
        assertTrue("Opanowane: 0 z ${withQuiz.size}" in texts())
        assertFalse("Opanowane" in texts())
        val exercises = all.single { it.id == "ser-vs-estar" }.quiz!!.exerciseIds
        val enough = (exercises.size * 4 + 4) / 5
        showReviews("muy-czy-mucho" to GuideReviews(0, 0, null, isMastered = true), exercises = exercises.take(enough - 1).toSet())
        assertTrue("Opanowane: 1 z ${withQuiz.size}" in texts())
        compose.onNode(hasText("Muy czy mucho") and hasText("Opanowane")).assertExists()
        compose.onNode(hasText("Ser vs estar") and hasText("Opanowane")).assertDoesNotExist()
        showReviews("muy-czy-mucho" to GuideReviews(0, 0, null, isMastered = true), exercises = exercises.take(enough).toSet())
        assertTrue("Opanowane: 2 z ${withQuiz.size}" in texts())
        compose.onNode(hasText("Ser vs estar") and hasText("Opanowane")).assertExists()
        restart()
        assertTrue("Opanowane: 2 z ${withQuiz.size}" in texts())
    }

    @Test
    fun waitingQuestionsOfChosenGuidesOpenTheirRound() {
        open()
        val waiting = "muy-czy-mucho" to GuideReviews(4, 0, null, isMastered = false)
        showReviews(waiting)
        compose.onNode(hasText("Powtórz gramatykę", substring = true)).assertDoesNotExist()
        showReviews(waiting, tracked = setOf("muy-czy-mucho"))
        compose.onNodeWithText("Powtórz gramatykę (4)").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf("repeat"), opened)
    }

    private fun onlyUnread() = compose.onNode(isToggleable() and hasText("Tylko nieprzeczytane"))

    /** Without guides about articles their hint would lead nowhere. */
    @Test
    fun hintThatFindsNothingIsHidden() {
        open(guides = all.filter { it.id == "ser-vs-estar" })
        type("qqqq")
        compose.onNodeWithText("ser vs estar").assertExists()
        compose.onNodeWithText("rodzajniki").assertDoesNotExist()
    }

    private fun setRead(ids: Collection<String>, isRead: Boolean = true) {
        runBlocking { for (id in ids) progress.setRead(id, isRead) }
        compose.waitForIdle()
    }

    @Test
    fun readGuidesCanBeHiddenOnlyWhileSomeAreLeft() {
        open()
        val total = all.size
        assertTrue("Przeczytane: 0 z $total przewodników" in texts())
        onlyUnread().assertDoesNotExist()

        setRead(listOf("ser-vs-estar"))
        assertTrue("Przeczytane: 1 z $total przewodników" in texts())
        onlyUnread().performScrollTo().assertHeightIsAtLeast(48.dp).assertIsOff().performClick().assertIsOn()
        assertEquals(titles.toSet() - "Ser vs estar", shownGuides())
        val verbs = GuideCatalog.groupByTopic(all).getValue(GuideTopic.VERBS).size
        assertTrue("The hidden one still counts", "Przeczytane: 1 z $verbs" in texts())
        type("ser vs estar")
        onlyUnread().assertDoesNotExist()
        assertTrue("The search looks everywhere", "Ser vs estar" in shownGuides())
        type("")

        setRead(all.map { it.id })
        onlyUnread().assertDoesNotExist()
        assertTrue("Wszystkie przewodniki przeczytane" in texts())
        assertEquals(titles.toSet(), shownGuides())
        assertFalse(viewModel.state.value.onlyUnread)
        setRead(listOf("subjuntivo"), isRead = false)
        onlyUnread().assertIsOff()
    }

    @Test
    fun onlyUnreadIsClearedWithTheLastReadMark() {
        progress = MemoryGuideProgress("ser-vs-estar")
        open()
        onlyUnread().performScrollTo().performClick()
        setRead(listOf("ser-vs-estar"), isRead = false)
        onlyUnread().assertDoesNotExist()
        setRead(listOf("subjuntivo"))
        onlyUnread().assertIsOff()
        assertEquals(titles.toSet(), shownGuides())
    }

    /** The first state after a restart has no read guides yet, because they are still being read from the disk. */
    @Test
    fun onlyUnreadSurvivesARestart() {
        progress = MemoryGuideProgress("ser-vs-estar")
        open()
        onlyUnread().performScrollTo().performClick()
        val disk = CompletableDeferred<Unit>()
        val memory = progress
        progress = object : GuideProgressRepository by memory {
            override val readIds = flow {
                disk.await()
                emitAll(memory.readIds)
            }
        }
        restart()
        compose.waitForIdle()
        onlyUnread().assertDoesNotExist()
        disk.complete(Unit)
        compose.waitForIdle()
        onlyUnread().assertIsOn()
        assertFalse("Ser vs estar" in shownGuides())
    }

    @Test
    fun levelWithEverythingReadLeadsBackToAll() {
        val easy = all.filter { it.level <= Level.A2 }
        progress = MemoryGuideProgress(*easy.map { it.id }.toTypedArray())
        open()
        onlyUnread().performScrollTo().performClick()
        choose("A1–A2")
        assertEquals("The levels stay", emptySet<String>(), shownGuides())
        compose.onNodeWithText("Na tym poziomie wszystkie przewodniki są już przeczytane.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Pokaż wszystkie").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.waitForIdle()
        assertEquals(titles.toSet(), shownGuides())
        onlyUnread().assertIsOff()
        compose.onNode(isSelectable() and hasText("Wszystkie")).assertIsSelected()
    }

    @Test
    fun guideFoundByATableOpensAtItsSection() {
        open()
        type("aburrido")
        tile("Ser vs estar").performScrollTo().performClick()
        type("ser vs estar")
        tile("Ser vs estar").performScrollTo().performClick()
        assertEquals("The title opens the guide at its top", listOf("ser-vs-estar#przymiotniki", "ser-vs-estar"), opened)
    }

    /** Two columns leave little room next to the sign. */
    @Test
    fun readMarkIsNeverCut() {
        runBlocking { progress.setRead("ser-vs-estar", true) }
        open(width = 360)
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNode(hasText("Przeczytane"), useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        assertTrue("${layout.getLineRight(0)} in ${layout.size}", layout.getLineRight(0) <= layout.size.width + 1)
    }

    @Test
    fun withoutGuidesTheTensesStillWork() {
        open(guides = null, failed = true)
        compose.onNodeWithText("Nie udało się wczytać przewodników.").performScrollTo().assertIsDisplayed()
        tap("Mapa czasów")
        assertEquals(listOf("map"), opened)
        type("przeszly")
        assertTrue("Znaleziono: 8 czasów" in texts())
    }

    @Test
    fun unapprovedGuideIsLabelled() {
        open(guides = all.map { if (it.id == "por-vs-para") it.copy(trust = ContentTrust.EXAMPLE) else it })
        compose.onNode(hasText("Por vs para") and hasText("Szkic do sprawdzenia")).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun ordinaryPhoneHasTwoColumns() {
        open()
        val (first, second) = listOf("Ser vs estar", "Indefinido vs imperfecto").map { tile(it).fetchSemanticsNode() }
        assertEquals(first.positionInRoot.y, second.positionInRoot.y, 0.5f)
        assertEquals("Equal heights", first.size.height, second.size.height)
        assertTrue(second.positionInRoot.x > first.positionInRoot.x)
    }

    @Test
    fun largeTextInTheLightThemeKeepsEverythingInOneColumn() = narrowScreen(darkTheme = false)

    @Test
    fun largeTextInTheDarkThemeKeepsEverythingInOneColumn() = narrowScreen(darkTheme = true)

    /** 320 dp with text at 200%. */
    private fun narrowScreen(darkTheme: Boolean) {
        runBlocking { progress.setRead("ser-vs-estar", true) }
        open(width = 320, fontScale = 2f, darkTheme = darkTheme)
        val mastered = GuideReviews(12, 0, null, isMastered = true)
        showReviews("muy-czy-mucho" to mastered, tracked = setOf("muy-czy-mucho"))
        compose.onNode(hasText("Muy czy mucho") and hasText("Opanowane")).assertExists()
        compose.onNodeWithText("Powtórz gramatykę (12)").performScrollTo().assertIsDisplayed()
        val places = titles.map { tile(it).fetchSemanticsNode().positionInRoot }
        assertEquals("One column", 1, places.map { it.x }.distinct().size)
        assertEquals(titles.size, places.map { it.y }.distinct().size)
        compose.onNode(hasText("Ser vs estar") and hasText("Przeczytane")).assertExists()
        onlyUnread().assertExists()
        assertEverythingFits()
        type("przesz")
        assertEverythingFits()
        compose.onNode(hasText("Czasy") and isHeading()).performScrollTo().assertIsDisplayed()
    }

    /** No button is too small, nothing sticks out at a side, and no word is broken without a hyphen. */
    private fun assertEverythingFits() {
        val density = compose.density
        val width = with(density) { 320.dp.toPx() }
        val left = compose.onNode(hasSetTextAction()).fetchSemanticsNode().positionInRoot.x - with(density) { 16.dp.toPx() }
        for (node in nodes()) {
            val name = node.config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }.orEmpty()
            assertTrue(name, node.positionInRoot.x >= left - 1 && node.positionInRoot.x + node.size.width <= left + width + 1 || node.isRoot)
            if (SemanticsActions.OnClick in node.config) assertTrue(name, node.size.height >= with(density) { 48.dp.toPx() } - 1)
            val layouts = mutableListOf<TextLayoutResult>()
            node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
            for (layout in layouts.filter { it.layoutInput.style.hyphens != Hyphens.Auto }) {
                val text = layout.layoutInput.text.text
                for (line in 0 until layout.lineCount - 1) {
                    val end = layout.getLineEnd(line)
                    assertFalse("$text breaks at $end", text[end - 1].isLetter() && text.getOrNull(end)?.isLetter() == true)
                }
            }
        }
    }
}
