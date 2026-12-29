package io.github.maershal.spanigation.home

import androidx.annotation.StringRes
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.MainActivity
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.SpanigationApplication
import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.domain.exercises.DailyCrossword
import io.github.maershal.spanigation.domain.exercises.GrammarExercise
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.waitForFirstLoad
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The exercise of the day in the installed app. Which one it is depends on the date of the phone. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class DailyGrammarNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val container get() = (compose.activity.application as SpanigationApplication).container

    @Before
    fun prepare() {
        compose.activity.waitForFirstLoad()
        // An open round left by another test would hide the card.
        runBlocking { container.sessions.resume(ItemKind.FORM)?.let { container.sessions.close(it.id) } }
    }

    @Test
    fun exerciseOpensAndBothWaysBackLeadToToday() {
        val title = compose.activity.getString(titleOf(runBlocking { container.dailyGrammar.first() }))
        openExercise(title)
        val back = hasContentDescription("Wróć do ekranu Dzisiaj")
        waitFor(back)
        compose.onNode(back).performClick()
        waitFor(hasText("Dzisiaj") and isHeading())

        openExercise(title)
        compose.activity.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor(hasText("Dzisiaj") and isHeading())

        tap("Inne ćwiczenie")
        waitFor(hasText("Ćwiczenia") and isHeading())
    }

    @Test
    fun startedCrosswordOfTheDayComesFirst() {
        // Without any words the screen replaces it with a proper board, so nothing is left for other tests.
        val started = DailyCrossword(LocalDate.now().toEpochDay(), layout = emptyList(), shownCells = setOf(CellPos(0, 0)))
        runBlocking { container.crossword.save(started) }
        openExercise(compose.activity.getString(R.string.crossword_title))
        val back = hasContentDescription("Wróć do ekranu Dzisiaj")
        waitFor(back)
        compose.onNode(back).performClick()
        waitFor(hasText("Dzisiaj") and isHeading())
    }

    private fun openExercise(title: String) {
        waitFor(hasText("2 minuty gramatyki") and isHeading())
        waitFor(hasText(title))
        tap("Zacznij")
        waitFor(hasText(title) and isHeading())
    }

    @StringRes
    private fun titleOf(exercise: GrammarExercise): Int = when (exercise) {
        GrammarExercise.GAPS -> R.string.gap_quiz_title
        GrammarExercise.DOMINO -> R.string.domino_title
        GrammarExercise.ALLY -> R.string.ally_title
        GrammarExercise.SUDOKU -> R.string.sudoku_title
        GrammarExercise.CROSSWORD -> R.string.crossword_title
    }

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntilExactlyOneExists(matcher, TIMEOUT)

    private fun tap(text: String) {
        val button = hasText(text) and hasClickAction()
        waitFor(button)
        // Longer than a double tap, which the app ignores on purpose.
        Thread.sleep(DOUBLE_TAP)
        compose.onNode(button).performScrollTo().performClick()
    }

    private companion object {
        const val TIMEOUT = 30_000L
        const val DOUBLE_TAP = 350L
    }
}
