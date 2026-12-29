package io.github.maershal.spanigation

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.database.Cursor
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.PracticeTarget
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    /** All tests share one installation, so with the limit only the first round of a day would have ten new forms. */
    @Before
    fun waitForTheLibrary() {
        composeRule.activity.waitForFirstLoad()
        val app = composeRule.activity.application as SpanigationApplication
        runBlocking { app.container.settings.setNewPerDay(null) }
    }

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
    fun newInstallationHasTheWholeApprovedLibrary() {
        val counts = composeRule.activity.getString(R.string.library_counts, 550, 44725, 48874, 16, 495)
        openSettings()
        waitFor(counts)
        composeRule.onNodeWithText(counts).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.library_example_notice)).assertDoesNotExist()
    }

    @Test
    fun chosenThemeIsKept() {
        openSettings()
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
        waitForTitle("Dzisiaj")
        openSection("Postępy")
        waitFor("Powtórz błędy · 1 forma")
        openSection("Dzisiaj")
        restoreTheme()
    }

    /** The acceptance path of stages 05 and 06: one mistake comes back alone and is then put right. */
    @Test
    fun onlyTheMistakeComesBackAndIsPutRight() {
        startRound()
        val before = storedAttempts()
        repeat(2) { knowIt(it + 1) }

        waitFor("Karta 3 z 10")
        switchMethod("Wpisuję")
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
        openSettings()
        choose("Ciemny")
        back()
        tap("Wznów · karta 4/10")
        composeRule.waitUntilExactlyOneExists(hasSetTextAction() and hasText("ab"), TIMEOUT)
        tap("ñ")
        composeRule.waitUntilExactlyOneExists(hasSetTextAction() and hasText("añb"), TIMEOUT)
        switchMethod("W myślach")
        for (number in 4..10) knowIt(number)
        waitFor("Samodzielnie poprawne: 9 z 10")

        val toRepeat = hasText(" · ", substring = true) and hasClickAction() and !hasText("Powtórz błędy", substring = true)
        composeRule.onNode(toRepeat).performScrollTo().performClick()
        composeRule.waitUntilExactlyOneExists(hasContentDescription("Wróć do podsumowania"), TIMEOUT)
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitFor("Samodzielnie poprawne: 9 z 10")

        composeRule.onNode(hasText("Powtórz błędy", substring = true)).performScrollTo()
        Thread.sleep(350)
        composeRule.onNode(hasText("Powtórz błędy", substring = true)).performClick()
        waitFor("Karta 1 z 1")
        assertEquals(missed, currentQuestion())
        switchMethod("Wpisuję")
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
        restoreTheme()
    }

    /** Through the installed app: its settings, navigation and database. */
    @Test
    fun setChosenOnItsScreenIsUsedAndSurvivesRecreation() {
        tap("Zmień zestaw")
        waitFor("W zestawie: 44725 kart · 550 czasowników")
        openRow("Osoby i zaimki")
        toggle("Wszystkie osoby")
        toggle("tú")
        // In the sheet and in the bar below it.
        composeRule.waitUntilAtLeastOneExists(hasText("W zestawie: 7418 kart · 545 czasowników"), TIMEOUT)
        composeRule.activityRule.scenario.recreate()
        composeRule.waitUntilAtLeastOneExists(hasText("W zestawie: 7418 kart · 545 czasowników") and hasAnyAncestor(isDialog()), TIMEOUT)
        closeSheet()
        waitFor("W zestawie: 7418 kart · 545 czasowników")
        composeRule.onNode(hasText("Ćwicz") and hasClickAction()).performClick()
        composeRule.waitUntilExactlyOneExists(hasText("Karta 1 z", substring = true), TIMEOUT)
        assertEquals(0L, read("SELECT COUNT(*) FROM session_occurrences WHERE itemId NOT LIKE '%.2sg' AND sessionId IN (SELECT id FROM sessions WHERE openKind IS NOT NULL)") {
            it.getLong(0)
        })
        back()
        waitFor("tú")
        tap("Zakończ rundę")
        tap("Zmień zestaw")
        tap("Wyczyść ograniczenia")
        waitFor("W zestawie: 44725 kart · 550 czasowników")
        composeRule.onNode(hasText("Ćwicz") and hasClickAction()).performClick()
        composeRule.waitUntilExactlyOneExists(hasText("Karta 1 z", substring = true), TIMEOUT)
        back()
        waitFor("Wszystkie osoby")
        tap("Zakończ rundę")
    }

    /** One of the rows with choices, which open in a sheet. */
    private fun openRow(title: String) {
        val row = hasText(title) and hasClickAction()
        composeRule.waitUntilExactlyOneExists(row, TIMEOUT)
        composeRule.onNode(row).performScrollTo().performClick()
        composeRule.waitUntilExactlyOneExists(hasText(title) and isHeading(), TIMEOUT)
    }

    private fun toggle(text: String) =
        composeRule.onNode(hasText(text) and isToggleable()).performScrollTo().performClick()

    private fun closeSheet() {
        Espresso.pressBack()
        composeRule.waitUntil(TIMEOUT) { composeRule.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun importOpensFromSettingsAndReturns() {
        openSettings()
        composeRule.onNode(section("Dzisiaj")).assertDoesNotExist()
        tap("Importuj paczkę")
        waitFor("Nowa paczka")
        composeRule.activityRule.scenario.recreate()
        waitFor("Nowa paczka")
        back()
        waitForTitle("Ustawienia")
        back()
        waitFor("Zestaw")
    }

    /** The rehearsal of chapter G03 in the installed app. The system picker is replaced by its answer. */
    @Test
    fun restoredBackupBringsTheRoundBack() {
        val copy = File(composeRule.activity.cacheDir, "test-copy.jsonl")
        startRound()
        knowIt(1)
        knowIt(2)
        waitFor("Karta 3 z 10")
        val asked = currentQuestion()
        val before = storedAttempts()
        back()
        waitFor("Wznów · karta 3/10")
        openSettings()
        withPickerAnswering(Intent.ACTION_CREATE_DOCUMENT, copy) {
            tap("Zapisz kopię")
            composeRule.waitUntilExactlyOneExists(hasText("Kopia zapisana i sprawdzona", substring = true), COPY_TIMEOUT)
        }
        back()
        // Today differs from the copy: the round goes on and ends.
        tap("Wznów · karta 3/10")
        knowIt(3)
        waitFor("Karta 4 z 10")
        back()
        tap("Zakończ rundę")
        waitFor("Zestaw")
        assertEquals(before + 1, storedAttempts())

        openSettings()
        withPickerAnswering(Intent.ACTION_OPEN_DOCUMENT, copy) {
            tap("Odtwórz kopię")
            waitFor("Co się zmieni", COPY_TIMEOUT)
        }
        waitFor("Oceny: ${before + 1} → $before")
        waitFor("Trwająca runda: Nie → Tak")
        tap("Zastąp moje dane")
        waitFor("Zastąp")
        composeRule.onNodeWithText("Zastąp").performClick()
        waitFor("Dane odtworzone z kopii.", COPY_TIMEOUT)
        assertEquals(before, storedAttempts())
        back()
        tap("Wznów · karta 3/10")
        waitFor("Karta 3 z 10")
        assertEquals(asked, currentQuestion())
        back()
        tap("Zakończ rundę")
        waitFor("Zestaw")
        assertTrue(copy.delete())
    }

    private fun withPickerAnswering(action: String, file: File, block: () -> Unit) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val answer = Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
        val monitor = instrumentation.addMonitor(IntentFilter(action, "*/*"), answer, true)
        try {
            block()
        } finally {
            instrumentation.removeMonitor(monitor)
        }
    }

    /** The bar leads between working sections only, keeps their state, and gives way to a round. */
    @Test
    fun sectionsKeepTheirStateAndTheRoundIsNotTouched() {
        startRound()
        val before = storedAttempts()
        knowIt(1)
        waitFor("Karta 2 z 10")
        composeRule.onNode(section("Biblioteka")).assertDoesNotExist()
        val asked = currentQuestion()
        back()
        waitFor("Wznów · karta 2/10")

        openSection("Biblioteka")
        waitForTitle("Biblioteka")
        waitFor("550 haseł")
        composeRule.onNode(hasSetTextAction()).performTextInput("salio")
        waitFor("1 hasło")
        openSection("Dzisiaj")
        waitFor("Wznów · karta 2/10")
        openSection("Biblioteka")
        composeRule.waitUntilExactlyOneExists(hasSetTextAction() and hasText("salio"), TIMEOUT)
        waitFor("1 hasło")

        // "Back" keeps the query as well, and so does the import opened from here.
        back()
        waitFor("Wznów · karta 2/10")
        openSection("Biblioteka")
        waitForTitle("Biblioteka")
        composeRule.onNodeWithContentDescription("Importuj paczkę").performClick()
        waitFor("Nowa paczka")
        composeRule.onNode(section("Dzisiaj")).assertDoesNotExist()
        back()
        waitForTitle("Biblioteka")
        composeRule.activityRule.scenario.recreate()
        composeRule.waitUntilExactlyOneExists(hasSetTextAction() and hasText("salio"), TIMEOUT)

        openSection("Dzisiaj")
        tap("Wznów · karta 2/10")
        waitFor("Karta 2 z 10")
        assertEquals(asked, currentQuestion())
        assertEquals(before + 1, storedAttempts())
        back()
        tap("Zakończ rundę")
        waitFor("Zestaw")
    }

    /** The real deck holds sentences, so a quiz can be started, left and resumed from its section. */
    @Test
    fun quizStartsFromItsSectionAndCanBeResumed() {
        waitFor("Zestaw")
        val before = storedAttempts()
        openSection("Quizy")
        val start = hasText("Rozpocznij quiz", substring = true)
        composeRule.waitUntilExactlyOneExists(start, TIMEOUT)
        composeRule.onNode(start).performScrollTo().performClick()
        waitFor("Zdanie 1 z 10")
        composeRule.onNode(section("Dzisiaj")).assertDoesNotExist()
        // The system "back" would only close the keyboard.
        composeRule.onNodeWithContentDescription("Wróć do quizów").performClick()
        waitFor("Wznów quiz · zdanie 1 z 10")
        back()
        waitFor("Zestaw")
        openSection("Quizy")
        tap("Zakończ rundę")
        composeRule.waitUntilExactlyOneExists(start, TIMEOUT)
        assertEquals(before, storedAttempts())
    }

    /** Dzisiaj → the path → a step far ahead → a round, and the same way back. Nothing is answered. */
    @Test
    fun pathLeadsToAnyStepAndHidesTheSectionsOnlyThere() {
        waitFor("Zestaw")
        val before = storedAttempts()
        val card = hasText("Ścieżka nauki") and hasClickAction()
        composeRule.waitUntilExactlyOneExists(card, TIMEOUT)
        composeRule.onNode(card).performScrollTo().performClick()
        composeRule.waitUntilExactlyOneExists(section("Dzisiaj") and isSelected(), TIMEOUT)
        val step = hasText("Poziom 46", substring = true) and hasClickAction()
        composeRule.waitUntilExactlyOneExists(hasScrollToNodeAction(), TIMEOUT)
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(step)
        composeRule.onNode(step).performClick()
        waitFor("Zacznij quiz (5 pytań)")
        composeRule.onNode(section("Dzisiaj")).assertDoesNotExist()
        composeRule.onNodeWithText("Zacznij quiz (5 pytań)").performClick()
        waitFor("Pytanie 1 z 5")
        tap("Zakończ i zobacz błędy")
        waitFor("Jeszcze bez odpowiedzi")
        back()
        waitFor("Zacznij quiz (5 pytań)")
        back()
        composeRule.waitUntilExactlyOneExists(section("Dzisiaj") and isSelected(), TIMEOUT)
        back()
        waitFor("Zestaw")
        assertEquals(before, storedAttempts())
    }

    /** Guides → the list of tenses → one tense → a verb of its table, and back the same way. */
    @Test
    fun tenseGuidesBelongToTheirSection() {
        openSection("Poradnik")
        waitForTitle("Poradnik")
        composeRule.onNodeWithText("20 czasów").performScrollTo().performClick()
        composeRule.waitUntilExactlyOneExists(hasContentDescription("Wróć do poradnika"), TIMEOUT)
        composeRule.onNode(hasText("Presente") and hasClickAction()).performScrollTo().performClick()
        waitFor("Otwórz odmianę: tener, tengo")
        composeRule.onNodeWithText("Otwórz odmianę: tener, tengo").performScrollTo().performClick()
        composeRule.waitUntilExactlyOneExists(hasContentDescription("Wróć do przewodnika"), TIMEOUT)
        waitFor("tenemos")
        composeRule.onNode(section("Poradnik")).assertIsSelected()
        back()
        composeRule.waitUntilExactlyOneExists(hasContentDescription("Wróć do listy czasów"), TIMEOUT)
        openSection("Dzisiaj")
        waitFor("Zestaw")
        openSection("Poradnik")
        composeRule.waitUntilExactlyOneExists(hasContentDescription("Wróć do listy czasów"), TIMEOUT)
        back()
        composeRule.waitUntilExactlyOneExists(hasContentDescription("Wróć do poradnika"), TIMEOUT)
        back()
        waitForTitle("Poradnik")
    }

    /** The map and a single tense open straight from the section, and the query waits for the return. */
    @Test
    fun mapShortcutsAndSearchOpenFromTheGuides() {
        openSection("Poradnik")
        waitForTitle("Poradnik")
        composeRule.onNodeWithText("Mapa czasów").performScrollTo().performClick()
        waitForTitle("Mapa czasów")
        back()
        waitForTitle("Poradnik")
        composeRule.onNodeWithText("Otwórz przewodnik po czasie: Pretérito imperfecto").performScrollTo().performClick()
        composeRule.waitUntilExactlyOneExists(hasContentDescription("Wróć do poradnika"), TIMEOUT)
        waitForTitle("Indicativo · Pretérito imperfecto")
        back()
        waitForTitle("Poradnik")
        composeRule.onNode(hasSetTextAction()).performTextInput("przeszly")
        waitFor("Znaleziono: 8 czasów i 1 przewodnik")
        composeRule.onNodeWithText("Szukaj czasownika w Bibliotece").performScrollTo().performClick()
        waitFor("550 haseł")
        composeRule.onNode(section("Biblioteka")).assertIsSelected()
        openSection("Poradnik")
        waitFor("Znaleziono: 8 czasów i 1 przewodnik")
        composeRule.activityRule.scenario.recreate()
        waitFor("Znaleziono: 8 czasów i 1 przewodnik")
    }

    @Test
    fun guidesKeepTheirPlaceAfterRecreation() {
        openSection("Poradnik")
        val tile = hasText("Subjuntivo vs indicativo") and hasClickAction()
        composeRule.waitUntilExactlyOneExists(tile, TIMEOUT)
        // The very end, because it is the first to be lost on a page that is too short for a moment.
        val page = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        composeRule.onNode(page).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 100_000f) }
        composeRule.waitForIdle()
        val before = composeRule.onNode(tile).fetchSemanticsNode().positionInRoot.y
        composeRule.activityRule.scenario.recreate()
        composeRule.waitUntilExactlyOneExists(tile, TIMEOUT)
        composeRule.waitForIdle()
        assertEquals(before, composeRule.onNode(tile).fetchSemanticsNode().positionInRoot.y, 1f)
    }

    /** Whether there are answers yet depends on the tests run before, so only the way there and back is checked. */
    @Test
    fun progressOpensFromItsSectionAndBackLeadsToToday() {
        waitFor("Zestaw")
        openSection("Postępy")
        waitForTitle("Postępy")
        composeRule.waitUntil(TIMEOUT) {
            listOf("Jeszcze bez odpowiedzi", "Cel dzienny").any { composeRule.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() }
        }
        back()
        waitFor("Zestaw")
    }

    /** List → verb → note and back, in the installed app with its real deck, and a detour to the other section. */
    @Test
    fun verbOpensFromTheListAndEveryReturnKeepsItsPlace() {
        waitFor("Zestaw")
        val before = storedAttempts()
        openSection("Biblioteka")
        waitFor("550 haseł")
        composeRule.onNode(hasSetTextAction()).performTextInput("salio")
        waitFor("1 hasło")
        val row = hasText("salir") and hasClickAction()
        composeRule.onNode(row).performClick()
        composeRule.waitUntilExactlyOneExists(hasContentDescription("Wróć do listy"), TIMEOUT)
        // The tense of the form that was found is already unfolded.
        waitFor("salieron")
        composeRule.onNodeWithText("O czasie: $PRETERITE").performClick()
        waitFor("Wskazówki")
        composeRule.activityRule.scenario.recreate()
        waitFor("Wskazówki")
        back()
        waitFor("salieron")
        composeRule.onNodeWithText("O czasie: $PRETERITE").assertIsFocused()

        // The section remembers the verb; its own tab leads back to the list.
        openSection("Dzisiaj")
        waitFor("Zestaw")
        openSection("Biblioteka")
        waitFor("salieron")
        back()
        composeRule.waitUntilExactlyOneExists(hasSetTextAction() and hasText("salio"), TIMEOUT)
        composeRule.waitUntilExactlyOneExists(row and isFocused(), TIMEOUT)
        composeRule.onNode(row).performClick()
        composeRule.waitUntilExactlyOneExists(hasContentDescription("Wróć do listy"), TIMEOUT)
        composeRule.onNode(section("Biblioteka")).performClick()
        waitFor("1 hasło")
        assertEquals(before, storedAttempts())
    }

    /** A round with one verb, begun on its screen. Another open round is ended only after a question. */
    @Test
    fun oneVerbCanBePractisedFromItsScreen() {
        startRound()
        knowIt(1)
        waitFor("Karta 2 z 10")
        back()
        waitFor("Wznów · karta 2/10")
        val before = storedAttempts()

        openVerb("hacer")
        scrollToItem("Mapa opanowania")
        scrollToItem("Ćwicz tylko hacer")
        tap("Ćwicz tylko hacer")
        waitFor("Zakończyć otwartą rundę?")
        composeRule.onNodeWithText("Anuluj").performClick()
        composeRule.waitUntilDoesNotExist(hasText("Zakończyć otwartą rundę?"), TIMEOUT)
        scrollToItem("Ćwicz tylko hacer")
        tap("Ćwicz tylko hacer")
        waitFor("Zakończ i ćwicz")
        composeRule.onNodeWithText("Zakończ i ćwicz").performClick()
        waitFor("Karta 1 z 10")
        assertEquals("Only this verb", 0L, read("$OPEN_QUESTIONS AND itemId NOT LIKE 'hacer.%'") { it.getLong(0) })
        assertEquals("Grades of the ended round stay", before, storedAttempts())

        composeRule.onNodeWithContentDescription("Wróć do czasownika").performScrollTo().performClick()
        scrollToItem("Mapa opanowania")
        openSection("Dzisiaj")
        waitFor("Wznów · karta 1/10")
        waitFor("Otwarta runda dotyczy jednego czasownika. Zestaw wróci w następnej.")
        // The same verb resumes its round without a question.
        openSection("Biblioteka")
        scrollToItem("Ćwicz tylko hacer")
        tap("Ćwicz tylko hacer")
        waitFor("Karta 1 z 10")
        back()
        scrollToItem("Mapa opanowania")
        openSection("Dzisiaj")
        tap("Zakończ rundę")
        waitFor("Ćwicz")
    }

    /** Every round started from the progress leads back to the screen it was started from. */
    @Test
    fun roundsStartFromTheProgressAndLeadBackToIt() {
        startRound()
        knowIt(1)
        waitFor("Karta 2 z 10")
        back()
        openSection("Postępy")
        waitFor("Skuteczność według czasu")
        val before = storedAttempts()
        val tense = hasText("Ostatnio: dzisiaj") and hasClickAction()
        composeRule.waitUntilAtLeastOneExists(tense, TIMEOUT)
        composeRule.onAllNodes(tense).onFirst().performScrollTo().performClick()
        waitFor("Zakończ i ćwicz")
        composeRule.onNodeWithText("Zakończ i ćwicz").performClick()
        waitFor("Karta 1 z 10")
        composeRule.onNodeWithContentDescription("Wróć do postępów").performScrollTo().performClick()
        waitFor("Skuteczność według czasu")

        tap("Otwórz mądre powtórki")
        waitForTitle("Mądre powtórki")
        composeRule.onNode(section("Postępy")).assertIsSelected()
        waitFor("-car / -gar / -zar")
        tap("e → ie")
        waitFor("Zakończ i ćwicz")
        composeRule.onNodeWithText("Zakończ i ćwicz").performClick()
        waitFor("Karta 1 z 10")
        assertEquals("One tense only", 0L, read("$OPEN_QUESTIONS AND itemId NOT LIKE '%.pres._%'") { it.getLong(0) })
        waitUntilNone("Runda snajperska")
        composeRule.onNodeWithContentDescription("Wróć do mądrych powtórek").performScrollTo().performClick()
        waitForTitle("Mądre powtórki")
        // The same pattern resumes its round without a question.
        tap("e → ie")
        waitFor("Karta 1 z 10")
        back()
        waitForTitle("Mądre powtórki")
        back()
        waitFor("Skuteczność według czasu")
        assertEquals("Grades of the ended rounds stay", before, storedAttempts())
        openSection("Dzisiaj")
        // At once, while the screen may still show a round that has been replaced since.
        tap("Zakończ rundę")
        waitFor("Ćwicz")
    }

    private fun waitUntilNone(text: String) = composeRule.waitUntilDoesNotExist(hasText(text), TIMEOUT)

    /** Below the tenses of a verb, in a list that builds only what is visible. */
    private fun scrollToItem(text: String) = composeRule.waitUntil(TIMEOUT) {
        runCatching { composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text)) }.isSuccess
    }

    private fun openVerb(lemma: String) {
        openSection("Biblioteka")
        waitFor("550 haseł")
        composeRule.onNode(hasSetTextAction()).performTextInput(lemma)
        val row = hasText(lemma) and hasClickAction() and hasSetTextAction().not()
        composeRule.waitUntilExactlyOneExists(row, TIMEOUT)
        composeRule.onNode(row).performClick()
        composeRule.waitUntilExactlyOneExists(hasContentDescription("Wróć do listy"), TIMEOUT)
    }

    /** The list opened from the notice on the start screen is a section like any other, so both ways back work. */
    @Test
    fun listOfWhatIsSwitchedOffLeadsBackToTheStartScreen() {
        waitFor("Zestaw")
        val container = (composeRule.activity.application as SpanigationApplication).container
        runBlocking {
            container.library.setFavorite("salir", true)
            container.library.setInPractice(PracticeTarget.VERB, "salir", false)
            container.settings.setPracticeSet(FormFilter(favoritesOnly = true))
        }
        try {
            // First with nothing kept for the sections, then with a list left behind.
            repeat(2) {
                tap("Pokaż wyłączone")
                composeRule.waitUntilExactlyOneExists(hasText("Wyłączone") and isSelected(), TIMEOUT)
                waitFor("1 hasło")
                if (it == 0) openSection("Dzisiaj") else back()
                waitFor("Pokaż wyłączone")
            }
            openSection("Biblioteka")
            composeRule.waitUntilExactlyOneExists(hasText("Wyłączone") and isSelected(), TIMEOUT)
            openSection("Quizy")
            openSection("Dzisiaj")
            waitFor("Pokaż wyłączone")
        } finally {
            runBlocking {
                container.settings.setPracticeSet(FormFilter())
                container.library.setInPractice(PracticeTarget.VERB, "salir", true)
                container.library.setFavorite("salir", false)
            }
        }
    }

    /** Sideways the sections stand in a column at the left, and turning the phone loses nothing. */
    @Test
    fun turnedPhoneKeepsTheQueryAndTheSections() {
        waitFor("Zestaw")
        openSection("Biblioteka")
        waitFor("550 haseł")
        composeRule.onNode(hasSetTextAction()).performTextInput("salio")
        waitFor("1 hasło")
        try {
            turn(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, Configuration.ORIENTATION_LANDSCAPE)
            composeRule.waitUntilExactlyOneExists(section("Biblioteka") and isSelected(), TIMEOUT)
            val (today, library) = listOf("Dzisiaj", "Biblioteka").map {
                composeRule.onNode(section(it)).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            }
            assertEquals("One under the other", today.left, library.left, 1f)
            assertTrue("$today, $library", library.top >= today.bottom)
            val field = composeRule.onNode(hasSetTextAction()).fetchSemanticsNode().boundsInRoot
            assertTrue("The screen starts beside the column", field.left >= library.right)
            composeRule.waitUntilExactlyOneExists(hasSetTextAction() and hasText("salio"), TIMEOUT)

            openSection("Dzisiaj")
            waitFor("Zestaw")
            openSection("Biblioteka")
            composeRule.waitUntilExactlyOneExists(hasSetTextAction() and hasText("salio"), TIMEOUT)
        } finally {
            turn(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, Configuration.ORIENTATION_PORTRAIT)
        }
        composeRule.waitUntilExactlyOneExists(hasSetTextAction() and hasText("salio"), TIMEOUT)
        composeRule.activityRule.scenario.onActivity {
            it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    private fun openSettings() {
        composeRule.waitUntilExactlyOneExists(hasContentDescription("Ustawienia"), TIMEOUT)
        composeRule.onNodeWithContentDescription("Ustawienia").performScrollTo().performClick()
        waitForTitle("Ustawienia")
    }

    private fun restoreTheme() {
        waitForTitle("Dzisiaj")
        openSettings()
        choose("Jak w systemie")
    }

    private fun turn(request: Int, expected: Int) {
        composeRule.activityRule.scenario.onActivity { it.requestedOrientation = request }
        composeRule.waitUntil(TIMEOUT) {
            var orientation = Configuration.ORIENTATION_UNDEFINED
            composeRule.activityRule.scenario.onActivity { orientation = it.resources.configuration.orientation }
            orientation == expected
        }
    }

    private fun section(name: String) =
        hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun openSection(name: String) {
        composeRule.waitUntilExactlyOneExists(section(name), TIMEOUT)
        composeRule.onNode(section(name)).assertHeightIsAtLeast(48.dp).performClick()
        composeRule.waitUntilExactlyOneExists(section(name) and isSelected(), TIMEOUT)
    }

    private fun back() = composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

    /** The bar at the bottom repeats the name of the section. */
    private fun waitForTitle(text: String) = composeRule.waitUntilExactlyOneExists(hasText(text) and isHeading(), TIMEOUT)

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
        switchMethod("Wpisuję")
        composeRule.waitUntilExactlyOneExists(hasSetTextAction(), TIMEOUT)
        composeRule.onNode(hasSetTextAction()).performTextInput("cons")
        composeRule.onNode(hasSetTextAction()).performTextInputSelection(TextRange(2))
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

        waitFor("Wznów · karta 4/10")
        openSettings()
        choose("Ciemny")
        back()
        tap("Wznów · karta 4/10")

        waitFor("Karta 4 z 10")
        composeRule.waitUntilExactlyOneExists(hasSetTextAction() and hasText("cons"), TIMEOUT)
        composeRule.onNode(hasSetTextAction())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(2)))
        assertEquals(attempts, storedAttempts())
        switchMethod("W myślach")
    }

    private fun startRound() {
        waitFor("Zestaw")
        if (composeRule.onAllNodesWithText("Zakończ rundę").fetchSemanticsNodes().isNotEmpty()) tap("Zakończ rundę")
        tap("Ćwicz")
        // The app remembers the answer method of earlier rounds.
        waitFor("Karta 1 z 10")
        switchMethod("W myślach")
    }

    private fun tap(text: String) {
        waitFor(text)
        // Longer than a double tap, which the app ignores on purpose.
        Thread.sleep(350)
        composeRule.onNodeWithText(text).performScrollTo().performClick()
    }

    /** All ways of answering are in one button of the header. */
    private fun switchMethod(label: String) {
        val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList)
        composeRule.waitUntilExactlyOneExists(button, TIMEOUT)
        Thread.sleep(350)
        composeRule.onNode(button).performScrollTo().performClick()
        val item = hasText(label) and hasAnyAncestor(isPopup())
        composeRule.waitUntilExactlyOneExists(item, TIMEOUT)
        Thread.sleep(350)
        composeRule.onNode(item).performClick()
        composeRule.waitUntilDoesNotExist(isPopup(), TIMEOUT)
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
        waitForTitle("Dzisiaj")
        waitFor("Zestaw")
        composeRule.onNodeWithText("Zestaw").performScrollTo().assertIsDisplayed()
        openSettings()
        composeRule.onNodeWithText(versionText).assertDoesNotExist()
        tap("Wersja próbna")
        waitFor(versionText)
        composeRule.onNodeWithText(versionText).performScrollTo().assertIsDisplayed()
    }

    /** Settings and the library are read from disk, which the Compose test clock does not wait for. */
    private fun waitFor(text: String, timeout: Long = TIMEOUT) = composeRule.waitUntilExactlyOneExists(hasText(text), timeout)

    private companion object {
        const val TIMEOUT = 30_000L

        /** The whole library is written or read, which alone takes from 26 to 30 s on an emulator. */
        const val COPY_TIMEOUT = 90_000L
        const val OPEN_QUESTIONS = "SELECT COUNT(*) FROM session_occurrences WHERE sessionId IN (SELECT id FROM sessions WHERE openKind = 'PRACTICE')"
        const val PRETERITE = "Pretérito perfecto simple (indefinido)"
    }
}
