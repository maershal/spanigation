package io.github.maershal.spanigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.ui.Section
import io.github.maershal.spanigation.ui.SectionBar
import io.github.maershal.spanigation.ui.SectionColumn
import io.github.maershal.spanigation.ui.WithSections
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SectionBarTest {
    @get:Rule
    val compose = createComposeRule()

    private val two = listOf(Section.TODAY, Section.LIBRARY)
    private val three = listOf(Section.TODAY, Section.QUIZZES, Section.LIBRARY)
    private val four = listOf(Section.TODAY, Section.QUIZZES, Section.LIBRARY, Section.PROGRESS)
    private val five = Section.entries.toList()
    private val isTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun show(size: DpSize, fontScale: Float, content: @Composable () -> Unit) = compose.setContent {
        DeviceConfigurationOverride(
            DeviceConfigurationOverride.ForcedSize(size) then DeviceConfigurationOverride.FontScale(fontScale),
        ) { SpanigationTheme(darkTheme = false) { content() } }
    }

    private fun showBar(sections: List<Section>, fontScale: Float, width: Int = 320) = show(DpSize(width.dp, 640.dp), fontScale) {
        Box(Modifier.fillMaxSize(), Alignment.BottomCenter) { SectionBar(Section.TODAY, sections, onSelect = {}) }
    }

    /** Checks every item and returns how many of them stand in each row. */
    private fun rows(count: Int): List<Int> {
        val tabs = compose.onAllNodes(isTab).assertCountEquals(count)
        val labels = compose.onAllNodes(hasAnyAncestor(isTab) and hasAnyLabel, useUnmergedTree = true).assertCountEquals(count)
        for (index in 0 until count) {
            tabs[index].assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            assertEquals(1, lines(labels[index]))
        }
        val byRow = tabs.fetchSemanticsNodes().groupBy { it.positionInRoot.y }.values
        for (row in byRow) assertEquals("Equal heights", 1, row.map { it.size.height }.distinct().size)
        return byRow.map { it.size }
    }

    private fun lines(label: SemanticsNodeInteraction): Int {
        val results = mutableListOf<TextLayoutResult>()
        label.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single().lineCount
    }

    private val hasAnyLabel =
        hasText("Dzisiaj") or hasText("Quizy") or hasText("Poradnik") or hasText("Biblioteka") or hasText("Postępy")

    @Test
    fun twoSectionsStayInOneRowWithLargeText() {
        showBar(two, fontScale = 2f)
        assertEquals(listOf(2), rows(2))
    }

    @Test
    fun threeSectionsFitInOneRowWithOrdinaryText() {
        showBar(three, fontScale = 1f)
        assertEquals(listOf(3), rows(3))
    }

    @Test
    fun threeSectionsTakeTwoRowsWithLargeText() {
        showBar(three, fontScale = 2f)
        assertEquals(listOf(2, 1), rows(3))
    }

    @Test
    fun fourSectionsFitInOneRowWithOrdinaryText() {
        showBar(four, fontScale = 1f)
        assertEquals(listOf(4), rows(4))
    }

    @Test
    fun fourSectionsTakeTwoRowsWithLargeText() {
        showBar(four, fontScale = 2f)
        assertEquals(listOf(2, 2), rows(4))
    }

    @Test
    fun fiveSectionsFitInOneRowOnAnOrdinaryPhone() {
        showBar(five, fontScale = 1f, width = 411)
        assertEquals(listOf(5), rows(5))
    }

    @Test
    fun fiveSectionsTakeTwoRowsOnANarrowPhone() {
        showBar(five, fontScale = 1f)
        assertEquals(listOf(3, 2), rows(5))
    }

    @Test
    fun fiveSectionsTakeTwoRowsWithEnlargedText() {
        showBar(five, fontScale = 1.5f, width = 411)
        assertEquals(listOf(3, 2), rows(5))
    }

    /** Three in a row would break "Biblioteka" inside the word. */
    @Test
    fun fiveSectionsTakeThreeRowsOnANarrowPhoneWithLargeText() {
        showBar(five, fontScale = 2f)
        assertEquals(listOf(2, 2, 1), rows(5))
        // Lower than with icons, which took about 212 dp.
        val tabs = compose.onAllNodes(isTab).fetchSemanticsNodes()
        val density = tabs.first().layoutInfo.density.density
        for (tab in tabs) assertTrue("${tab.size.height / density} dp", tab.size.height / density < 60f)
        val all = tabs.maxOf { it.boundsInRoot.bottom } - tabs.minOf { it.boundsInRoot.top }
        assertTrue("${all / density} dp", all / density < 180f)
    }

    @Test
    fun rowIsCentredOnAWideScreen() {
        showBar(two, fontScale = 1f, width = 800)
        val items = compose.onAllNodes(isTab).fetchSemanticsNodes()
        val density = items.first().layoutInfo.density.density
        val left = items.first().boundsInRoot.left / density
        val right = items.last().boundsInRoot.right / density
        assertTrue("$left..$right", right - left <= 560)
        assertEquals("The middle of the screen", 400f, (left + right) / 2, 1f)
    }

    @Test
    fun everySectionOfAColumnCanBeReached() {
        show(DpSize(800.dp, 360.dp), fontScale = 2f) { SectionColumn(Section.TODAY, five, onSelect = {}) }
        val tabs = compose.onAllNodes(isTab).assertCountEquals(5)
        for (index in 0 until 5) tabs[index].performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        val labels = compose.onAllNodes(hasAnyAncestor(isTab) and hasAnyLabel, useUnmergedTree = true)
        for (index in 0 until 5) assertEquals(1, lines(labels[index]))
        assertEquals("One under another", 1, tabs.fetchSemanticsNodes().map { it.positionInRoot.x }.distinct().size)
    }

    /** Paddings are rounded to whole pixels, so the width of a label may come out one pixel short. */
    @Test
    fun columnNeverBreaksALabelWhateverTheDensity() {
        var density by mutableFloatStateOf(1f)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
                SpanigationTheme(darkTheme = false) { SectionColumn(Section.LIBRARY, five, onSelect = {}) }
            }
        }
        for (tested in listOf(1.5f, 1.875f, 2.125f, 2.625f, 2.8125f, 3.375f)) {
            density = tested
            val labels = compose.onAllNodes(hasAnyAncestor(isTab) and hasAnyLabel, useUnmergedTree = true).assertCountEquals(5)
            for (index in 0 until 5) assertEquals("$tested", 1, lines(labels[index]))
        }
    }

    @Test
    fun lowWideWindowPutsTheSectionsBesideTheScreen() {
        val opened = mutableListOf<Section>()
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowSize(DpSize(800.dp, 360.dp))) {
                SpanigationTheme(darkTheme = false) {
                    WithSections(Section.TODAY, { opened += it }) { modifier -> Box(modifier.fillMaxSize().testTag("screen")) }
                }
            }
        }
        val library = compose.onNode(isTab and hasText("Biblioteka")).assertIsDisplayed().performClick()
        assertEquals(listOf(Section.LIBRARY), opened)
        val screen = compose.onNodeWithTag("screen").fetchSemanticsNode().boundsInRoot
        assertTrue(library.fetchSemanticsNode().boundsInRoot.right <= screen.left)
    }
}
