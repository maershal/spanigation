package io.github.maershal.spanigation.course

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.MemorySettings
import io.github.maershal.spanigation.data.course.RoomCoursePool
import io.github.maershal.spanigation.data.course.RoomCourseProgressRepository
import io.github.maershal.spanigation.data.grammar.AssetGrammarRepository
import io.github.maershal.spanigation.data.learning.RoomProgressRepository
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.course.CourseCatalog
import io.github.maershal.spanigation.domain.course.CourseMode
import io.github.maershal.spanigation.domain.course.CourseSelector
import io.github.maershal.spanigation.domain.grammar.GrammarGuideRef
import io.github.maershal.spanigation.domain.learning.DraftKeeper
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.SessionQuestion
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.library.APPROVED_LIBRARY
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.settings.AccentPolicy
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.ui.course.CoursePathScreen
import io.github.maershal.spanigation.ui.course.CoursePathViewModel
import io.github.maershal.spanigation.ui.course.CourseRoundNavigation
import io.github.maershal.spanigation.ui.course.CourseRoundScreen
import io.github.maershal.spanigation.ui.course.CourseRoundViewModel
import io.github.maershal.spanigation.ui.course.CourseStepActions
import io.github.maershal.spanigation.ui.course.CourseStepScreen
import io.github.maershal.spanigation.ui.course.CourseStepViewModel
import io.github.maershal.spanigation.ui.course.RoundStep
import io.github.maershal.spanigation.ui.home.HomeActions
import io.github.maershal.spanigation.ui.home.HomeScreen
import io.github.maershal.spanigation.ui.home.HomeViewModel
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.ZoneOffset
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The path with real view models and repositories, on a library that has the 25 first verbs without the later tenses. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class CourseFlowTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    /** Every opened screen gets view models of its own, as in the navigation of the app. */
    private class Page(val place: Place, val saved: SavedStateHandle = SavedStateHandle()) : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    private sealed interface Place {
        data object Today : Place
        data object Path : Place
        data class Step(val id: String) : Place
        data class Round(val id: String, val mode: CourseMode) : Place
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

    /** The pool watches the library for good, so nobody can wait for its end. */
    private val watching = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var drafts = newDraftKeeper()
    private var page by mutableStateOf<Page?>(Page(Place.Today))
    private var imports = 0
    private val openedGuides = mutableListOf<String>()
    private val grammar = AssetGrammarRepository(
        list = { db.context.assets.list(AssetGrammarRepository.FOLDER).orEmpty().toList() },
        open = { db.appAsset("${AssetGrammarRepository.FOLDER}/$it") },
    )

    private val sessions get() = RoomSessionRepository(db.database, db.repository, TestDatabase.clock, { ZoneOffset.UTC }) { 7 }
    private val reviews get() = RoomReviewRepository(db.database, TestDatabase.clock) { ZoneOffset.UTC }
    private val progress get() = RoomCourseProgressRepository(db.database, sessions, TestDatabase.clock)
    private var pool: RoomCoursePool? = null

    private fun pool() = pool ?: RoomCoursePool(db.database, db.repository, watching).also { pool = it }

    private fun newDraftKeeper() = DraftKeeper({ question, draft -> sessions.saveDraft(question, draft) }, storage)

    @Before
    fun loadLibrary() = runBlocking<Unit> {
        val packs = setOf("miejsca-w-rankingu-1-35", "czasowniki-25-presente", "czasowniki-25-perfecto")
        val loaded = db.wholeLibraryLoader(APPROVED_LIBRARY.filter { it.packId in packs }).load()
        assertTrue("$loaded", loaded is StarterDeckState.Ready)
        db.import(SENTENCES)
    }

    @After
    fun stopWatching() = watching.cancel()

    @Test
    fun levelIsPassedFromTheStartScreenAndLeadsToTheNext() {
        show()
        waitFor("Poziom 1 z 46 · Presente: regularne -ar")
        tap("Ścieżka nauki", isPart = true)
        waitFor("Ukończone: 0 z 46 poziomów")
        openStep("Poziom 1 ·")
        waitFor("Presente: regularne -ar")
        tap("Zacznij quiz (5 pytań)")
        repeat(5) { answer("Pytanie ${it + 1} z 5", isRight = true) }
        waitFor("Koniec quizu")
        waitFor("Samodzielnie poprawne: 5 z 5")
        assertEquals(listOf(1L, 0L), progressOf("L01"))
        tap("Wróć do ścieżki")
        waitFor("Ukończone: 0 z 46 poziomów")

        openStep("Poziom 1 ·")
        waitFor("Ukończone quizy: 1")
        tap("Zaliczenie poziomu (10 pytań)")
        repeat(10) { answer("Pytanie ${it + 1} z 10", isRight = it >= 2) }
        waitFor("Poziom ukończony")
        waitFor("Samodzielnie poprawne: 8 z 10")
        waitFor("Do przejrzenia")
        assertEquals(listOf(1L, TestDatabase.clock.millis()), progressOf("L01"))
        assertEquals("No round is left open", 0L, db.long("SELECT COUNT(*) FROM sessions WHERE openKind IS NOT NULL"))

        tap("Następny krok")
        waitFor("Presente: regularne -er")
        go(Place.Path)
        waitFor("Ukończone: 1 z 46 poziomów")
        compose.onNode(hasText("Poziom 1 ·", substring = true) and hasStateDescription("Ukończony")).assertExists()
        compose.onNode(hasText("Poziom 2 ·", substring = true) and hasStateDescription("Bieżący")).assertExists()
        openStep("Poziom 1 ·")
        waitFor("Ukończone quizy: 1 · Najlepszy wynik testu: 8/10")
        waitFor("Powtórz poziom")
        go(Place.Today)
        waitFor("Poziom 2 z 46 · Presente: regularne -er")
    }

    @Test
    fun sevenOfTenDoNotPassAndTheRoundCanBeRepeated() {
        go(Place.Round("L01", CourseMode.CHECK))
        show()
        repeat(10) { answer("Pytanie ${it + 1} z 10", isRight = it >= 3) }
        waitFor("Jeszcze nie tym razem")
        waitFor("Do zaliczenia potrzeba 8 z 10 samodzielnych odpowiedzi.")
        waitFor("Następny krok")
        assertEquals(0L, db.long("SELECT COUNT(*) FROM course_progress"))
        assertEquals("Every answer counts for repetitions", 10L, db.long("SELECT COUNT(*) FROM attempts"))
        tap("Spróbuj ponownie")
        waitFor("Pytanie 1 z 10")
    }

    @Test
    fun cheatSheetIsInTheQuizOfAStepButNotWhereTheStepIsPassed() {
        go(Place.Round("L01", CourseMode.QUIZ))
        show()
        waitFor("Pytanie 1 z 5")
        Thread.sleep(500)
        compose.onNodeWithContentDescription("Otwórz ściągę").performClick()
        waitFor("Typowe nieregularności")
        assertTrue(question().helped)
        compose.onNodeWithText("Zamknij").performClick()
        waitFor("Z pomocą · wróci do powtórki")
        type(question().answers.first())
        tap("Sprawdź")
        waitFor("Dalej")
        assertEquals(1L, db.long("SELECT COUNT(*) FROM attempts WHERE helped"))
        tap("Zakończ i zobacz błędy")
        waitFor("Samodzielnie poprawne: 0 z 1")

        go(Place.Round("L01", CourseMode.CHECK))
        waitFor("Pytanie 1 z 10")
        compose.onNodeWithContentDescription("Otwórz ściągę").assertDoesNotExist()
        runBlocking { sessions.resumeCourse()?.let { sessions.close(it.id) } }
        go(Place.Round("M1", CourseMode.MILESTONE))
        waitFor("Pytanie 1 z 2")
        compose.onNodeWithContentDescription("Otwórz ściągę").assertDoesNotExist()
    }

    @Test
    fun roundEndedEarlyShowsItsMistakesAndPassesNothing() {
        go(Place.Round("L01", CourseMode.QUIZ))
        show()
        answer("Pytanie 1 z 5", isRight = true)
        waitFor("Pytanie 2 z 5")
        val missed = question()
        val whole = missed.answers.first()
        assertFalse("Nothing gives the answer away", allTexts().any { text -> whole in text.split(Regex("[^\\p{L}]+")) })
        tap("Nie wiem")
        waitFor(whole)
        tap("Zakończ i zobacz błędy")
        waitFor("Runda przerwana")
        waitFor("Samodzielnie poprawne: 1 z 2")
        waitFor(whole, isPart = true)
        val rule = runBlocking { db.repository.builds(missed.item.id) }.first().rulePl
        waitFor(rule, isPart = true)
        assertEquals(0L, db.long("SELECT COUNT(*) FROM course_progress"))
        assertEquals(0L, db.long("SELECT COUNT(*) FROM sessions WHERE openKind IS NOT NULL"))
    }

    @Test
    fun nothingIsLockedAndAnOldRoundCanBeResumedOrLeft() {
        val practice = runBlocking { sessions.start(SessionRequest(ItemKind.FORM)) }
        go(Place.Round("L01", CourseMode.QUIZ))
        show()
        answer("Pytanie 1 z 5", isRight = true)
        waitFor("Pytanie 2 z 5")
        type("abc")
        restart(Place.Path)
        openStep("Poziom 10 ·")
        tap("Zacznij quiz (5 pytań)")
        waitFor("Masz otwartą inną rundę ścieżki")
        tapInDialog("Wznów poprzedni krok")
        waitFor("Pytanie 2 z 5")
        waitFor("Poziom 1")
        compose.waitUntilExactlyOneExists(hasSetTextAction() and hasText("abc"), TIMEOUT)

        go(Place.Round("L10", CourseMode.QUIZ))
        waitFor("Masz otwartą inną rundę ścieżki")
        tapInDialog("Zacznij ten krok")
        waitFor("Pytanie 1 z 5")
        assertTrue(question().item.id, ".perf." in question().item.id)
        assertEquals("One round of the path and the untouched practice", 2L, db.long("SELECT COUNT(*) FROM sessions WHERE openKind IS NOT NULL"))
        assertEquals(practice.toString().substringAfter("("), runBlocking { sessions.start(SessionRequest(ItemKind.FORM)) }.toString().substringAfter("("))
    }

    @Test
    fun milestoneAsksInASentenceWithTheChoicesOfTheGuides() {
        go(Place.Step("M1"))
        show()
        waitFor("Rozpocznij kamień (2 pytania)")
        tap("Rozpocznij kamień (2 pytania)")
        repeat(2) { index ->
            waitFor("Pytanie ${index + 1} z 2")
            val (es, pl, why) = SENTENCE_TEXTS.getValue(question().item.id)
            waitFor(es.replace("___", "luka"))
            val texts = allTexts()
            assertFalse("The meaning comes after the answer", pl in texts)
            if (question().item.id == "grammar-quiz-01.01") {
                assertTrue("$texts", "ser / estar · ellos / ellas / ustedes" in texts)
            }
            val answer = question().answers.first()
            type(answer)
            tap("Sprawdź")
            waitFor(es.replace("___", answer))
            waitFor(pl)
            waitFor("Dlaczego? $why")
            tap("Posłuchaj: ${es.replace("___", answer)}")
            assertEquals(es.replace("___", answer), speaker.heard.last())
            tap(if (index == 1) "Podsumowanie" else "Dalej")
        }
        waitFor("Kamień ukończony")
        assertEquals(listOf(0L, TestDatabase.clock.millis()), progressOf("M1"))
    }

    @Test
    fun missingPackLeadsToTheImporter() {
        go(Place.Path)
        show()
        scrollTo("Poziom 24 ·")
        compose.onNode(hasText("Poziom 24 ·", substring = true) and hasClickAction())
            .assert(hasText("Brak paczki — zaimportuj w Bibliotece", substring = true))
        openStep("Poziom 24 ·")
        waitFor("Condicional simple: regularne")
        compose.onNode(hasText("Zacznij quiz", substring = true)).assertDoesNotExist()
        tap("Importuj paczkę")
        assertEquals(1, imports)
        go(Place.Step("M6"))
        waitFor("Kamień 6: Condicional i zakazy")
        waitFor("Importuj paczkę")
    }

    @Test
    fun switchedOffFormsStayOutAndTheEmptyStepSaysWhy() {
        runBlocking {
            for (verb in db.repository.formCandidates().map { it.slot.verbId }.distinct()) {
                db.repository.setInPractice(PracticeTarget.VERB, verb, false)
            }
        }
        go(Place.Step("L01"))
        show()
        waitFor("Wszystkie karty tego kroku są wyłączone z ćwiczeń. Możesz je włączyć w Bibliotece.")
        go(Place.Round("L01", CourseMode.QUIZ))
        waitFor("Wszystkie karty tego kroku są wyłączone z ćwiczeń. Możesz je włączyć w Bibliotece.")
        tap("Wróć do ścieżki")
        waitFor("Ukończone: 0 z 46 poziomów")
    }

    @Test
    fun accentFollowsTheSettingAndTheGuideOpens() {
        runBlocking { settings.setAccentPolicy(AccentPolicy.RETRY_ONCE) }
        go(Place.Step("L05"))
        show()
        tap("Przeczytaj poradnik: Ser i estar")
        assertEquals(listOf("ser-vs-estar"), openedGuides)
        go(Place.Round("L01", CourseMode.CHECK))
        waitFor("Pytanie 1 z 10")
        tap("Sprawdź")
        assertEquals("An empty field is not an answer", 0L, db.long("SELECT COUNT(*) FROM attempts"))
        fun plain(answer: String) = answer.replace('á', 'a').replace('é', 'e').replace('í', 'i').replace('ó', 'o').replace('ú', 'u')
        var number = 1
        while (question().answers.first().let { it == plain(it) }) answer("Pytanie ${number++} z 10", isRight = true)
        waitFor("Pytanie $number z 10")
        type(plain(question().answers.first()))
        tap("Sprawdź")
        waitFor("Prawie! Sprawdź akcent i spróbuj jeszcze raz.")
        assertEquals("One more try", number - 1L, db.long("SELECT COUNT(*) FROM attempts"))
        type(question().answers.first())
        tap("Sprawdź")
        waitFor(if (number == 10) "Podsumowanie" else "Dalej")
        assertEquals(number.toLong(), db.long("SELECT COUNT(*) FROM attempts"))
    }

    @Test
    fun everythingFitsOnASmallScreenWithLargeText() = fits(isDark = false)

    @Test
    fun everythingFitsOnASmallScreenWithLargeTextInTheDarkTheme() = fits(isDark = true)

    /** 320 dp with text at 200%. */
    private fun fits(isDark: Boolean) {
        show(isDark, isSmall = true)
        val card = hasText("Ścieżka nauki", substring = true) and hasClickAction()
        compose.waitUntilExactlyOneExists(card, TIMEOUT)
        compose.onNode(card).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        scrollTo("Poziom 9 ·")
        compose.onNode(hasText("Poziom 9 ·", substring = true) and hasClickAction()).assertIsDisplayed().assertHeightIsAtLeast(64.dp)
        openStep("Kamień 1:")
        waitFor("Rozpocznij kamień", isPart = true)
        compose.onNode(hasText("Rozpocznij kamień", substring = true) and hasClickAction()).assertIsDisplayed()
        go(Place.Step("L01"))
        waitFor("Zacznij quiz (5 pytań)")
        for (button in listOf("Zacznij quiz (5 pytań)", "Zaliczenie poziomu (10 pytań)")) compose.onNodeWithText(button).assertIsDisplayed()
        tap("Zacznij quiz (5 pytań)")
        answer("Pytanie 1 z 5", isRight = false)
        waitFor("Pytanie 2 z 5")
        compose.onNodeWithText("Zakończ i zobacz błędy").performScrollTo().assertIsDisplayed()
        tap("Zakończ i zobacz błędy")
        waitFor("Do przejrzenia")
        for (button in listOf("Spróbuj ponownie", "Następny krok", "Wróć do ścieżki")) {
            compose.onNodeWithText(button).performScrollTo().assertIsDisplayed()
        }
    }

    private fun answer(position: String, isRight: Boolean) {
        waitFor(position)
        type(if (isRight) question().answers.first() else "xx")
        tap("Sprawdź")
        waitFor(if (isRight) "Dobrze!" else "Do powtórki")
        val (number, total) = Regex("\\d+").findAll(position).map { it.value }.toList()
        tap(if (number == total) "Podsumowanie" else "Dalej")
    }

    private fun question(): SessionQuestion = checkNotNull(runBlocking { sessions.resumeCourse() }?.current)

    /** The number of finished quizzes and the time of passing. */
    private fun progressOf(stepId: String): List<Long> =
        listOf("quizzesDone", "IFNULL(passedAt, 0)").map { db.long("SELECT $it FROM course_progress WHERE stepId = '$stepId'") }

    private fun go(place: Place) {
        page = Page(place)
        compose.waitForIdle()
    }

    /** What is left after the process has been killed: only the database file. */
    private fun restart(place: Place) {
        compose.waitForIdle()
        val old = checkNotNull(page)
        page = null
        compose.waitForIdle()
        compose.runOnUiThread { old.viewModelStore.clear() }
        runBlocking { storage.coroutineContext.job.children.forEach { it.join() } }
        db.reopen()
        pool = null
        drafts = newDraftKeeper()
        go(place)
    }

    private fun show(isDark: Boolean = false, isSmall: Boolean = false) = compose.setContent {
        val current = page ?: return@setContent
        CompositionLocalProvider(LocalViewModelStoreOwner provides current) {
            // The keyboard of the device opens after a random delay and moves buttons away from taps.
            InterceptPlatformTextInput(interceptor = { _, _ -> awaitCancellation() }) {
                val screen = @Composable { SpanigationTheme(isDark) { key(current) { Screen(current) } } }
                if (isSmall) {
                    DeviceConfigurationOverride(
                        DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(2f), screen,
                    )
                } else {
                    screen()
                }
            }
        }
    }

    @Composable
    private fun Screen(page: Page) {
        when (val place = page.place) {
            Place.Today -> {
                val model = viewModel {
                    val deck = MutableStateFlow<StarterDeckState>(StarterDeckState.Ready(loadedNow = false))
                    HomeViewModel(
                        db.repository, deck, flowOf(emptyList()), sessions, settings,
                        RoomProgressRepository(db.database, TestDatabase.clock, { ZoneOffset.UTC }), CourseSelector.summary(progress, pool()),
                    )
                }
                val state by model.state.collectAsStateWithLifecycle()
                HomeScreen(state, HomeActions(onCoursePath = { this.page = Page(Place.Path) }))
            }
            Place.Path -> {
                val model = viewModel { CoursePathViewModel(progress, pool()) }
                val state by model.state.collectAsStateWithLifecycle()
                CoursePathScreen(state, onOpen = { this.page = Page(Place.Step(it.id)) }, onBack = { this.page = Page(Place.Today) })
            }
            is Place.Step -> {
                val step = checkNotNull(CourseCatalog.step(place.id))
                val model = viewModel { CourseStepViewModel(step, progress, pool(), speaker) }
                val state by model.state.collectAsStateWithLifecycle()
                CourseStepScreen(
                    state, step.guideId?.let { GrammarGuideRef(it, "Ser i estar") },
                    CourseStepActions(
                        onStart = { this.page = Page(Place.Round(place.id, it)) }, onImport = { imports++ },
                        onOpenGuide = { openedGuides += it }, onListen = model::listen, onBack = { this.page = Page(Place.Path) },
                    ),
                )
            }
            is Place.Round -> {
                val model = viewModel {
                    CourseRoundViewModel(
                        checkNotNull(CourseCatalog.step(place.id)), place.mode, sessions, reviews, db.repository, settings, grammar, pool(),
                        progress, drafts, speaker, page.saved, Random(7),
                    )
                }
                val state by model.state.collectAsStateWithLifecycle()
                LaunchedEffect(state.step == RoundStep.Closed) {
                    if (state.step == RoundStep.Closed) this@CourseFlowTest.page = Page(Place.Step(place.id))
                }
                CourseRoundScreen(
                    state, model,
                    CourseRoundNavigation(
                        onBack = { this.page = Page(Place.Step(place.id)) }, onPath = { this.page = Page(Place.Path) },
                        onOpenStep = { this.page = Page(Place.Step(it.id)) },
                    ),
                )
            }
        }
    }

    private fun type(text: String) {
        compose.waitUntilExactlyOneExists(hasSetTextAction(), TIMEOUT)
        compose.onNode(hasSetTextAction()).performTextReplacement(text)
        compose.waitForIdle()
    }

    private fun scrollTo(title: String) {
        compose.waitUntilExactlyOneExists(hasScrollToNodeAction(), TIMEOUT)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(title, substring = true) and hasClickAction())
    }

    private fun openStep(title: String) {
        scrollTo(title)
        compose.onNode(hasText(title, substring = true) and hasClickAction()).performClick()
        compose.waitForIdle()
    }

    private fun tap(text: String, isPart: Boolean = false) {
        val node: SemanticsMatcher = hasText(text, substring = isPart) and hasClickAction()
        compose.waitUntilExactlyOneExists(node, TIMEOUT)
        // A person needs longer than a double tap to react to a new screen, and the app relies on it.
        Thread.sleep(350)
        // The buttons at the bottom of a step do not scroll.
        runCatching { compose.onNode(node).performScrollTo() }
        compose.onNode(node).performClick()
        compose.waitForIdle()
    }

    private fun tapInDialog(text: String) {
        waitFor(text)
        Thread.sleep(350)
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    private fun waitFor(text: String, isPart: Boolean = false) =
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasText(text, substring = isPart)).fetchSemanticsNodes().isNotEmpty() }

    /** Every text that an accessibility service could read, from the unmerged tree. */
    private fun allTexts(): List<String> {
        fun collect(node: SemanticsNode): List<String> =
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + node.children.flatMap { collect(it) }
        return collect(compose.onNode(isRoot(), useUnmergedTree = true).fetchSemanticsNode())
    }

    private companion object {
        const val TIMEOUT = 15_000L

        val SENTENCE_TEXTS = mapOf(
            "grammar-quiz-01.01" to Triple("Mis padres ___ de Sevilla.", "Moi rodzice są z Sewilli.", "Pochodzenie."),
            "course-test.01" to Triple("Hoy ___ mucho trabajo.", "Dziś mam dużo pracy.", "Mówisz o sobie."),
        )

        /** Two sentences in the present. The first has the ID of one from a guide, which gives a choice of verbs. */
        val SENTENCES = """{"schemaVersion": 1, "packId": "course-test", "titlePl": "Test", "locale": "es-ES", "source": "test",
            "verbs": [], "forms": [], "notes": [], "builds": [], "notApplicable": [],
            "exercises": [${SENTENCE_TEXTS.entries.zip(listOf("ser.pres.3pl", "tener.pres.1sg")).joinToString { (entry, form) ->
            val (es, pl, why) = entry.value
            """{"id": "${entry.key}", "level": "A2", "topic": "Test", "formIds": ["$form"], "es": "$es", "pl": "$pl", "whyPl": "$why"}"""
        }}]}"""
    }
}
