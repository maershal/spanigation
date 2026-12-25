package io.github.maershal.spanigation.grammar

import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.MainActivity
import io.github.maershal.spanigation.SpanigationApplication
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.waitForFirstLoad
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Links between verbs, guides and tenses in the installed app, with its real library. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class GrammarNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun waitForTheLibrary() = compose.activity.waitForFirstLoad()

    @Test
    fun verbsAndGuidesLeadToEachOtherWithoutPilingUp() {
        waitFor("Zestaw")
        openSection("Biblioteka")
        compose.waitUntilExactlyOneExists(hasSetTextAction(), TIMEOUT)
        compose.onNode(hasSetTextAction()).performTextInput("ser")
        val row = hasText("ser") and hasClickAction() and !hasSetTextAction()
        compose.waitUntilExactlyOneExists(row, TIMEOUT)
        compose.onNode(row).performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Wróć do listy"), TIMEOUT)

        openLinkedGuide()
        waitForTitle("Ser vs estar")
        compose.onNodeWithText("Szkic do sprawdzenia").assertDoesNotExist()
        waitFor("Sprawdź się · 5 zdań")

        // Round and round: the guide is one screen, however often it is opened from a verb.
        for (verb in listOf("estar", "ser", "estar")) {
            tap("Otwórz odmianę: $verb")
            waitForVerb(verb)
            openLinkedGuide()
            waitForTitle("Ser vs estar")
        }
        back()
        compose.waitUntilExactlyOneExists(hasContentDescription("Wróć do listy"), TIMEOUT)
        waitForVerb("ser")
        back()
        compose.waitUntilExactlyOneExists(hasSetTextAction() and hasText("ser"), TIMEOUT)
    }

    /** The sentences come with the app. The infinitive would give the answer away, so both verbs are shown. */
    @Test
    fun quizOpensFromItsGuideAndReturnsThere() {
        waitFor("Zestaw")
        closeQuiz()
        openSection("Poradnik")
        waitForTitle("Poradnik")
        compose.onNode(hasText("Ser vs estar", substring = true) and hasClickAction()).performScrollTo().performClick()
        waitForTitle("Ser vs estar")
        tap("Sprawdź się · 5 zdań")
        waitFor("Zdanie 1 z 5")
        waitFor("ser / estar", substring = true)
        back()
        waitForTitle("Ser vs estar")
        waitFor("Wznów quiz · zdanie 1 z 5")
        closeQuiz()
        waitFor("Sprawdź się · 5 zdań")
    }

    /** From a word in a table straight to its section, then on through the topic, and back to the same search. */
    @Test
    fun foundGuideOpensAtItsSectionAndLeadsToTheNextOne() {
        waitFor("Zestaw")
        val progress = (compose.activity.application as SpanigationApplication).container.guideProgress
        val before = runBlocking { progress.readIds.first() }
        runBlocking { for (id in before) progress.setRead(id, false) }
        try {
            openSection("Poradnik")
            waitForTitle("Poradnik")
            compose.onNode(hasSetTextAction()).performTextInput("aburrido")
            val tile = hasText("Ser vs estar", substring = true) and hasClickAction()
            compose.waitUntilExactlyOneExists(tile, TIMEOUT)
            compose.onNode(tile).performScrollTo().performClick()
            waitForTitle("Przymiotniki, które zmieniają znaczenie")
            compose.waitUntil(TIMEOUT) {
                runCatching { compose.onNode(hasText("Przymiotniki, które zmieniają znaczenie") and isHeading()).assertIsDisplayed() }.isSuccess
            }
            compose.onNode(hasText("Ser vs estar") and isHeading()).assertIsNotDisplayed()
            waitFor("Dalej w dziale")
            tap("Indefinido vs imperfecto")
            waitForTitle("Indefinido vs imperfecto")
            compose.onNode(hasText("Indefinido vs imperfecto") and isHeading()).assertIsDisplayed()
            back()
            compose.waitUntilExactlyOneExists(hasSetTextAction() and hasText("aburrido"), TIMEOUT)
        } finally {
            runBlocking { for (id in before) progress.setRead(id, true) }
        }
    }

    /** To the exercise and back to the guide, and from a solution to a guide that stays in the same section. */
    @Test
    fun exerciseOpensFromItsGuideAndReturnsThere() {
        waitFor("Zestaw")
        openSection("Poradnik")
        waitForTitle("Poradnik")
        compose.onNode(hasText("Ser vs estar", substring = true) and hasClickAction()).performScrollTo().performClick()
        waitForTitle("Ser vs estar")
        tap("Sojusznik czy zdrajca?")
        waitFor("Karta 1 z 10")
        compose.onNode(section("Poradnik")).assertDoesNotExist()
        compose.onNode(hasContentDescription("Wróć do przewodnika")).performClick()
        waitForTitle("Ser vs estar")

        tap("Sojusznik czy zdrajca?")
        // Four of the ten cards are about the guide.
        val link = hasText("Zobacz przewodnik gramatyczny: Ser vs estar")
        for (number in 1..10) {
            waitFor("Karta $number z 10")
            tap("Ufam")
            tap("Pokaż odpowiedź")
            waitFor("Umiem")
            if (compose.onAllNodes(link).fetchSemanticsNodes().isNotEmpty()) break
            tap("Umiem")
        }
        tap("Zobacz przewodnik gramatyczny: Ser vs estar")
        waitForTitle("Ser vs estar")
        // The section below is still the one of the guides, so its button leads to their list.
        openSection("Poradnik")
        waitForTitle("Poradnik")
    }

    @Test
    fun guideOpenedFromAnExerciseReturnsToTheSameCard() {
        waitFor("Zestaw")
        openSection("Quizy")
        compose.waitUntilExactlyOneExists(hasText("Sojusznik czy zdrajca?", substring = true) and hasClickAction(), TIMEOUT)
        compose.onNode(hasText("Sojusznik czy zdrajca?", substring = true) and hasClickAction()).performScrollTo().performClick()
        val link = hasText("Zobacz przewodnik gramatyczny:", substring = true)
        // Eight of the forty cards have no guide, so at least two of the ten do.
        var card = 0
        do {
            card++
            waitFor("Karta $card z 10")
            assertEquals("Not before the solution", 0, compose.onAllNodes(link).fetchSemanticsNodes().size)
            tap("Ufam")
            tap("Pokaż odpowiedź")
            waitFor("Umiem")
            val isLinked = compose.onAllNodes(link).fetchSemanticsNodes().isNotEmpty()
            if (!isLinked) tap("Umiem")
        } while (!isLinked)
        Thread.sleep(DOUBLE_TAP)
        // A hint may have more than one guide.
        compose.onAllNodes(link).onFirst().performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(hasContentDescription("Wróć"), TIMEOUT)
        back()
        waitFor("Karta $card z 10")
        waitFor("Umiem")
        compose.onNode(hasContentDescription("Wróć do quizów")).performScrollTo().performClick()
        waitForTitle("Ćwiczenia")
    }

    @Test
    fun listOfTopicsLeadsToATenseAndBack() {
        waitFor("Zestaw")
        openSection("Poradnik")
        waitForTitle("Poradnik")
        compose.onNode(hasText("Subjuntivo vs indicativo", substring = true) and hasClickAction()).performScrollTo().performClick()
        waitForTitle("Subjuntivo vs indicativo")
        tap("Otwórz przewodnik po czasie: ${VerbCategory.SUBJUNCTIVE_PRESENT.nameEs}")
        waitFor("Powiązana gramatyka")
        tap("Zobacz przewodnik gramatyczny: Subjuntivo vs indicativo")
        waitForTitle("Subjuntivo vs indicativo")
        back()
        waitForTitle("Poradnik")
        back()
        waitFor("Zestaw")
    }

    /** From an answered card to the guide, on to a verb, and back to the same card, which still counts as unaided. */
    @Test
    fun guideOpenedFromARoundReturnsToTheSameCard() {
        waitFor("Zestaw")
        val sessions = (compose.activity.application as SpanigationApplication).container.sessions
        val question = runBlocking {
            sessions.resume(ItemKind.FORM)?.let { sessions.close(it.id) }
            val filter = SessionFilter(FormFilter(categories = setOf(VerbCategory.PRETERITE)))
            sessions.start(SessionRequest(ItemKind.FORM, filter, maxQuestions = 2))
            checkNotNull(sessions.resume(ItemKind.FORM)).questions.first().item.id
        }
        val before = attempts()
        tap("Wznów · karta 1/2")
        tap("Stuknij, aby pokazać odpowiedź")
        waitFor("Umiem")
        tap("Książka")
        waitFor("Powiązana gramatyka")
        tap("Zobacz przewodnik gramatyczny: Indefinido vs imperfecto")
        waitForTitle("Indefinido vs imperfecto")
        waitFor("Quiz do tego tematu otworzysz po zakończeniu rundy", substring = true)
        compose.onNode(section("Biblioteka")).assertDoesNotExist()
        compose.onNode(section("Poradnik")).assertDoesNotExist()
        tap("Otwórz odmianę: saber")
        waitForVerb("saber")
        back()
        waitForTitle("Indefinido vs imperfecto")
        back()
        waitFor("Powiązana gramatyka")
        tap("Wróć do karty")
        waitFor("Karta 1 z 2")
        assertEquals("Reading grades nothing", before, attempts())
        tap("Umiem")
        waitFor("Karta 2 z 2")
        assertEquals("$question 0", read("SELECT itemId || ' ' || helped FROM attempts ORDER BY seq DESC LIMIT 1"))
        runBlocking { sessions.resume(ItemKind.FORM)?.let { sessions.close(it.id) } }
    }

    private fun closeQuiz() = runBlocking {
        val sessions = (compose.activity.application as SpanigationApplication).container.sessions
        sessions.resume(ItemKind.EXERCISE)?.let { sessions.close(it.id) }
    }

    private fun openSection(name: String) {
        compose.waitUntilExactlyOneExists(section(name), TIMEOUT)
        compose.onNode(section(name)).performClick()
    }

    /** The link stands below the tables of tenses, in a list that builds only what is visible. */
    private fun openLinkedGuide() {
        val link = hasText("Zobacz przewodnik gramatyczny: Ser vs estar")
        compose.waitUntil(TIMEOUT) {
            runCatching { compose.onNode(hasScrollToNodeAction()).performScrollToNode(link) }.isSuccess
        }
        Thread.sleep(DOUBLE_TAP)
        compose.onNode(link).performClick()
    }

    private fun section(name: String) = hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun back() = compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

    /** The name, meaning and kind of a verb are read together. */
    private fun waitForVerb(lemma: String) =
        compose.waitUntilExactlyOneExists(hasText(lemma) and hasText("Nieregularny"), TIMEOUT)

    private fun waitForTitle(text: String) = compose.waitUntilExactlyOneExists(hasText(text) and isHeading(), TIMEOUT)

    private fun waitFor(text: String, substring: Boolean = false) =
        compose.waitUntilExactlyOneExists(hasText(text, substring = substring), TIMEOUT)

    private fun tap(text: String) {
        waitFor(text)
        // Longer than a double tap, which the app ignores on purpose.
        Thread.sleep(DOUBLE_TAP)
        compose.onNodeWithText(text).performScrollTo().performClick()
    }

    private fun attempts(): String = read("SELECT COUNT(*) FROM attempts")

    private fun read(sql: String): String {
        val file = compose.activity.getDatabasePath(SpanigationDatabase.FILE_NAME).path
        return SQLiteDatabase.openDatabase(file, null, SQLiteDatabase.OPEN_READWRITE).use { database ->
            database.rawQuery(sql, null).use {
                it.moveToFirst()
                it.getString(0)
            }
        }
    }

    private companion object {
        const val TIMEOUT = 30_000L
        const val DOUBLE_TAP = 350L
    }
}
