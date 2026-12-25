package io.github.maershal.spanigation.home

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.HardForm
import io.github.maershal.spanigation.domain.learning.PracticeOverview
import io.github.maershal.spanigation.domain.learning.Score
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.ui.home.HomeActions
import io.github.maershal.spanigation.ui.home.HomeScreen
import io.github.maershal.spanigation.ui.home.HomeState
import io.github.maershal.spanigation.ui.home.PracticeInfo
import io.github.maershal.spanigation.ui.home.Recent
import io.github.maershal.spanigation.ui.theme.LightPalette
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The start screen with a known hardest form, which in the installed app depends on the answers so far. */
@RunWith(AndroidJUnit4::class)
class HardestFormTest {
    @get:Rule
    val compose = createComposeRule()

    private val slot = FormSlot("hacer", VerbCategory.PRETERITE, Person.THIRD_PLURAL)
    private val opened = mutableListOf<FormSlot>()

    @Test
    fun hardestFormHasTheSignOfItsTense() = check(width = 411, fontScale = 1f)

    @Test
    fun hardestFormFitsASmallScreenWithLargeText() = check(width = 320, fontScale = 2f)

    private fun check(width: Int, fontScale: Float) {
        val overview = PracticeOverview(
            open = null, toFix = 0, due = 6, newCount = 64, nextDueDay = null, categories = listOf(VerbCategory.PRETERITE),
        )
        val state = HomeState(
            deck = StarterDeckState.Ready(loadedNow = false),
            practice = PracticeInfo.Ready(overview),
            recent = Recent(streak = 3, hardest = HardForm(slot, "hacer", Score(1, 5))),
        )
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(fontScale),
            ) { SpanigationTheme(darkTheme = false) { HomeScreen(state, HomeActions(onOpenForm = { opened += it })) } }
        }
        // The sign adds nothing to what a screen reader says.
        val name = "hacer · ellos/ellas/ustedes · ${VerbCategory.PRETERITE.nameEs}"
        val row = compose.onNode(hasText("Najtrudniejsza forma ostatnio") and hasText(name) and hasClickAction())
        row.performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        val pixels = row.captureToImage().toPixelMap()
        val tile = with(compose.density) { 32.dp.roundToPx() }
        assertTrue((0 until tile).any { x -> (0 until pixels.height).any { y -> pixels[x, y] == LightPalette.hero } })
        row.performClick()
        assertEquals(listOf(slot), opened)
    }
}
