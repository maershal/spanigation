package io.github.maershal.spanigation.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.AppInfo
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.LibrarySummary
import io.github.maershal.spanigation.domain.library.PackRelease
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.reminder.Reminder
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.domain.settings.ThemeChoice
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [summary] is null until the library has been read, or when it cannot be read. */
data class SettingsState(
    val appInfo: AppInfo,
    val deck: StarterDeckState = StarterDeckState.Preparing,
    /** The importer offers approved packs of the app that the library lacks. */
    val areUpdatesOffered: Boolean = false,
    val summary: LibrarySummary? = null,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    /** The last chosen theme that could not be stored; [theme] is still the stored one. */
    val unsavedTheme: ThemeChoice? = null,
    val reminder: ReminderState = ReminderState(),
    val effects: Boolean = true,
    /** The last change of [effects] was not stored. */
    val effectsFailed: Boolean = false,
)

/** [isBlocked]: the system shows no notifications of this app. [saveFailed]: the last change was not stored. */
data class ReminderState(
    val reminder: Reminder = Reminder(),
    val isBlocked: Boolean = false,
    val saveFailed: Boolean = false,
)

class SettingsViewModel(
    appInfo: AppInfo,
    library: LibraryRepository,
    starterDeck: StateFlow<StarterDeckState>,
    availableUpdates: Flow<List<PackRelease>>,
    private val settings: SettingsRepository,
    private val canNotify: () -> Boolean,
) : ViewModel() {
    // A database that cannot be opened is reported through starterDeck and must not crash the screen.
    private val summary: Flow<LibrarySummary?> =
        library.summary.map<LibrarySummary, LibrarySummary?> { it }.onStart { emit(null) }.catch { emit(null) }

    private val updates = availableUpdates.onStart { emit(emptyList()) }.catch { emit(emptyList()) }

    private val unsavedTheme = MutableStateFlow<ThemeChoice?>(null)

    private val isBlocked = MutableStateFlow(!canNotify())
    private val reminderFailed = MutableStateFlow(false)
    private val effectsFailed = MutableStateFlow(false)
    private val reminder: Flow<ReminderState> =
        combine(settings.settings, isBlocked, reminderFailed) { stored, blocked, failed ->
            ReminderState(stored.reminder, blocked, failed)
        }

    val state: StateFlow<SettingsState> =
        combine(starterDeck, updates, summary, settings.settings, unsavedTheme) { deck, updates, summary, stored, unsaved ->
            SettingsState(appInfo, deck, updates.isNotEmpty(), summary, stored.theme, unsaved)
        }.combine(reminder) { state, reminder -> state.copy(reminder = reminder) }
            .combine(settings.settings) { state, stored -> state.copy(effects = stored.effects) }
            .combine(effectsFailed) { state, failed -> state.copy(effectsFailed = failed) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsState(appInfo))

    /** Also retries a failed choice: storing the same theme again changes nothing. */
    fun setTheme(theme: ThemeChoice) {
        viewModelScope.launch {
            unsavedTheme.value = try {
                settings.setTheme(theme)
                null
            } catch (_: IOException) {
                theme
            }
        }
    }

    fun setReminder(reminder: Reminder) {
        viewModelScope.launch {
            reminderFailed.value = try {
                settings.setReminder(reminder)
                false
            } catch (_: IOException) {
                true
            }
        }
    }

    fun setEffects(isOn: Boolean) {
        viewModelScope.launch {
            effectsFailed.value = try {
                settings.setEffects(isOn)
                false
            } catch (_: IOException) {
                true
            }
        }
    }

    /** The answer can change in the system while the app is in the background. */
    fun checkNotifications() {
        isBlocked.value = !canNotify()
    }
}
