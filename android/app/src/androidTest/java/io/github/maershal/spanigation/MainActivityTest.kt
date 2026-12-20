package io.github.maershal.spanigation

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun startScreenShowsTrialBuildAndSpanishCharacters() {
        assertStartScreen()
    }

    @Test
    fun startScreenSurvivesRecreation() {
        composeRule.activityRule.scenario.recreate()
        assertStartScreen()
    }

    @Test
    fun approvedStarterDeckIsShownWithoutExampleNotice() {
        val counts = composeRule.activity.getString(R.string.library_counts, 12, 72, 72, 1, 0)
        waitFor(counts)
        composeRule.onNodeWithText(counts).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.library_example_notice)).assertDoesNotExist()
    }

    @Test
    fun chosenThemeIsKept() {
        choose("Ciemny")
        composeRule.activityRule.scenario.recreate()
        waitFor("Ciemny")
        composeRule.onNodeWithText("Ciemny").performScrollTo().assertIsSelected()
        choose("Jak w systemie")
    }

    @Test
    fun debugBuildHasSeparateApplicationId() {
        assertEquals("io.github.maershal.spanigation.debug", composeRule.activity.packageName)
    }

    private fun choose(theme: String) {
        waitFor(theme)
        composeRule.onNodeWithText(theme).performScrollTo().performClick()
        composeRule.waitUntil(TIMEOUT) {
            runCatching { composeRule.onNodeWithText(theme).assertIsSelected() }.isSuccess
        }
    }

    private fun assertStartScreen() {
        val versionText = composeRule.activity.getString(R.string.home_version, BuildConfig.VERSION_NAME)
        waitFor(versionText)
        for (text in listOf("Trener hiszpańskiego", "Wersja próbna", versionText, "á é í ó ú ü ñ ¿ ¡")) {
            composeRule.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        }
    }

    /** Settings and the library are read from disk, which the Compose test clock does not wait for. */
    private fun waitFor(text: String) = composeRule.waitUntilExactlyOneExists(hasText(text), TIMEOUT)

    private companion object {
        const val TIMEOUT = 30_000L
    }
}
