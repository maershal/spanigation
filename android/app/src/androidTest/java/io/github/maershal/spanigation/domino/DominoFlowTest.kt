package io.github.maershal.spanigation.domino

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsNode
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
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.domino.DominoPair
import io.github.maershal.spanigation.domain.domino.DominoRepository
import io.github.maershal.spanigation.domain.domino.DominoSet
import io.github.maershal.spanigation.domain.domino.DominoTemplate
import io.github.maershal.spanigation.domain.domino.DominoToken
import io.github.maershal.spanigation.domain.domino.PossessedGender
import io.github.maershal.spanigation.domain.domino.PossessedNumber
import io.github.maershal.spanigation.domain.grammar.GrammarGuideRef
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.VerbEntry
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.ui.domino.DominoScreen
import io.github.maershal.spanigation.ui.domino.DominoViewModel
import io.github.maershal.spanigation.ui.quiz.ExerciseEntry
import io.github.maershal.spanigation.ui.quiz.QuizContent
import io.github.maershal.spanigation.ui.quiz.QuizHomeActions
import io.github.maershal.spanigation.ui.quiz.QuizHomeScreen
import io.github.maershal.spanigation.ui.quiz.QuizHomeState
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real screen and view model with one or two known sentences. The way through the whole app is in [DominoNavigationTest]. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class DominoFlowTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private class FakeSpeaker : Speaker {
        override val isAvailable = MutableStateFlow(true)
        override val isSearching = MutableStateFlow(false)
        val heard = mutableListOf<String>()
        var stops = 0
        override fun prepare() = Unit
        override fun setRate(rate: Float) = Unit
        override fun toggle(text: String) { heard += text }
        override fun stop() { stops++ }
    }

    private class VerbsOnly(library: LibraryRepository, private val verbs: Map<String, VerbEntry>) : LibraryRepository by library {
        override suspend fun verbEntry(verbId: String) = verbs[verbId]
    }

    private val speaker = FakeSpeaker()
    private lateinit var viewModel: DominoViewModel
    private val openedGuides = mutableListOf<String>()

    private fun viewModel(
        saved: SavedStateHandle = SavedStateHandle(),
        verbs: Map<String, VerbEntry> = VERBS,
        repository: DominoRepository = SetOf(FRIENDS),
        seed: Long = 7,
    ) = DominoViewModel(repository, VerbsOnly(db.repository, verbs), speaker, saved) { seed }

    private fun open(
        opened: DominoViewModel = viewModel(),
        darkTheme: Boolean = false,
        width: Int = 411,
        fontScale: Float = 1f,
        guides: List<GrammarGuideRef> = emptyList(),
    ) {
        viewModel = opened
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(fontScale),
            ) {
                SpanigationTheme(darkTheme) {
                    var isOpen by remember { mutableStateOf(false) }
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    if (isOpen) {
                        DominoScreen(state, viewModel, onBack = {}, guides = guides, onOpenGuide = { openedGuides += it })
                    } else {
                        QuizHomeScreen(
                            QuizHomeState(QuizContent.Empty), QuizHomeActions(),
                            exercises = listOf(ExerciseEntry("domino", R.string.domino_title, R.string.domino_summary) { isOpen = true }),
                        )
                    }
                }
            }
        }
        waitFor("Ćwiczenia")
        compose.onNode(hasText("Domino", substring = true) and hasClickAction()).performScrollTo().performClick()
        waitFor("Domino")
    }

    @Test
    fun lastForgottenTileIsNamedWithoutItsNewForm() {
        open()
        waitFor("Zdanie 1 z 1")
        waitFor("Poprawione: 0")
        assertNothingIsGivenAway()
        compose.runOnIdle { viewModel.listen(TARGET) }

        put("Me", "Os")
        put("despido", "despedís")
        put("mis", "vuestros")
        put("vuelvo", "volvéis")
        waitFor("Poprawione: 4")
        assertNothingIsGivenAway()

        tap("Sprawdź")
        waitFor("Został jeden kafelek: mi")
        waitFor("Sprawdź ponownie")
        compose.onNode(tile("mi")).assert(needsWork)
        compose.onNode(hasText("vuestro")).assertDoesNotExist()
        assertNothingIsGivenAway()
        assertEquals("Silent before the solution", emptyList<String>(), speaker.heard)

        put("mi", "vuestro")
        compose.onNode(tile("vuestro zamiast mi")).assert(!needsWork)
        tap("Sprawdź ponownie")
        waitFor("Dobrze!")
        waitFor(TARGET)
        waitFor("Żegnacie się.")
        waitFor("Poprawione zdania: 1 z 1")
        tap("Posłuchaj: $TARGET")
        compose.runOnIdle { assertEquals(listOf(TARGET), speaker.heard) }
        tap("Zakończ")
        // Leaving is up to the navigation of the app, see [DominoNavigationTest].
        compose.waitUntilDoesNotExist(hasText("Zakończ"), TIMEOUT)
        assertEquals(0L, attempts())
    }

    @Test
    fun trapLooksAndOpensLikeAnyOtherTile() {
        open(viewModel(repository = SetOf(NAME)))
        waitFor("Zdanie 1 z 1")
        tap("Me")
        val trap = compose.onAllNodes(isSelectable()).fetchSemanticsNodes().size
        compose.onNode(isSelectable() and hasText("Me")).assertIsDisplayed()
        tap("dices")
        assertEquals(3, trap)
        compose.onAllNodes(isSelectable()).assertCountEquals(trap)
        tap("nombre")
        waitFor("To słowo nie ma formy osobowej — zostaje bez zmian")

        put("Me", "Se")
        put("dices", "dice")
        put("tu", "su")
        tap("Sprawdź")
        waitFor("Me tutaj zostaje bez zmian.")
        compose.onNode(tile("Se zamiast Me")).assert(needsWork)
        put("Se zamiast Me", "Me")
        waitFor("Poprawione: 2")
        tap("Sprawdź ponownie")
        waitFor("¿Me dice su nombre?")
    }

    @Test
    fun hintPointsAtATileAndTheWholeSentenceCanBeShown() {
        open()
        waitFor("Zdanie 1 z 1")
        tap("Podpowiedź")
        waitFor("Przyjrzyj się kafelkowi: Me")
        compose.onNode(tile("Me")).assert(needsWork)
        compose.onAllNodes(needsWork).assertCountEquals(1)
        assertNothingIsGivenAway()
        tap("Pokaż całość")
        waitFor("Całe zdanie po zmianie")
        waitFor(TARGET)
        waitFor("Poprawione zdania: 0 z 1")
        waitFor("Pokazane w całości: 1")
        tap("Posłuchaj: $TARGET")
        compose.runOnIdle { assertEquals(listOf(TARGET), speaker.heard) }
        tap("Nowa runda")
        waitFor("Poprawione: 0")
        assertEquals(0L, attempts())
    }

    @Test
    fun formCanBeTypedAndItsAccentPutWithTheBar() {
        open()
        waitFor("Zdanie 1 z 1")
        tap("Me")
        compose.onNode(hasText("Wpisuję")).assertDoesNotExist()
        tap("despido")
        tap("Wpisuję")
        compose.onNode(hasSetTextAction()).assertIsFocused()
        tap("Wstaw")
        waitFor("Wpisz formę.")
        compose.onNode(hasSetTextAction()).performTextInput("despedis")
        tap("Wstaw")
        waitForTile("despedis zamiast despido")
        compose.onNode(hasSetTextAction()).assertIsNotFocused()
        put("Me", "Os")
        put("mis", "vuestros")
        put("mi", "vuestro")
        tap("vuelvo")
        compose.onNode(hasSetTextAction()).performTextInput("volvéis")
        tap("Wstaw")
        tap("Sprawdź")
        waitFor("Sprawdź akcent: despedis")
        tap("despedis zamiast despido")
        tap("i, postaw akcent: í, litera 7 z 8")
        tap("Wstaw")
        tap("Sprawdź ponownie")
        waitFor("Dobrze!")
    }

    /** 320 dp: the tile is above the panel, and the page must not stay at the field. */
    @Test
    fun changedTileComesBackIntoView() {
        open(width = 320, fontScale = 2f)
        waitFor("Zdanie 1 z 1")
        put("Me", "Os")
        compose.onNode(tile("Os zamiast Me")).assertIsDisplayed()
        tap("despido")
        tap("Wpisuję")
        compose.onNode(hasSetTextAction()).performTextInput("despedís")
        tap("Wstaw")
        waitForTile("despedís zamiast despido")
        waitUntilStill(tile("despedís zamiast despido"))
        compose.onNode(tile("despedís zamiast despido")).assertIsDisplayed()
    }

    @Test
    fun nextSentenceStartsAnew() {
        open(viewModel(repository = SetOf(FRIENDS, NAME)))
        waitFor("Zdanie 1 z 2")
        tap("Pokaż całość")
        val stops = speaker.stops
        tap("Następne zdanie")
        waitFor("Zdanie 2 z 2")
        waitFor("Poprawione: 0")
        compose.runOnIdle { assertTrue("The next sentence is silent", speaker.stops > stops) }
    }

    /** What a turned phone keeps is the saved state: the view model is new. */
    @Test
    fun sentenceReturnsFromTheSavedState() {
        val saved = SavedStateHandle()
        val first = viewModel(saved)
        val store = ViewModelStore().apply { put("first", first) }
        compose.waitUntil(TIMEOUT) { saved.get<ArrayList<String>>("dominoTasks") != null }
        compose.runOnUiThread { first.put("friends yo vosotros", 0, "os") }
        Thread.sleep(DOUBLE_TAP)
        compose.runOnUiThread { first.check("friends yo vosotros") }
        compose.runOnUiThread { store.clear() }

        open(viewModel(saved))
        waitFor("Poprawione: 1")
        waitFor("Sprawdź ponownie")
        waitForTile("Os zamiast Me")
        compose.onAllNodes(needsWork).assertCountEquals(4)
    }

    /** The title of the guide would tell that a pronoun is the trap. One of the two guides is not in the app. */
    @Test
    fun guideIsLinkedOnlyOnceTheSentenceIsOver() {
        val asked = NAME.copy(id = "decir-nombre")
        open(viewModel(repository = SetOf(asked, asked.copy(id = "prestar-coche"))), guides = listOf(OBJECT_GUIDE))
        waitFor("Zdanie 1 z 2")
        assertNoGuide()
        put("Me", "Se")
        tap("Sprawdź")
        waitFor("Me tutaj zostaje bez zmian.")
        assertNoGuide()
        put("Se zamiast Me", "Me")
        put("dices", "dice")
        put("tu", "su")
        tap("Sprawdź ponownie")
        waitFor("Dobrze!")
        waitFor("Powiązana gramatyka")
        tap(OBJECT_LINK)
        compose.runOnIdle { assertEquals(listOf(OBJECT_GUIDE.id), openedGuides) }
        tap("Następne zdanie")
        waitFor("Zdanie 2 z 2")
        assertNoGuide()
        tap("Pokaż całość")
        waitFor("Całe zdanie po zmianie")
        assertButtons(OBJECT_LINK)
        assertTrue("A guide that is not there", texts().none { "osobowe" in it })
    }

    @Test
    fun sentenceWithoutAGuideHasNoLink() {
        open(guides = listOf(OBJECT_GUIDE))
        waitFor("Zdanie 1 z 1")
        tap("Pokaż całość")
        waitFor("Całe zdanie po zmianie")
        assertNoGuide()
    }

    /** The seed alone would now give other sentences, so the round would be lost. */
    @Test
    fun roundAboutAGuideReturnsFromTheSavedState() {
        val asked = NAME.copy(
            id = "decir-nombre",
            pairs = NAME.pairs + DominoPair(Person.SECOND_SINGULAR, "tú", Person.SECOND_PLURAL, "vosotros", "Powiesz mi?", "Powiecie mi?", "Pułapka."),
        )
        val set = SetOf(*Array(8) { FRIENDS.copy(id = "friends$it") }, asked)
        val saved = SavedStateHandle(mapOf("guideId" to "zaimki-osobowe-i-ty"))
        val first = viewModel(saved, repository = set)
        val store = ViewModelStore().apply { put("first", first) }
        compose.waitUntil(TIMEOUT) { saved.get<ArrayList<String>>("dominoTasks") != null }
        val tasks = checkNotNull(saved.get<ArrayList<String>>("dominoTasks")).toList()
        assertEquals("decir-nombre tú usted", tasks.first())
        assertEquals(5, tasks.size)
        assertEquals("zaimki-osobowe-i-ty", saved.get<String>("dominoRoundGuide"))
        compose.runOnUiThread {
            first.put(tasks.first(), 1, "dice")
            store.clear()
        }

        open(viewModel(saved, repository = set, seed = 8))
        waitFor("Zdanie 1 z 5")
        waitFor("Poprawione: 1")
        waitForTile("dice zamiast dices")
        assertEquals(tasks, saved.get<ArrayList<String>>("dominoTasks")?.toList())

        for (number in 1..5) {
            waitFor("Zdanie $number z 5")
            tap("Pokaż całość")
            if (number < 5) tap("Następne zdanie")
        }
        tap("Nowa runda")
        waitFor("Zdanie 1 z 5")
        waitFor("Poprawione: 0")
        assertEquals(null, saved.get<String>("guideId"))
        assertEquals("The next round is about everything", null, saved.get<String>("dominoRoundGuide"))
    }

    /** The second tap of a double one falls where the next stage has its own button. */
    @Test
    fun quickSecondTapDoesNotSkipTheSolution() {
        open(viewModel(repository = SetOf(FRIENDS, NAME)))
        waitFor("Zdanie 1 z 2")
        Thread.sleep(DOUBLE_TAP)
        compose.runOnUiThread {
            for (id in listOf("friends yo vosotros", "name tú usted")) {
                viewModel.showAll(id)
                viewModel.next(id)
            }
        }
        waitFor("Całe zdanie po zmianie")
        waitFor("Zdanie 1 z 2")
    }

    @Test
    fun withoutVerbsThereIsACalmMessage() {
        open(viewModel(verbs = VERBS - "volver"))
        waitFor("Brak zdań")
        compose.onNode(hasText("Sprawdź") and hasClickAction()).assertDoesNotExist()
    }

    @Test
    fun unreadableFileCanBeReadAgain() {
        var isBroken = true
        open(viewModel(repository = object : DominoRepository {
            override suspend fun sentences() = if (isBroken) throw IOException() else SetOf(FRIENDS).sentences()
        }))
        waitFor("Nie udało się wczytać zdań.")
        isBroken = false
        tap("Spróbuj ponownie")
        waitFor("Zdanie 1 z 1")
    }

    @Test
    fun onlyUnapprovedSentencesAreMarkedAsADraft() {
        open(viewModel(repository = SetOf(FRIENDS, trust = ContentTrust.APPROVED)))
        waitFor("Zdanie 1 z 1")
        compose.onNode(hasText("Szkic do sprawdzenia")).assertDoesNotExist()
    }

    @Test
    fun largeTextInTheLightThemeKeepsEverythingReachable() = everythingIsReachable(darkTheme = false)

    @Test
    fun largeTextInTheDarkThemeKeepsEverythingReachable() = everythingIsReachable(darkTheme = true)

    /** 320 dp with text at 200%. */
    private fun everythingIsReachable(darkTheme: Boolean) {
        open(
            viewModel(repository = SetOf(FRIENDS.copy(id = "traer-fotos"))),
            darkTheme = darkTheme, width = 320, fontScale = 2f, guides = listOf(OBJECT_GUIDE),
        )
        waitFor("Szkic do sprawdzenia")
        put("despido", "despedís")
        for (word in listOf("Me", "despedís zamiast despido", "de", "mis", "amigos", "y", "vuelvo", "a", "mi", "hotel")) {
            compose.onNode(tile(word)).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        assertButtons("Wpisuję", "Podpowiedź", "Pokaż całość", "Sprawdź")
        tap("Sprawdź")
        waitFor("Zostały 4 kafelki")
        tap("Pokaż całość")
        assertButtons("Posłuchaj: $TARGET", OBJECT_LINK, "Zakończ", "Nowa runda")
    }

    private val needsWork = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "wymaga poprawy")

    /** Tiles are the only buttons that cannot be selected and bear these words. */
    private fun tile(name: String) = hasText(name) and hasClickAction() and !isSelectable()

    private fun put(tile: String, word: String) {
        tapNode(tile(tile))
        tapNode(isSelectable() and hasText(word))
    }

    private fun assertButtons(vararg labels: String) {
        for (label in labels) {
            compose.onNode(hasText(label) and hasClickAction()).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
    }

    /** Neither the whole solution nor how many tiles have to change. */
    private fun assertNothingIsGivenAway() {
        val texts = texts()
        assertEquals(emptyList<String>(), texts.filter { it == TARGET || it == "Żegnacie się." || it == "Bo tak." || "Posłuchaj" in it })
        assertTrue(texts.filter { it.startsWith("Poprawione") }.all { it.matches(Regex("Poprawione: \\d")) })
        assertTrue("$texts", texts.none { "z 5" in it })
    }

    private fun assertNoGuide() =
        assertEquals(emptyList<String>(), texts().filter { it == "Powiązana gramatyka" || OBJECT_GUIDE.titlePl in it })

    /** Every text and description that an accessibility service could read, from the unmerged tree. */
    private fun texts(): List<String> {
        fun collect(node: SemanticsNode): List<String> = node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + node.children.flatMap { collect(it) }
        return collect(compose.onNode(isRoot(), useUnmergedTree = true).fetchSemanticsNode())
    }

    private fun attempts(): Long = db.database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM attempts").use {
        it.moveToFirst()
        it.getLong(0)
    }

    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), TIMEOUT)

    private fun waitForTile(name: String) = compose.waitUntilExactlyOneExists(tile(name), TIMEOUT)

    private fun tap(text: String, substring: Boolean = false) = tapNode(hasText(text, substring = substring) and hasClickAction())

    private fun tapNode(button: SemanticsMatcher) {
        compose.waitUntilExactlyOneExists(button, TIMEOUT)
        // Longer than a double tap, which the app ignores on purpose.
        Thread.sleep(DOUBLE_TAP)
        compose.onNode(button).performScrollTo()
        waitUntilStill(button)
        compose.onNode(button).performClick()
        compose.waitForIdle()
    }

    /** The keyboard moves the page as it opens and closes, which the test rule does not wait for. */
    private fun waitUntilStill(button: SemanticsMatcher) {
        var place = compose.onNode(button).fetchSemanticsNode().boundsInRoot
        var since = System.currentTimeMillis()
        compose.waitUntil(TIMEOUT) {
            Thread.sleep(50)
            val now = compose.onNode(button).fetchSemanticsNode().boundsInRoot
            if (now != place) {
                place = now
                since = System.currentTimeMillis()
            }
            System.currentTimeMillis() - since >= STILL
        }
    }

    private class SetOf(private vararg val templates: DominoTemplate, private val trust: ContentTrust = ContentTrust.EXAMPLE) :
        DominoRepository {
        override suspend fun sentences() = DominoSet(1, "domino", templates.toList(), trust)
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val DOUBLE_TAP = 350L
        const val STILL = 200L
        val OBJECT_GUIDE = GrammarGuideRef("zaimki-lo-la-le", "Zaimki lo, la i le")
        const val OBJECT_LINK = "Zobacz przewodnik gramatyczny: Zaimki lo, la i le"
        const val TARGET = "Os despedís de vuestros amigos y volvéis a vuestro hotel."

        fun entry(id: String, vararg answers: String): Pair<String, VerbEntry> {
            val forms = (Person.entries - Person.NONE).zip(answers) { person, answer ->
                val slot = FormSlot(id, VerbCategory.PRESENT, person)
                VerbForm(slot.formId, slot, listOf(answer))
            }
            return id to VerbEntry(Verb(id, id, "znaczenie"), forms, emptyList())
        }

        val VERBS = mapOf(
            entry("despedirse", "me despido", "te despides", "se despide", "nos despedimos", "os despedís", "se despiden"),
            entry("volver", "vuelvo", "vuelves", "vuelve", "volvemos", "volvéis", "vuelven"),
            entry("decir", "digo", "dices", "dice", "decimos", "decís", "dicen"),
        )

        fun fixed(text: String, suffix: String = "") = DominoToken.Fixed(text, emptyList(), "", suffix, false)

        fun verb(id: String, strips: Boolean = false) = DominoToken.Verb(id, VerbCategory.PRESENT, strips, "", "", false)

        fun mine(number: PossessedNumber) = DominoToken.Possessive(PossessedGender.M, number, "", "", false)

        val FRIENDS = DominoTemplate(
            "friends",
            listOf(
                DominoToken.Reflexive("", "", true), verb("despedirse", strips = true), fixed("de"), mine(PossessedNumber.PL),
                fixed("amigos"), fixed("y"), verb("volver"), fixed("a"), mine(PossessedNumber.SG), fixed("hotel", "."),
            ),
            listOf(DominoPair(Person.FIRST_SINGULAR, "yo", Person.SECOND_PLURAL, "vosotros", "Żegnam się.", "Żegnacie się.", "Bo tak.")),
        )

        val NAME = DominoTemplate(
            "name",
            listOf(
                DominoToken.Fixed("me", listOf("me", "te", "se"), "¿", "", true), verb("decir"), mine(PossessedNumber.SG),
                fixed("nombre", "?"),
            ),
            listOf(DominoPair(Person.SECOND_SINGULAR, "tú", Person.THIRD_SINGULAR, "usted", "Powiesz mi?", "Powie mi pan?", "Pułapka.")),
        )
    }
}
