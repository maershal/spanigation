package io.github.maershal.spanigation.gapquiz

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
import io.github.maershal.spanigation.domain.gapquiz.GapQuestion
import io.github.maershal.spanigation.waitForFirstLoad
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The quiz in the installed app, with its real sentences and database. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class GapQuizNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    /** What another test has answered would change the order of questions. */
    @Before
    fun startWithoutAnyRepetitions() {
        compose.activity.waitForFirstLoad()
        inDatabase { for (table in listOf("grammar_reviews", "grammar_tracked_guides")) it.delete(table, null, null) }
    }

    @Test
    fun wholeQuizOfAGuideReturnsThereAndLeavesTheVerbsAlone() = wholeQuiz("muy-czy-mucho", "Muy czy mucho")

    @Test
    fun guideAboutSeHasItsOwnQuiz() = wholeQuiz("rozne-znaczenia-se", "Różne znaczenia se")

    private fun wholeQuiz(guideId: String, title: String) {
        val before = stored()
        openSection("Poradnik")
        tap(title, substring = true)
        waitFor(hasText(title) and isHeading())
        tap("Rozpocznij quiz")
        waitFor(hasText("Jakie słowo pasuje?") and isHeading())
        for (number in 1..10) {
            waitFor(hasText("Zdanie $number z 10"))
            if ("guide-quiz-$guideId" !in APPROVED_EXERCISES) waitFor(hasText("Szkic do sprawdzenia"))
            tap(current(guideId).answer)
            tap("Dalej")
        }
        waitFor(hasText("Poprawne: 10 z 10"))
        tap("Zakończ")
        waitFor(hasText(title) and isHeading())
        assertEquals(before, stored())
        assertEquals(10, inDatabase { count(it, "grammar_reviews") })
    }

    @Test
    fun mixedQuizOpensFromTheQuizzesAndLeadsToAGuide() {
        openSection("Quizy")
        tap("Jakie słowo pasuje?", substring = true)
        waitFor(hasText("Powtórki gramatyki") and isHeading())
        tap("Runda ze wszystkich tematów")
        waitFor(hasText("Zdanie 1 z 10"))
        tap(current().answer)
        tap("Zobacz przewodnik gramatyczny", substring = true)
        compose.waitUntilDoesNotExist(hasText("Zdanie 1 z 10"), TIMEOUT)
        compose.activity.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor(hasText("Zdanie 1 z 10"))
        compose.onNode(hasContentDescription("Wróć do quizów")).performClick()
        waitFor(hasText("Ćwiczenia") and isHeading())
    }

    /** A mistake waits in "Poradnik", and the way back leads there. */
    @Test
    fun chosenGuideIsRepeatedFromTheHub() {
        openSection("Poradnik")
        tap("Muy czy mucho", substring = true)
        waitFor(hasText("Muy czy mucho") and isHeading())
        tap("Powtarzaj ten temat (FSRS)")
        tap("Rozpocznij quiz")
        waitFor(hasText("Zdanie 1 z 10"))
        val mistaken = current("muy-czy-mucho")
        tap(mistaken.distractors.first())
        waitFor(hasText("Do powtórki"))
        compose.onNode(hasContentDescription("Wróć do przewodnika")).performClick()
        waitFor(hasText("Na dziś: 1 pytanie"))
        compose.activity.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        tap("Powtórz gramatykę (1)")
        waitFor(hasText("Zdanie 1 z 6"))
        assertEquals("The mistake and five new questions", mistaken, current())
        tap(mistaken.answer)
        tap("Zobacz przewodnik gramatyczny", substring = true)
        waitFor(hasText("Muy czy mucho") and isHeading())
        compose.activity.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor(hasText("Zdanie 1 z 6"))
        compose.onNode(hasContentDescription("Wróć do poradnika")).performClick()
        waitFor(hasText("Poradnik") and isHeading())
        compose.waitUntilDoesNotExist(hasText("Powtórz gramatykę", substring = true), TIMEOUT)
    }

    private fun current(guideId: String? = null): GapQuestion {
        val container = (compose.activity.application as SpanigationApplication).container
        val quizzes = runBlocking { container.gapQuizzes.quizzes() }.filter { guideId == null || it.guideId == guideId }
        return quizzes.flatMap { it.questions }.single { compose.onAllNodes(hasText(it.pl)).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Whole rows, because no grade, state or round of verbs may change. */
    private fun stored(): List<List<String?>> = inDatabase { database ->
        listOf("attempts", "review_states", "sessions").flatMap { table ->
            database.rawQuery("SELECT * FROM $table", null).use { rows ->
                buildList { while (rows.moveToNext()) add(List(rows.columnCount) { rows.getString(it) } + table) }
            }
        }
    }

    private fun count(database: SQLiteDatabase, table: String): Int = database.rawQuery("SELECT * FROM $table", null).use { it.count }

    private fun <T> inDatabase(block: (SQLiteDatabase) -> T): T {
        val file = compose.activity.getDatabasePath(SpanigationDatabase.FILE_NAME).path
        return SQLiteDatabase.openDatabase(file, null, SQLiteDatabase.OPEN_READWRITE).use(block)
    }

    private fun openSection(name: String) {
        val tab = hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        waitFor(tab)
        compose.onNode(tab).performClick()
    }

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
