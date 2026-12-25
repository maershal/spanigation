package io.github.maershal.spanigation.tenses

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.formation
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.ui.tenses.TenseGuideScreen
import io.github.maershal.spanigation.ui.tenses.TenseGuideViewModel
import io.github.maershal.spanigation.ui.tenses.TenseGuidesScreen
import io.github.maershal.spanigation.ui.tenses.TenseMapPlaces
import io.github.maershal.spanigation.ui.theme.LightPalette
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real screens, view model and database. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class TenseGuideFlowTest {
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
    private val opened = mutableListOf<Any>()
    private var backs = 0

    private fun show(isNarrow: Boolean = false, isDark: Boolean = isNarrow, content: @Composable () -> Unit) = compose.setContent {
        SpanigationTheme(darkTheme = isDark) {
            if (isNarrow) {
                DeviceConfigurationOverride(
                    DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(2f),
                ) { content() }
            } else {
                content()
            }
        }
    }

    private fun open(tense: VerbCategory, isNarrow: Boolean = false) {
        runBlocking { db.loadStarterDeck() }
        val viewModel = TenseGuideViewModel(tense, db.repository, speaker)
        show(isNarrow) {
            val state by viewModel.state.collectAsStateWithLifecycle()
            TenseGuideScreen(state, viewModel, onOpenVerb = { verbId, shown -> opened += verbId to shown }, onBack = { backs++ })
        }
    }

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntilAtLeastOneExists(matcher, TIMEOUT)

    @Test
    fun everyTenseIsListedWithTheRareOnesLast() {
        show { TenseGuidesScreen(onOpen = { opened += it }, onBack = { backs++ }) }
        for (tense in VerbCategory.entries) {
            compose.onNode(hasText(tense.nameEs) and hasText(tense.formation.anchor.es) and hasClickAction())
                .performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        }
        assertEquals(VerbCategory.entries, opened)
        val places = VerbCategory.entries.associateWith { compose.onNodeWithText(it.nameEs).fetchSemanticsNode().positionInRoot.y }
        val (rare, basic) = VerbCategory.entries.partition { it.isAdvanced }
        assertTrue(rare.minOf(places::getValue) > basic.maxOf(places::getValue))
        compose.onNodeWithText("Zaawansowane / rzadsze").assert(isHeading())
        compose.onNodeWithContentDescription("Wróć do poradnika").performScrollTo().performClick()
        assertEquals(1, backs)
    }

    private fun showGuides(active: Set<VerbCategory> = emptySet(), isNarrow: Boolean = false, isDark: Boolean = isNarrow) =
        show(isNarrow, isDark) { TenseGuidesScreen(onOpen = { opened += it }, onBack = { backs++ }, activeCategories = active) }

    private fun place(tense: VerbCategory) =
        compose.onNode(hasText("${TenseMapPlaces.all.single { it.tense == tense }.example}, ${tense.nameEs}") and hasClickAction())

    @Test
    fun screenMayStartWithTheMap() {
        show { TenseGuidesScreen(onOpen = { opened += it }, onBack = { backs++ }, startsWithMap = true) }
        compose.onNodeWithText("Mapa czasów").assert(isHeading())
        compose.onNodeWithContentDescription("Pokaż listę czasów").performClick()
        compose.onNodeWithText("Przewodnik po czasach").assert(isHeading())
        compose.onNodeWithContentDescription("Wróć do poradnika").performClick()
        assertEquals(1, backs)
    }

    @Test
    fun mapShowsEveryTenseAndOpensItsGuide() {
        showGuides()
        compose.onNodeWithContentDescription("Pokaż mapę czasów").assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("Mapa czasów").assert(isHeading())
        for (tense in VerbCategory.entries) {
            place(tense).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        }
        assertEquals(VerbCategory.entries, opened)
        compose.onNodeWithText("hablara odpowiada i hablaba, i hablé. Nie zawsze mówi o przeszłości: ojalá hablara ahora")
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Co by było, gdyby…").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("ćwiczysz teraz").assertDoesNotExist()
        // The stated tenses on the left of the axis, the wished ones on the right, at the same height of the line.
        fun left(tense: VerbCategory) = place(tense).fetchSemanticsNode().boundsInRoot
        assertTrue(left(VerbCategory.PLUPERFECT).right <= left(VerbCategory.SUBJUNCTIVE_PLUPERFECT).left)
        assertEquals(left(VerbCategory.PLUPERFECT).top, left(VerbCategory.SUBJUNCTIVE_PLUPERFECT).top, 1f)

        compose.onNodeWithContentDescription("Pokaż listę czasów").performScrollTo().performClick()
        compose.onNodeWithText("Przewodnik po czasach").assertIsDisplayed()
        compose.onNodeWithText("Zaawansowane / rzadsze").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun mapFitsANarrowScreenWithLargeText() = checkNarrowMap(isDark = false)

    @Test
    fun darkMapFitsANarrowScreenWithLargeText() = checkNarrowMap(isDark = true)

    private fun checkNarrowMap(isDark: Boolean) {
        showGuides(setOf(VerbCategory.PRETERITE), isNarrow = true, isDark = isDark)
        compose.onNodeWithContentDescription("Pokaż mapę czasów").performScrollTo().performClick()
        val screen = compose.onNode(isRoot()).fetchSemanticsNode().boundsInRoot
        for (tense in VerbCategory.entries) {
            val bounds = place(tense).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
                .fetchSemanticsNode().boundsInRoot
            assertTrue("$tense: $bounds in $screen", bounds.left >= screen.left && bounds.right <= screen.right)
        }
        assertEquals(VerbCategory.entries, opened)
        val sideways = SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange)
        compose.onAllNodes(sideways).assertCountEquals(0)
    }

    @Test
    fun mapMarksOnlyTheTensesOfTheSet() {
        showGuides(setOf(VerbCategory.PRETERITE))
        compose.onNodeWithContentDescription("Pokaż mapę czasów").performClick()
        compose.onNodeWithText("ćwiczysz teraz").assertIsDisplayed()
        val marked = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "w Twoim zestawie")
        compose.onAllNodes(marked).assertCountEquals(1)
        place(VerbCategory.PRETERITE).assert(marked)
        // The name once, and nothing from the sign or the mark.
        val spoken = place(VerbCategory.PRETERITE).fetchSemanticsNode().config
        assertEquals(1, spoken[SemanticsProperties.Text].size)
        assertFalse(SemanticsProperties.ContentDescription in spoken)
    }

    @Test
    fun importedTenseShowsItsTableItsNoteAndOpensKnownVerbs() {
        open(VerbCategory.PRETERITE)
        waitFor(hasText("Sens"))
        for (row in listOf("yo, -ar: -é, -er: -í, -ir: -í", "ellos / ellas / ustedes, -ar: -aron, -er: -ieron, -ir: -ieron")) {
            compose.onNodeWithText(row).performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText("Posłuchaj: Ayer hablé con mi hermana.").performScrollTo().performClick()
        compose.onNodeWithText("Posłuchaj: Ayer comí pizza.").performScrollTo().performClick()
        assertEquals(listOf("Ayer hablé con mi hermana.", "Ayer comí pizza."), speaker.heard)
        compose.onNodeWithText("Otwórz odmianę: hacer, hice").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf<Any>("hacer" to VerbCategory.PRETERITE), opened)
        // The starter deck has no such verb, so there is nothing to open.
        compose.onNodeWithText("saber, supe").performScrollTo().assertHasNoClickAction()
        compose.onNodeWithText("Żadne z tych słów samo nie przesądza", substring = true).performScrollTo().assertIsDisplayed()
        compose.onAllNodes(hasText("zaimportowan", substring = true)).assertCountEquals(0)
    }

    @Test
    fun tenseThatIsNotImportedStillShowsItsTable() {
        speaker.isAvailable.value = false
        open(VerbCategory.CONDITIONAL)
        waitFor(hasText("Notka i formy tego czasu nie są jeszcze zaimportowane.", substring = true))
        compose.onNodeWithText("yo, -ar: -ía, -er: -ía, -ir: -ía").performScrollTo().assertIsDisplayed()
        compose.onNode(hasText("Posłuchaj", substring = true)).assertDoesNotExist()
        compose.onNodeWithContentDescription("Wróć do listy czasów").performScrollTo().performClick()
        assertEquals(1, backs)
    }

    /** 320 dp with text at 200%: only the widest table scrolls sideways. */
    @Test
    fun wideTableScrollsOnANarrowScreen() {
        open(VerbCategory.SUBJUNCTIVE_IMPERFECT, isNarrow = true)
        waitFor(hasText("Notka i formy", substring = true))
        val sideways = SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange)
        compose.onAllNodes(sideways).assertCountEquals(1)
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy) and !sideways).assertExists()
        // Scrolling to a cell moves only the table itself, so the page has to show the table first.
        compose.onNode(sideways).performScrollTo()
        compose.onNodeWithText("yo, -ar: -ara / -ase, -er: -iera / -iese, -ir: -iera / -iese").performScrollTo().assertIsDisplayed()
    }

    /** The endings move under the finger, while every person stays at the left edge, on the line of its own row. */
    @Test
    fun personsStayInPlaceWhileTheEndingsScroll() {
        open(VerbCategory.SUBJUNCTIVE_IMPERFECT, isNarrow = true)
        waitFor(hasText("Notka i formy", substring = true))
        val table = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange))
        val row = compose.onNodeWithText("yo, -ar: -ara / -ase, -er: -iera / -iese, -ir: -iera / -iese")
        row.performScrollTo()
        fun scrolled() = table.fetchSemanticsNode().config[SemanticsProperties.HorizontalScrollAxisRange].value()
        val before = row.fetchSemanticsNode().boundsInRoot
        assertTrue(before.right <= table.fetchSemanticsNode().boundsInRoot.left)
        assertEquals(0f, scrolled())
        table.performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertTrue("${scrolled()}", scrolled() > 0f)
        assertEquals(before, row.assertIsDisplayed().fetchSemanticsNode().boundsInRoot)
        // Both parts of the table end together, so their rows are equally high.
        val last = compose.onNodeWithText("ellos / ellas / ustedes, -ar:", substring = true).fetchSemanticsNode()
        val end = table.fetchSemanticsNode().let { it.positionInRoot.y + it.size.height }
        assertEquals(end, last.positionInRoot.y + last.size.height, 1f)
    }

    /** The sign says nothing to a screen reader, so only its colour before the name tells of it. */
    @Test
    fun guideHasTheSignOfItsTense() {
        open(VerbCategory.PRETERITE)
        val name = compose.onNode(hasText("Pretérito", substring = true) and isHeading()).performScrollTo().fetchSemanticsNode().boundsInRoot
        val pixels = compose.onNode(isRoot()).captureToImage().toPixelMap()
        val left = with(compose.density) { (name.left - 30.dp.toPx()).toInt() }
        val y = name.center.y.toInt()
        assertTrue((left until name.left.toInt()).any { pixels[it, y] == LightPalette.hero })
    }

    private companion object {
        const val TIMEOUT = 15_000L
    }
}
