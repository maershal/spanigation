package io.github.maershal.spanigation.practiceset

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.then
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.MemorySettings
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.data.library.RoomSavedSetsRepository
import io.github.maershal.spanigation.db.MIXED_PACK
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.Session
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.ChangeKind
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.PracticeChoices
import io.github.maershal.spanigation.domain.library.PracticeSetDraft
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.speech.SpeechSupport
import io.github.maershal.spanigation.ui.SpanishLocale
import io.github.maershal.spanigation.ui.practiceset.PracticeSetScreen
import io.github.maershal.spanigation.ui.practiceset.PracticeSetViewModel
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real screen, view model and database. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class PracticeSetFlowTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val settings = MemorySettings()
    private val stored get() = settings.settings.value.practiceSet
    private val sessions by lazy { RoomSessionRepository(db.database, db.repository, TestDatabase.clock, { ZoneOffset.UTC }) { 1 } }
    private val saved by lazy { RoomSavedSetsRepository(db.database.savedSetsDao(), TestDatabase.clock) }
    private val restoration by lazy { StateRestorationTester(compose) }
    private var closed = 0
    private var practiceOpened = 0

    /** From the quizzes unless [forPractice], because their "Zastosuj" shows best what one choice stores. */
    private fun open(
        set: FormFilter = FormFilter(),
        isNarrow: Boolean = false,
        withAdvanced: Boolean = false,
        forPractice: Boolean = false,
        canListen: Boolean = true,
        speech: SpeechSupport = SpeechSupport.UNAVAILABLE,
        darkTheme: Boolean = false,
    ) {
        runBlocking {
            db.import(MIXED_PACK)
            if (withAdvanced) db.import(ADVANCED_PACK)
        }
        settings.settings.update { it.copy(practiceSet = set) }
        val viewModel = PracticeSetViewModel(db.repository, settings, sessions, saved)
        restoration.setContent {
            val content = @Composable {
                SpanigationTheme(darkTheme) {
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    PracticeSetScreen(
                        state, viewModel, onBack = { closed++ },
                        isFromQuizzes = !forPractice, canListen = canListen, speechSupport = speech,
                        onOpenPractice = { practiceOpened++ },
                    )
                }
            }
            if (isNarrow) {
                DeviceConfigurationOverride(
                    DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 640.dp)) then
                        DeviceConfigurationOverride.FontScale(2f),
                ) { content() }
            } else {
                content()
            }
        }
    }

    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), TIMEOUT)

    /** A choice in an open sheet. */
    private fun row(text: String) = compose.onNode(hasText(text) and (isToggleable() or isSelectable())).performScrollTo()

    private fun button(text: String) = compose.onNode(hasText(text) and hasClickAction() and !isToggleable())

    /** Opens the sheet of one summary row, whose text also names what is chosen. */
    private fun openSheet(title: String) {
        button(title).performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText(title) and isHeading(), TIMEOUT)
    }

    private fun closeSheet() {
        Espresso.pressBack()
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
    }

    private fun inSheet(title: String, act: () -> Unit) {
        openSheet(title)
        act()
        closeSheet()
    }

    private fun apply() {
        compose.onNodeWithText("Zastosuj").performClick()
        compose.waitUntil(TIMEOUT) { closed == 1 }
    }

    private fun waitForPractice() = compose.waitUntil(TIMEOUT) {
        compose.waitForIdle()
        practiceOpened == 1
    }

    private fun openRound(): Session? = runBlocking { sessions.resume(ItemKind.FORM) }

    @Test
    fun choicesComeFromTheLibraryWithoutWithdrawnContent() = runBlocking {
        db.import(MIXED_PACK)
        val tenses = listOf(
            VerbCategory.PRESENT, VerbCategory.PRETERITE, VerbCategory.IMPERFECT,
            VerbCategory.SUBJUNCTIVE_IMPERFECT, VerbCategory.GERUND,
        )
        val all = PracticeChoices(tenses, lastRank = 20, unrankedVerbs = 2, hasUnknownRegularity = true)
        assertEquals(all, db.repository.practiceChoices())
        db.execute("UPDATE verbs SET active = 0 WHERE id IN ('ir', 'oir')")
        val left = listOf(VerbCategory.PRESENT, VerbCategory.PRETERITE, VerbCategory.SUBJUNCTIVE_IMPERFECT)
        assertEquals(PracticeChoices(left, lastRank = 1, unrankedVerbs = 1), db.repository.practiceChoices())
    }

    @Test
    fun theCountFollowsEveryChoiceAndOnlyApplyingStoresIt() {
        open()
        waitFor("W zestawie: 6 kart · 4 czasowniki")
        openSheet("Czasy")
        row("Oznajmujący").assertIsOn().performClick().assertIsOff()
        waitFor("W zestawie: 2 karty · 2 czasowniki")
        row("Presente").assertIsOff().performClick().assertIsOn()
        row("Oznajmujący").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Indeterminate),
        )
        waitFor("W zestawie: 3 karty · 3 czasowniki")
        closeSheet()
        openSheet("Osoby i zaimki")
        row("Wszystkie osoby").performClick()
        waitFor("Wybierz co najmniej jeden czas i jedną osobę.")
        compose.onNodeWithText("Zastosuj").assertDoesNotExist()
        row("vosotros/as").performClick()
        waitFor("W zestawie: 1 karta · 1 czasownik")
        closeSheet()
        button("Osoby i zaimki").assert(hasText("vosotros/as"))
        assertEquals("Nothing is stored before applying", FormFilter(), stored)

        compose.onNodeWithText("Zastosuj").assertHeightIsAtLeast(48.dp).performClick()
        compose.waitUntil(TIMEOUT) { closed == 1 }
        val tenses = setOf(VerbCategory.PRESENT, VerbCategory.SUBJUNCTIVE_IMPERFECT, VerbCategory.GERUND)
        assertEquals(FormFilter(categories = tenses, persons = setOf(Person.SECOND_PLURAL)), stored)
    }

    /** MIXED_PACK: *ser* is irregular, *levantarse* regular and pronominal, and nothing is known about *ir* and *oír*. */
    @Test
    fun kindsOfVerbsNarrowTheSet() {
        open()
        waitFor("W zestawie: 6 kart · 4 czasowniki")
        openSheet("Typ zmian i końcówki")
        row("Bez danych").assertIsOn().performClick().assertIsOff()
        waitFor("W zestawie: 3 karty · 2 czasowniki")
        row("Regularne").performClick()
        waitFor("W zestawie: 2 karty · 1 czasownik")
        row("Nieregularne").performClick()
        waitFor("Wybierz co najmniej jedną grupę w części „Regularność”.")
        closeSheet()
        button("Typ zmian i końcówki").assert(hasText("Nic nie wybrano"))
        compose.onNodeWithText("Zastosuj").assertDoesNotExist()
        button("Wyczyść ograniczenia").performScrollTo().performClick()
        waitFor("W zestawie: 6 kart · 4 czasowniki")

        openSheet("Typ zmian i końcówki")
        row("Tylko zwrotne (-se)").performClick().assertIsSelected()
        waitFor("W zestawie: 1 karta · 1 czasownik")
        row("Bez zwrotnych").performClick()
        waitFor("W zestawie: 5 kart · 3 czasowniki")
        row("-er").performClick()
        waitFor("W zestawie: 3 karty · 2 czasowniki")
        closeSheet()
        button("Typ zmian i końcówki").assert(hasText("Bez zwrotnych · -ar/-ir"))
        apply()
        assertEquals(
            FormFilter(pronominal = FormFilter.NON_PRONOMINAL_OR_UNKNOWN, endings = setOf("ar", "ir")), stored,
        )
    }

    @Test
    fun favouritesAloneCanBePractised() {
        runBlocking { db.repository.setFavorite("oir", true) }
        open()
        waitFor("W zestawie: 6 kart")
        inSheet("Czasowniki i listy") { row("Tylko ulubione (1)").assertIsOff().performClick().assertIsOn() }
        waitFor("W zestawie: 1 karta · 1 czasownik")
        apply()
        assertEquals(FormFilter(favoritesOnly = true), stored)
    }

    @Test
    fun pronounsAndVosotrosCanBeLeftOut() {
        open()
        waitFor("W zestawie: 6 kart")
        openSheet("Osoby i zaimki")
        row("Pomiń vosotros/as").assertIsOff().performClick().assertIsOn()
        row("vosotros/as").assertIsOff()
        row("Pomiń vosotros/as").performClick().assertIsOff()
        compose.onNodeWithText("ustedes").assertDoesNotExist()
        button("Wybierz pojedyncze zaimki").performScrollTo().performClick()
        for (pronoun in listOf("ellos", "ellas")) row(pronoun).assertIsOn().performClick().assertIsOff()
        row("ellos / ellas / ustedes").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Indeterminate),
        )
        closeSheet()
        waitFor("W zestawie: 6 kart")
        apply()
        assertEquals(PracticeSetDraft.ALL_PERSONS.flatMap { it.pronouns }.toSet() - "ellos" - "ellas", stored.pronouns)
        assertEquals("Forms without a person stay", Person.entries.toSet(), stored.persons)
    }

    @Test
    fun everyTenseHasASentenceWithItsForm() {
        open()
        waitFor("W zestawie: 6 kart")
        openSheet("Czasy")
        val sentence = "Ellos hablan despacio en clase."
        compose.onNode(hasText("Presente") and hasText(sentence) and hasClickAction()).performScrollTo().assertIsOn()
        val text = compose.onNodeWithText(sentence, useUnmergedTree = true).fetchSemanticsNode().config[SemanticsProperties.Text].single()
        val bold = text.spanStyles.single { it.item.fontWeight == FontWeight.Bold }
        assertEquals("hablan", text.substring(bold.start, bold.end))
        assertEquals(SpanishLocale, text.spanStyles.single { it.item.localeList != null }.item.localeList)
        compose.onNodeWithText("Pokaż czasy zaawansowane").assertDoesNotExist()
    }

    @Test
    fun advancedTensesJoinTheSetOnlyWhenChosen() {
        open(withAdvanced = true)
        waitFor("W zestawie: 6 kart · 4 czasowniki")
        openSheet("Czasy")
        compose.onNodeWithText("Futuro compuesto").assertDoesNotExist()
        row("Pokaż czasy zaawansowane").assertIsOff().performClick().assertIsOn()
        waitFor("W zestawie: 6 kart · 4 czasowniki")
        row("Futuro compuesto").assertIsOff().performClick().assertIsOn()
        waitFor("W zestawie: 7 kart · 4 czasowniki")
        row("Pokaż czasy zaawansowane").performClick()
        waitFor("W zestawie: 6 kart · 4 czasowniki")
        row("Pokaż czasy zaawansowane").performClick()
        row("Futuro compuesto").assertIsOff().performClick()
        closeSheet()
        apply()
        assertEquals(FormFilter(withAdvanced = true), stored)
    }

    /** MIXED_PACK has one gerund. */
    @Test
    fun formsWithoutAPersonCanBeKeptWithSomePersons() {
        open()
        waitFor("W zestawie: 6 kart")
        openSheet("Osoby i zaimki")
        val include = "Dołącz formy nieosobowe"
        compose.onNodeWithText(include).assertDoesNotExist()
        row("Wszystkie osoby").performClick()
        waitFor("Wybierz co najmniej jeden czas i jedną osobę.")
        row(include).assertIsOff().performClick().assertIsOn()
        waitFor("W zestawie: 1 karta · 1 czasownik")
        closeSheet()
        button("Osoby i zaimki").assert(hasText("Formy nieosobowe"))
        apply()
        assertEquals(FormFilter(persons = setOf(Person.NONE)), stored)
    }

    @Test
    fun aStoredSetIsShownAndCanBeCleared() {
        open(FormFilter(categories = setOf(VerbCategory.PRESENT), maxRank = 50))
        // Neither verb with a place in the ranking has a form in this tense.
        waitFor("Brak pasujących kart.")
        inSheet("Czasy") { row("Pretérito imperfecto").assertIsOff() }
        openSheet("Czasowniki i listy")
        row("Miejsca 1–50 w rankingu").assertIsSelected()
        row("Także czasowniki spoza rankingu (2)").assertIsOff().performClick()
        waitFor("W zestawie: 1 karta · 1 czasownik")
        closeSheet()
        button("Czasowniki i listy").assert(hasText("Miejsca 1–50 i czasowniki spoza rankingu"))
        button("Wyczyść ograniczenia").performScrollTo().performClick()
        waitFor("W zestawie: 6 kart · 4 czasowniki")
        compose.onNodeWithText("Wyczyść ograniczenia").assertDoesNotExist()
        apply()
        assertEquals(FormFilter(), stored)
    }

    @Test
    fun aFailedSaveKeepsTheScreenAndCanBeRepeated() {
        settings.failWrites = true
        open()
        waitFor("W zestawie: 6 kart")
        inSheet("Osoby i zaimki") { row("tú").performClick() }
        compose.onNodeWithText("Zastosuj").performClick()
        waitFor("Nie udało się zapisać zestawu. Został poprzedni.")
        assertEquals(0, closed)
        settings.failWrites = false
        apply()
        assertEquals(5, stored.persons.size)
    }

    // Several verbs and kinds of changes

    @Test
    fun verbsArePickedOneByOneAndByAList() {
        runBlocking { saved.saveList("Na zajęcia", listOf("ser", "ir", "gone")) }
        open(FormFilter(verbIds = setOf("oir")))
        waitFor("W zestawie: 1 karta · 1 czasownik")
        openSheet("Czasowniki i listy")
        waitFor("1 wybrany czasownik")
        row("Na zajęcia").assertIsOff().performClick().assertIsOn()
        waitFor("4 wybrane czasowniki")
        waitFor("1 wybranego czasownika nie ma teraz w bibliotece.")
        waitFor("W zestawie: 5 kart · 3 czasowniki")
        reach("oír").assertIsOn().performClick().assertIsOff()
        reach("ser").assertIsOn()
        closeSheet()
        button("Czasowniki i listy").assert(hasText("Lista: Na zajęcia (3)"))
        apply()
        assertEquals("The verb that is gone stays too", FormFilter(verbIds = setOf("ser", "ir", "gone")), stored)
    }

    @Test
    fun aVerbIsFoundByItsMeaningAndEveryChoiceCanBeCleared() {
        open()
        waitFor("W zestawie: 6 kart")
        openSheet("Czasowniki i listy")
        reach("levantarse")
        sheetList().performScrollToNode(hasSetTextAction())
        compose.onNode(hasSetTextAction()).performTextInput("slysz")
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasText("levantarse")).fetchSemanticsNodes().isEmpty() }
        // Without scrolling, because the keyboard must not cover what has been found.
        val found = compose.onNode(hasText("oír") and isToggleable())
        waitUntilStill(found)
        found.performClick().assertIsOn()
        waitFor("W zestawie: 1 karta · 1 czasownik")
        sheetList().performScrollToNode(hasSetTextAction())
        compose.onNode(hasSetTextAction()).performTextInput("zzz")
        waitFor("Nic nie pasuje do „slyszzzz”.")
        sheetList().performScrollToNode(hasText("Wszystkie czasowniki"))
        row("Wszystkie czasowniki").assertIsNotSelected().performClick().assertIsSelected()
        waitFor("W zestawie: 6 kart · 4 czasowniki")
    }

    /** MIXED_PACK explains only both answers of *ser* in one tense. */
    @Test
    fun kindsOfChangesAreChipsThatMayAllBeOff() {
        open()
        waitFor("W zestawie: 6 kart")
        openSheet("Typ zmian i końcówki")
        row("Silnie nieregularna").assertIsOff().performClick().assertIsOn()
        waitFor("W zestawie: 1 karta · 1 czasownik")
        row("Silnie nieregularna").performClick().assertIsOff()
        waitFor("W zestawie: 6 kart")
        for (kind in listOf("Regularna", "Inny zapis akcentu", "Zmiana pisowni", "Zmiana w temacie", "Silnie nieregularna")) row(kind).performClick()
        waitFor("W zestawie: 1 karta · 1 czasownik")
        closeSheet()
        apply()
        assertEquals(FormFilter(changeKinds = ChangeKind.entries.toSet()), stored)
    }

    @Test
    fun listsAreMadeChangedAndDeleted() {
        open(FormFilter(verbIds = setOf("ser")))
        waitFor("W zestawie: 2 karty")
        openSheet("Czasowniki i listy")
        button("Nowa lista").performScrollTo().performClick()
        waitFor("Nazwa listy")
        button("Zapisz", inSheet = true).performClick()
        waitFor("Wpisz nazwę.")
        compose.onNode(hasSetTextAction() and hasText("Nazwa listy")).performTextInput("Ruch")
        reach("ir").assertIsOff().performClick().assertIsOn()
        sheetList().performScrollToNode(hasText("Anuluj"))
        button("Zapisz", inSheet = true).performClick()
        waitFor("Edytuj: Ruch")
        row("Ruch").assertIsOn()
        assertEquals(setOf("ser", "ir"), lists().single().verbIds)
        waitFor("W zestawie: 4 karty · 2 czasowniki")

        named("Edytuj: Ruch").performScrollTo().performClick()
        waitFor("Edytuj listę")
        reach("ser").assertIsOn().performClick()
        sheetList().performScrollToNode(hasText("Anuluj"))
        button("Zapisz", inSheet = true).performClick()
        waitFor("W zestawie: 2 karty · 1 czasownik")
        assertEquals("Ruch" to setOf("ir"), lists().single().run { name to verbIds })

        named("Usuń: Ruch").performScrollTo().performClick()
        waitFor("Usunąć „Ruch”?")
        button("Usuń").performClick()
        waitFor("Nie masz jeszcze własnych list.")
        assertEquals(0, lists().size)
        waitFor("1 wybrany czasownik")
    }

    @Test
    fun aListOpensAtItsNameAfterASearch() {
        runBlocking {
            // More lists and verbs than fit on the screen, so that the sheet has to be scrolled to the buttons.
            for (number in 1..8) saved.saveList("Lista $number", listOf("ser"))
            saved.saveList("Ruch", listOf("ir"))
            val verbs = (1..40).joinToString { """{"id": "ver$it", "lemma": "ver$it", "pl": "widzieć"}""" }
            db.import("""{"schemaVersion": 1, "packId": "many-01", "titlePl": "Dużo", "locale": "es-ES", "source": "test",
                "verbs": [$verbs], "forms": [], "exercises": []}""")
        }
        open()
        waitFor("W zestawie: 6 kart")
        openSheet("Czasowniki i listy")
        for (open in listOf("Nowa lista", "Edytuj: Ruch")) {
            sheetList().performScrollToNode(hasSetTextAction())
            compose.onNode(hasSetTextAction()).performTextReplacement("r")
            compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasText("oír") and isToggleable()).fetchSemanticsNodes().isNotEmpty() }
            // Hides the keyboard. While that one still moves, the sheet goes back to the search field.
            compose.onNode(hasSetTextAction()).performImeAction()
            compose.waitUntil(TIMEOUT) {
                runCatching {
                    sheetList().performScrollToNode(hasText(open))
                    button(open).performScrollTo().assertIsDisplayed().performClick()
                }.isSuccess
            }
            val name = compose.onNode(hasSetTextAction() and hasText("Nazwa listy"))
            compose.waitUntil(TIMEOUT) { name.isDisplayed() }
            button("Zapisz", inSheet = true).assertIsDisplayed()
            button("Anuluj").performClick()
            compose.waitUntil(TIMEOUT) { compose.onNode(hasText("Czasowniki i listy") and isHeading()).isDisplayed() }
        }
    }

    // The second step and the round

    @Test
    fun aRoundStartsWithItsOwnMethodAndLengthAndSettingsStay() {
        open(forPractice = true)
        waitFor("W zestawie: 6 kart")
        val before = settings.settings.value
        compose.onNodeWithText("Zastosuj").assertDoesNotExist()
        tile("W myślach").assertIsSelected()
        tile("Wpisuję").performClick().assertIsSelected()
        button("Liczba pytań").assert(hasText("Domyślna (10)"))
        inSheet("Liczba pytań") { row("5").performClick().assertIsSelected() }
        button("Liczba pytań").assert(hasText("5 (jednorazowo)"))
        button("Ćwicz").performClick()
        waitForPractice()
        val round = checkNotNull(openRound())
        assertEquals(AnswerMethod.TYPED to 5, round.answerMethod to round.questions.size)
        assertEquals(before, settings.settings.value)
        assertEquals(0, closed)
    }

    @Test
    fun onlyMethodsThatWorkAreOffered() {
        settings.settings.update { it.copy(answerMethod = AnswerMethod.AUDIO_ONLY) }
        open(forPractice = true, canListen = false, speech = SpeechSupport.LANGUAGE_MISSING)
        waitFor("W zestawie: 6 kart")
        for (method in listOf("W myślach", "Wpisuję", "Wybieram")) tile(method).assertHeightIsAtLeast(48.dp)
        for (method in listOf("Ze słuchu", "Mówię")) compose.onNodeWithText(method).assertDoesNotExist()
        tile("W myślach").assertIsSelected()
    }

    @Test
    fun fromTheQuizzesThereIsOnlyTheFirstStep() {
        open(speech = SpeechSupport.READY)
        waitFor("W zestawie: 6 kart")
        for (text in listOf("2. Jak ćwiczyć", "Liczba pytań", "Mówię", "Ćwicz")) compose.onNodeWithText(text).assertDoesNotExist()
        apply()
        assertEquals(null, openRound())
    }

    @Test
    fun anOpenRoundIsEndedOnlyAfterAsking() {
        open(forPractice = true)
        val old = runBlocking { sessions.start(SessionRequest(ItemKind.FORM)) as StartResult.Started }.session
        waitFor("W zestawie: 6 kart")
        // The gerund goes too, because it has no person.
        inSheet("Osoby i zaimki") { row("vosotros/as").performClick() }
        waitFor("W zestawie: 4 karty")
        button("Ćwicz").performClick()
        waitFor("Zakończyć otwartą rundę?")
        button("Anuluj").performClick()
        compose.waitUntilDoesNotExist(hasText("Zakończyć otwartą rundę?"), TIMEOUT)
        assertEquals(old.id to FormFilter(), openRound()?.id to stored)

        button("Ćwicz").performClick()
        waitFor("Zakończyć otwartą rundę?")
        button("Zakończ i ćwicz").performClick()
        waitForPractice()
        assertNotEquals(old.id, openRound()?.id)
        assertEquals(PracticeSetDraft.ALL_PERSONS.toSet() - Person.SECOND_PLURAL, stored.persons)
    }

    /** Everything has been learned today, so neither the stored set nor the open round may change. */
    @Test
    fun withNothingDueNothingChanges() {
        open(forPractice = true)
        val reviews = RoomReviewRepository(db.database, TestDatabase.clock) { ZoneOffset.UTC }
        runBlocking {
            val only = SessionRequest(ItemKind.FORM, SessionFilter(FormFilter(persons = setOf(Person.SECOND_PLURAL))))
            val round = (sessions.start(only) as StartResult.Started).session
            sessions.reveal(round.current!!.key)
            reviews.grade(round.current!!.key, Answer.SelfAssessed(true))
            sessions.close(round.id)
        }
        waitFor("W zestawie: 6 kart")
        openSheet("Osoby i zaimki")
        row("Wszystkie osoby").performClick()
        row("vosotros/as").performClick()
        closeSheet()
        waitFor("W zestawie: 1 karta")
        button("Ćwicz").performClick()
        waitFor("Na dziś wszystko powtórzone. Najbliższa powtórka: ")
        assertEquals(FormFilter() to 0, stored to practiceOpened)
        tile("Wpisuję").performClick()
        compose.waitUntilDoesNotExist(hasText("Na dziś wszystko powtórzone", substring = true), TIMEOUT)
    }

    // Saved sets

    @Test
    fun aSetIsSavedLoadedReplacedAndStartedAtOnce() {
        open(FormFilter(maxRank = 10), forPractice = true)
        waitFor("W zestawie: 2 karty · 1 czasownik")
        tile("Wpisuję").performClick()
        button("Zapisane (0)").performClick()
        waitFor("Nie masz jeszcze zapisanych zestawów.")
        closeSheet()
        button("Zapisz").performClick()
        waitFor("Nazwa zestawu")
        button("Zapisz", inSheet = true).performClick()
        waitFor("Wpisz nazwę.")
        compose.onNode(hasSetTextAction()).performTextInput("Tylko ser")
        button("Zapisz", inSheet = true).performClick()
        waitFor("Zapisane (1)")
        assertEquals("Saving is not applying", FormFilter(maxRank = 10), stored)

        button("Wyczyść ograniczenia").performScrollTo().performClick()
        waitFor("W zestawie: 6 kart")
        button("Zapisane (1)").performClick()
        waitFor("Zapisane zestawy")
        button("Tylko ser").performClick()
        waitFor("W zestawie: 2 karty · 1 czasownik")
        tile("Wpisuję").assertIsSelected()

        tile("Wybieram").performClick()
        button("Zapisz").performClick()
        waitFor("Zapisz jako nowy")
        button("Nadpisz „Tylko ser”").performClick()
        compose.waitUntil(TIMEOUT) { sets().singleOrNull()?.answerMethod == AnswerMethod.MULTIPLE_CHOICE }

        button("Wyczyść ograniczenia").performScrollTo().performClick()
        waitFor("W zestawie: 6 kart")
        button("Zapisane (1)").performClick()
        named("Ćwicz: Tylko ser").performClick()
        waitForPractice()
        assertEquals(AnswerMethod.MULTIPLE_CHOICE to 2, openRound()!!.run { answerMethod to questions.size })
        assertEquals(FormFilter(maxRank = 10), stored)
        assertEquals("The setting stays", AnswerMethod.IN_MIND, settings.settings.value.answerMethod)
    }

    @Test
    fun savedSetsAreRenamedAndDeletedAndAnUnreadableOneIsNamed() {
        runBlocking { saved.saveSet("Pierwszy", FormFilter(maxRank = 10), questionCount = 15) }
        db.execute("INSERT INTO saved_sets VALUES ('bad', 'Zły', '{', NULL, NULL, 0)")
        open()
        waitFor("Zapisane (2)")
        button("Zapisane (2)").performClick()
        waitFor("Miejsca 1–10 w rankingu · Liczba pytań: 15 · 20 grudnia")
        waitFor("Ta wersja aplikacji nie umie odczytać tego zestawu.")
        named("Wczytaj: Pierwszy").assertExists()
        named("Wczytaj: Zły").assertDoesNotExist()

        named("Zmień nazwę: Pierwszy").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Nowy")
        button("Zapisz", inSheet = true).performClick()
        waitFor("Nowy")
        named("Usuń: Zły").performClick()
        waitFor("Usunąć „Zły”?")
        button("Anuluj").performClick()
        assertEquals(2, sets().size)
        named("Usuń: Zły").performClick()
        button("Usuń").performClick()
        compose.waitUntil(TIMEOUT) { sets().map { it.name } == listOf("Nowy") }
        named("Wczytaj: Nowy").performClick()
        waitFor("W zestawie: 2 karty · 1 czasownik")
    }

    @Test
    fun anOpenSheetSurvivesRecreation() {
        open(forPractice = true)
        waitFor("W zestawie: 6 kart")
        openSheet("Osoby i zaimki")
        row("tú").performClick().assertIsOff()
        restoration.emulateSavedInstanceStateRestore()
        waitFor("Pomiń vosotros/as")
        row("tú").assertIsOff()
    }

    @Test
    fun narrowLightScreenWithLargeTextReachesEverything() = narrowScreen(darkTheme = false)

    @Test
    fun narrowDarkScreenWithLargeTextReachesEverything() = narrowScreen(darkTheme = true)

    private fun narrowScreen(darkTheme: Boolean) {
        open(FormFilter(maxRank = 50), isNarrow = true, forPractice = true, speech = SpeechSupport.READY, darkTheme = darkTheme)
        waitFor("W zestawie: 4 karty")
        for (text in listOf("Czasy", "Osoby i zaimki", "Czasowniki i listy", "Typ zmian i końcówki", "Liczba pytań", "Wyczyść ograniczenia")) {
            button(text).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        for (text in listOf("W myślach", "Wpisuję", "Wybieram", "Ze słuchu", "Mówię")) {
            tile(text).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        for (text in listOf("Zapisane (0)", "Zapisz", "Ćwicz")) button(text).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        // The bar must leave most of the screen to the choices. It also keeps clear of the system's own buttons, up to 48 dp.
        val list = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy))
        list.assertHeightIsAtLeast(440.dp)
    }

    private fun tile(text: String) = compose.onNode(hasText(text) and isSelectable()).performScrollTo()

    /** An action on one of many things alike, by the name that a screen reader says. */
    private fun named(text: String) = compose.onNode(hasText(text) and hasClickAction())

    /** With [inSheet] the one above the screen, which has a button of the same name in its bar. */
    private fun button(text: String, inSheet: Boolean) =
        if (inSheet) compose.onNode(hasText(text) and hasClickAction() and hasAnyAncestor(isDialog())) else button(text)

    /** Visible, and in one place for a while: a sheet moves together with the keyboard, which no test rule waits for. */
    private fun waitUntilStill(node: SemanticsNodeInteraction) {
        var place: Rect? = null
        var since = 0L
        compose.waitUntil(TIMEOUT) {
            val now = if (node.isDisplayed()) node.fetchSemanticsNode().boundsInWindow else null
            if (now != place) {
                place = now
                since = SystemClock.uptimeMillis()
            }
            now != null && SystemClock.uptimeMillis() - since >= STILL
        }
    }

    private fun sheetList() = compose.onNode(hasScrollToNodeAction())

    /** A verb of the long list in a sheet. */
    private fun reach(verb: String): SemanticsNodeInteraction {
        val matcher = hasText(verb) and isToggleable()
        sheetList().performScrollToNode(matcher)
        return compose.onNode(matcher)
    }

    private fun sets() = runBlocking { saved.sets.first() }

    private fun lists() = runBlocking { saved.lists.first() }

    private companion object {
        const val TIMEOUT = 15_000L

        /** Longer than the keyboard needs to begin to move and to stop. */
        const val STILL = 1_000L

        const val ADVANCED_PACK = """{"schemaVersion": 1, "packId": "advanced-01", "titlePl": "Rzadsze", "locale": "es-ES",
            "source": "test", "verbs": [], "exercises": [],
            "forms": [{"id": "ser.futperf.1sg", "verbId": "ser", "category": "ind.futperf", "person": "1sg", "answers": ["habré sido"]}]}"""
    }
}
