package io.github.maershal.spanigation.quiz

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.MemorySettings
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.data.grammar.AssetGrammarRepository
import io.github.maershal.spanigation.data.learning.RoomProgressRepository
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.db.MIXED_PACK
import io.github.maershal.spanigation.db.MovableClock
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.grammar.GrammarGuide
import io.github.maershal.spanigation.domain.grammar.GrammarRepository
import io.github.maershal.spanigation.domain.learning.DraftKeeper
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionQuestion
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.HintPermission
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.ui.quiz.ExerciseEntry
import io.github.maershal.spanigation.ui.cheatsheet.LocalCheatSheetGuides
import io.github.maershal.spanigation.ui.quiz.QuizHomeActions
import io.github.maershal.spanigation.ui.quiz.QuizHomeScreen
import io.github.maershal.spanigation.ui.quiz.QuizHomeViewModel
import io.github.maershal.spanigation.ui.quiz.QuizPlayScreen
import io.github.maershal.spanigation.ui.quiz.QuizPlayViewModel
import io.github.maershal.spanigation.ui.theme.LightPalette
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real screens, view models and repositories on a real database file. The topic "hotel" has two sentences. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class QuizFlowTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private class Owner : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    private class FakeSpeaker : Speaker {
        override val isAvailable = MutableStateFlow(true)
        override val isSearching = MutableStateFlow(false)
        val heard = mutableListOf<String>()
        override fun prepare() = Unit
        override fun setRate(rate: Float) = Unit
        override fun toggle(text: String) { heard += text }
        override fun stop() = Unit
    }

    private val speaker = FakeSpeaker()
    private val settings = MemorySettings()
    private val storage = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var drafts = newDraftKeeper()
    private var owner by mutableStateOf<Owner?>(null)
    private var isPlaying by mutableStateOf(false)
    private var imports = 0
    private var openedForm: String? = null
    private var exercises = emptyList<ExerciseEntry>()
    private var openedExercises = 0
    private var grammar = GrammarRepository { emptyList() }
    private val realGuides = AssetGrammarRepository(
        list = { db.context.assets.list(AssetGrammarRepository.FOLDER).orEmpty().toList() },
        open = { db.appAsset("${AssetGrammarRepository.FOLDER}/$it") },
    )

    /** An ordinary phone without system bars, instead of the device. */
    private var size: DpSize? = null
    private var keyboard by mutableStateOf(0.dp)

    private val time = MovableClock("2026-12-20T10:00", ZoneId.of("UTC"))
    private val sessions get() = RoomSessionRepository(db.database, db.repository, time, { time.zone }) { 7 }
    private val reviews get() = RoomReviewRepository(db.database, time) { time.zone }

    private fun newDraftKeeper() = DraftKeeper({ question, draft -> sessions.saveDraft(question, draft) }, storage)

    @Test
    fun quizIsPlayedInterruptedResumedAndCorrected() {
        import("madryt-demo.json")
        show()
        waitFor("Dostępne zdania: 10")
        tap("hotel")
        waitFor("Dostępne zdania: 2")
        tap("Rozpocznij quiz · 2 zdania")
        waitFor("Zdanie 1 z 2")

        val first = question()
        val (sentence, why) = HOTEL.getValue(first.item.id)
        waitFor(sentence.replace("___", "luka"))
        waitFor("Indicativo · Presente")
        assertFalse("Neither the answer nor its explanation", allTexts().any { first.answers.single() in it })
        compose.onNodeWithText("Posłuchaj").assertDoesNotExist()
        type(first.answers.single())
        tap("Sprawdź")
        waitFor("Dobrze!")
        waitFor("Dlaczego? $why")
        val whole = sentence.replace("___", first.answers.single())
        waitFor(whole)
        compose.onNodeWithText("Posłuchaj: $whole").performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { speaker.heard == listOf(whole) }

        tap("Dalej")
        waitFor("Zdanie 2 z 2")
        val second = question().item.id
        type("xx")
        restart()
        tap("Wznów quiz · zdanie 2 z 2")
        compose.waitUntilExactlyOneExists(hasSetTextAction() and hasText("xx"), TIMEOUT)
        tap("Sprawdź")
        waitFor("Do powtórki")
        waitFor("Twój wpis: xx")
        tap("Podsumowanie")
        waitFor("Samodzielnie poprawne: 1 z 2")
        assertEquals(2, attempts())

        tap("Powtórz błędy · 1 zdanie")
        waitFor("Zdanie 1 z 1")
        waitFor("Powtórka trudnych zdań")
        assertEquals(second, question().item.id)
    }

    @Test
    fun answerGivenInMindIsJudgedByTheUser() {
        startMixed(prepare = { tap("W myślach") })
        waitFor("Stuknij, aby pokazać odpowiedź")
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        assertFalse(allTexts().any { "fui" in it })
        tap("Stuknij, aby pokazać odpowiedź")
        waitFor("Ayer fui a Toledo.")
        waitFor("Dlaczego? Jednorazowa podróż.")
        assertEquals("Revealing is not a grade", 0, attempts())
        tap("Umiem")
        waitFor("Samodzielnie poprawne: 1 z 1")
        waitFor("Brak błędów do powtórki")
    }

    @Test
    fun shownTenseRefusesTheOtherForm() {
        startMixed()
        waitFor("Indicativo · Pretérito indefinido")
        waitFor("Czas: Indicativo · Pretérito indefinido")
        type("iba")
        tap("Sprawdź")
        waitFor("Twój wpis: iba")
        compose.onNodeWithText("Dobrze!").assertDoesNotExist()
        assertEquals(1, attempts())
    }

    @Test
    fun mistakeInASentenceIsExplainedWithoutStepsNobodyHasWritten() {
        startMixed()
        type("fuy")
        tap("Sprawdź")
        waitFor("Poprawna forma: fui")
        waitFor("Twój wpis: fuy")
        waitFor("Zamiast y powinno być i.")
        compose.onNodeWithText("Krok po kroku").assertDoesNotExist()
    }

    @Test
    fun stepsOfAnExplainedFormOpenTheBookWithoutBeingHelp() {
        startMixed(before = {
            db.execute("INSERT INTO builds (formId, answer, rulePl, revision, active, batchId) SELECT 'ir.pret.1sg', 'fui', 'Inny wyraz', 1, 1, MAX(id) FROM import_batches")
            db.execute("INSERT INTO build_blocks (formId, answer, position, op, text, replacement) VALUES ('ir.pret.1sg', 'fui', 0, 'replace', 'ir', 'fui')")
        })
        compose.onNodeWithText("Krok po kroku").assertDoesNotExist()
        type("fuy")
        tap("Sprawdź")
        waitFor("Twój wpis: fuy")
        tap("Krok po kroku")
        tap("Wróć do karty")
        waitFor("Twój wpis: fuy")
        assertEquals(0, db.long("SELECT COUNT(*) FROM session_occurrences WHERE helped"))
    }

    @Test
    fun summaryNamesTheTenseOfTheSentenceAndOpensItsForm() {
        startMixed()
        type("iba")
        tap("Sprawdź")
        tap("Podsumowanie")
        val tense = VerbCategory.PRETERITE.nameEs
        compose.waitUntilExactlyOneExists(hasText(tense) and hasText("0 z 1"), TIMEOUT)
        waitFor("Każda płytka pokazuje, jaki czas ćwiczysz.")
        compose.waitUntilExactlyOneExists(hasContentDescription("Cel dzienny: 1 z 20 odpowiedzi. Seria: 1 dzień"), TIMEOUT)
        tap("ir · yo · $tense")
        compose.waitUntil(TIMEOUT) { openedForm == "ir.pret.1sg" }
    }

    @Test
    fun hiddenTenseAcceptsEveryFormOfTheSentence() {
        startMixed(
            before = { db.repository.setHintPermission("mixed-01.01", 1, HintPermission(canHideCategory = true)) },
            prepare = {
                compose.onNodeWithText("Ukryj osobę").assertDoesNotExist()
                tap("Ukryj czas")
            },
        )
        waitFor("Czas ukryty")
        assertFalse(allTexts().any { "Pretérito" in it })
        assertNoTenseAtTheField()
        assertFalse("The sign would give the tense away", hasSign("Czas ukryty"))
        type("iba")
        tap("Sprawdź")
        waitFor("Dobrze!")
        waitFor("Poprawne też: iba")
        waitFor("Indicativo · Pretérito indefinido")
        assertTrue(hasSign("Indicativo · Pretérito indefinido"))
    }

    @Test
    fun shownTenseHasItsSign() {
        startMixed()
        waitFor("Indicativo · Pretérito indefinido")
        assertTrue(hasSign("Indicativo · Pretérito indefinido"))
    }

    /**
     * The sign says nothing to a screen reader, so only its quieter blue in the corner, under the [badge], tells of it.
     * The gap has the same colour, but stands nearer the middle.
     */
    private fun hasSign(badge: String): Boolean {
        compose.waitForIdle()
        val top = compose.onNodeWithText(badge).performScrollTo().fetchSemanticsNode().boundsInRoot.top.toInt()
        val pixels = compose.onRoot().captureToImage().toPixelMap()
        val corner = with(compose.density) { 32.dp.roundToPx()..72.dp.roundToPx() }
        val height = with(compose.density) { 64.dp.roundToPx() }
        return (top..top + height).any { y -> corner.any { x -> pixels[x, y] == LightPalette.heroDeep } }
    }

    @Test
    fun permissionGivenAfterAnsweringUnlocksTheSwitch() {
        startMixed(prepare = { compose.onNodeWithText("Ukryj czas").assertDoesNotExist() })
        type("fui")
        tap("Sprawdź")
        tap("Podpowiedzi w tym zdaniu")
        tap("Można ukryć czas")
        compose.waitUntil(TIMEOUT) { db.long("SELECT COUNT(*) FROM hint_permissions WHERE canHideCategory") == 1L }
        isPlaying = false
        waitFor("Ukryj czas")
    }

    @Test
    fun bookOpenedBeforeAnsweringCountsAsHelp() {
        startMixed()
        tap("Książka")
        tap("Wróć do karty")
        waitFor("Zdanie 1 z 1")
        type("fui")
        tap("Sprawdź")
        // The notice about help is there before the grade, so only this button says that it has been stored.
        waitFor("Podsumowanie")
        waitFor("Z pomocą · wróci do powtórki")
        assertEquals(1, db.long("SELECT COUNT(*) FROM attempts WHERE helped"))
    }

    @Test
    fun fieldTakesNoMoreThanTheLimit() {
        startMixed()
        type("a".repeat(120))
        type("b".repeat(121))
        waitFor("Tekst bez zmian. Limit: 120 znaków.")
        compose.onNodeWithText("ñ").performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(hasSetTextAction() and hasText("a".repeat(120)), TIMEOUT)
        assertEquals(0, attempts())
    }

    /** Two sentences that differ only in the length of "Dlaczego?". */
    private fun startWithTwoExplanations(inMind: Boolean) {
        val second = """
            }, {
              "id": "mixed-01.02", "level": "A2", "topic": "podróż", "formIds": ["ir.pret.1sg"],
              "es": "Ayer ___ a Madrid.", "pl": "Wczoraj pojechałem do Madrytu.", "whyPl": "$LONG_WHY"
            }],
        """
        val pack = MIXED_PACK.replace(Regex("""\}\],\s*"notes"""")) { "$second \"notes\"" }
        runBlocking { db.import(pack) }
        size = DpSize(411.dp, 860.dp)
        show()
        waitFor("Dostępne zdania: 2")
        if (inMind) tap("W myślach")
        tap("Rozpocznij quiz · 2 zdania")
    }

    @Test
    fun buttonAfterTypingStaysInPlaceWhateverTheExplanation() {
        startWithTwoExplanations(inMind = false)
        val places = listOf("Dalej", "Podsumowanie").mapIndexed { index, button ->
            waitFor("Zdanie ${index + 1} z 2")
            type("fui")
            tap("Sprawdź")
            waitFor(button)
            assertTrue(isShownWhole(button))
            top(button).also { tap(button) }
        }
        assertEquals(places[0], places[1], 1f)
    }

    @Test
    fun ratingButtonsStayInPlaceWhateverTheExplanation() {
        startWithTwoExplanations(inMind = true)
        val places = (1..2).map { number ->
            waitFor("Zdanie $number z 2")
            val book = top("Książka")
            tap("Stuknij, aby pokazać odpowiedź")
            waitFor("Umiem")
            assertEquals("Revealing moves nothing below the card", book, top("Książka"), 1f)
            assertTrue(isShownWhole("Umiem"))
            assertEquals(top("Umiem"), top("Powtórz"), 1f)
            top("Umiem").also { tap("Umiem") }
        }
        assertEquals(places[0], places[1], 1f)
    }

    @Test
    fun accentIsPutOnTheTypedWordAndBothButtonsFitAboveTheKeyboard() {
        size = DpSize(411.dp, 860.dp)
        startMixed(prepare = { keyboard = 300.dp })
        type("hablo")
        compose.onNodeWithText("o, postaw akcent: ó, litera 5 z 5").performClick()
        compose.waitUntilExactlyOneExists(hasSetTextAction() and hasText("habló"), TIMEOUT)
        compose.waitUntil(TIMEOUT) { listOf("Sprawdź", "Nie wiem").all { isShownWhole(it) } }
        assertEquals(top("Sprawdź"), top("Nie wiem"), 1f)
    }

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

    private fun isShownWhole(text: String): Boolean {
        val node = compose.onNodeWithText(text).fetchSemanticsNode()
        return node.boundsInRoot.height >= node.size.height - 1f
    }

    @Test
    fun emptyLibraryLeadsToTheImport() {
        show()
        waitFor("Brak zdań")
        compose.onNodeWithText("Rozpocznij quiz", substring = true).assertDoesNotExist()
        tap("Importuj paczkę")
        assertEquals(1, imports)
    }

    @Test
    fun exercisesAreOfferedBelowTheQuiz() {
        exercises = listOf(ExerciseEntry("ally-or-traitor", R.string.ally_title, R.string.ally_summary) { openedExercises++ })
        import("madryt-demo.json")
        show()
        waitFor("Dostępne zdania: 10")
        waitFor("Ćwiczenia")
        openExercise()
        assertEquals(1, openedExercises)
    }

    @Test
    fun exercisesNeedNoSentencesInTheLibrary() {
        exercises = listOf(ExerciseEntry("ally-or-traitor", R.string.ally_title, R.string.ally_summary) { openedExercises++ })
        show()
        waitFor("Brak zdań")
        waitFor("Ćwiczenia")
        openExercise()
        assertEquals(1, openedExercises)
    }

    @Test
    fun withoutExercisesThereIsNoCardForThem() {
        import("madryt-demo.json")
        show()
        waitFor("Dostępne zdania: 10")
        compose.onNodeWithText("Ćwiczenia").assertDoesNotExist()
    }

    /** The title and the summary are one button. */
    private fun openExercise() {
        compose.onNodeWithText("Sojusznik czy zdrajca?", substring = true).performScrollTo().performClick()
        compose.waitForIdle()
    }

    @Test
    fun setOfUstedesAloneExplainsWhyNothingIsLeft() {
        import("madryt-demo.json")
        settings.settings.update { it.copy(practiceSet = FormFilter(pronouns = setOf("ustedes"))) }
        show()
        compose.waitUntilExactlyOneExists(hasText("Zdania nie rozróżniają tych zaimków", substring = true), TIMEOUT)
        waitFor("Zmień zestaw")
        compose.onNodeWithText("Rozpocznij quiz", substring = true).assertDoesNotExist()
    }

    @Test
    fun serAndEstarAreAChoiceInEveryQuiz() {
        startContrast("Ser vs estar")
        assertHint(shown = "ser / estar · ellos / ellas / ustedes", hidden = "ser · ")
        type("están")
        tap("Sprawdź")
        waitFor("Do powtórki")
        waitFor("ser · ellos / ellas / ustedes")
        tap("Podsumowanie")
        tap("Powtórz błędy · 1 zdanie")
        waitFor("Zdanie 1 z 1")
        waitFor("Powtórka trudnych zdań")
        assertHint(shown = "ser / estar · ellos / ellas / ustedes", hidden = "ser · ")
    }

    @Test
    fun contrastOfTensesHidesTheRightOneWithoutPermission() {
        startContrast("Indefinido vs imperfecto")
        assertHint(shown = "Indefinido / Imperfecto", hidden = "Pretérito")
        assertNoTenseAtTheField()
        type("veía")
        tap("Sprawdź")
        waitFor("Indicativo · Pretérito indefinido")
        assertFalse("Indefinido / Imperfecto" in allTexts())
        // The tense is always hidden here, so only the person can be decided on.
        tap("Podpowiedzi w tym zdaniu")
        waitFor("Można ukryć osobę")
        compose.onNodeWithText("Można ukryć czas").assertDoesNotExist()
    }

    @Test
    fun contrastOfMoodsAnsweredInMindShowsTheTenseOnlyOnceRevealed() {
        startContrast("Subjuntivo vs indicativo", prepare = { tap("W myślach") })
        waitFor("Stuknij, aby pokazać odpowiedź")
        assertHint(shown = "Indicativo / Subjuntivo", hidden = "resente")
        tap("Stuknij, aby pokazać odpowiedź")
        waitFor("No creo que la farmacia esté abierta.")
        waitFor("Presente de subjuntivo")
        assertFalse("Indicativo / Subjuntivo" in allTexts())
    }

    @Test
    fun otherSentencesOfGuidesKeepTheirHints() {
        startContrast("Por vs para")
        waitFor("Indicativo · Presente")
        waitFor("pasar · yo")
    }

    @Test
    fun brokenGuidesDoNotStopTheQuiz() {
        startContrast("Ser vs estar", guides = { error("Broken guides") })
        waitFor("ser · ellos / ellas / ustedes")
        waitFor("Indicativo · Presente")
    }

    @Test
    fun roundInSentenceHidesTheTenseAndExplainsIt() {
        runBlocking { db.import(IN_SENTENCE_PACK) }
        show()
        waitFor("Dostępne: 1 · do poprawy: 0")
        tap("Rozpoznaj czas · 1 zdanie")
        waitFor("Zdanie 1 z 1")
        assertHint(shown = "Czas ukryty", hidden = "Pretérito")
        waitFor("ver · yo")
        type("veía")
        tap("Sprawdź")
        waitFor("Indicativo · Pretérito indefinido")
        waitFor("Dlaczego? Ayer wskazuje miniony dzień.")
        // The tense is always hidden here, so only the person can be decided on.
        tap("Podpowiedzi w tym zdaniu")
        waitFor("Można ukryć osobę")
        compose.onNodeWithText("Można ukryć czas").assertDoesNotExist()
    }

    @Test
    fun cheatSheetOfAHiddenTenseOffersEveryTense() {
        runBlocking { db.import(IN_SENTENCE_PACK) }
        show()
        tap("Rozpoznaj czas · 1 zdanie")
        waitFor("Zdanie 1 z 1")
        openCheatSheet()
        waitFor("Czasy")
        compose.onNodeWithText("Typowe nieregularności").assertDoesNotExist()
        assertTrue("Stored before anything is shown", question().helped)
        tap("Zamknij")
        waitFor("Z pomocą · wróci do powtórki")
        waitFor("Czas ukryty")
    }

    @Test
    fun cheatSheetOfAChoiceIsTheGuideAboutIt() {
        startContrast("Ser vs estar")
        openCheatSheet()
        waitFor("Ser vs estar")
        compose.onNodeWithText("Typowe nieregularności").assertDoesNotExist()
        tap("Wszystkie tematy")
        waitFor("Przewodniki")
    }

    private fun openCheatSheet() {
        Thread.sleep(500)
        compose.onNodeWithContentDescription("Otwórz ściągę").performScrollTo().performClick()
        waitFor("Ściąga")
    }

    @Test
    fun ordinaryQuizHidesTheTenseOfTheseSentencesToo() {
        runBlocking { db.import(IN_SENTENCE_PACK) }
        show()
        tap("W myślach")
        tap("Rozpocznij quiz · 2 zdania")
        waitFor("Zdanie 1 z 2")
        val sentence = question().item.id
        if (sentence == "w-zdaniu-01.001") waitFor("Czas ukryty") else waitFor("Indicativo · Pretérito indefinido")
        isPlaying = false
        waitFor("Najpierw dokończ albo zakończ otwarty quiz.")
        compose.onNodeWithText("Rozpoznaj czas ·", substring = true).assertDoesNotExist()
    }

    @Test
    fun withoutThePackThereIsNoRoundInSentence() {
        runBlocking { db.import(CONTRAST_PACK) }
        show()
        waitFor("Zdania z luką")
        compose.onNodeWithText("Rozpoznaj czas", substring = true).assertDoesNotExist()
    }

    @Test
    fun choiceOfTensesFitsWithLargeTextInTheLightTheme() = choiceFits("grammar-quiz-01.17", "Indefinido / Imperfecto", isDark = false)

    @Test
    fun choiceOfTensesFitsWithLargeTextInTheDarkTheme() = choiceFits("grammar-quiz-01.17", "Indefinido / Imperfecto", isDark = true)

    @Test
    fun choiceOfMoodsFitsWithLargeTextInTheLightTheme() = choiceFits("grammar-quiz-01.14", "Indicativo / Subjuntivo", isDark = false)

    @Test
    fun choiceOfMoodsFitsWithLargeTextInTheDarkTheme() = choiceFits("grammar-quiz-01.14", "Indicativo / Subjuntivo", isDark = true)

    /** 320 dp with text at 200%. */
    private fun choiceFits(exerciseId: String, label: String, isDark: Boolean) {
        grammar = realGuides
        runBlocking {
            db.import(CONTRAST_PACK)
            sessions.start(SessionRequest(ItemKind.EXERCISE, SessionFilter(exerciseIds = setOf(exerciseId))))
        }
        isPlaying = true
        val device = DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(2f)
        show(isDark, device)
        waitFor(label)
        val badge = compose.onNodeWithText(label).performScrollTo().assertIsDisplayed().fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        badge.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val text = layouts.single()
        assertFalse("Cut off", text.hasVisualOverflow)
        // A line may end only after a space, never inside a word.
        for (line in 0 until text.lineCount - 1) assertEquals(' ', label[text.getLineEnd(line) - 1])
    }

    /** The keyboard may cover the badge, but the field must not say what the badge does not. */
    private fun assertNoTenseAtTheField() {
        compose.onNode(hasSetTextAction()).assertExists()
        assertFalse(allTexts().any { it.startsWith("Czas:") })
    }

    /** Before the answer. No text for the eye or for a screen reader may give away the [hidden] hint. */
    private fun assertHint(shown: String, hidden: String) {
        waitFor(shown)
        assertFalse(allTexts().any { hidden in it })
    }

    /** One sentence of a topic, chosen on the first screen of quizzes, so nothing in the round says where it comes from. */
    private fun startContrast(topic: String, guides: GrammarRepository = realGuides, prepare: () -> Unit = {}) {
        grammar = guides
        runBlocking { db.import(CONTRAST_PACK) }
        show()
        tap(topic)
        waitFor("Dostępne zdania: 1")
        prepare()
        tap("Rozpocznij quiz · 1 zdanie")
        waitFor("Zdanie 1 z 1")
        val filter = checkNotNull(runBlocking { sessions.resume(ItemKind.EXERCISE) }).filter
        assertTrue(filter.verbChoice.isEmpty() && !filter.hideCategory && filter.exerciseIds.isEmpty())
    }

    private fun import(sample: String) = runBlocking<Unit> { db.import(TestDatabase.sample(sample)) }

    /** A quiz of one sentence, *Ayer ___ a Toledo.*, which has two forms. */
    private fun startMixed(before: suspend () -> Unit = {}, prepare: () -> Unit = {}) {
        runBlocking {
            db.import(MIXED_PACK)
            before()
        }
        show()
        waitFor("Dostępne zdania: 1")
        prepare()
        tap("Rozpocznij quiz · 1 zdanie")
        waitFor("Zdanie 1 z 1")
    }

    private fun show(isDark: Boolean = false, device: DeviceConfigurationOverride? = null) {
        owner = Owner()
        compose.setContent {
            val current = owner ?: return@setContent
            CompositionLocalProvider(LocalViewModelStoreOwner provides current) {
                // The keyboard of the device opens after a random delay and moves buttons away from taps.
                InterceptPlatformTextInput(interceptor = { _, _ -> awaitCancellation() }) {
                    val screen = @Composable { SpanigationTheme(isDark) { if (isPlaying) Play() else Home() } }
                    val phone = size
                    if (device != null) {
                        DeviceConfigurationOverride(device, screen)
                    } else if (phone == null) {
                        screen()
                    } else {
                        val height = with(LocalDensity.current) { keyboard.roundToPx() }
                        val insets = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, height)).build()
                        val configuration = DeviceConfigurationOverride.WindowInsets(insets) then
                            DeviceConfigurationOverride.ForcedSize(phone) then DeviceConfigurationOverride.FontScale(1f)
                        DeviceConfigurationOverride(configuration) { screen() }
                    }
                }
            }
        }
    }

    @Composable
    private fun Home() {
        val model = viewModel {
            val deck = MutableStateFlow<StarterDeckState>(StarterDeckState.Ready(loadedNow = false))
            QuizHomeViewModel(db.repository, sessions, settings, deck, SavedStateHandle())
        }
        val state by model.state.collectAsStateWithLifecycle()
        LaunchedEffect(state.opensQuiz) {
            if (state.opensQuiz) {
                model.quizOpened()
                isPlaying = true
            }
        }
        QuizHomeScreen(
            state = state,
            actions = QuizHomeActions(
                onStart = model::start,
                onStartInSentence = model::startInSentence,
                onResume = { isPlaying = true },
                onEndRound = model::endRound,
                onChoose = model::choose,
                onImport = { imports++ },
            ),
            exercises = exercises,
        )
    }

    @Composable
    private fun Play() {
        val model = viewModel { 
            val progress = RoomProgressRepository(db.database, time, { time.zone })
            QuizPlayViewModel(sessions, reviews, db.repository, settings, progress, grammar, drafts, speaker)
        }
        val state by model.state.collectAsStateWithLifecycle()
        val guides by produceState(emptyList<GrammarGuide>()) { value = runCatching { grammar.guides() }.getOrDefault(emptyList()) }
        CompositionLocalProvider(LocalCheatSheetGuides provides guides) {
            QuizPlayScreen(state, model, onBack = { isPlaying = false }, onAllTenses = { _, _ -> }, onOpenForm = { openedForm = it.formId })
        }
    }

    /** What is left after the process has been killed: only the database file. */
    private fun restart() {
        compose.waitForIdle()
        val old = checkNotNull(owner)
        owner = null
        compose.waitForIdle()
        compose.runOnUiThread { old.viewModelStore.clear() }
        runBlocking { storage.coroutineContext.job.children.forEach { it.join() } }
        db.reopen()
        drafts = newDraftKeeper()
        isPlaying = false
        owner = Owner()
    }

    private fun question(): SessionQuestion = checkNotNull(runBlocking { sessions.resume(ItemKind.EXERCISE) }?.current)

    private fun attempts(): Long = db.long("SELECT COUNT(*) FROM attempts")

    private fun type(text: String) {
        compose.waitUntilExactlyOneExists(hasSetTextAction(), TIMEOUT)
        compose.onNode(hasSetTextAction()).performTextReplacement(text)
        compose.waitForIdle()
    }

    private fun tap(text: String) {
        waitFor(text)
        // A person needs longer than a double tap to react to a new screen, and the app relies on it.
        Thread.sleep(350)
        compose.onNodeWithText(text).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun waitFor(text: String) = compose.waitUntilExactlyOneExists(hasText(text), TIMEOUT)

    /** Every text that an accessibility service could read, from the unmerged tree. */
    private fun allTexts(): List<String> {
        fun collect(node: SemanticsNode): List<String> =
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + node.children.flatMap { collect(it) }
        return collect(compose.onNode(isRoot(), useUnmergedTree = true).fetchSemanticsNode())
    }

    private companion object {
        const val TIMEOUT = 10_000L
        val LONG_WHY = "To jedna, zakończona podróż w określonym momencie przeszłości. ".repeat(4).trim()

        /** Sentences with the IDs of those in the guides, and nothing else about the guides. */
        const val CONTRAST_PACK = """{"schemaVersion": 1, "packId": "contrast-test", "titlePl": "Test", "locale": "es-ES", "source": "test",
            "verbs": [{"id": "ser", "lemma": "ser", "pl": "być"}, {"id": "estar", "lemma": "estar", "pl": "być"},
              {"id": "ver", "lemma": "ver", "pl": "widzieć"}, {"id": "pasar", "lemma": "pasar", "pl": "przechodzić"}],
            "forms": [{"id": "ser.pres.3pl", "verbId": "ser", "category": "ind.pres", "person": "3pl", "answers": ["son"]},
              {"id": "estar.subj.pres.3sg", "verbId": "estar", "category": "subj.pres", "person": "3sg", "answers": ["esté"]},
              {"id": "ver.pret.1sg", "verbId": "ver", "category": "ind.pret", "person": "1sg", "answers": ["vi"]},
              {"id": "pasar.pres.1sg", "verbId": "pasar", "category": "ind.pres", "person": "1sg", "answers": ["paso"]}],
            "exercises": [
              {"id": "grammar-quiz-01.01", "level": "A2", "topic": "Ser vs estar", "formIds": ["ser.pres.3pl"],
                "es": "Mis padres ___ de Sevilla.", "pl": "Moi rodzice są z Sewilli.", "whyPl": "Pochodzenie."},
              {"id": "grammar-quiz-01.06", "level": "B1", "topic": "Por vs para", "formIds": ["pasar.pres.1sg"],
                "es": "Todas las mañanas ___ por el parque.", "pl": "Codziennie rano przechodzę przez park.", "whyPl": "Trasa."},
              {"id": "grammar-quiz-01.14", "level": "B1", "topic": "Subjuntivo vs indicativo", "formIds": ["estar.subj.pres.3sg"],
                "es": "No creo que la farmacia ___ abierta.", "pl": "Nie sądzę, żeby apteka była otwarta.", "whyPl": "Zaprzeczona opinia."},
              {"id": "grammar-quiz-01.17", "level": "A2", "topic": "Indefinido vs imperfecto", "formIds": ["ver.pret.1sg"],
                "es": "Ayer ___ a Marta.", "pl": "Wczoraj widziałem Martę.", "whyPl": "Jedno wydarzenie."}],
            "notes": [], "builds": [], "notApplicable": []}"""

        /** One sentence of the round "W zdaniu" and one of any other topic. */
        const val IN_SENTENCE_PACK = """{"schemaVersion": 1, "packId": "in-sentence-test", "titlePl": "Test", "locale": "es-ES", "source": "test",
            "verbs": [{"id": "ver", "lemma": "ver", "pl": "widzieć"}],
            "forms": [{"id": "ver.pret.1sg", "verbId": "ver", "category": "ind.pret", "person": "1sg", "answers": ["vi"]}],
            "exercises": [
              {"id": "w-zdaniu-01.001", "level": "A2", "topic": "W zdaniu", "formIds": ["ver.pret.1sg"],
                "es": "Ayer ___ a Marta.", "pl": "Wczoraj widziałem Martę.", "whyPl": "Ayer wskazuje miniony dzień."},
              {"id": "other.01", "level": "A2", "topic": "Inne", "formIds": ["ver.pret.1sg"],
                "es": "Anoche ___ a Luis.", "pl": "Wczoraj wieczorem widziałem Luisa.", "whyPl": "Jedno wydarzenie."}],
            "notes": [], "builds": [], "notApplicable": []}"""

        /** From madryt-demo.json: the sentence and its explanation. */
        val HOTEL = mapOf(
            "madryt-demo-01.01" to ("¿Vosotros ___ la llave de la habitación?" to
                "Pytasz grupę znajomych. Dla vosotros w czasie teraźniejszym użyj tenéis, z akcentem nad é."),
            "madryt-demo-01.02" to ("¿Ustedes ___ una reserva a nombre de García?" to
                "Ustedes oznacza tu grzecznościowe „państwo”, ale łączy się z trzecią osobą liczby mnogiej: tienen, nie tenéis."),
        )
    }
}
