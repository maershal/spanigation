package io.github.maershal.spanigation.tenses

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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

    private fun show(isNarrow: Boolean = false, content: @Composable () -> Unit) = compose.setContent {
        SpanigationTheme(darkTheme = isNarrow) {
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
        compose.onNodeWithContentDescription("Wróć do biblioteki").performScrollTo().performClick()
        assertEquals(1, backs)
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

    private companion object {
        const val TIMEOUT = 15_000L
    }
}
