package io.github.maershal.spanigation.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.AppInfo
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.LibrarySummary
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.domain.settings.ThemeChoice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [summary] is null until the library has been read, or when it cannot be read. */
data class HomeState(
    val appInfo: AppInfo,
    val deck: StarterDeckState = StarterDeckState.Preparing,
    val summary: LibrarySummary? = null,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
)

class HomeViewModel(
    appInfo: AppInfo,
    library: LibraryRepository,
    starterDeck: StateFlow<StarterDeckState>,
    private val settings: SettingsRepository,
) : ViewModel() {
    // A database that cannot be opened is reported through starterDeck and must not crash the screen.
    private val summary: Flow<LibrarySummary?> =
        library.summary.map<LibrarySummary, LibrarySummary?> { it }.catch { emit(null) }

    val state: StateFlow<HomeState> =
        combine(starterDeck, summary, settings.settings) { deck, summary, settings ->
            HomeState(appInfo, deck, summary, settings.theme)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState(appInfo))

    fun setTheme(theme: ThemeChoice) {
        viewModelScope.launch { settings.setTheme(theme) }
    }
}
