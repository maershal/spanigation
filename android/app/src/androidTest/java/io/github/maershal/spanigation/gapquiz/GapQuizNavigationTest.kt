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

    @Before
    fun waitForTheLibrary() = compose.activity.waitForFirstLoad()

    @Test
    fun wholeQuizOfAGuideReturnsThereAndChangesNothingInTheDatabase() = wholeQuiz("muy-czy-mucho", "Muy czy mucho")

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
    }

    @Test
    fun mixedQuizOpensFromTheQuizzesAndLeadsToAGuide() {
        openSection("Quizy")
        tap("Jakie słowo pasuje?", substring = true)
        waitFor(hasText("Zdanie 1 z 10"))
        tap(current().answer)
        tap("Zobacz przewodnik gramatyczny", substring = true)
        compose.waitUntilDoesNotExist(hasText("Zdanie 1 z 10"), TIMEOUT)
        compose.activity.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor(hasText("Zdanie 1 z 10"))
        compose.onNode(hasContentDescription("Wróć do quizów")).performClick()
        waitFor(hasText("Ćwiczenia") and isHeading())
    }

    private fun current(guideId: String? = null): GapQuestion {
        val container = (compose.activity.application as SpanigationApplication).container
        val quizzes = runBlocking { container.gapQuizzes.quizzes() }.filter { guideId == null || it.guideId == guideId }
        return quizzes.flatMap { it.questions }.single { compose.onAllNodes(hasText(it.pl)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun stored(): List<Long> {
        val file = compose.activity.getDatabasePath(SpanigationDatabase.FILE_NAME).path
        return SQLiteDatabase.openDatabase(file, null, SQLiteDatabase.OPEN_READWRITE).use { database ->
            listOf("attempts", "review_states", "sessions").map { table ->
                database.rawQuery("SELECT COUNT(*) FROM $table", null).use {
                    it.moveToFirst()
                    it.getLong(0)
                }
            }
        }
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
