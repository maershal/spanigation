package io.github.maershal.spanigation.undo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.content.JsonContentPackReader
import io.github.maershal.spanigation.data.library.RoomChangeHistory
import io.github.maershal.spanigation.data.library.RoomPackImport
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.library.ApprovalResult
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import io.github.maershal.spanigation.ui.undo.UndoScreen
import io.github.maershal.spanigation.ui.undo.UndoViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real screen, view model and database with Madrid and Valencia on top of the bundled deck. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class UndoFlowTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private class Owner : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    private var owner by mutableStateOf(Owner())
    private lateinit var viewModel: UndoViewModel
    private var left = 0

    @Before
    fun prepare(): Unit = runBlocking {
        db.loadStarterDeck()
        approve("madryt-demo.json")
        approve("walencja-01.json")
    }

    private suspend fun approve(sample: String) {
        val imports = RoomPackImport(db.database, db.repository, JsonContentPackReader(), TestDatabase.clock)
        val pack = TestDatabase.accepted(imports.check(TestDatabase.sample(sample)))
        assertTrue(imports.approve(imports.save(pack).id, pack, emptyMap()) is ApprovalResult.Approved)
    }

    private fun open(width: Int? = null, fontScale: Float = 1f, darkTheme: Boolean = false) {
        compose.setContent {
            val content = @Composable {
                SpanigationTheme(darkTheme) {
                    key(owner) {
                        CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                            viewModel = viewModel { UndoViewModel(RoomChangeHistory(db.database, TestDatabase.clock)) }
                            val state by viewModel.state.collectAsStateWithLifecycle()
                            UndoScreen(state, viewModel, onBack = { left++ })
                        }
                    }
                }
            }
            if (width == null) {
                content()
            } else {
                DeviceConfigurationOverride(
                    DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, 640.dp)) then
                        DeviceConfigurationOverride.FontScale(fontScale),
                ) { content() }
            }
        }
        waitFor("Cofanie zmian")
    }

    /** The process ends and the app starts again: only the database file is left. */
    private fun restart() {
        val old = owner
        db.reopen()
        compose.runOnUiThread {
            old.viewModelStore.clear()
            owner = Owner()
        }
        waitFor("Cofanie zmian")
    }

    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), TIMEOUT)

    /** Items below the edge of a lazy list do not exist until it is scrolled. */
    private fun scrollTo(matcher: SemanticsMatcher) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(matcher)
    }

    private fun tap(text: String) {
        compose.waitUntilAtLeastOneExists(hasScrollToNodeAction(), TIMEOUT)
        scrollTo(hasText(text) and hasClickAction())
        compose.onNode(hasText(text) and hasClickAction()).assertIsDisplayed().performClick()
    }

    private fun show(title: String) {
        waitFor("Najnowsza zmiana")
        tap("Pokaż skutki cofnięcia: $title")
        waitFor("Skutki cofnięcia")
    }

    private fun tapInDialog(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isDialog())).performClick()

    private fun sentences() = db.long("SELECT COUNT(*) FROM exercises WHERE active")

    @Test
    fun effectsAreShownBeforeAConfirmedUndo() {
        open()
        val before = db.dump()
        show(VALENCIA)
        compose.onNodeWithText("Zdania z luką\nwycofane:\u00A08, przywrócone:\u00A00, zmienione:\u00A00").assertIsDisplayed()
        scrollTo(hasText("Wycofane · 8"))
        scrollTo(hasText("walencja-01.08"))
        compose.onNodeWithText("Ayer saliste del hotel a las nueve. ¿Adónde fuiste después?", substring = true).assertExists()
        tap("Cofnij tę zmianę")
        tapInDialog("Zostaw")
        assertEquals(before, db.dump())
        tap("Cofnij tę zmianę")
        tapInDialog("Cofnij")
        waitFor("Zmiana cofnięta")
        compose.onNodeWithText("Wycofane wpisy: 8, przywrócone: 0, zmienione: 0.").assertIsDisplayed()
        assertEquals(10L, sentences())
        tap("Gotowe")
        waitFor("Najnowsza zmiana")
        compose.waitUntilDoesNotExist(hasText(VALENCIA), TIMEOUT)

        show(MADRID)
        tap("Cofnij tę zmianę")
        tapInDialog("Cofnij")
        waitFor("Zmiana cofnięta")
        tap("Gotowe")
        waitFor("Nie ma zmian do cofnięcia.")
        assertEquals(12L, db.long("SELECT COUNT(*) FROM verbs WHERE active"))
        Espresso.pressBack()
        assertEquals("The base deck stays", 72L, db.long("SELECT COUNT(*) FROM forms WHERE active"))
    }

    @Test
    fun repeatedTapsUndoOneChangeAlsoAfterARestart() {
        open()
        show(VALENCIA)
        compose.runOnUiThread { repeat(3) { viewModel.undo() } }
        waitFor("Zmiana cofnięta")
        compose.runOnUiThread { viewModel.undo() }
        compose.waitForIdle()
        assertEquals(10L, sentences())
        restart()
        waitFor("Najnowsza zmiana")
        compose.runOnUiThread { viewModel.undo() }
        compose.waitForIdle()
        assertEquals(10L, sentences())
        assertEquals(1L, db.long("SELECT COUNT(*) FROM import_batches WHERE revertedAt IS NOT NULL"))
        compose.onNodeWithText(MADRID).assertIsDisplayed()
    }

    @Test
    fun olderChangeNamesWhatNeedsItAndTheOrder() {
        open()
        scrollTo(hasText("Najpierw cofnij nowsze zmiany z tej listy."))
        show(MADRID)
        waitFor("Tej zmiany nie można teraz cofnąć.")
        compose.onNodeWithText("Cofnij tę zmianę").assertDoesNotExist()
        compose.onNodeWithText("Cofaj w tej kolejności:\n1. $VALENCIA\n2. $MADRID").assertExists()
        compose.onNodeWithText("Zdanie z luką walencja-01.03: po cofnięciu nie pasuje do wpisu ir.impf.2sg.").assertExists()
        compose.runOnUiThread { viewModel.undo() }
        compose.waitForIdle()
        assertEquals(18L, sentences())
        Espresso.pressBack()
        waitFor("Cofanie zmian")
        assertEquals("Back leaves the preview, not the screen", 0, left)
    }

    @Test
    fun changeUnderThePreviewStopsUndoing() {
        open()
        show(VALENCIA)
        db.execute("UPDATE exercises SET pl = 'Poprawka', revision = 2 WHERE id = 'walencja-01.02'")
        val before = db.dump()
        tap("Cofnij tę zmianę")
        tapInDialog("Cofnij")
        waitFor("Niczego nie cofnięto, bo biblioteka zmieniła się od podglądu.")
        compose.onNodeWithText("Zdanie z luką walencja-01.02: wpis zmieniono później.").assertExists()
        assertEquals(before, db.dump())
    }

    @Test
    fun failedWriteCanBeRepeated() {
        open()
        show(VALENCIA)
        db.execute("CREATE TRIGGER broken BEFORE UPDATE ON import_batches BEGIN SELECT RAISE(ABORT, 'test'); END")
        tap("Cofnij tę zmianę")
        tapInDialog("Cofnij")
        waitFor("Nie udało się cofnąć zmiany.")
        assertEquals(18L, sentences())
        db.execute("DROP TRIGGER broken")
        tap("Cofnij tę zmianę")
        tapInDialog("Cofnij")
        waitFor("Zmiana cofnięta")
        assertEquals(10L, sentences())
    }

    /** 320 dp with text at 200%: everything can be reached and tapped. */
    @Test
    fun narrowScreenWithLargeTextReachesEverything() {
        open(width = 320, fontScale = 2f, darkTheme = true)
        scrollTo(hasText("Pokaż skutki cofnięcia: $MADRID"))
        show(VALENCIA)
        scrollTo(hasText("walencja-01.08"))
        compose.onNodeWithText("walencja-01.08").assertIsDisplayed()
        scrollTo(hasText("Cofnij tę zmianę"))
        compose.onNodeWithText("Cofnij tę zmianę").assertHeightIsAtLeast(48.dp)
        tap("Cofnij tę zmianę")
        compose.onNode(hasText("Cofnij") and hasAnyAncestor(isDialog())).assertIsDisplayed()
    }

    private companion object {
        const val TIMEOUT = 15_000L
        const val MADRID = "Weekend w Madrycie – 10 luk"
        const val VALENCIA = "Weekend w Walencji"
    }
}
