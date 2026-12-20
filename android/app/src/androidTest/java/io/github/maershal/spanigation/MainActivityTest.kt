package io.github.maershal.spanigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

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
    fun debugBuildHasSeparateApplicationId() {
        assertEquals("io.github.maershal.spanigation.debug", composeRule.activity.packageName)
    }

    private fun assertStartScreen() {
        val versionText = composeRule.activity.getString(R.string.home_version, BuildConfig.VERSION_NAME)
        for (text in listOf("Trener hiszpańskiego", "Wersja próbna", versionText, "á é í ó ú ü ñ ¿ ¡")) {
            composeRule.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        }
    }
}
