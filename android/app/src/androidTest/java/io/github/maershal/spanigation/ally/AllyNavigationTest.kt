package io.github.maershal.spanigation.ally

import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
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
import io.github.maershal.spanigation.SpanigationApplication
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.domain.exercises.APPROVED_EXERCISES
import io.github.maershal.spanigation.waitForFirstLoad
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The exercise in the installed app, with the cards and the database that it really has. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AllyNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun waitForTheLibrary() = compose.activity.waitForFirstLoad()

    @Test
    fun wholeRoundChangesNothingInTheDatabase() {
        val before = stored()
        compose.waitUntilExactlyOneExists(section("Quizy"), TIMEOUT)
        compose.onNode(section("Quizy")).performClick()
        waitFor(hasText("Ćwiczenia") and isHeading())
        tap("Sojusznik czy zdrajca?", substring = true)
        waitFor(hasText("Sojusznik czy zdrajca?") and isHeading())
        if (APPROVED_EXERCISES.isEmpty()) waitFor(hasText("Szkic do sprawdzenia"))
        compose.onNode(section("Quizy")).assertDoesNotExist()
        for (number in 1..10) {
            waitFor(hasText("Karta $number z 10"))
            tap("Ufam")
            tap("Pokaż odpowiedź")
            tap(if (number % 2 == 0) "Umiem" else "Powtórz")
        }
        waitFor(hasText("Zdania samodzielnie: 5 z 10"))
        tap("Zakończ")
        compose.waitUntilExactlyOneExists(section("Quizy"), TIMEOUT)
        waitFor(hasText("Ćwiczenia") and isHeading())
        assertEquals(before, stored())
    }

    @Test
    fun arrowLeadsBackToTheQuizzes() {
        compose.waitUntilExactlyOneExists(section("Quizy"), TIMEOUT)
        compose.onNode(section("Quizy")).performClick()
        tap("Sojusznik czy zdrajca?", substring = true)
        waitFor(hasText("Karta 1 z 10"))
        compose.onNode(hasContentDescription("Wróć do quizów")).performClick()
        waitFor(hasText("Ćwiczenia") and isHeading())
    }

    /** Attempts, reviews, rounds and what counts for the daily goal. */
    private fun stored(): List<Long> {
        val file = compose.activity.getDatabasePath(SpanigationDatabase.FILE_NAME).path
        val rows = SQLiteDatabase.openDatabase(file, null, SQLiteDatabase.OPEN_READWRITE).use { database ->
            listOf("attempts", "review_states", "sessions").map { table ->
                database.rawQuery("SELECT COUNT(*) FROM $table", null).use {
                    it.moveToFirst()
                    it.getLong(0)
                }
            }
        }
        val container = (compose.activity.application as SpanigationApplication).container
        return rows + runBlocking { container.progress.answersToday.first() }.toLong()
    }

    private fun section(name: String) = hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntilExactlyOneExists(matcher, TIMEOUT)

    private fun tap(text: String, substring: Boolean = false) {
        val button = hasText(text, substring = substring) and hasClickAction()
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
