package io.github.maershal.spanigation.home

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.ui.LocalEffects
import io.github.maershal.spanigation.ui.SignalRightAnswer
import io.github.maershal.spanigation.ui.home.GoalMosaic
import io.github.maershal.spanigation.ui.practice.SelfAssessment
import io.github.maershal.spanigation.ui.progress.DailyGoal
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Movement and vibration that go with answers, and the switch that turns them off. */
@RunWith(AndroidJUnit4::class)
class EffectsTest {
    @get:Rule
    val compose = createComposeRule()

    private val signals = mutableListOf<HapticFeedbackType>()
    private val haptics = object : HapticFeedback {
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            signals += hapticFeedbackType
        }
    }
    private var question by mutableStateOf(1)
    private var isRight by mutableStateOf<Boolean?>(null)

    @Test
    fun onlyAnAnswerThatTurnsRightGivesASignal() {
        showAnswers(effects = true)
        answer(true)
        assertEquals(listOf(HapticFeedbackType.Confirm), signals)
        ask(2)
        answer(false)
        assertEquals("A mistake is silent", 1, signals.size)
        ask(3)
        answer(true)
        assertEquals(2, signals.size)
    }

    @Test
    fun answerThatWasThereAlreadyGivesNoSignal() {
        isRight = true
        showAnswers(effects = true)
        compose.waitForIdle()
        assertTrue(signals.isEmpty())
    }

    @Test
    fun onlyKnowingTheAnswerGivesASignal() {
        showAnswers(effects = true)
        compose.onNodeWithText("Powtórz").performClick()
        assertTrue(signals.isEmpty())
        compose.onNodeWithText("Umiem").performClick()
        assertEquals(1, signals.size)
    }

    @Test
    fun switchedOffNothingVibrates() {
        showAnswers(effects = false)
        compose.onNodeWithText("Umiem").performClick()
        answer(true)
        assertTrue(signals.isEmpty())
    }

    @Test
    fun tilesOfTheRoundArriveOneAfterAnother() {
        compose.mainClock.autoAdvance = false
        showWall(effects = true)
        compose.mainClock.advanceTimeByFrame()
        val start = whiteOnTheWall()
        compose.mainClock.advanceTimeBy(700)
        val middle = whiteOnTheWall()
        compose.mainClock.advanceTimeBy(3_000)
        val end = whiteOnTheWall()
        assertTrue("$start < $middle < $end", middle in (start + 1)..<end)
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals("It happens once", end, whiteOnTheWall())
    }

    @Test
    fun switchedOffTheWallIsWholeAtOnce() {
        compose.mainClock.autoAdvance = false
        showWall(effects = false)
        compose.mainClock.advanceTimeByFrame()
        val start = whiteOnTheWall()
        compose.mainClock.advanceTimeBy(3_000)
        assertEquals(whiteOnTheWall(), start)
    }

    private fun showAnswers(effects: Boolean) = compose.setContent {
        SpanigationTheme(darkTheme = false) {
            CompositionLocalProvider(LocalHapticFeedback provides haptics, LocalEffects provides effects) {
                Column {
                    SignalRightAnswer(question, isRight)
                    SelfAssessment(onRate = {})
                }
            }
        }
    }

    private fun answer(right: Boolean) {
        compose.runOnIdle { isRight = right }
        compose.waitForIdle()
    }

    private fun ask(next: Int) {
        compose.runOnIdle {
            question = next
            isRight = null
        }
        compose.waitForIdle()
    }

    private fun showWall(effects: Boolean) = compose.setContent {
        SpanigationTheme(darkTheme = false) {
            CompositionLocalProvider(LocalEffects provides effects) {
                GoalMosaic(DailyGoal(answers = 14, goal = 20), streak = null, laidBefore = 4)
            }
        }
    }

    private fun whiteOnTheWall(): Int {
        val picture = compose.onNode(hasContentDescription("Cel dzienny: 14 z 20 odpowiedzi")).captureToImage().asAndroidBitmap()
        val white = android.graphics.Color.WHITE
        // The numbers beside the wall do not change.
        return (0 until picture.width step 2).sumOf { x -> (0 until picture.height step 2).count { y -> picture.getPixel(x, y) == white } }
    }
}
