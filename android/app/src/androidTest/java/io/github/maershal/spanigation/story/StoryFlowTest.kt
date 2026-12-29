package io.github.maershal.spanigation.story

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.story.AssetStoryRepository
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.library.APPROVED_LIBRARY
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.domain.story.Story
import io.github.maershal.spanigation.domain.story.StoryRepository
import io.github.maershal.spanigation.ui.story.StoryScreen
import io.github.maershal.spanigation.ui.story.StoryViewModel
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The first episode with the forms that the library has. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class StoryFlowTest {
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

    private class Broken(private val stories: StoryRepository) : StoryRepository by stories {
        var isBroken = true
        override suspend fun stories(): List<Story> = if (isBroken) error("Test") else stories.stories()
    }

    private val speaker = FakeSpeaker()
    private val stories = AssetStoryRepository(
        list = { db.context.assets.list(AssetStoryRepository.FOLDER).orEmpty().toList() },
        open = { db.appAsset("${AssetStoryRepository.FOLDER}/$it") },
    )
    private val story = runBlocking { stories.stories().first() }
    private var left = 0

    @Before
    fun loadLibrary() = runBlocking<Unit> {
        val packs = APPROVED_LIBRARY.filter { it.packId in PACKS }
        assertEquals(PACKS.size, packs.size)
        val loaded = db.wholeLibraryLoader(packs).load()
        assertTrue("$loaded", loaded is StarterDeckState.Ready)
    }

    private fun model(saved: SavedStateHandle = SavedStateHandle(), repository: StoryRepository = stories) =
        StoryViewModel(1, repository, db.repository, speaker, saved)

    private fun open(viewModel: StoryViewModel = model(), darkTheme: Boolean = false, width: Int = 411, fontScale: Float = 1f) =
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, 800.dp)) then DeviceConfigurationOverride.FontScale(fontScale),
            ) {
                SpanigationTheme(darkTheme) {
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    StoryScreen(state, viewModel, viewModel::picture, onBack = { left++ })
                }
            }
        }

    @Test
    fun wholeEpisodeIsReadAndStoresNothing() {
        val before = db.dump()
        open()
        waitFor("La llave azul de Segovia")
        // The gap hides the lines below it.
        waitFor("llegar · él / ella / usted")
        compose.onNode(hasText("cansada", substring = true)).assertDoesNotExist()
        readScenes(wrongLine = "s1.02")
        for ((index, question) in story.questions.withIndex()) {
            waitFor("Pytanie ${index + 1} z 4")
            tap(question.options[if (index == 3) 2 else question.correctIndex])
            waitFor(question.whyPl)
            tap("Dalej")
        }
        waitFor("Dobre formy: 9 z 10")
        waitFor("Dobre odpowiedzi o treści: 3 z 4")
        waitFor("Do przejrzenia")
        assertEquals(before, db.dump())
        tap("Przejdź do kamienia 1")
        compose.runOnIdle { assertEquals(1, left) }
        tap("Przeczytaj od nowa")
        waitFor("Scena 1 z 4")
        waitFor("llegar · él / ella / usted")
    }

    @Test
    fun lineShowsItsTranslationAndIsReadAloud() {
        open()
        tap("llega")
        val line = story.scenes.first().lines.first()
        waitFor(line.wholeEs)
        compose.onNode(hasText(line.pl)).assertDoesNotExist()
        tap("Posłuchaj: ${line.wholeEs}")
        compose.runOnIdle { assertEquals(listOf(line.wholeEs), speaker.heard) }
        compose.onNode(hasText(line.wholeEs) and hasClickAction() and !hasText("Posłuchaj", substring = true)).performScrollTo().performClick()
        waitFor(line.pl)
    }

    /** What a turned phone keeps is the saved state: the view model is new. */
    @Test
    fun placeReturnsFromTheSavedState() {
        val saved = SavedStateHandle()
        val first = model(saved)
        val store = ViewModelStore().apply { put("first", first) }
        var page = 0
        compose.waitUntil(TIMEOUT) {
            compose.runOnUiThread {
                first.choose("s1.01", "llega")
                first.choose("s1.02", "está")
                first.choose("s1.03", "quiero")
                first.next(0)
            }
            compose.waitForIdle()
            page = saved["storyPage"] ?: 0
            page == 1
        }
        compose.runOnUiThread { store.clear() }
        open(model(saved))
        waitFor("Scena 2 z 4")
        waitFor("beber · ellos / ellas / ustedes")
    }

    /** The options of the next gap may appear where the finger has just been. */
    @Test
    fun quickSecondTapIsIgnored() {
        val viewModel = model()
        open(viewModel)
        waitFor("llegar · él / ella / usted")
        Thread.sleep(DOUBLE_TAP)
        compose.runOnUiThread {
            viewModel.choose("s1.01", "llega")
            viewModel.choose("s1.02", "está")
        }
        waitFor("estar · tú")
    }

    @Test
    fun storyThatCannotBeReadIsTriedAgain() {
        val broken = Broken(stories)
        open(model(repository = broken))
        waitFor("Nie udało się wczytać historii.")
        broken.isBroken = false
        tap("Spróbuj ponownie")
        waitFor("Scena 1 z 4")
    }

    @Test
    fun narrowScreenWithLargeTextShowsEverything() {
        open(darkTheme = true, width = 320, fontScale = 2f)
        readScenes()
        waitFor("Pytanie 1 z 4")
        for (option in story.questions.first().options) compose.onNode(hasText(option)).performScrollTo().assertIsDisplayed()
    }

    private fun readScenes(wrongLine: String? = null) {
        story.scenes.forEachIndexed { index, scene ->
            waitFor("Scena ${index + 1} z 4")
            for (line in scene.lines) {
                val gap = line.gap ?: continue
                if (line.id == wrongLine) {
                    tap("está")
                    waitFor("Twój wybór: está", isPart = true)
                } else {
                    tap(gap.answer.lowercase())
                }
                waitFor(gap.whyPl, isPart = true)
            }
            tap(if (index == story.scenes.lastIndex) "Pytania o historię" else "Dalej")
        }
    }

    private fun waitFor(text: String, isPart: Boolean = false) =
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasText(text, substring = isPart)).fetchSemanticsNodes().isNotEmpty() }

    private fun tap(text: String) {
        val button: SemanticsMatcher = hasText(text) and hasClickAction()
        compose.waitUntilExactlyOneExists(button, TIMEOUT)
        // Longer than a double tap, which the app ignores on purpose.
        Thread.sleep(DOUBLE_TAP)
        compose.onNode(button).performScrollTo().performClick()
    }

    private companion object {
        val PACKS = setOf(
            "miejsca-w-rankingu-1-35", "czasowniki-25-presente", "czasowniki-26-35-presente", "czasowniki-36-105-presente",
        )
        const val TIMEOUT = 30_000L
        const val DOUBLE_TAP = 350L
    }
}
