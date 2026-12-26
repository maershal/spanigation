package io.github.maershal.spanigation.importing

import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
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
import androidx.test.platform.app.InstrumentationRegistry
import io.github.maershal.spanigation.data.content.AndroidPackFiles
import io.github.maershal.spanigation.data.content.JsonContentPackReader
import io.github.maershal.spanigation.data.library.RoomPackImport
import io.github.maershal.spanigation.data.library.StarterDeckLoader
import io.github.maershal.spanigation.db.EXAMPLES_PACK
import io.github.maershal.spanigation.db.MIXED_PACK
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.AppInfo
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.library.APPROVED_LIBRARY
import io.github.maershal.spanigation.domain.library.BundledPacks
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.library.PackFiles
import io.github.maershal.spanigation.domain.library.PackRelease
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.ui.SpanishLocale
import io.github.maershal.spanigation.ui.home.HomeActions
import io.github.maershal.spanigation.ui.home.HomeScreen
import io.github.maershal.spanigation.ui.home.HomeState
import io.github.maershal.spanigation.ui.importing.ImportScreen
import io.github.maershal.spanigation.ui.importing.ImportViewModel
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real screen, view model, clipboard and database. Only the system file picker is left out. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ImportFlowTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private class Owner : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    private val madrid = TestDatabase.sample("madryt-demo.json")
    private val reader = JsonContentPackReader()
    private var files: PackFiles = AndroidPackFiles(db.context.contentResolver, reader)
    private var bundled: BundledPacks = object : BundledPacks {
        override val availableUpdates = flowOf(emptyList<PackRelease>())
        override suspend fun read(release: PackRelease) = error("Nothing is offered")
        override suspend fun titlePl(release: PackRelease) = null
    }

    /** Offers [texts] by the ID of the pack until each is in force, as the app does with its own packs. */
    private inner class Offered(
        private val texts: Map<String, String>,
        private val beforeReading: suspend (String) -> Unit = {},
    ) : BundledPacks {
        override val availableUpdates = db.database.invalidationTracker.createFlow("import_batches").map {
            val inForce = db.database.draftDao().releasesInForce().map { it.packId }
            (texts.keys - inForce.toSet()).map { PackRelease(it, contentHash = "") }
        }

        override suspend fun read(release: PackRelease): String {
            beforeReading(release.packId)
            return texts.getValue(release.packId)
        }

        override suspend fun titlePl(release: PackRelease) = "Tytuł ${release.packId}"
    }

    private var owner by mutableStateOf(Owner())
    private lateinit var viewModel: ImportViewModel
    private var left = 0

    @Before
    fun prepare(): Unit = runBlocking { db.loadStarterDeck() }

    private fun open(width: Int? = null, fontScale: Float = 1f, darkTheme: Boolean = false) {
        compose.setContent {
            val content = @Composable {
                SpanigationTheme(darkTheme) {
                    key(owner) {
                        CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                            viewModel = viewModel {
                                val packs = RoomPackImport(db.database, db.repository, reader, TestDatabase.clock)
                                ImportViewModel(files, packs, bundled)
                            }
                            val state by viewModel.state.collectAsStateWithLifecycle()
                            ImportScreen(state, viewModel, onBack = { left++ })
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
    }

    /** The process ends and the app starts again: only the database file is left. */
    private fun restart() {
        val old = owner
        db.reopen()
        compose.runOnUiThread {
            old.viewModelStore.clear()
            owner = Owner()
        }
        waitFor("Nowa paczka")
    }

    private val clipboard = db.context.getSystemService(ClipboardManager::class.java)

    private fun copy(clip: ClipData) = InstrumentationRegistry.getInstrumentation().runOnMainSync { clipboard.setPrimaryClip(clip) }

    private fun paste(text: String) {
        copy(ClipData.newPlainText("test", text))
        tap("Wklej ze schowka")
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

    private fun drafts(where: String = "rejectedAt IS NULL") = db.long("SELECT COUNT(*) FROM drafts WHERE $where")

    @Test
    fun pastedPackIsPreviewedSavedResumedAndRejected() {
        open()
        val library = db.dump() - "drafts"
        paste(madrid)
        waitFor("Podgląd paczki")
        compose.onNodeWithText("Hasła\nnowe:\u00A03, zmienione:\u00A00, identyczne:\u00A03, konflikty:\u00A00").assertIsDisplayed()
        compose.onNodeWithText("Źródło podane w paczce: AI: przykład do sprawdzenia").assertIsDisplayed()
        assertEquals("A preview stores nothing", 0L, drafts())
        val sentence = "¿Vosotros ya habéis vuelto de la excursión a Toledo?"
        scrollTo(hasText(sentence, substring = true))
        val text = compose.onNode(hasText(sentence, substring = true)).fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.Text)!!.single()
        val spoken = text.spanStyles.single { it.item.localeList == SpanishLocale }
        assertEquals("Read by a Spanish voice", sentence, text.substring(spoken.start, spoken.end))

        tap("Zapisz szkic")
        waitFor("Szkic zapisany")
        compose.onNodeWithText("Zapisz szkic").assertDoesNotExist()
        assertEquals(1L, drafts())

        restart()
        waitFor("Zapisany")
        scrollTo(hasText("Otwórz szkic: Weekend w Madrycie – 10 luk"))
        compose.onNode(hasText("Otwórz szkic: Weekend w Madrycie – 10 luk")).performClick()
        waitFor("Szkic zapisany")
        compose.onNodeWithText("Od zapisania szkicu", substring = true).assertDoesNotExist()

        tap("Odrzuć szkic")
        compose.onNode(hasText("Zostaw") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(1L, drafts())
        tap("Odrzuć szkic")
        compose.onNode(hasText("Odrzuć") and hasAnyAncestor(isDialog())).performClick()
        waitFor("Szkic odrzucony. Biblioteka bez zmian.")
        compose.waitUntilDoesNotExist(hasText("Zapisany", substring = true), TIMEOUT)
        assertEquals(0L, drafts())
        assertEquals(library, db.dump() - "drafts")
    }

    @Test
    fun newerDeckIsPreviewedLikeAnyOtherPack() {
        // A copy under the same ID; only this test calls it approved.
        val newer = db.appAsset(StarterDeckLoader.ASSET_PATH).use { it.readBytes().decodeToString() }
            .replaceFirst("\"pl\":\"mieć\"", "\"pl\":\"mieć, posiadać\"")
        val loader = db.loader(trustOf = { ContentTrust.APPROVED }) { newer.byteInputStream() }
        loader.lookForUpdates()
        bundled = loader
        open()
        val before = db.dump()
        waitFor("Paczki z aplikacji")
        tap(OPEN_DECK)
        waitFor("Podgląd paczki")
        scrollTo(hasText("mieć, posiadać", substring = true))
        assertEquals("A preview stores nothing", before, db.dump())
        scrollTo(hasText("Zapisz szkic"))
        tap("Zapisz szkic")
        waitFor("Szkic zapisany")
        assertEquals(before - "drafts", db.dump() - "drafts")

        tap("Odrzuć szkic")
        compose.onNode(hasText("Odrzuć") and hasAnyAncestor(isDialog())).performClick()
        waitFor("Szkic odrzucony. Biblioteka bez zmian.")
        compose.waitUntilDoesNotExist(hasText("Paczki z aplikacji"), TIMEOUT)
        assertEquals(before - "drafts", db.dump() - "drafts")
    }

    private fun addAll() {
        waitFor("Paczki z aplikacji")
        tap("Dodaj wszystkie")
        tapInDialog("Dodaj")
    }

    private fun batches() = db.long("SELECT COUNT(*) FROM import_batches")

    @Test
    fun allPacksOfTheAppAreAddedInOrderAfterOneConfirmation() {
        // Both packs of forms need the verbs of the first one or of the deck.
        bundled = db.wholeLibraryLoader(APPROVED_LIBRARY.take(3)).apply { lookForUpdates() }
        open()
        val before = db.dump()
        waitFor("Paczki z aplikacji")
        tap("Dodaj wszystkie")
        compose.onNodeWithText("Liczba paczek: 3.", substring = true).assertIsDisplayed()
        tapInDialog("Anuluj")
        assertEquals(before, db.dump())

        addAll()
        waitFor("Koniec dodawania")
        compose.onNodeWithText("Dodane paczki: 3 z 3").assertIsDisplayed()
        assertEquals("Each can be undone by itself", 4L, batches())
        assertEquals(0L, db.long("SELECT COUNT(*) FROM drafts WHERE id NOT IN (SELECT draftId FROM import_batches WHERE draftId IS NOT NULL)"))
        tap("Gotowe")
        waitFor("Nowa paczka")
        compose.waitUntilDoesNotExist(hasText("Paczki z aplikacji"), TIMEOUT)
    }

    @Test
    fun packsThatCannotJoinByThemselvesStayOnTheList() {
        runBlocking { db.import(MIXED_PACK) }
        bundled = Offered(mapOf("fix-01" to CONFLICTING_PACK, "gone-01" to ORPHAN_PACK, "madryt-demo-01" to madrid))
        open()
        addAll()
        waitFor("Koniec dodawania")
        compose.onNodeWithText("Dodane paczki: 1 z 3").assertIsDisplayed()
        scrollTo(hasText("„Tytuł fix-01” wymaga Twojej decyzji.", substring = true))
        scrollTo(hasText("„Tytuł gone-01” nie pasuje do Twojej biblioteki.", substring = true))
        assertEquals("The answer of the library stays", 1L, db.long("SELECT COUNT(*) FROM answers WHERE text = 'iba'"))
        assertEquals(10L, db.long("SELECT COUNT(*) FROM exercises WHERE id LIKE 'madryt%'"))
        tap("Gotowe")
        waitFor("Paczki z aplikacji")
        tap("Zobacz różnice: Tytuł fix-01")
        waitFor("Podgląd paczki")
    }

    @Test
    fun addingAllCanBeStoppedBetweenPacks() {
        val never = CompletableDeferred<Unit>()
        bundled = Offered(mapOf("madryt-demo-01" to madrid, "examples-01" to EXAMPLES_PACK)) {
            if (it == "examples-01") never.await()
        }
        open()
        addAll()
        waitFor("Paczka 2 z 2")
        compose.onNodeWithText("Tytuł examples-01").assertIsDisplayed()
        val before = db.dump()
        tap("Przerwij")
        waitFor("Nowa paczka")
        assertEquals("The first one stays", 2L, batches())
        assertEquals(before, db.dump())
        scrollTo(hasText("Zobacz różnice: Tytuł examples-01"))
    }

    @Test
    fun packThatCannotBeReadStopsAddingAll() {
        bundled = Offered(mapOf("madryt-demo-01" to madrid, "examples-01" to EXAMPLES_PACK)) { throw IOException() }
        open()
        val before = db.dump()
        addAll()
        waitFor("Nie udało się dodać „Tytuł madryt-demo-01”.")
        compose.onNodeWithText("Dodane paczki: 0 z 2").assertIsDisplayed()
        compose.onNodeWithText("Tytuł examples-01", substring = true).assertDoesNotExist()
        assertEquals(before, db.dump())
    }

    @Test
    fun todayMentionsPacksOfTheAppOnlyWhenTheyAreOffered() {
        var state by mutableStateOf(HomeState(StarterDeckState.Ready(loadedNow = false)))
        compose.setContent { SpanigationTheme { HomeScreen(state, HomeActions()) } }
        val notice = "Aplikacja ma zatwierdzone paczki, których nie ma w Twojej bibliotece."
        compose.onNodeWithText(notice, substring = true).assertDoesNotExist()
        compose.runOnUiThread { state = state.copy(areUpdatesOffered = true) }
        compose.onNodeWithText(notice, substring = true).assertExists()
    }

    @Test
    fun wrongPackNamesRecordPathAndReasonAndCopiesTheReport() {
        open()
        val before = db.dump()
        paste(madrid.replaceFirst("[\"ir.impf.2sg\"]", "[\"ir.impf.3sg\"]"))
        waitFor("Nic nie zapisano")
        compose.onNode(hasText("Nic nie zapisano") and isHeading()).assertIsDisplayed()
        scrollTo(hasText("Ścieżka: exercises[5].formIds[0]"))
        compose.onNodeWithText("Rekord: madryt-demo-01.06").assertExists()
        compose.onNode(hasText("ir.impf.3sg", substring = true)).assertExists()
        tap("Kopiuj raport")
        waitFor("Raport skopiowany")
        var copied = ""
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            copied = clipboard.primaryClip!!.getItemAt(0).text.toString()
        }
        assertTrue(copied, copied.startsWith("Paczka odrzucona. Etap: spójność. Usterki: 1.\nexercises[5].formIds[0] · madryt-demo-01.06"))
        Espresso.pressBack()
        waitFor("Nowa paczka")
        assertEquals("Back leaves the report, not the screen", 0, left)
        assertEquals(before, db.dump())
    }

    @Test
    fun fileIsReadThroughItsAddress() {
        open()
        val file = File(db.context.cacheDir, "import-test.json")
        try {
            file.writeText(madrid)
            compose.runOnUiThread { viewModel.openFile(Uri.fromFile(file).toString()) }
            waitFor("Podgląd paczki")
            tap("Zapisz szkic")
            waitFor("Szkic zapisany")
            compose.onNode(hasContentDescription("Wróć")).performClick()
            waitFor("Nowa paczka")

            file.writeBytes(madrid.toByteArray(Charsets.ISO_8859_1))
            compose.runOnUiThread { viewModel.openFile(Uri.fromFile(file).toString()) }
            waitFor("Tekst nie jest poprawnie zapisany w UTF-8.")
        } finally {
            file.delete()
        }
        compose.runOnUiThread { viewModel.back() }
        waitFor("Nowa paczka")
        for (address in listOf(Uri.fromFile(file).toString(), "content://nobody.example/1", "https://example.com/a.json")) {
            compose.runOnUiThread { viewModel.openFile(address) }
            waitFor("Nie udało się odczytać pliku.")
            compose.runOnUiThread { viewModel.back() }
            waitFor("Nowa paczka")
        }
    }

    @Test
    fun cancelledFileNeverComesBack() {
        val content = CompletableDeferred<String>()
        var cancelled = false
        files = object : PackFiles {
            override suspend fun read(address: String): PackResult<String> = try {
                PackResult.Accepted(content.await())
            } catch (e: CancellationException) {
                cancelled = true
                throw e
            }
        }
        open()
        waitFor("Nowa paczka")
        compose.runOnUiThread { viewModel.openFile("slow") }
        waitFor("Sprawdzam paczkę…")
        tap("Anuluj")
        waitFor("Nowa paczka")
        content.complete(madrid)
        compose.waitForIdle()
        assertTrue(cancelled)
        compose.onNodeWithText("Podgląd paczki").assertDoesNotExist()
        assertEquals(0L, drafts("1"))
    }

    @Test
    fun emptyClipboardAndLinksOpenNothing() {
        open()
        waitFor("Nowa paczka")
        copy(ClipData.newRawUri("test", Uri.parse("content://nobody.example/1")))
        tap("Wklej ze schowka")
        waitFor("W schowku nie ma tekstu.")
        paste("  ")
        waitFor("W schowku nie ma tekstu.")
        paste("https://example.com/paczka.json")
        waitFor("Nic nie zapisano")
    }

    @Test
    fun fullDiskKeepsThePreviewForAnotherTry() {
        open()
        paste(madrid)
        waitFor("Podgląd paczki")
        db.limitSize(extraPages = 0)
        tap("Zapisz szkic")
        waitFor("Nie udało się zapisać zmiany.")
        assertEquals(0L, drafts())
        db.limitSize(extraPages = 1_000)
        tap("Zapisz szkic")
        waitFor("Szkic zapisany")
        compose.onNodeWithText("Nie udało się zapisać zmiany.", substring = true).assertDoesNotExist()
        assertEquals(1L, drafts())
    }

    @Test
    fun conflictsComeFirstWithBothVersionsAndDependentSentences() {
        runBlocking { db.import(MIXED_PACK) }
        open()
        paste(
            """
            {"schemaVersion": 1, "packId": "fix-01", "titlePl": "Poprawka", "locale": "es-ES", "source": "https://example.com",
             "verbs": [{"id": "ser", "lemma": "ser", "pl": "być (cecha)"}],
             "forms": [{"id": "ir.impf.1sg", "verbId": "ir", "category": "ind.impf", "person": "1sg", "answers": ["iba yo"]}],
             "exercises": []}
            """.trimIndent(),
        )
        waitFor("Podgląd paczki")
        scrollTo(hasText("Konflikty · 1"))
        scrollTo(hasText("Inne odpowiedzi niż w bibliotece. Wymaga osobnej decyzji."))
        for (text in listOf(
            "Odpowiedzi, było: iba", "Odpowiedzi, będzie: iba yo",
            "mixed-01.01, było: \nAyer fui a Toledo.\nAyer iba a Toledo.",
            "mixed-01.01, będzie: \nAyer fui a Toledo.\nAyer iba yo a Toledo.",
            "Zmienione · 1", "Znaczenie, było: być", "Znaczenie, będzie: być (cecha)", "Pozycja w rankingu: 1",
        )) {
            scrollTo(hasText(text))
            compose.onNodeWithText(text).assertExists()
        }
    }

    @Test
    fun examplesArePreviewedAndNamedWhenTheirAnswerLeaves() {
        open()
        paste(EXAMPLES_PACK)
        waitFor("Podgląd paczki")
        for (text in listOf(
            "Zdanie: Ayer salí del trabajo a las seis.", "Tłumaczenie: Wczoraj wyszedłem z pracy o szóstej.",
            "Odpowiedź: salí", "Forma: salir.pret.1sg", "Styl: potocznie",
        )) {
            scrollTo(hasText(text))
            compose.onNodeWithText(text).assertExists()
        }
        runBlocking { db.import(EXAMPLES_PACK) }
        restart()
        paste(
            """
            {"schemaVersion": 1, "packId": "fix-01", "titlePl": "Poprawka", "locale": "es-ES", "source": "test", "verbs": [], "exercises": [],
             "forms": [{"id": "salir.pret.1sg", "verbId": "salir", "category": "ind.pret", "person": "1sg", "answers": ["salí yo"]}]}
            """.trimIndent(),
        )
        waitFor("Podgląd paczki")
        scrollTo(hasText("Przykłady, które przestaną pasować i zostaną wycofane"))
        compose.onNodeWithText("ex-01.3: Ayer salí del trabajo a las seis.").assertExists()
    }

    private fun tapInDialog(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isDialog())).performClick()

    private fun saveDraft(text: String) {
        paste(text)
        waitFor("Podgląd paczki")
        tap("Zapisz szkic")
        waitFor("Szkic zapisany")
    }

    @Test
    fun approvalNeedsAConfirmationAndEndsTheDraft() {
        open()
        paste(madrid)
        waitFor("Podgląd paczki")
        compose.onNodeWithText("Przejdź do zatwierdzenia").assertDoesNotExist()
        tap("Zapisz szkic")
        waitFor("Szkic zapisany")
        val library = db.dump()
        tap("Przejdź do zatwierdzenia")
        waitFor("Nowe wpisy: 20, zmienione: 0.")
        tap("Zatwierdź paczkę")
        tapInDialog("Wróć do podglądu")
        assertEquals(library, db.dump())
        tap("Zatwierdź paczkę")
        tapInDialog("Zatwierdź")
        waitFor("Szkic zatwierdzony")
        compose.onNodeWithText("Nowe wpisy: 20, zmienione: 0.").assertIsDisplayed()
        assertEquals(10L, db.long("SELECT COUNT(*) FROM exercises"))
        tap("Gotowe")
        waitFor("Nowa paczka")
        compose.waitUntilDoesNotExist(hasText("Zapisany", substring = true), TIMEOUT)

        saveDraft(madrid)
        tap("Przejdź do zatwierdzenia")
        tap("Zatwierdź paczkę")
        tapInDialog("Zatwierdź")
        waitFor("Szkic zatwierdzony")
        compose.onNodeWithText("Bez zmian. Biblioteka zostaje taka, jaka jest.").assertIsDisplayed()
    }

    @Test
    fun everyConflictIsDecidedAndTheWholeResultIsCheckedAgain() {
        runBlocking { db.import(MIXED_PACK) }
        open()
        // The pack explains its own new answer, so it cannot be taken without that answer.
        saveDraft(CONFLICTING_PACK)
        scrollTo(hasText("W bibliotece z: Mieszana\nPodane źródło: test"))
        tap("Przejdź do zatwierdzenia")
        waitFor("Konflikty bez decyzji: 1.")
        compose.onNodeWithText("Zatwierdź paczkę").assertDoesNotExist()
        tap("Zostaw wpis z biblioteki")
        tap("Przejdź do zatwierdzenia")
        waitFor("Przy tych decyzjach wpisy do siebie nie pasują.")
        compose.onNodeWithText("Zatwierdź paczkę").assertDoesNotExist()
        tap("Zastąp wersją z paczki")
        tap("Przejdź do zatwierdzenia")
        waitFor("Nowe wpisy: 1, zmienione: 1.")
        assertEquals(1L, db.long("SELECT COUNT(*) FROM answers WHERE text = 'iba'"))
        tap("Zatwierdź paczkę")
        tapInDialog("Zatwierdź")
        waitFor("Szkic zatwierdzony")
        assertEquals(1L, db.long("SELECT COUNT(*) FROM answers WHERE text = 'iba yo'"))
    }

    @Test
    fun changeUnderThePreviewShowsNewDifferencesFromTheTop() {
        open()
        saveDraft(madrid)
        tap("Przejdź do zatwierdzenia")
        waitFor("Nowe wpisy: 20, zmienione: 0.")
        runBlocking { db.import(MIXED_PACK) }
        val library = db.dump()
        tap("Zatwierdź paczkę")
        tapInDialog("Zatwierdź")
        waitFor("Nic nie zapisano, bo biblioteka zmieniła się od podglądu.")
        compose.onNodeWithText("Nic nie zapisano, bo", substring = true).assertIsDisplayed()
        assertEquals(library, db.dump())
        tap("Przejdź do zatwierdzenia")
        compose.onNodeWithText("Nowe wpisy: 20, zmienione: 0.").assertDoesNotExist()
    }

    /** 320 dp with text at 200%: everything can be reached and tapped. */
    @Test
    fun narrowScreenWithLargeTextReachesEverything() {
        open(width = 320, fontScale = 2f, darkTheme = true)
        waitFor("Nowa paczka")
        for (button in listOf("Wklej ze schowka", "Wybierz plik")) {
            scrollTo(hasText(button))
            compose.onNodeWithText(button).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        paste(madrid)
        waitFor("Podgląd paczki")
        tap("Zapisz szkic")
        waitFor("Szkic zapisany")
        scrollTo(hasText("Odrzuć szkic"))
        compose.onNodeWithText("Odrzuć szkic").assertIsDisplayed()
        scrollTo(hasText("madryt-demo-01.10"))
        compose.onNodeWithText("madryt-demo-01.10").assertIsDisplayed()
        tap("Zatwierdź paczkę")
        compose.onNode(hasText("Zatwierdź") and hasAnyAncestor(isDialog())).assertIsDisplayed()
    }

    private companion object {
        const val TIMEOUT = 15_000L

        /** Another answer than the one of [MIXED_PACK]. */
        val CONFLICTING_PACK = """
            {"schemaVersion": 1, "packId": "fix-01", "titlePl": "Poprawka", "locale": "es-ES", "source": "test",
             "verbs": [], "exercises": [],
             "forms": [{"id": "ir.impf.1sg", "verbId": "ir", "category": "ind.impf", "person": "1sg", "answers": ["iba yo"]}],
             "builds": [{"formId": "ir.impf.1sg", "answer": "iba yo", "rulePl": "Próba",
                         "blocks": [{"op": "replace", "from": "ir", "to": "iba yo"}]}]}
        """.trimIndent()

        /** Its verb is not in any library. */
        val ORPHAN_PACK = """
            {"schemaVersion": 1, "packId": "gone-01", "titlePl": "Bez hasła", "locale": "es-ES", "source": "test",
             "verbs": [], "exercises": [],
             "forms": [{"id": "gone.impf.1sg", "verbId": "gone", "category": "ind.impf", "person": "1sg", "answers": ["iba"]}]}
        """.trimIndent()
        const val OPEN_DECK = "Zobacz różnice: Talia startowa – 12 czasowników w indefinido"
    }
}
