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
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import androidx.core.net.toUri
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
import io.github.maershal.spanigation.ui.settings.BackupCard
import io.github.maershal.spanigation.ui.settings.BackupViewModel
import io.github.maershal.spanigation.ui.settings.SettingsActions
import io.github.maershal.spanigation.ui.settings.SettingsScreen
import io.github.maershal.spanigation.ui.settings.SettingsState
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The card in the settings with its view model. The system picker and the backup itself are fakes; see BackupTest for the latter. */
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

    private val picker = Picker()
    private val backup = FakeBackup()
    private var owner by mutableStateOf(Owner())
    private val document = "content://test/document/1".toUri()

    @Composable
    private fun Content(darkTheme: Boolean = false) {
        CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker, LocalViewModelStoreOwner provides owner) {
            SpanigationTheme(darkTheme) {
                val viewModel = viewModel(owner) { BackupViewModel(backup) }
                val state by viewModel.state.collectAsStateWithLifecycle()
                SettingsScreen(
                    SettingsState(AppInfo("test", isTrialBuild = true)), SettingsActions(), onBack = {},
                    backup = { BackupCard(state, viewModel) },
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
        compose.onNodeWithText("dtwórz", substring = true).assertDoesNotExist()
        compose.onNodeWithText("rzywróć", substring = true).assertDoesNotExist()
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
        const val NAME = "spanigation-kopia-2026-12-25.jsonl"
        val SAVED = BackupResult.Saved(
            bytes = 1_500_000, BackupCounts(mapOf("verbs" to 12, "forms" to 72, "exercises" to 10, "attempts" to 45, "drafts" to 0)),
        )
    }
}
