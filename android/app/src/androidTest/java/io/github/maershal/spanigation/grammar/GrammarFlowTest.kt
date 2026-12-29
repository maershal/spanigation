package io.github.maershal.spanigation.grammar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.data.grammar.AssetGrammarRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.db.MovableClock
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.exercises.ExerciseGuideLinks
import io.github.maershal.spanigation.domain.gapquiz.GuideReviews
import io.github.maershal.spanigation.domain.grammar.GrammarBlock
import io.github.maershal.spanigation.domain.grammar.GrammarGuide
import io.github.maershal.spanigation.domain.grammar.GrammarGuideRef
import io.github.maershal.spanigation.domain.grammar.GrammarRepository
import io.github.maershal.spanigation.domain.grammar.GrammarSection
import io.github.maershal.spanigation.domain.grammar.GuideProgressRepository
import io.github.maershal.spanigation.domain.grammar.PictureContent
import io.github.maershal.spanigation.domain.grammar.TextSpan
import io.github.maershal.spanigation.domain.grammar.TimelineScene
import io.github.maershal.spanigation.domain.grammar.TimelineVariant
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.gapquiz.MemoryGrammarReviews
import io.github.maershal.spanigation.ui.grammar.AxisLabels
import io.github.maershal.spanigation.ui.grammar.GrammarGuideScreen
import io.github.maershal.spanigation.ui.grammar.GrammarNavigation
import io.github.maershal.spanigation.ui.grammar.GrammarViewModel
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** One guide with its real text, view model and database. The way through the whole app is in [GrammarNavigationTest]. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class GrammarFlowTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    /** Says nothing and remembers what it was asked for. Null means silence. */
    private class RecordingSpeaker : Speaker {
        val requests = mutableListOf<String?>()
        override val isAvailable = MutableStateFlow(true)
        override val isSearching = MutableStateFlow(false)
        override fun prepare() = Unit
        override fun setRate(rate: Float) = Unit
        override fun toggle(text: String) {
            requests += text
        }
        override fun stop() {
            requests += null
        }
    }

    private val speaker = RecordingSpeaker()

    private val time = MovableClock("2026-12-20T10:00", ZoneId.of("UTC"))
    private val sessions get() = RoomSessionRepository(db.database, db.repository, time, { time.zone }) { 7 }
    private val grammar = AssetGrammarRepository(
        list = { db.context.assets.list(AssetGrammarRepository.FOLDER).orEmpty().toList() },
        open = { db.appAsset("${AssetGrammarRepository.FOLDER}/$it") },
    )
    private var progress: GuideProgressRepository = MemoryGuideProgress()
    private val reviews = MemoryGrammarReviews()
    private var guideId = "ser-vs-estar"
    private val guide: GrammarGuide by lazy { runBlocking { grammar.guides().single { it.id == guideId } } }
    private val scenes by lazy { guide.blocks.filterIsInstance<GrammarBlock.TimeSlider>().single().scenes }
    private lateinit var restoration: StateRestorationTester
    private lateinit var viewModel: GrammarViewModel
    private val opened = mutableListOf<String>()

    private fun open(
        isInRound: Boolean = false,
        darkTheme: Boolean = false,
        width: Int = 411,
        fontScale: Float = 1f,
        source: GrammarRepository = grammar,
        sectionId: String? = null,
        next: GrammarGuideRef? = null,
    ) {
        viewModel = GrammarViewModel(guide.id, isInRound, source, db.repository, sessions, speaker, progress, reviews)
        val navigation = GrammarNavigation(
            onOpenVerb = { opened += it },
            onOpenTense = { opened += it.code },
            onImport = { opened += "import" },
            onResumeQuiz = { opened += "quiz" },
            onOpenGuide = { opened += it },
            onOpenAlly = { opened += "ally $it" },
            onOpenDomino = { opened += "domino $it" },
        )
        restoration = StateRestorationTester(compose)
        restoration.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(fontScale),
            ) {
                SpanigationTheme(darkTheme) {
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    GrammarGuideScreen(state, viewModel, navigation, emptyList(), R.string.grammar_back, sectionId, next)
                }
            }
        }
        waitFor(guide.summaryPl)
    }

    @Test
    fun largeTextInTheLightThemeShowsTablesAndTraps() = everythingIsReachable(darkTheme = false)

    @Test
    fun largeTextInTheDarkThemeShowsTablesAndTraps() = everythingIsReachable(darkTheme = true)

    /** It has the most tables, and no quiz. */
    @Test
    fun guideWithoutAQuizShowsTablesAndTraps() {
        guideId = "alfabet-sylaby-akcent"
        everythingIsReachable(darkTheme = false)
        assertNoQuizButton()
        compose.onNodeWithText("Importuj paczkę").assertDoesNotExist()
    }

    @Test
    fun scenesOnAnAxisAreReadWithLargeText() = pictureIsReachable("od-kiedy-hace-desde")

    @Test
    fun tilesAreReadWithLargeText() = pictureIsReachable("zaimki-lo-la-le")

    @Test
    fun branchesAreReadWithLargeText() = pictureIsReachable("muy-czy-mucho")

    @Test
    fun borderIsReadWithLargeText() = pictureIsReachable("saber-vs-conocer")

    private fun pictureIsReachable(id: String) {
        guideId = id
        assertTrue(guide.blocks.any { it is GrammarBlock.Picture })
        everythingIsReachable(darkTheme = true)
    }

    /** The drawings themselves say nothing, so a screen reader has to find their meaning in these texts. */
    private fun GrammarBlock.Picture.spokenParts(): List<String> = listOf(titlePl) + when (val picture = content) {
        is PictureContent.Scenes -> picture.scenes.map { it.pl } + picture.scenes.filter { it.becomes.isNotEmpty() }.map { scene ->
            "${scene.tiles.joinToString(" ") { it.text }} zmienia się w ${scene.becomes.joinToString(" ") { it.text }}"
        }
        is PictureContent.Syllables -> picture.groups.flatMap { it.words }.map { "${it.word}, akcent na sylabie ${it.syllables[it.stressed]}" }
        is PictureContent.Branches -> picture.branches.flatMap { branch -> branch.cases.map { it.text.whole() } + branch.notePl }
        is PictureContent.Border -> picture.sides.map { it.example.whole() }
    }

    /** 320 dp with text at 200%. A row of a table is read as one text with the names of its columns. */
    private fun everythingIsReachable(darkTheme: Boolean) {
        open(darkTheme = darkTheme, width = 320, fontScale = 2f)
        assertEquals(guide.trust != ContentTrust.APPROVED, "Szkic do sprawdzenia" in texts())
        for (block in guide.blocks) {
            when (block) {
                is GrammarBlock.ComparisonTable -> for (row in block.rows) {
                    val spoken = block.headers.zip(row).joinToString(". ") { (header, cell) -> "${header.whole()}: ${cell.whole()}" }
                    compose.onNodeWithText(spoken).performScrollTo().assertIsDisplayed()
                }
                is GrammarBlock.Callout -> compose.onNode(hasText(block.titlePl)).performScrollTo().assertIsDisplayed()
                is GrammarBlock.Picture -> for (text in block.spokenParts()) {
                    // A table may repeat the text.
                    compose.onAllNodes(hasText(text, substring = true)).onFirst().performScrollTo().assertIsDisplayed()
                }
                else -> Unit
            }
        }
        if (ExerciseGuideLinks.allyCuesForGuide(guide.id).isNotEmpty()) {
            compose.onNodeWithText("Sojusznik czy zdrajca?").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        assertTrue("Pułapka" in texts())
        assertFalse("No markup", texts().any { text -> text.any { it in "<>*" } })
    }

    @Test
    fun guideThatNobodyHasApprovedIsLabelled() {
        open(source = object : GrammarRepository {
            override suspend fun guides() = listOf(guide.copy(trust = ContentTrust.EXAMPLE))
        })
        compose.onNodeWithText("Szkic do sprawdzenia").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun questionsOfAGuideCanComeBack() {
        guideId = "muy-czy-mucho"
        fun show(waiting: Int, new: Int, next: LocalDate?) {
            reviews.overview.update { it.copy(guides = mapOf(guideId to GuideReviews(waiting, new, next, isMastered = false))) }
        }
        show(waiting = 0, new = 12, next = null)
        open(width = 320, fontScale = 2f)
        waitFor("Nowe: 12 pytań")
        val switch = compose.onNode(hasText("Powtarzaj ten temat (FSRS)") and isToggleable())
        switch.performScrollTo().assertHeightIsAtLeast(48.dp).assertIsOff().performClick().assertIsOn()
        assertEquals(setOf(guideId), reviews.overview.value.tracked)
        show(waiting = 3, new = 9, next = LocalDate.parse("2026-12-23"))
        waitFor("Na dziś: 3 pytania")
        show(waiting = 0, new = 9, next = LocalDate.parse("2026-12-23"))
        waitFor("Najbliższa powtórka: ")

        reviews.failWrites = true
        switch.performClick().assertIsOn()
        waitFor("Nie udało się zapisać")
        reviews.failWrites = false
        switch.performClick().assertIsOff()
    }

    @Test
    fun withoutItsSentencesTheQuizOffersOnlyTheImport() {
        runBlocking { db.loadStarterDeck() }
        open()
        waitFor("nie ma jeszcze w bibliotece")
        assertNoQuizButton()
        compose.onNodeWithText("Importuj paczkę").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf("import"), opened)
    }

    @Test
    fun oneImportedSentenceIsEnoughForAQuiz() {
        importSentence()
        open()
        waitFor(START)
        compose.onNodeWithText(START).performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        waitFor("Masz rozpoczęty quiz")
        assertTrue(viewModel.state.value.opensQuiz)
        val quiz = runBlocking { sessions.resume(ItemKind.EXERCISE) }
        assertEquals(listOf(SENTENCE), quiz?.questions?.map { it.item.id })
        assertEquals(setOf("ser", "estar"), quiz?.filter?.verbChoice)
        assertNoQuizButton()
        assertEquals("Reading and starting grade nothing", 0L, db.long("SELECT COUNT(*) FROM attempts"))
    }

    @Test
    fun switchedOffVerbLeavesNoDeadButton() {
        importSentence()
        runBlocking { db.repository.setInPractice(PracticeTarget.VERB, "ser", false) }
        open()
        waitFor("są wyłączone z ćwiczeń")
        assertNoQuizButton()
        compose.onNodeWithText("Importuj paczkę").assertDoesNotExist()
    }

    @Test
    fun aboveARoundThereIsNoQuiz() {
        importSentence()
        open(isInRound = true)
        waitFor("po zakończeniu rundy")
        assertNoQuizButton()
        compose.onNodeWithText("Importuj paczkę").assertDoesNotExist()
    }

    @Test
    fun onlyVerbsOfTheLibraryAreLinked() {
        importSentence()
        open()
        waitFor("Powiązane czasowniki")
        compose.onNodeWithText("Otwórz odmianę: ser").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("Otwórz odmianę: estar").assertDoesNotExist()
        val tense = VerbCategory.IMPERFECT
        compose.onNodeWithText("Otwórz przewodnik po czasie: ${tense.nameEs}").performScrollTo().performClick()
        assertEquals(listOf("ser", tense.code), opened)
    }

    private fun chip(section: GrammarSection) = compose.onNodeWithText("Przejdź do sekcji: ${section.titlePl}")

    private fun scrolled(): Float =
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()

    /** Below the top of the screen. */
    private fun top(section: GrammarSection): Float {
        val root = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).fetchSemanticsNode()
        return compose.onNode(hasText(section.titlePl) and isHeading()).fetchSemanticsNode().positionInRoot.y - root.positionInRoot.y
    }

    private fun assertAtTheTop(section: GrammarSection) {
        compose.waitForIdle()
        val room = with(compose.density) { 60.dp.toPx() }
        assertTrue("${section.titlePl}: ${top(section)}", top(section) in 0f..room)
    }

    @Test
    fun chipsLeadToEverySection() {
        guideId = "indefinido-vs-imperfecto"
        open()
        // Scrolling to a chip moves only the row of chips, so the page has to be brought back to it first.
        fun showChips() = compose.onNodeWithText(guide.summaryPl).performScrollTo()
        for (section in guide.sections.dropLast(1)) {
            showChips()
            chip(section).performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
            assertAtTheTop(section)
        }
        showChips()
        chip(guide.sections.last()).performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNode(hasText(guide.sections.last().titlePl) and isHeading()).assertIsDisplayed()
    }

    @Test
    fun chipsAreReachableWithLargeText() {
        open(width = 320, fontScale = 2f)
        for (section in guide.sections) chip(section).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        chip(guide.sections[2]).performScrollTo().performClick()
        assertAtTheTop(guide.sections[2])
    }

    /** For two seconds a new activity brings the page back to its place. A jump, even to the very end, comes first. */
    @Test
    fun jumpToTheEndRightAfterARestartIsNotUndone() {
        open()
        chip(guide.sections[1]).performScrollTo().performClick()
        assertAtTheTop(guide.sections[1])
        val before = scrolled()
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        assertEquals("The place is kept", before, scrolled(), 1f)
        chip(guide.sections.last()).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        val after = scrolled()
        assertTrue("$before → $after", after > before)
        compose.mainClock.advanceTimeBy(2_500)
        compose.waitForIdle()
        assertEquals(after, scrolled(), 1f)
    }

    @Test
    fun guideOpensAtTheGivenSectionOnlyOnce() {
        open(sectionId = guide.sections[2].id)
        assertAtTheTop(guide.sections[2])
        chip(guide.sections[1]).performSemanticsAction(SemanticsActions.OnClick)
        assertAtTheTop(guide.sections[1])
        val before = scrolled()
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        assertEquals(before, scrolled(), 1f)
    }

    @Test
    fun unknownSectionOpensTheGuideAtItsTop() {
        open(sectionId = "nie-istnieje")
        compose.waitForIdle()
        assertEquals(0f, scrolled(), 0f)
    }

    @Test
    fun nextGuideIsOffered() {
        open(next = GrammarGuideRef("subjuntivo", "Subjuntivo vs indicativo"))
        compose.onNode(hasText("Dalej w dziale") and isHeading()).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Subjuntivo vs indicativo").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf("subjuntivo"), opened)
    }

    @Test
    fun withoutANextGuideThereIsNoCard() {
        open()
        compose.onNodeWithText("Dalej w dziale").assertDoesNotExist()
    }

    @Test
    fun exercisesWithCardsAboutTheGuideAreOffered() {
        open()
        compose.onNodeWithText("Poćwicz w ćwiczeniach").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Domino").assertDoesNotExist()
        tap("Sojusznik czy zdrajca?")
        assertEquals(listOf("ally ser-vs-estar"), opened)
    }

    @Test
    fun guideWithoutCardsOffersNoExercises() {
        guideId = "imperativo-zaimki"
        open()
        compose.onNodeWithText(MARK).performScrollTo()
        for (text in listOf("Poćwicz w ćwiczeniach", "Sojusznik czy zdrajca?", "Domino")) assertFalse(text, text in texts())
    }

    @Test
    fun guideIsMarkedAsReadOnlyOnRequest() {
        open()
        val mark = compose.onNodeWithText(MARK).performScrollTo().assertIsOff().assertHeightIsAtLeast(48.dp)
        mark.performClick().assertIsOn()
        assertEquals(setOf(guide.id), runBlocking { progress.readIds.first() })
        mark.performClick().assertIsOff()
        assertEquals(emptySet<String>(), runBlocking { progress.readIds.first() })
        assertEquals("Reading grades nothing", 0L, db.long("SELECT COUNT(*) FROM attempts"))
    }

    @Test
    fun markThatCannotBeStoredSaysSo() {
        var isBroken = true
        val memory = MemoryGuideProgress()
        progress = object : GuideProgressRepository by memory {
            override suspend fun setRead(guideId: String, isRead: Boolean) {
                if (isBroken) throw IOException("The disk is full")
                memory.setRead(guideId, isRead)
            }
        }
        open()
        compose.onNodeWithText(MARK).performScrollTo().performClick()
        waitFor(NOT_SAVED)
        compose.onNodeWithText(MARK).assertIsOff()
        isBroken = false
        compose.onNodeWithText(MARK).performClick().assertIsOn()
        compose.onNodeWithText(NOT_SAVED).assertDoesNotExist()
    }

    @Test
    fun exploringShowsAndReadsTheSentenceOfEveryPosition() {
        openTimeSlider()
        val scene = scenes.first()
        for (variant in listOf(scene.before, scene.after, scene.during)) {
            tapPosition(variant.labelPl)
            assertExplored(scene, variant)
            compose.onNodeWithText("Posłuchaj: ${variant.example.es}").performScrollTo().performClick()
            assertEquals(variant.example.es, speaker.requests.last())
        }
        tapPosition(scene.before.labelPl)
        assertNull("The sentence before is silenced", speaker.requests.last())
    }

    @Test
    fun scenesGoRoundInBothDirections() {
        openTimeSlider()
        tap("Poprzednia")
        assertExplored(scenes.last(), scenes.last().during)
        assertNull("The sentence before is silenced", speaker.requests.last())
        tap("Następna")
        assertExplored(scenes.first(), scenes.first().during)
        tap("Następna")
        assertExplored(scenes[1], scenes[1].during)
    }

    /** The axis is hidden from a screen reader, so a finger finds it right above the first of the buttons. */
    @Test
    fun draggingMovesTheEventAndUpwardsItScrolls() {
        openTimeSlider()
        val scene = scenes.first()
        compose.onNodeWithText("Ćwicz").performScrollTo()
        compose.onNode(position(scene.before.labelPl)).performScrollTo()
        val root = compose.onNode(isRoot())
        fun button(variant: TimelineVariant) = compose.onNode(position(variant.labelPl)).fetchSemanticsNode().boundsInRoot
        // The panel has a padding of 12 dp, two lines of marks, 8 dp of space and then the fields. A moved event may
        // scroll the page to its sentence, so the place of the axis is looked for before every gesture.
        fun axis() = with(compose.density) { button(scene.before).top - 90.dp.toPx() }
        val (first, last) = button(scene.before) to button(scene.after)
        axis().let { y -> root.performTouchInput { swipe(Offset((first.left + last.right) / 2, y), Offset(last.center.x, y), 300) } }
        compose.waitForIdle()
        assertExplored(scene, scene.after)
        axis().let { y -> root.performTouchInput { swipe(Offset(last.center.x, y), Offset(first.center.x, y), 300) } }
        compose.waitForIdle()
        assertExplored(scene, scene.before)

        compose.onNodeWithText("Ćwicz").performScrollTo()
        val before = button(scene.before).top
        axis().let { y -> root.performTouchInput { swipe(Offset(first.center.x, y), Offset(first.center.x, y - 200f), 300) } }
        compose.waitForIdle()
        assertExplored(scene, scene.before)
        assertTrue(button(scene.before).top < before)
    }

    @Test
    fun practiceHidesTheMeaningUntilTheRightPosition() {
        openTimeSlider()
        tap("Ćwicz")
        val (scene, target) = asked()
        assertNoAnswer(scene)
        assertFalse(isSelected(scene.variants.map { it.labelPl }))
        compose.onNodeWithText("Posłuchaj: ${target.example.es}").performScrollTo().performClick()
        assertEquals(target.example.es, speaker.requests.last())

        tap("Sprawdź")
        compose.onNodeWithText("Wybierz położenie na osi.").performScrollTo().assertIsDisplayed()

        val wrong = scene.variants.first { it != target }
        tapPosition(wrong.labelPl)
        tap("Sprawdź")
        compose.onNodeWithText("Tak byłoby przy ${wrong.example.highlight}.").performScrollTo().assertIsDisplayed()
        assertTrue(wrong.example.pl in texts())
        assertFalse("The right answer stays hidden", target.example.pl in texts())
        assertFalse(scene.variants.any { it.example.whyPl in texts() })

        tapPosition(target.labelPl)
        assertNoAnswer(scene)
        tap("Sprawdź")
        compose.onNodeWithText("Dobrze!").performScrollTo().assertIsDisplayed()
        assertTrue(target.example.pl in texts() && target.example.whyPl in texts())
        tap("Następna scena")
        assertNoAnswer(asked().first)
        assertNull("The sentence before is silenced", speaker.requests.last())
        assertEquals("Practice grades nothing", 0L, db.long("SELECT COUNT(*) FROM attempts"))
    }

    @Test
    fun answerCanBeShownAfterAMistakeAndPracticeEndsWithASummary() {
        openTimeSlider()
        tap("Ćwicz")
        for (number in scenes.indices) {
            val (scene, target) = asked()
            if (number == 0) {
                compose.onNodeWithText("Pokaż odpowiedź").assertDoesNotExist()
                tapPosition(scene.variants.first { it != target }.labelPl)
                tap("Sprawdź")
                tap("Pokaż odpowiedź")
                compose.onNodeWithText("Właściwe położenie: ${target.labelPl}").performScrollTo().assertIsDisplayed()
                assertTrue(target.example.pl in texts() && target.example.whyPl in texts())
            } else {
                tapPosition(target.labelPl)
                tap("Sprawdź")
            }
            tap(if (number == scenes.lastIndex) "Podsumowanie" else "Następna scena")
        }
        compose.onNodeWithText("Za pierwszym razem: 9 z 10").performScrollTo().assertIsDisplayed()
        tap("Zacznij od nowa")
        assertNoAnswer(asked().first)
        assertEquals("Practice grades nothing", 0L, db.long("SELECT COUNT(*) FROM attempts"))
    }

    @Test
    fun turnedPhoneKeepsThePlaceAndChangingTheModeClearsIt() {
        openTimeSlider()
        tap("Następna")
        tapPosition(scenes[1].after.labelPl)
        restoration.emulateSavedInstanceStateRestore()
        assertExplored(scenes[1], scenes[1].after)

        tap("Ćwicz")
        assertNull("The sentence before is silenced", speaker.requests.last())
        val (scene, target) = asked()
        assertFalse("Nothing comes from exploring", isSelected(scene.variants.map { it.labelPl }))
        val wrong = scene.variants.first { it != target }
        tapPosition(wrong.labelPl)
        tap("Sprawdź")
        restoration.emulateSavedInstanceStateRestore()
        assertEquals(scene to target, asked())
        compose.onNodeWithText("Tak byłoby przy ${wrong.example.highlight}.").performScrollTo().assertIsDisplayed()

        tap("Odkrywaj")
        assertExplored(scenes[1], scenes[1].during)
        tap("Ćwicz")
        assertNoAnswer(asked().first)
    }

    @Test
    fun largeTextInTheLightThemeKeepsThePositions() = positionsAreReachable(darkTheme = false)

    @Test
    fun largeTextInTheDarkThemeKeepsThePositions() = positionsAreReachable(darkTheme = true)

    /** 320 dp with text at 200%. */
    private fun positionsAreReachable(darkTheme: Boolean) {
        openTimeSlider(darkTheme, width = 320, fontScale = 2f)
        for (scene in scenes) {
            for (variant in scene.variants) {
                val button = compose.onNode(position(variant.labelPl)).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
                val layouts = mutableListOf<TextLayoutResult>()
                button.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                assertFalse(variant.labelPl, layouts.single().hasVisualOverflow)
                button.performClick()
                assertExplored(scene, variant)
            }
            tap("Następna")
        }
    }

    /** The axis is silent, so its labels are looked at alone, in the width they have at 320 dp. */
    @Test
    fun outermostHoursKeepAwayFromTheFrameOfTheAxis() {
        guideId = "indefinido-vs-imperfecto"
        val fontScale = mutableFloatStateOf(2f)
        val labels = mutableStateOf(scenes.first().axisLabels)
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale.floatValue)) {
                SpanigationTheme(darkTheme = false) { Box(Modifier.width(236.dp).testTag("axis")) { AxisLabels(labels.value, Color.Black) } }
            }
        }
        for (scale in listOf(1f, 2f)) {
            for (scene in scenes) {
                compose.runOnIdle {
                    fontScale.floatValue = scale
                    labels.value = scene.axisLabels
                }
                val axis = compose.onNodeWithTag("axis").fetchSemanticsNode().let { it.positionInRoot.x..it.positionInRoot.x + it.size.width }
                for (label in scene.axisLabels) {
                    val text = compose.onNodeWithText(label).fetchSemanticsNode()
                    val place = text.positionInRoot.x..text.positionInRoot.x + text.size.width
                    assertTrue("$scale $label: $place in $axis", place.start >= axis.start && place.endInclusive <= axis.endInclusive)
                }
                if (scale == 1f) {
                    // Ordinary text has room enough to stay under its mark, in the middle of a quarter.
                    val (side, inside) = with(compose.density) { 4.dp.toPx() to 228.dp.toPx() }
                    val first = compose.onNodeWithText(scene.axisLabels.first()).fetchSemanticsNode()
                    assertEquals(axis.start + side + inside / 8, first.positionInRoot.x + first.size.width / 2f, 2f)
                }
            }
        }
    }

    /** 320 dp with text at 200%: the buttons fill the screen, so the sentence has to come to them. */
    @Test
    fun movedEventBringsItsSentenceIntoView() {
        openTimeSlider(width = 320, fontScale = 2f)
        val scene = scenes.first()
        for (variant in listOf(scene.before, scene.after)) {
            compose.onNode(position(variant.labelPl)).performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNodeWithText(variant.example.es).assertIsDisplayed()
        }
    }

    private fun openTimeSlider(darkTheme: Boolean = false, width: Int = 411, fontScale: Float = 1f) {
        guideId = "indefinido-vs-imperfecto"
        open(darkTheme = darkTheme, width = width, fontScale = fontScale)
    }

    private fun position(label: String) = isSelectable() and hasText(label)

    private fun tapPosition(label: String) {
        compose.onNode(position(label)).performScrollTo().performClick()
        compose.onNode(position(label)).assertIsSelected()
    }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun isSelected(labels: List<String>) =
        labels.any { compose.onAllNodes(position(it) and SemanticsMatcher.expectValue(SemanticsProperties.Selected, true)).fetchSemanticsNodes().isNotEmpty() }

    private fun assertExplored(scene: TimelineScene, shown: TimelineVariant) {
        compose.onNode(position(shown.labelPl)).assertIsSelected()
        val texts = texts()
        for (variant in scene.variants) {
            for (text in with(variant.example) { listOf(es, pl, whyPl) }) assertEquals(text, variant == shown, text in texts)
        }
    }

    /** The scene and the position of the only sentence on the screen. */
    private fun asked(): Pair<TimelineScene, TimelineVariant> {
        val texts = texts()
        return scenes.flatMap { scene -> scene.variants.map { scene to it } }.single { (_, variant) -> variant.example.es in texts }
    }

    private fun assertNoAnswer(scene: TimelineScene) {
        val texts = texts()
        for (variant in scene.variants) assertFalse(texts.any { variant.example.pl in it || variant.example.whyPl in it })
    }

    private fun assertNoQuizButton() = assertFalse(texts().any { it.startsWith("Sprawdź się ·") })

    private fun importSentence() {
        runBlocking {
            db.import(
                """{"schemaVersion": 1, "packId": "guide-test", "titlePl": "Test", "locale": "es-ES", "source": "test",
                   "verbs": [{"id": "ser", "lemma": "ser", "pl": "być"}],
                   "forms": [{"id": "ser.pres.3pl", "verbId": "ser", "category": "ind.pres", "person": "3pl", "answers": ["son"]}],
                   "exercises": [{"id": "$SENTENCE", "level": "A2", "topic": "Ser vs estar", "formIds": ["ser.pres.3pl"],
                     "es": "Mis padres ___ de Sevilla.", "pl": "Moi rodzice są z Sewilli.", "whyPl": "Pochodzenie."}],
                   "notes": [], "builds": [], "notApplicable": []}""",
            )
        }
    }

    private fun List<TextSpan>.whole() = joinToString("") { it.text }

    private fun texts(): List<String> {
        fun all(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::all)
        return all(compose.onNode(isRoot()).fetchSemanticsNode())
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }
    }

    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), TIMEOUT)

    private companion object {
        const val TIMEOUT = 30_000L
        const val SENTENCE = "grammar-quiz-01.01"
        const val MARK = "Oznacz jako przeczytany"
        const val NOT_SAVED = "Nie udało się zapisać. Spróbuj ponownie."
        const val START = "Sprawdź się · 1 zdanie"
    }
}
