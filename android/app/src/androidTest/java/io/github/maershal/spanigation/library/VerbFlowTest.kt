package io.github.maershal.spanigation.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.data.library.RoomSavedSetsRepository
import io.github.maershal.spanigation.db.CountingLibrary
import io.github.maershal.spanigation.db.EXAMPLES_PACK
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.PracticeExclusions
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.ui.library.VerbContent
import io.github.maershal.spanigation.ui.library.VerbLists
import io.github.maershal.spanigation.ui.library.VerbListsViewModel
import io.github.maershal.spanigation.ui.library.VerbScreen
import io.github.maershal.spanigation.ui.library.VerbViewModel
import io.github.maershal.spanigation.ui.library.verbContent
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real table of tenses, view model and database. [TENSES_PACK] is test data and never reaches the app. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class VerbFlowTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private class FakeSpeaker : Speaker {
        override val isAvailable = MutableStateFlow(true)
        override val isSearching = MutableStateFlow(false)
        val heard = mutableListOf<String>()
        override fun prepare() = Unit
        override fun setRate(rate: Float) = Unit
        override fun toggle(text: String) { heard += text }
        override fun stop() = Unit
    }

    private val restoration by lazy { StateRestorationTester(compose) }
    private val speaker = FakeSpeaker()
    private val saved = SavedStateHandle()
    private lateinit var viewModel: VerbViewModel
    private var backs = 0
    private val ownLists by lazy { RoomSavedSetsRepository(db.database.savedSetsDao(), TestDatabase.clock) }

    private fun open(
        withManyTenses: Boolean = true,
        withSentences: Boolean = false,
        start: VerbCategory? = null,
        startForm: String? = null,
        size: DpSize? = null,
        fontScale: Float = 1f,
        darkTheme: Boolean = false,
    ) {
        runBlocking {
            db.loadStarterDeck()
            if (withManyTenses) db.import(TENSES_PACK)
            if (withSentences) db.import(SENTENCES_PACK)
        }
        viewModel = VerbViewModel("salir", start, db.repository, speaker, saved, startForm)
        val lists = VerbListsViewModel("salir", ownLists)
        restoration.setContent {
            val content = @Composable {
                SpanigationTheme(darkTheme) {
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    val listsState by lists.state.collectAsStateWithLifecycle()
                    VerbScreen(
                        state, viewModel, R.string.tenses_back_to_list, onBack = { backs++ },
                        lists = VerbLists(listsState, lists::setInList, lists::create),
                    )
                }
            }
            if (size == null) {
                content()
            } else {
                DeviceConfigurationOverride(
                    DeviceConfigurationOverride.ForcedSize(size) then DeviceConfigurationOverride.FontScale(fontScale),
                ) { content() }
            }
        }
        waitFor(hasText("salir"))
    }

    /** The process ends and the app starts again: only the saved state and the database are left. */
    private fun restart() {
        val left = SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) })
        viewModel = VerbViewModel("salir", null, db.repository, speaker, left)
        restoration.emulateSavedInstanceStateRestore()
    }

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntilExactlyOneExists(matcher, TIMEOUT)

    private fun scrollTo(matcher: SemanticsMatcher) {
        compose.waitUntil(TIMEOUT) {
            runCatching { compose.onNode(hasScrollToNodeAction()).performScrollToNode(matcher) }.isSuccess ||
                runCatching { compose.onNode(matcher).assertIsDisplayed() }.isSuccess
        }
    }

    /** What has just changed may be outside the screen, and then the list does not hold it. */
    private fun reach(matcher: SemanticsMatcher) = compose.waitUntil(TIMEOUT) { runCatching { scrollTo(matcher) }.isSuccess }

    private fun header(tense: String) = hasText(tense) and isHeading() and hasClickAction()

    /** One of the tenses above the examples. */
    private fun choice(label: String) = hasText(label) and isSelectable()

    private fun tap(matcher: SemanticsMatcher) {
        scrollTo(matcher)
        compose.onNode(matcher).performClick()
        compose.waitForIdle()
    }

    private fun assertHeader(tense: String, isOpen: Boolean) {
        scrollTo(header(tense))
        compose.onNode(header(tense)).assert(hasStateDescription(if (isOpen) "rozwinięta" else "zwinięta"))
    }

    private fun top(matcher: SemanticsMatcher) = compose.onNode(matcher).fetchSemanticsNode().positionInRoot.y

    @Test
    fun starterVerbHasOneRealTenseAndSaysWhatIsMissing() {
        open(withManyTenses = false)
        compose.onNodeWithText("Oznajmujący").assertIsSelected()
        assertHeader(PRETERITE, isOpen = false)
        compose.onNode(header("Presente")).assertDoesNotExist()
        scrollTo(hasText("Brak danych"))
        compose.onNode(hasText("Brak danych") and hasText("Presente · Pretérito imperfecto", substring = true)).assertIsDisplayed()

        tap(header(PRETERITE))
        waitFor(hasText("salió"))
        for (tab in listOf("Łączący", "Inne")) {
            tap(hasText(tab))
            waitFor(hasText(NOTHING))
            compose.onNode(isHeading() and hasClickAction()).assertDoesNotExist()
        }
        tap(hasText("Oznajmujący"))
        assertHeader(PRETERITE, isOpen = true)
    }

    @Test
    fun severalTensesAndPersonsStayUnfoldedTogether() {
        open()
        tap(header("Presente"))
        tap(header(PRETERITE))
        assertHeader("Presente", isOpen = true)
        assertHeader(PRETERITE, isOpen = true)
        // The same form of the same person in two tenses still gives two different buttons.
        for (tense in listOf(0, 1)) {
            scrollTo(hasText(listOf("salgo", "salí")[tense]))
            val rows = hasText("salimos") and hasClickAction()
            if (tense == 0) {
                scrollTo(rows)
                compose.onAllNodes(rows)[0].performClick()
            } else {
                scrollTo(hasText("salisteis"))
                val all = compose.onAllNodes(rows)
                all[all.fetchSemanticsNodes().lastIndex].performClick()
            }
            compose.waitForIdle()
        }
        assertEquals(setOf("salir.pres.1pl", "salir.pret.1pl"), viewModel.state.value.place.openForms)
        tap(hasText("Posłuchaj: salimos, nosotros/as, $PRETERITE"))
        tap(hasText("Posłuchaj: salimos, nosotros/as, Presente"))
        assertEquals(listOf("salimos", "salimos"), speaker.heard)

        tap(header("Presente"))
        assertHeader("Presente", isOpen = false)
        assertHeader(PRETERITE, isOpen = true)
        restart()
        assertHeader("Presente", isOpen = false)
        assertHeader(PRETERITE, isOpen = true)
        assertEquals(setOf("salir.pres.1pl", "salir.pret.1pl"), viewModel.state.value.place.openForms)
    }

    @Test
    fun otherGroupsAreHonestAboutPersonsVariantsAndGaps() {
        open()
        tap(hasText("Łączący"))
        tap(header("Imperfecto de subjuntivo"))
        compose.onNode(header("Imperfecto de subjuntivo") and hasText("Formy: 1 z 6")).assertExists()
        tap(hasText("saliera / saliese"))
        scrollTo(hasText("Odrzuć -ir, dodaj -iera."))
        waitFor(hasText("Brak objaśnienia budowy"))
        waitFor(hasText("Posłuchaj: saliese, yo, Imperfecto de subjuntivo"))

        tap(hasText("Inne"))
        tap(header("Imperativo afirmativo"))
        waitFor(hasText("Nie dotyczy: Przykład testowy"))
        waitFor(hasText("usted") and hasText("Brak danych"))
        compose.onNodeWithText("yo").assertDoesNotExist()
        tap(header("Gerundio"))
        scrollTo(hasText("Forma nieosobowa"))
        tap(hasText("saliendo"))
        waitFor(hasText("Posłuchaj: saliendo, Gerundio"))
        assertHeader("Imperativo afirmativo", isOpen = true)
    }

    @Test
    fun noteOpensAndReturnsToTheSamePlace() {
        open()
        val before = db.dump()
        tap(header("Presente"))
        tap(header(PRETERITE))
        // The forms are read after the tap, and until then there is nothing to scroll.
        waitFor(hasText("salgo"))
        waitFor(hasText("salieron"))
        scrollTo(NOTE)
        val unscrolled = top(NOTE)
        compose.onNode(hasScrollToNodeAction()).performTouchInput { swipeUp(startY = centerY, endY = centerY - 400f) }
        compose.waitForIdle()
        val place = viewModel.state.value.place
        val position = top(NOTE)
        assertTrue("$unscrolled → $position", position < unscrolled - 100)

        compose.onNode(NOTE).assertHeightIsAtLeast(48.dp).performClick()
        waitFor(hasText("Wskazówki"))
        waitFor(hasText("él / ella / usted, -ar: -ó, -er: -ió, -ir: -ió"))
        // Rotation and the end of the process.
        restart()
        waitFor(hasText("Wskazówki"))
        compose.onNodeWithText("Posłuchaj: Ayer comí pizza.").performScrollTo().performClick()
        assertEquals("Ayer comí pizza.", speaker.heard.last())
        Espresso.pressBack()
        waitFor(NOTE)
        assertEquals(place, viewModel.state.value.place)
        assertEquals(position, top(NOTE), 1f)
        compose.onNode(NOTE).assertIsFocused()

        compose.onNode(NOTE).performClick()
        waitFor(hasText("Wróć do czasów"))
        compose.onNodeWithText("Wróć do czasów").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        waitFor(NOTE)
        compose.onNode(NOTE).assertIsFocused()
        assertEquals(position, top(NOTE), 1f)
        assertEquals(0, backs)
        assertEquals("Looking around writes nothing", before, db.dump())
    }

    @Test
    fun aTenseWithoutANoteStillShowsHowItIsFormed() {
        open()
        tap(hasText("O czasie: Presente"))
        waitFor(hasText("yo, -ar: -o, -er: -o, -ir: -o"))
        waitFor(hasText("Brak notki o tym czasie."))
        compose.onNodeWithText("Posłuchaj: Ellos hablan despacio en clase.").performScrollTo().performClick()
        assertEquals(listOf("Ellos hablan despacio en clase."), speaker.heard)
        restart()
        waitFor(hasText("Brak notki o tym czasie."))
        Espresso.pressBack()
        waitFor(header("Presente"))
        assertEquals(0, backs)
    }

    @Test
    fun advancedTensesAreFoldedAwayUntilAskedFor() {
        open()
        compose.onNodeWithText("Pokaż czasy zaawansowane").assertDoesNotExist()
        runBlocking { db.import(ADVANCED_PACK) }
        val switch = hasText("Pokaż czasy zaawansowane")
        reach(switch)
        compose.onNode(header("Futuro compuesto")).assertDoesNotExist()
        compose.onNode(switch).assertIsOff().assertHeightIsAtLeast(48.dp).performClick()
        reach(header("Futuro compuesto"))
        restart()
        reach(header("Futuro compuesto"))
        tap(switch)
        compose.onNode(header("Futuro compuesto")).assertDoesNotExist()
    }

    @Test
    fun startsAtAnAdvancedTenseThatIsShownAtOnce() {
        open(start = VerbCategory.FUTURE_PERFECT)
        runBlocking { db.import(ADVANCED_PACK) }
        reach(hasText("habré salido"))
    }

    @Test
    fun examplesOfAllTensesUnfoldAndCanBeFilteredAndHeard() {
        open()
        compose.onNode(hasText("Przykłady", substring = true)).assertDoesNotExist()
        runBlocking { db.import(SENTENCES_PACK) }
        assertHeader("Przykłady (3)", isOpen = false)
        runBlocking { db.import(EXAMPLES_PACK) }
        assertHeader("Przykłady (4)", isOpen = false)
        tap(header("Przykłady (4)"))
        val sentence = hasText("Ayer salí tarde.")
        scrollTo(sentence)
        compose.onNode(sentence and hasText("yo · $PRETERITE") and hasText("Dlaczego? Powód 2")).assertExists()
        val example = hasText("Ayer salí del trabajo a las seis.")
        compose.onNode(
            example and hasText("yo · $PRETERITE · potocznie") and hasText("Wczoraj wyszedłem z pracy o szóstej.") and
                hasText("Dlaczego? Skończona czynność."),
        ).assertExists()
        assertTrue("Tenses in their order", top(hasText("Salgo a las ocho.")) < top(sentence))
        tap(hasText("Posłuchaj: Ayer salí del trabajo a las seis."))
        assertEquals(listOf("Ayer salí del trabajo a las seis."), speaker.heard)

        // The sentences do not follow the tabs of the table, but a filter of their own.
        tap(hasText("Inne"))
        scrollTo(sentence)
        scrollTo(choice("Wszystkie czasy"))
        compose.onNode(choice("Wszystkie czasy")).assertIsSelected()
        for (tense in listOf("Presente", PRETERITE, "Imperativo afirmativo")) compose.onNode(choice(tense)).assertExists()
        compose.onNode(choice("Gerundio")).assertDoesNotExist()
        tap(choice("Imperativo afirmativo"))
        assertHeader("Przykłady (1)", isOpen = true)
        scrollTo(hasText("¡Sal de ahí!"))
        compose.onNode(sentence).assertDoesNotExist()
        compose.runOnUiThread { viewModel.listen("Ayer salí tarde.") }
        assertEquals("Only what is on the screen", 1, speaker.heard.size)
        restart()
        assertHeader("Przykłady (1)", isOpen = true)
        tap(choice("Wszystkie czasy"))
        assertHeader("Przykłady (4)", isOpen = true)
    }

    @Test
    fun manyExamplesAreShownInParts() {
        open()
        val list = (1..45).joinToString {
            """{"id": "m.${it + 100}", "verbId": "salir", "formId": "salir.pret.1sg", "answer": "salí", "es": "Salí $it.",
                "pl": "Test", "targetStart": 0, "targetEnd": 4}"""
        }
        runBlocking {
            db.import(
                """{"schemaVersion": 1, "packId": "many-01", "titlePl": "Dużo", "locale": "es-ES", "source": "test",
                    "verbs": [], "forms": [], "exercises": [], "examples": [$list]}""",
            )
        }
        reach(header("Przykłady (45)"))
        tap(header("Przykłady (45)"))
        compose.onNode(choice("Wszystkie czasy")).assertDoesNotExist()
        scrollTo(hasText("Salí 20."))
        compose.onNodeWithText("Salí 21.").assertDoesNotExist()
        tap(hasText("Pokaż więcej (25)"))
        scrollTo(hasText("Salí 40."))
        tap(hasText("Pokaż więcej (5)"))
        scrollTo(hasText("Salí 45."))
        compose.onNodeWithText("Pokaż więcej", substring = true).assertDoesNotExist()
    }

    @Test
    fun withoutAVoiceNothingOffersToListen() {
        speaker.isAvailable.value = false
        open(start = VerbCategory.PRETERITE)
        waitFor(hasText("salió"))
        tap(hasText("salió"))
        waitFor(hasText("-ió", substring = true))
        compose.onNode(hasText("Posłuchaj", substring = true)).assertDoesNotExist()
    }

    @Test
    fun startsAtTheTenseOfTheBook() {
        open(start = VerbCategory.GERUND)
        waitFor(hasText("saliendo"))
        compose.onNodeWithText("Inne").assertIsSelected()
        assertHeader("Imperativo afirmativo", isOpen = false)
    }

    @Test
    fun startsAtTheFormThatWasFound() {
        open(start = VerbCategory.PRETERITE, startForm = "salir.pret.3sg")
        waitFor(row("salió") and hasStateDescription("rozwinięta"))
        compose.onNode(row("salí")).assert(hasStateDescription("zwinięta"))
        tap(row("salió"))
        restart()
        waitFor(row("salió") and hasStateDescription("zwinięta"))
    }

    @Test
    fun foldedFormsCanBeHeardWithoutUnfoldingThem() {
        open(start = VerbCategory.SUBJUNCTIVE_IMPERFECT)
        val both = hasText("Posłuchaj: saliera/saliese, yo, Imperfecto de subjuntivo")
        reach(both)
        compose.onNode(both).assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick()
        assertEquals(listOf("saliera, saliese"), speaker.heard)
        compose.onNode(row("saliera / saliese")).assert(hasStateDescription("zwinięta"))
        tap(row("saliera / saliese"))
        waitFor(hasText("Posłuchaj: saliera, yo, Imperfecto de subjuntivo"))
        compose.onNode(both).assertDoesNotExist()
    }

    @Test
    fun verbThatIsNotInTheLibraryIsAFailureAndNotACrash() {
        runBlocking { db.loadStarterDeck() }
        viewModel = VerbViewModel("nikt", VerbCategory.PRETERITE, db.repository, speaker, saved, "nikt.pret.1sg")
        restoration.setContent {
            SpanigationTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                VerbScreen(state, viewModel, R.string.tenses_back_to_list, onBack = { backs++ })
            }
        }
        waitFor(hasText("Tego hasła nie ma już w bibliotece."))
        compose.onNodeWithContentDescription("Wróć do listy").performClick()
        assertEquals(1, backs)
    }

    @Test
    fun tenseThatAVerbDoesNotHaveSaysSoOnce() {
        val persons = listOf("2sg", "3sg", "1pl", "2pl", "3pl")
        runBlocking {
            db.loadStarterDeck()
            db.import(
                """{"schemaVersion": 1, "packId": "gaps", "titlePl": "Luki", "locale": "es-ES", "source": "test",
                   "verbs": [], "forms": [], "exercises": [],
                   "notApplicable": [${persons.joinToString { """{"verbId": "salir", "category": "imp.aff", "person": "$it", "reasonPl": "Powód testowy"}""" }}]}""",
            )
        }
        open(withManyTenses = false)
        tap(hasText("Inne"))
        val commands = header("Imperativo afirmativo")
        compose.onNode(commands and hasText("Nie dotyczy")).assertExists()
        tap(commands)
        waitFor(hasText("Nie dotyczy: Powód testowy"))
        compose.onNodeWithText("tú").assertDoesNotExist()
    }

    @Test
    fun onlyUnfoldedTensesAreReadAndContentStaysCurrent() {
        open(start = VerbCategory.PRETERITE)
        val content = runBlocking { db.repository.verbContent("salir", setOf(VerbCategory.PRESENT)) } as VerbContent.Ready
        assertEquals(setOf(VerbCategory.PRESENT), content.pages.keys)
        assertEquals(setOf(VerbCategory.PRETERITE), content.notes.keys)
        assertFalse(content.entry.forms.isEmpty())

        waitFor(hasText("salió"))
        runBlocking { db.import(LATER_PACK) }
        waitFor(header("Futuro simple"))
        assertHeader(PRETERITE, isOpen = true)
    }

    @Test
    fun verbAndFormsAreSwitchedOffAndOnAgain() {
        open(withManyTenses = false, start = VerbCategory.PRETERITE)
        val content = db.dump() - "practice_exclusions"
        fun exclusions() = runBlocking { db.repository.practiceExclusions() }
        val form = hasText("W ćwiczeniach: salió, él / ella / usted, $PRETERITE")
        reach(hasText("W ćwiczeniach: 6 z 6"))
        compose.onNodeWithText("Włącz wszystkie formy").assertDoesNotExist()
        tap(row("salió"))
        reach(form)
        compose.onNode(form).assertIsOn().assertHeightIsAtLeast(48.dp).performClick()
        reach(hasText("W ćwiczeniach: 5 z 6"))
        reach(form)
        compose.onNode(form).assertIsOff()
        assertEquals(PracticeExclusions(formIds = setOf("salir.pret.3sg")), exclusions())

        tap(hasText("W ćwiczeniach: 5 z 6"))
        waitFor(hasText("W ćwiczeniach: 0 z 6"))
        waitFor(hasText("Cały czasownik jest wyłączony. Ustawienia pojedynczych form są zapamiętane i wrócą, gdy go włączysz."))
        assertEquals(0, runBlocking { db.repository.formCandidates() }.count { it.slot.verbId == "salir" })
        tap(hasText("W ćwiczeniach: 0 z 6"))
        reach(hasText("W ćwiczeniach: 5 z 6"))

        tap(hasText("Włącz wszystkie formy"))
        reach(hasText("W ćwiczeniach: 6 z 6"))
        assertEquals(PracticeExclusions(), exclusions())
        assertEquals("Only the switches were written", content, db.dump() - "practice_exclusions")
    }

    @Test
    fun starIsKeptAndSaysWhatATapWouldDo() {
        open()
        val star = compose.onNodeWithContentDescription("Dodaj do ulubionych")
        star.assertIsOff().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick()
        waitFor(hasContentDescription("Usuń z ulubionych"))
        assertEquals(setOf("salir"), runBlocking { db.repository.favorites() })
        restart()
        waitFor(hasContentDescription("Usuń z ulubionych"))
        compose.onNodeWithContentDescription("Usuń z ulubionych").assertIsOn().performClick()
        waitFor(hasContentDescription("Dodaj do ulubionych"))
        assertEquals(emptySet<String>(), runBlocking { db.repository.favorites() })
    }

    @Test
    fun verbIsPutOnListsAndTakenOff() {
        fun lists() = runBlocking { ownLists.lists.first() }.associate { it.name to it.verbIds }
        runBlocking { ownLists.saveList("Ruch", listOf("ir", "gone")) }
        open()
        reach(hasText("Listy czasowników"))
        tap(hasText("Listy czasowników") and hasClickAction())
        val list = hasText("Ruch") and isToggleable()
        waitFor(list)
        compose.onNode(list).assertIsOff().performClick()
        compose.waitUntil(TIMEOUT) { lists() == mapOf("Ruch" to setOf("gone", "ir", "salir")) }
        waitFor(list and hasText("3 czasowniki"))
        compose.onNode(list).assertIsOn().performClick()
        compose.waitUntil(TIMEOUT) { lists() == mapOf("Ruch" to setOf("gone", "ir")) }

        compose.onNode(hasText("Nowa lista") and hasClickAction()).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Codzienne")
        compose.onNode(hasText("Zapisz") and hasClickAction()).performClick()
        compose.waitUntil(TIMEOUT) { lists()["Codzienne"] == setOf("salir") }
    }

    @Test
    fun failedReadCanBeRepeated() {
        runBlocking { db.loadStarterDeck() }
        db.execute("ALTER TABLE not_applicable RENAME TO hidden")
        viewModel = VerbViewModel("salir", null, db.repository, speaker, saved)
        restoration.setContent {
            SpanigationTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                VerbScreen(state, viewModel, R.string.tenses_back_to_list, onBack = { backs++ })
            }
        }
        waitFor(hasText("Nie udało się wczytać odmiany."))
        db.execute("ALTER TABLE hidden RENAME TO not_applicable")
        compose.onNodeWithText("Spróbuj ponownie").performClick()
        waitFor(header(PRETERITE))
        compose.onNodeWithContentDescription("Wróć do listy").performClick()
        assertEquals(1, backs)
    }

    @Test
    fun unfoldingATenseReadsOnlyThatOneUntilTheLibraryChanges() = runBlocking {
        db.loadStarterDeck()
        db.import(TENSES_PACK)
        val library = CountingLibrary(db.repository)
        viewModel = VerbViewModel("salir", null, library, speaker, saved)
        val shown = launch(Dispatchers.Default) { viewModel.state.collect { } }
        suspend fun waitForPages(vararg tenses: VerbCategory) = withTimeout(TIMEOUT) {
            viewModel.state.first { (it.content as? VerbContent.Ready)?.pages?.keys == tenses.toSet() }
        }
        val (present, past) = listOf(VerbCategory.PRESENT, VerbCategory.PRETERITE)
        waitForPages()
        viewModel.setUnfolded(present, true)
        waitForPages(present)
        viewModel.setUnfolded(past, true)
        waitForPages(present, past)
        viewModel.setUnfolded(present, false)
        waitForPages(past)
        viewModel.setUnfolded(present, true)
        waitForPages(present, past)
        assertEquals(listOf(present, past), library.pages)

        db.repository.setInPractice(PracticeTarget.FORM, "salir.pret.1sg", false)
        withTimeout(TIMEOUT) { while (library.pages.size < 4) delay(20) }
        assertEquals("Both again", setOf(present, past), library.pages.drop(2).toSet())
        shown.cancelAndJoin()
    }

    /** What is left of an ordinary phone, 411 × 914 dp, above the bar and below the status bar. */
    @Test
    fun wholeTenseWithOnePersonUnfoldedFitsOnAnOrdinaryScreen() {
        open(withManyTenses = false, size = DpSize(411.dp, 802.dp))
        compose.onNode(header(PRETERITE)).performClick()
        waitFor(row("salió"))
        val place = top(header(PRETERITE))
        compose.onNode(row("salió")).performClick()
        waitFor(row("salió") and hasStateDescription("rozwinięta"))
        compose.waitForIdle()
        for (text in listOf(row("salieron"), hasText("Brak danych"))) {
            val node = compose.onNode(text).assertIsDisplayed().fetchSemanticsNode()
            assertEquals("Not cut off", node.size.height.toFloat(), node.boundsInRoot.height, 1f)
        }
        assertEquals("Nothing has been scrolled", place, top(header(PRETERITE)), 0.5f)

        val density = compose.onNode(row("salí")).fetchSemanticsNode().layoutInfo.density.density
        assertEquals("yo → tú", 49f, (top(row("saliste")) - top(row("salí"))) / density, 1f)
        for (form in listOf("salí", "saliste", "salió", "salimos", "salisteis", "salieron")) {
            compose.onNode(row(form)).assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun tabsStandUnderOneAnotherAsSoonAsANameWouldBreak() {
        open(size = DpSize(360.dp, 640.dp), fontScale = 1.3f)
        for (tab in TABS) assertEquals(tab, 1, lines(tab))
        val tops = TABS.map { top(hasText(it)) }
        assertEquals(tops.sorted().distinct(), tops)
        tap(header(PRETERITE))
        waitFor(hasText("salí"))
        scrollTo(hasText("Brak danych"))
        for (scrolledAway in listOf(hasContentDescription("Wróć do listy"), hasText("Oznajmujący"))) {
            compose.onNode(scrolledAway).assertIsNotDisplayed()
        }
    }

    @Test
    fun tabsStandNextToOneAnotherWhileTheirNamesFit() {
        open(size = DpSize(360.dp, 802.dp))
        for (tab in TABS) assertEquals(tab, 1, lines(tab))
        assertEquals(1, TABS.map { top(hasText(it)) }.distinct().size)
    }

    /** A screen reader goes from the left to the right and then down, and stops once at each of these. */
    @Test
    fun screenReaderMeetsTheWayBackTheVerbTheVoiceAndTheTabs() {
        open(size = DpSize(411.dp, 802.dp))
        val row = listOf(hasContentDescription("Wróć do listy"), hasText("salir") and hasText("wychodzić"), hasText("Posłuchaj: salir"))
        val stops = (row + TABS.map { hasText(it) }).map { compose.onNode(it).assertIsDisplayed().fetchSemanticsNode() }
        val bounds = stops.map { it.boundsInRoot }
        val (header, tabs) = bounds.chunked(3)
        for (line in listOf(header, tabs)) {
            for ((left, right) in line.zipWithNext()) assertTrue("$left, $right", left.right <= right.left)
        }
        assertTrue("$bounds", header.maxOf { it.bottom } <= tabs.minOf { it.top })
        val arrows = SemanticsMatcher("An arrow or a tick that would be read out") { node ->
            val config = node.config
            val texts = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            texts.any { text -> text.any { it in "←→▸▾›✓" } }
        }
        compose.onAllNodes(arrows).assertCountEquals(0)
    }

    private fun row(answer: String) = hasText(answer) and hasClickAction()

    private fun lines(text: String): Int {
        val results = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single().lineCount
    }

    @Test
    fun narrowDarkScreenWithLargeTextReachesEverything() = narrowScreen(darkTheme = true)

    @Test
    fun narrowLightScreenWithLargeTextReachesEverything() = narrowScreen(darkTheme = false)

    /** 320 dp with text at 200%. */
    private fun narrowScreen(darkTheme: Boolean) {
        open(withSentences = true, size = DpSize(320.dp, 640.dp), fontScale = 2f, darkTheme = darkTheme)
        for (tab in TABS) {
            scrollTo(hasText(tab))
            val node = compose.onNodeWithText(tab).assertIsDisplayed().assertHeightIsAtLeast(48.dp).fetchSemanticsNode()
            assertTrue("$tab fits in one line", node.size.height / compose.density.density < 90)
        }
        tap(header("Presente"))
        tap(header(PRETERITE))
        tap(hasText("salieron"))
        val spoken = hasText("Posłuchaj: salieron, ellos / ellas / ustedes, $PRETERITE")
        for (button in listOf(spoken, NOTE, hasText("Posłuchaj: salir"), hasContentDescription("Dodaj do ulubionych"), SWITCH, hasContentDescription("Wróć do listy"))) {
            scrollTo(button)
            compose.onNode(button).assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        }
        tap(header("Przykłady (3)"))
        for (label in listOf("Wszystkie czasy", PRETERITE)) {
            scrollTo(choice(label))
            compose.onNode(choice(label)).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        val sentence = hasText("Posłuchaj: Ayer salí tarde.")
        scrollTo(sentence)
        compose.onNode(sentence).assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        tap(NOTE)
        for (button in listOf(hasContentDescription("Wróć do czasów"), hasText("Wróć do czasów"))) {
            waitFor(button)
            compose.onNode(button).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
    }

    private companion object {
        const val TIMEOUT = 15_000L

        val TABS = listOf("Oznajmujący", "Łączący", "Inne")
        const val PRETERITE = "Pretérito perfecto simple (indefinido)"
        const val NOTHING = "Brak danych. Biblioteka nie ma jeszcze w tej grupie żadnej odmiany tego czasownika."
        val SWITCH = hasText("W ćwiczeniach: ", substring = true) and hasText(" z ", substring = true)
        val NOTE = hasText("O czasie: $PRETERITE")
    }
}

/** More tenses of a verb of the starter deck: complete, partial, with two variants, a gap and no person. */
val TENSES_PACK = """
    {
      "schemaVersion": 1, "packId": "tenses-01", "titlePl": "Czasy", "locale": "es-ES", "source": "test",
      "verbs": [],
      "forms": [
        {"id": "salir.pres.1sg", "verbId": "salir", "category": "ind.pres", "person": "1sg", "answers": ["salgo"]},
        {"id": "salir.pres.2sg", "verbId": "salir", "category": "ind.pres", "person": "2sg", "answers": ["sales"]},
        {"id": "salir.pres.3sg", "verbId": "salir", "category": "ind.pres", "person": "3sg", "answers": ["sale"]},
        {"id": "salir.pres.1pl", "verbId": "salir", "category": "ind.pres", "person": "1pl", "answers": ["salimos"]},
        {"id": "salir.pres.2pl", "verbId": "salir", "category": "ind.pres", "person": "2pl", "answers": ["salís"]},
        {"id": "salir.pres.3pl", "verbId": "salir", "category": "ind.pres", "person": "3pl", "answers": ["salen"]},
        {"id": "salir.subj.impf.1sg", "verbId": "salir", "category": "subj.impf", "person": "1sg", "answers": ["saliera", "saliese"]},
        {"id": "salir.imp.aff.2sg", "verbId": "salir", "category": "imp.aff", "person": "2sg", "answers": ["sal"]},
        {"id": "salir.nf.ger.none", "verbId": "salir", "category": "nf.ger", "person": "none", "answers": ["saliendo"]}
      ],
      "exercises": [],
      "builds": [
        {"formId": "salir.subj.impf.1sg", "answer": "saliera", "rulePl": "Odrzuć -ir, dodaj -iera.",
         "blocks": [{"op": "keep", "text": "sal"}, {"op": "remove", "text": "ir"}, {"op": "add", "text": "iera"}]}
      ],
      "notApplicable": [{"verbId": "salir", "category": "imp.aff", "person": "1pl", "reasonPl": "Przykład testowy"}]
    }
""".trimIndent()

private val ADVANCED_PACK = """
    {
      "schemaVersion": 1, "packId": "advanced-01", "titlePl": "Rzadsze", "locale": "es-ES", "source": "test",
      "verbs": [], "exercises": [],
      "forms": [{"id": "salir.futperf.1sg", "verbId": "salir", "category": "ind.futperf", "person": "1sg", "answers": ["habré salido"]}]
    }
""".trimIndent()

/** Sentences for two tenses of one tab and for a command, not in the order of the tenses. */
private val SENTENCES_PACK = """
    {
      "schemaVersion": 1, "packId": "sentences-01", "titlePl": "Zdania", "locale": "es-ES", "source": "test",
      "verbs": [], "forms": [],
      "exercises": [
        {"id": "s.1", "level": "A2", "topic": "test", "formIds": ["salir.imp.aff.2sg"],
         "es": "¡___ de ahí!", "pl": "Wyjdź stamtąd!", "whyPl": "Powód 1"},
        {"id": "s.2", "level": "A2", "topic": "test", "formIds": ["salir.pret.1sg"],
         "es": "Ayer ___ tarde.", "pl": "Wczoraj wyszedłem późno.", "whyPl": "Powód 2"},
        {"id": "s.3", "level": "A2", "topic": "test", "formIds": ["salir.pres.1sg"],
         "es": "___ a las ocho.", "pl": "Wychodzę o ósmej.", "whyPl": "Powód 3"}
      ]
    }
""".trimIndent()

private val LATER_PACK = """
    {
      "schemaVersion": 1, "packId": "later-01", "titlePl": "Później", "locale": "es-ES", "source": "test",
      "verbs": [],
      "forms": [{"id": "salir.fut.1sg", "verbId": "salir", "category": "ind.fut", "person": "1sg", "answers": ["saldré"]}],
      "exercises": []
    }
""".trimIndent()
