package io.github.maershal.spanigation.settings

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import androidx.core.net.toUri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.domain.AppInfo
import io.github.maershal.spanigation.domain.backup.BackupCounts
import io.github.maershal.spanigation.domain.backup.BackupResult
import io.github.maershal.spanigation.domain.backup.PersonalBackup
import io.github.maershal.spanigation.domain.backup.PersonalRestore
import io.github.maershal.spanigation.domain.backup.RestoreCheck
import io.github.maershal.spanigation.domain.backup.RestoreCounts
import io.github.maershal.spanigation.domain.backup.RestorePreview
import io.github.maershal.spanigation.domain.backup.RestoreProblem
import io.github.maershal.spanigation.domain.backup.RestoreResult
import io.github.maershal.spanigation.ui.settings.BackupCard
import io.github.maershal.spanigation.ui.settings.BackupViewModel
import io.github.maershal.spanigation.ui.settings.RestorePart
import io.github.maershal.spanigation.ui.settings.RestoreViewModel
import io.github.maershal.spanigation.ui.settings.SettingsActions
import io.github.maershal.spanigation.ui.settings.SettingsScreen
import io.github.maershal.spanigation.ui.settings.SettingsState
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The card in the settings with its view model. The system picker, the backup and the restore are fakes; see BackupTest and RestoreTest for the latter. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class BackupFlowTest {
    @get:Rule
    val compose = createComposeRule()

    private class Owner : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    /** Answers wait until a test gives them, like a person in front of the picker. */
    private class Picker : ActivityResultRegistry(), ActivityResultRegistryOwner {
        val names = mutableListOf<Any?>()
        var isMissing = false
        private var request = 0

        override val activityResultRegistry get() = this

        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
            if (isMissing) throw ActivityNotFoundException()
            names += input
            request = requestCode
        }

        fun answer(uri: Uri?) = dispatchResult(request, uri)
    }

    private class FakeBackup : PersonalBackup {
        var preparing = CompletableDeferred<BackupResult>(BackupResult.Prepared(NAME))
        var saving = CompletableDeferred<BackupResult>(SAVED)
        var leavesPartialFile = false
        var preparations = 0
        val addresses = mutableListOf<String>()
        var discards = 0
        var cancellations = 0

        override suspend fun prepare(): BackupResult {
            preparations++
            return preparing.await()
        }

        override suspend fun save(address: String, onPartialFile: () -> Unit): BackupResult {
            addresses += address
            try {
                return saving.await()
            } catch (e: CancellationException) {
                cancellations++
                throw e
            } finally {
                if (leavesPartialFile) onPartialFile()
            }
        }

        override suspend fun discard() {
            discards++
        }
    }

    private class FakeRestore : PersonalRestore {
        var checking = CompletableDeferred<RestoreCheck>(RestoreCheck.Accepted(PREVIEW))
        var replacing = CompletableDeferred(RestoreResult.DONE)
        val checked = mutableListOf<String?>()
        var replacements = 0
        var discards = 0

        override suspend fun check(address: String?): RestoreCheck {
            checked += address
            return checking.await()
        }

        override suspend fun replace(): RestoreResult {
            replacements++
            return replacing.await()
        }

        override suspend fun discard() {
            discards++
        }
    }

    private val picker = Picker()
    private val backup = FakeBackup()
    private val restore = FakeRestore()
    private val saved = SavedStateHandle()
    private var closings = 0
    private var owner by mutableStateOf(Owner())
    private val document = "content://test/document/1".toUri()

    @Composable
    private fun Content(darkTheme: Boolean = false) {
        CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker, LocalViewModelStoreOwner provides owner) {
            SpanigationTheme(darkTheme) {
                val viewModel = viewModel(owner) { BackupViewModel(backup) }
                val state by viewModel.state.collectAsStateWithLifecycle()
                val restoring = viewModel(owner) { RestoreViewModel(restore, saved, CoroutineScope(Dispatchers.Main)) }
                val step by restoring.step.collectAsStateWithLifecycle()
                SettingsScreen(
                    SettingsState(AppInfo("test", isTrialBuild = true)), SettingsActions(), onBack = {},
                    backup = {
                        BackupCard(state, viewModel, isRestoring = step.isBusy) {
                            RestorePart(
                                step, restoring, state.step.isWorking,
                                onSaveFirst = viewModel::prepare, onReplace = viewModel::forgetResult, onCloseApp = { closings++ },
                            )
                        }
                    },
                )
            }
        }
    }

    private fun waitFor(text: String) {
        compose.waitUntil("text: $text", TIMEOUT) { compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun answer(uri: Uri?) = compose.runOnUiThread { picker.answer(uri) }

    private fun openPicker() {
        tap("Zapisz kopię")
        compose.waitUntil(TIMEOUT) { picker.names.isNotEmpty() }
    }

    /** Chooses a file to restore. */
    private fun openCopy() {
        picker.names.clear()
        tap("Odtwórz kopię")
        compose.waitUntil(TIMEOUT) { picker.names.isNotEmpty() }
        answer(document)
    }

    private fun confirmReplacing() {
        tap("Zastąp moje dane")
        waitFor("Zastąpić wszystkie dane?")
        compose.onNodeWithText("Zastąp").performClick()
    }

    private fun assertAnnounced(text: String) {
        val isAnnounced = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        compose.onNode(isAnnounced and hasText(text, substring = true)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun savedCopyShowsItsSizeAndCounts() {
        backup.preparing = CompletableDeferred()
        backup.saving = CompletableDeferred()
        compose.setContent { Content() }
        compose.onNodeWithText("Plik nie jest zaszyfrowany", substring = true).performScrollTo().assertIsDisplayed()
        tap("Zapisz kopię")
        assertAnnounced("Przygotowuję kopię…")
        compose.onNodeWithText("Zapisz kopię").assertDoesNotExist()
        backup.preparing.complete(BackupResult.Prepared(NAME))
        compose.waitUntil(TIMEOUT) { picker.names == listOf<Any?>(NAME) }
        answer(document)
        waitFor("Zapisuję i sprawdzam plik…")
        assertAnnounced("Zapisuję i sprawdzam plik…")
        compose.onNodeWithText("Kopia zapisana", substring = true).assertDoesNotExist()
        backup.saving.complete(SAVED)
        waitFor("Kopia zapisana i sprawdzona")
        assertAnnounced("Kopia zapisana i sprawdzona")
        compose.onNodeWithText("Hasła: 12\nFormy: 72\nZdania z luką: 10\nOceny: 45\nSzkice: 0", substring = true).assertExists()
        assertEquals(listOf(document.toString()), backup.addresses)
        compose.onNodeWithText("Zapisz kopię").assertExists()
    }

    @Test
    fun leavingThePickerIsNotAnError() {
        compose.setContent { Content() }
        openPicker()
        answer(null)
        waitFor("Zapisz kopię")
        compose.waitUntil(TIMEOUT) { backup.discards == 1 }
        assertEquals(emptyList<String>(), backup.addresses)
        compose.onNodeWithText("Kopia nie powstała", substring = true).assertDoesNotExist()
    }

    @Test
    fun failureIsSaidAndCanBeTriedAgain() {
        backup.saving = CompletableDeferred(BackupResult.Failed)
        backup.leavesPartialFile = true
        compose.setContent { Content() }
        openPicker()
        answer(document)
        waitFor("Kopia nie powstała. Sprawdź wolne miejsce")
        assertAnnounced("W wybranym miejscu mógł zostać niepełny plik. Usuń go.")

        backup.saving = CompletableDeferred(BackupResult.Unchecked)
        backup.leavesPartialFile = false
        picker.names.clear()
        openPicker()
        compose.onNodeWithText("niepełny plik", substring = true).assertDoesNotExist()
        answer(document)
        waitFor("Nie udało się odczytać i sprawdzić zapisanego pliku.")

        backup.preparing = CompletableDeferred(BackupResult.DraftSaveFailed)
        tap("Zapisz kopię")
        waitFor("nie udało się zapisać wpisywanego tekstu")

        backup.preparing = CompletableDeferred(BackupResult.Prepared(NAME))
        backup.saving = CompletableDeferred(SAVED)
        picker.names.clear()
        openPicker()
        answer(document)
        waitFor("Kopia zapisana i sprawdzona")
    }

    @Test
    fun missingPickerIsAFailure() {
        picker.isMissing = true
        compose.setContent { Content() }
        tap("Zapisz kopię")
        waitFor("Kopia nie powstała. Sprawdź wolne miejsce")
        compose.waitUntil(TIMEOUT) { backup.discards == 1 }
    }

    @Test
    fun twoFastTapsMakeOneCopy() {
        backup.preparing = CompletableDeferred()
        compose.setContent { Content() }
        val button = compose.onNodeWithText("Zapisz kopię").performScrollTo()
        val click = checkNotNull(button.fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        compose.runOnUiThread {
            click()
            click()
        }
        waitFor("Przygotowuję kopię…")
        assertEquals(1, backup.preparations)
        backup.preparing.complete(BackupResult.Prepared(NAME))
        compose.waitUntil(TIMEOUT) { picker.names.size == 1 }
        compose.waitForIdle()
        assertEquals(1, picker.names.size)
    }

    @Test
    fun cancellingStopsTheWork() {
        backup.preparing = CompletableDeferred()
        compose.setContent { Content() }
        tap("Zapisz kopię")
        tap("Anuluj")
        waitFor("Zapisz kopię")
        backup.preparing.complete(BackupResult.Prepared(NAME))
        compose.waitForIdle()
        assertTrue("A cancelled copy asks for no place", picker.names.isEmpty())

        backup.preparing = CompletableDeferred(BackupResult.Prepared(NAME))
        backup.saving = CompletableDeferred()
        backup.leavesPartialFile = true
        openPicker()
        answer(document)
        waitFor("Zapisuję i sprawdzam plik…")
        tap("Anuluj")
        waitFor("W wybranym miejscu mógł zostać niepełny plik. Usuń go.")
        compose.onNodeWithText("Kopia nie powstała", substring = true).assertDoesNotExist()
    }

    @Test
    fun leavingTheScreenStopsTheWork() {
        backup.saving = CompletableDeferred()
        compose.setContent { Content() }
        openPicker()
        answer(document)
        waitFor("Zapisuję i sprawdzam plik…")
        compose.runOnUiThread { owner.viewModelStore.clear() }
        compose.waitUntil(TIMEOUT) { backup.cancellations == 1 }
    }

    @Test
    fun newActivityUnderTheOpenPickerGetsItsAnswerOnce() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { Content() }
        openPicker()
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        assertEquals("No second picker", 1, picker.names.size)
        answer(document)
        waitFor("Kopia zapisana i sprawdzona")
        assertEquals(1, backup.addresses.size)
    }

    @Test
    fun newProcessUnderTheOpenPickerGetsItsAnswer() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { Content() }
        openPicker()
        compose.runOnUiThread {
            owner.viewModelStore.clear()
            owner = Owner()
        }
        restoration.emulateSavedInstanceStateRestore()
        answer(document)
        waitFor("Kopia zapisana i sprawdzona")
        assertEquals(1, picker.names.size)
        assertEquals(1, backup.preparations)
    }

    @Test
    fun previewComparesAndCanBeLeftWithoutAChange() {
        restore.checking = CompletableDeferred()
        compose.setContent { Content() }
        openCopy()
        waitFor("Sprawdzam kopię…")
        assertAnnounced("Sprawdzam kopię…")
        compose.onNodeWithText("Zapisz kopię").assertDoesNotExist()
        restore.checking.complete(RestoreCheck.Accepted(PREVIEW))
        waitFor("Co się zmieni")
        assertEquals(listOf<String?>(document.toString()), restore.checked)
        for (row in listOf("Oceny: 7 → 45", "Szkice: 0 → 1", "Przeczytane przewodniki: 3 → 2", "Trwająca runda: Nie → Tak")) {
            compose.onNodeWithText(row).performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText("Kopia pochodzi z wersji próbnej.").assertExists()
        compose.onNodeWithText("Danych z obu miejsc nie da się połączyć.", substring = true).assertExists()

        // Leaving the question keeps the preview, and leaving the preview forgets the copy.
        tap("Zastąp moje dane")
        waitFor("Zastąpić wszystkie dane?")
        compose.onNode(hasText("Zostaw obecne") and hasAnyAncestor(isDialog())).performClick()
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        tap("Zostaw obecne")
        waitFor("Zapisz kopię")
        compose.onNodeWithText("Co się zmieni").assertDoesNotExist()
        compose.waitUntil(TIMEOUT) { restore.discards == 1 }
        assertEquals(0, restore.replacements)
    }

    @Test
    fun previewScrollsIntoViewByItself() {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(411.dp, 890.dp))) { Content() }
        }
        openCopy()
        waitFor("Co się zmieni")
        compose.waitForIdle()
        for (text in listOf("Co się zmieni", "Oceny: 7 → 45", "Trwająca runda: Nie → Tak")) compose.onNodeWithText(text).assertIsDisplayed()
    }

    /** Without it a refusal below the lower edge would look as if nothing had happened. */
    @Test
    fun refusalScrollsIntoViewByItself() {
        restore.checking = CompletableDeferred(RestoreCheck.Refused(RestoreProblem.DAMAGED))
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(2f),
            ) { Content() }
        }
        openCopy()
        waitFor("Plik jest niepełny")
        compose.waitForIdle()
        compose.onNodeWithText("Plik jest niepełny", substring = true).assertIsDisplayed()
        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val message = compose.onNodeWithText("Plik jest niepełny", substring = true).fetchSemanticsNode()
        assertTrue("All of it", message.positionInRoot.y + message.size.height <= screen.bottom + 1)
    }

    @Test
    fun presentDataCanBeSavedFirst() {
        compose.setContent { Content() }
        openCopy()
        waitFor("Co się zmieni")
        backup.saving = CompletableDeferred()
        picker.names.clear()
        tap("Najpierw zapisz obecną kopię")
        compose.waitUntil(TIMEOUT) { picker.names == listOf<Any?>(NAME) }
        compose.onNodeWithText("Zastąp moje dane").assertDoesNotExist()
        answer(document)
        waitFor("Zapisuję i sprawdzam plik…")
        backup.saving.complete(SAVED)
        waitFor("Kopia zapisana i sprawdzona")
        compose.onNodeWithText("Oceny: 7 → 45").performScrollTo().assertIsDisplayed()
        assertEquals("The file is not read again", 1, restore.checked.size)
        assertEquals(0, restore.discards)
        confirmReplacing()
        waitFor("Dane odtworzone z kopii.")
        // They were about the data that are gone.
        compose.onNodeWithText("Kopia zapisana", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Oceny: 45", substring = true).assertDoesNotExist()
    }

    @Test
    fun confirmedRestoreIsAnnounced() {
        restore.replacing = CompletableDeferred()
        compose.setContent { Content() }
        openCopy()
        waitFor("Co się zmieni")
        confirmReplacing()
        waitFor("Zastępuję dane…")
        assertAnnounced("Zastępuję dane…")
        for (button in listOf("Zapisz kopię", "Odtwórz kopię", "Anuluj", "Zostaw obecne")) compose.onNodeWithText(button).assertDoesNotExist()
        restore.replacing.complete(RestoreResult.DONE)
        waitFor("Dane odtworzone z kopii.")
        assertAnnounced("Dane odtworzone z kopii.")
        assertEquals(1, restore.replacements)
        compose.onNodeWithText("Zapisz kopię").assertExists()
        compose.onNodeWithText("Odtwórz kopię").assertExists()
    }

    @Test
    fun refusedCopyGivesOneShortReason() {
        compose.setContent { Content() }
        val reasons = mapOf(
            RestoreProblem.DAMAGED to "Plik jest niepełny, uszkodzony albo nie jest kopią Spanigation.",
            RestoreProblem.NEWER to "Ta kopia pochodzi z nowszej wersji aplikacji.",
            RestoreProblem.EXAMPLE to "Kopia zawiera niesprawdzone przykłady",
            RestoreProblem.FAILED to "Nie udało się odtworzyć kopii.",
        )
        for ((problem, reason) in reasons) {
            restore.checking = CompletableDeferred(RestoreCheck.Refused(problem))
            openCopy()
            waitFor(reason)
            assertAnnounced("Twoje dane są bez zmian.")
            compose.onNodeWithText("Zastąp moje dane").assertDoesNotExist()
        }
        assertEquals(0, restore.replacements)
    }

    @Test
    fun checkCanBeCancelledAndThePickerLeft() {
        restore.checking = CompletableDeferred()
        compose.setContent { Content() }
        tap("Odtwórz kopię")
        compose.waitUntil(TIMEOUT) { picker.names.isNotEmpty() }
        answer(null)
        compose.waitForIdle()
        assertEquals(emptyList<String?>(), restore.checked)
        openCopy()
        waitFor("Sprawdzam kopię…")
        tap("Anuluj")
        waitFor("Odtwórz kopię")
        compose.waitUntil(TIMEOUT) { restore.discards == 1 }
        restore.checking.complete(RestoreCheck.Accepted(PREVIEW))
        compose.waitForIdle()
        compose.onNodeWithText("Co się zmieni").assertDoesNotExist()
        picker.isMissing = true
        tap("Odtwórz kopię")
        waitFor("Nie udało się odtworzyć kopii.")
    }

    @Test
    fun unreadableDataAreReplacedAndTheAppHasToBeClosed() {
        restore.checking = CompletableDeferred(RestoreCheck.Accepted(PREVIEW.copy(now = null)))
        restore.replacing = CompletableDeferred(RestoreResult.RESTART_NEEDED)
        compose.setContent { Content() }
        openCopy()
        waitFor("Obecnych danych nie da się odczytać.")
        compose.onNodeWithText("Oceny: 45").assertExists()
        compose.onNodeWithText("Najpierw zapisz obecną kopię").assertDoesNotExist()
        confirmReplacing()
        waitFor("Zamknij aplikację i otwórz ją ponownie.")
        for (button in listOf("Zapisz kopię", "Odtwórz kopię")) compose.onNodeWithText(button).assertDoesNotExist()
        tap("Zamknij aplikację")
        compose.waitForIdle()
        assertEquals(1, closings)
    }

    /** The system may end the app under the picker that saves the present data. */
    @Test
    fun newProcessChecksTheKeptCopyAgain() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { Content() }
        openCopy()
        waitFor("Co się zmieni")
        compose.runOnUiThread { owner = Owner() }
        restoration.emulateSavedInstanceStateRestore()
        waitFor("Co się zmieni")
        assertEquals(listOf(document.toString(), null), restore.checked)
        assertEquals(0, restore.replacements)
    }

    @Test
    fun previewFitsASmallScreenWithLargeText() {
        var isDark by mutableStateOf(false)
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(2f),
            ) { Content(isDark) }
        }
        openCopy()
        waitFor("Co się zmieni")
        for (darkTheme in listOf(false, true)) {
            isDark = darkTheme
            for (text in listOf(
                "Co się zmieni", "Przeczytane przewodniki: 3 → 2", "Trwająca runda: Nie → Tak", "Najpierw zapisz obecną kopię", "Zastąp moje dane",
                "Zostaw obecne",
            )) {
                compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
            }
            tap("Zastąp moje dane")
            waitFor("Zastąpić wszystkie dane?")
            compose.onNodeWithText("Zastąp").assertIsDisplayed()
            compose.onNode(hasText("Zostaw obecne") and hasAnyAncestor(isDialog())).assertIsDisplayed().performClick()
            compose.waitUntil(TIMEOUT) { compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        }
    }

    @Test
    fun everythingFitsASmallScreenWithLargeText() {
        var isDark by mutableStateOf(false)
        backup.leavesPartialFile = true
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(2f),
            ) { Content(isDark) }
        }
        openPicker()
        answer(document)
        waitFor("Kopia zapisana i sprawdzona")
        for (darkTheme in listOf(false, true)) {
            isDark = darkTheme
            for (text in listOf("Kopia zapasowa", "Jeden plik z biblioteką", "Ta kopia zawiera", "Kopia zapisana", "Zapisz kopię")) {
                compose.onNode(hasText(text, substring = text != "Zapisz kopię")).performScrollTo().assertIsDisplayed()
            }
        }
    }

    private companion object {
        const val TIMEOUT = 5_000L
        val PREVIEW = RestorePreview(
            createdAt = Instant.parse("2026-12-24T18:30:00Z"),
            appVersion = "0.9.0",
            isTrial = true,
            now = RestoreCounts(12, 72, 10, 5, grades = 7, schedules = 6, guides = 3, drafts = 0, hasOpenRound = false),
            after = RestoreCounts(14, 84, 11, 6, grades = 45, schedules = 30, guides = 2, drafts = 1, hasOpenRound = true),
        )
        const val NAME = "spanigation-kopia-2026-12-25.jsonl"
        val SAVED = BackupResult.Saved(
            bytes = 1_500_000, BackupCounts(mapOf("verbs" to 12, "forms" to 72, "exercises" to 10, "attempts" to 45, "drafts" to 0)),
        )
    }
}
