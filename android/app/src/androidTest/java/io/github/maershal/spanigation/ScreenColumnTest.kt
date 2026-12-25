package io.github.maershal.spanigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.ui.ScreenColumn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A new activity learns only after its first frames how much room the bars leave to the page. */
@RunWith(AndroidJUnit4::class)
class ScreenColumnTest {
    @get:Rule
    val compose = createComposeRule()

    private val page get() = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
    private val range get() = page.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
    private val place get() = range.value()

    /** Its height is known only after a few frames of each new composition. */
    private fun open(): StateRestorationTester {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            var hasBars by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                repeat(3) { withFrameNanos {} }
                hasBars = true
            }
            Box(Modifier.requiredHeight(if (hasBars) 300.dp else 430.dp)) {
                ScreenColumn { Spacer(Modifier.height(1000.dp)) }
            }
        }
        compose.waitForIdle()
        return restoration
    }

    private fun scrollBy(distance: Float) {
        page.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, distance) }
        compose.waitForIdle()
    }

    @Test
    fun theVeryEndSurvivesARestart() {
        val restoration = open()
        scrollBy(100_000f)
        val end = place
        assertTrue(end > 0)
        assertEquals(range.maxValue(), end, 0f)
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        assertEquals(end, place, 0f)
    }

    @Test
    fun aScrollAfterARestartIsNotTakenBack() {
        val restoration = open()
        scrollBy(100_000f)
        val end = place
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        scrollBy(-end / 2)
        val chosen = place
        assertTrue("$chosen of $end", chosen < end)
        compose.mainClock.advanceTimeBy(5_000)
        assertEquals(chosen, place, 0f)
    }
}
