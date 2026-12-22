package io.github.maershal.spanigation

import android.database.Cursor
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.db.SpanigationDatabase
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
    fun startScreenShowsPracticeAndTrialBuild() {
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
        waitFor("Motyw")
        composeRule.onNodeWithText("Ciemny").assertDoesNotExist()
        tap("Motyw")
        choose("Ciemny")
        composeRule.activityRule.scenario.recreate()
        waitFor("Ciemny")
        composeRule.onNodeWithText("Ciemny").performScrollTo().assertIsSelected()
        choose("Jak w systemie")
    }

    /** Acceptance test of stage 06 in the installed app, with its own database and navigation. */
    @Test
    fun wholeRoundGivesTenAttemptsAndSurvivesRecreation() {
        startRound()
        val before = storedAttempts()
        for (number in 1..10) {
            waitFor("Karta $number z 10")
            if (number == 4) changeThemeWithTextHalfTyped(before + 3)
            tap("Stuknij, aby pokazać odpowiedź")
            waitFor("Umiem")
            if (number == 4) {
                composeRule.activityRule.scenario.recreate()
                waitFor("Karta 4 z 10")
                waitFor("Oceniono: 3")
                assertEquals(before + 3, storedAttempts())
            }
            if (number == 7) {
                composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
                tap("Wznów · karta 7/10")
            }
            tap(if (number == 5) "Powtórz" else "Umiem")
        }
        waitFor("Samodzielnie poprawne: 9 z 10")
        assertEquals(before + 10, storedAttempts())
        tap("Zakończ")
        waitFor("Dzisiaj")
        waitFor("Powtórz błędy · 1 forma")
        // The theme card has stayed unfolded since card 4.
        choose("Jak w systemie")
    }

    /** The acceptance path of stages 05 and 06: one mistake comes back alone and is then put right. */
    @Test
    fun onlyTheMistakeComesBackAndIsPutRight() {
        startRound()
        val before = storedAttempts()
        repeat(2) { knowIt(it + 1) }

        waitFor("Karta 3 z 10")
        tap("Wpisuję")
        val missed = currentQuestion()
        typeInto("zzzz")
        tap("Sprawdź")
        waitFor("Do powtórki")
        waitFor(missed.answer)
        assertEquals(before + 3, storedAttempts())
        tap("Dalej")

        waitFor("Karta 4 z 10")
        typeInto("ab")
        composeRule.onNode(hasSetTextAction()).performTextInputSelection(TextRange(1))
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitFor("Wznów · karta 4/10")
        tap("Motyw")
        choose("Ciemny")
        tap("Wznów · karta 4/10")
        composeRule.waitUntilExactlyOneExists(hasSetTextAction() and hasText("ab"), TIMEOUT)
        tap("ñ")
        composeRule.waitUntilExactlyOneExists(hasSetTextAction() and hasText("añb"), TIMEOUT)
        tap("W myślach")
        for (number in 4..10) knowIt(number)
        waitFor("Samodzielnie poprawne: 9 z 10")

        composeRule.onNode(hasText("Powtórz błędy", substring = true)).performScrollTo()
        Thread.sleep(350)
        composeRule.onNode(hasText("Powtórz błędy", substring = true)).performClick()
        waitFor("Karta 1 z 1")
        assertEquals(missed, currentQuestion())
        tap("Wpisuję")
        typeInto(missed.answer)
        tap("Sprawdź")
        waitFor("Dobrze!")
        tap("Podsumowanie")
        waitFor("Samodzielnie poprawne: 1 z 1")
        assertEquals(before + 11, storedAttempts())
        assertEquals(10L, read("SELECT COUNT(DISTINCT itemId) FROM attempts WHERE seq > (SELECT MAX(seq) - 11 FROM attempts)") {
            it.getLong(0)
        })
        tap("Zakończ")
        // The section is still unfolded since the theme was changed at card 4.
        choose("Jak w systemie")
    }

    @Test
    fun importOpensFromTheLibraryCardAndReturns() {
        tap("Importuj paczkę")
        waitFor("Nowa paczka")
        composeRule.activityRule.scenario.recreate()
        waitFor("Nowa paczka")
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitFor("Zestaw")
    }

    private fun knowIt(number: Int) {
        waitFor("Karta $number z 10")
        tap("Stuknij, aby pokazać odpowiedź")
        tap("Umiem")
    }

    private fun typeInto(text: String) {
        composeRule.waitUntilExactlyOneExists(hasSetTextAction(), TIMEOUT)
        composeRule.onNode(hasSetTextAction()).performTextInput(text)
        composeRule.waitForIdle()
    }

    private data class Asked(val item: String, val pronoun: String?, val answer: String)

    private fun currentQuestion() = read(
        "SELECT o.itemId, o.pronoun, o.answerSnapshot FROM session_occurrences o JOIN sessions s ON s.id = o.sessionId " +
            "WHERE s.openKind IS NOT NULL AND o.position = s.currentPosition",
    ) { Asked(it.getString(0), it.getString(1), it.getString(2).substringAfter('"').substringBefore('"')) }

    private fun <T> read(sql: String, row: (Cursor) -> T): T {
        val file = composeRule.activity.getDatabasePath(SpanigationDatabase.FILE_NAME).path
        return SQLiteDatabase.openDatabase(file, null, SQLiteDatabase.OPEN_READWRITE).use { database ->
            database.rawQuery(sql, null).use {
                it.moveToFirst()
                row(it)
            }
        }
    }

    /** Leaving the round, changing the theme and coming back keeps the card, the text and the cursor. */
    private fun changeThemeWithTextHalfTyped(attempts: Long) {
        tap("Wpisuję")
        composeRule.waitUntilExactlyOneExists(hasSetTextAction(), TIMEOUT)
        composeRule.onNode(hasSetTextAction()).performTextInput("cons")
        composeRule.onNode(hasSetTextAction()).performTextInputSelection(TextRange(2))
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

        waitFor("Wznów · karta 4/10")
        tap("Motyw")
        choose("Ciemny")
        tap("Wznów · karta 4/10")

        waitFor("Karta 4 z 10")
        composeRule.waitUntilExactlyOneExists(hasSetTextAction() and hasText("cons"), TIMEOUT)
        composeRule.onNode(hasSetTextAction())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(2)))
        assertEquals(attempts, storedAttempts())
        tap("W myślach")
    }

    private fun startRound() {
        waitFor("Zestaw")
        if (composeRule.onAllNodesWithText("Zakończ rundę").fetchSemanticsNodes().isNotEmpty()) tap("Zakończ rundę")
        tap("Ćwicz")
        // The app remembers the answer method of earlier rounds. The chosen one has a tick in its name.
        waitFor("Karta 1 z 10")
        if (composeRule.onAllNodesWithText("W myślach").fetchSemanticsNodes().isNotEmpty()) tap("W myślach")
    }

    private fun tap(text: String) {
        waitFor(text)
        // Longer than a double tap, which the app ignores on purpose.
        Thread.sleep(350)
        composeRule.onNodeWithText(text).performScrollTo().performClick()
    }

    private fun storedAttempts(): Long {
        val file = composeRule.activity.getDatabasePath(SpanigationDatabase.FILE_NAME).path
        return SQLiteDatabase.openDatabase(file, null, SQLiteDatabase.OPEN_READWRITE).use {
            DatabaseUtils.longForQuery(it, "SELECT COUNT(*) FROM attempts", null)
        }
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
        for (text in listOf("Dzisiaj", "Zestaw", "Wersja próbna")) {
            waitFor(text)
            composeRule.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        }
        composeRule.onNodeWithText(versionText).assertDoesNotExist()
        tap("Wersja próbna")
        waitFor(versionText)
        composeRule.onNodeWithText(versionText).performScrollTo().assertIsDisplayed()
    }

    /** Settings and the library are read from disk, which the Compose test clock does not wait for. */
    private fun waitFor(text: String) = composeRule.waitUntilExactlyOneExists(hasText(text), TIMEOUT)

    private companion object {
        const val TIMEOUT = 30_000L
    }
}
