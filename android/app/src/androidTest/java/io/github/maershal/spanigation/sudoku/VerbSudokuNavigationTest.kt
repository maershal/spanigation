package io.github.maershal.spanigation.sudoku

import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.MainActivity
import io.github.maershal.spanigation.SpanigationApplication
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.waitForFirstLoad
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The exercise in the installed app, with the sentences and the database that it really has. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class VerbSudokuNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun waitForTheLibrary() = compose.activity.waitForFirstLoad()

    @Test
    fun boardChangesNothingInTheDatabaseAndARoundReturnsToIt() {
        val before = stored()
        compose.waitUntilExactlyOneExists(section("Quizy"), TIMEOUT)
        compose.onNode(section("Quizy")).performClick()
        waitFor(hasText("Ćwiczenia") and isHeading())
        tap("Sudoku czasowników", substring = true)
        waitFor(hasText("Sudoku czasowników") and isHeading())
        compose.onNode(section("Quizy")).assertDoesNotExist()
        waitFor(hasText("Sprawdź planszę"))

        // A board of its own, because the one of the day may be finished already.
        tap("Dowolne")
        tap("Ułóż planszę")
        waitFor(hasText("Dowolne · 6 × 3 · Łatwy · 1 czasownik"))
        repeat(8) {
            compose.onAllNodes(hasStateDescription("puste"))[0].performScrollTo().performClick()
            tap("Odkryj formę (+0:30)")
        }
        waitFor(hasText("Plansza ułożona"))
        assertEquals(before, stored())

        tap("Poćwicz błędy")
        val back = hasContentDescription("Wróć do Sudoku")
        waitFor(back)
        compose.onNode(back).performClick()
        waitFor(hasText("Plansza ułożona"))
        // Leaves no open round to other tests.
        val sessions = (compose.activity.application as SpanigationApplication).container.sessions
        runBlocking { sessions.resume(ItemKind.FORM)?.let { sessions.close(it.id) } }
        // The screen returns scrolled down to the result.
        compose.onNode(hasContentDescription("Wróć do quizów")).performScrollTo().performClick()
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
