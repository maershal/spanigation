package io.github.maershal.spanigation.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.maershal.spanigation.AppContainer
import io.github.maershal.spanigation.ui.home.HomeActions
import io.github.maershal.spanigation.ui.home.HomeScreen
import io.github.maershal.spanigation.ui.home.HomeViewModel
import io.github.maershal.spanigation.ui.importing.ImportScreen
import io.github.maershal.spanigation.ui.importing.ImportViewModel
import io.github.maershal.spanigation.ui.library.LibraryScreen
import io.github.maershal.spanigation.ui.library.LibraryViewModel
import io.github.maershal.spanigation.ui.practice.ListeningWhileResumed
import io.github.maershal.spanigation.ui.practice.PracticeScreen
import io.github.maershal.spanigation.ui.practice.PracticeStep
import io.github.maershal.spanigation.ui.practice.PracticeViewModel
import io.github.maershal.spanigation.ui.undo.UndoScreen
import io.github.maershal.spanigation.ui.undo.UndoViewModel

private val HOME_ROUTE = Section.TODAY.route
private const val PRACTICE_ROUTE = "practice"
private const val IMPORT_ROUTE = "import"
private const val UNDO_ROUTE = "undo"

/** Navigation root. Add destinations only once their screens really work. */
@Composable
fun SpanigationApp(container: AppContainer) {
    val navigation = rememberNavController()
    val route = navigation.currentBackStackEntryAsState().value?.destination?.route
    val section = Section.entries.find { it.route == route }
    // The pattern of the navigation library for sections: each one keeps its state while another is open.
    val openSection = { target: Section ->
        // Asked for only now: captured, it would make NavHost build its graph again after every navigation.
        if (target.route != navigation.currentDestination?.route) {
            navigation.navigate(target.route) {
                popUpTo(HOME_ROUTE) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
    val openImport = { navigation.navigate(IMPORT_ROUTE) { launchSingleTop = true } }
    val openPractice = { navigation.navigate(PRACTICE_ROUTE) { launchSingleTop = true } }
    Scaffold(
        bottomBar = { if (section != null) SectionBar(section, openSection) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
    ) { bar ->
        NavHost(
            navController = navigation,
            startDestination = HOME_ROUTE,
            // Screens keep clear of system bars and the keyboard themselves, but the bar already covers a part of both.
            modifier = Modifier.padding(bar).consumeWindowInsets(bar),
        ) {
            composable(HOME_ROUTE) {
                val viewModel = viewModel {
                    HomeViewModel(
                        container.appInfo, container.library, container.starterDeck, container.starterDeckUpdate,
                        container.sessions, container.settings,
                    )
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                LaunchedEffect(state.command.openPractice) {
                    if (state.command.openPractice) {
                        viewModel.practiceOpened()
                        openPractice()
                    }
                }
                HomeScreen(
                    state = state,
                    actions = HomeActions(
                        onStart = viewModel::start,
                        onResume = openPractice,
                        onEndRound = viewModel::endRound,
                        onThemeChange = viewModel::setTheme,
                        onImport = openImport,
                        onUndo = { navigation.navigate(UNDO_ROUTE) { launchSingleTop = true } },
                    ),
                )
            }
            composable(Section.LIBRARY.route) {
                val viewModel = viewModel { LibraryViewModel(container.library, container.starterDeck, createSavedStateHandle()) }
                val state by viewModel.state.collectAsStateWithLifecycle()
                // Plain "back" would forget the query and the place in the list.
                BackHandler { openSection(Section.TODAY) }
                LibraryScreen(state, viewModel, onImport = openImport)
            }
            composable(PRACTICE_ROUTE) {
                val viewModel = viewModel {
                    PracticeViewModel(
                        container.sessions, container.reviews, container.library, container.settings, container.drafts,
                        container.speaker,
                    )
                }
                ListeningWhileResumed(container.speaker)
                val state by viewModel.state.collectAsStateWithLifecycle()
                // Names the target, so a double tap cannot leave the app without any screen.
                val goHome: () -> Unit = { navigation.popBackStack(HOME_ROUTE, inclusive = false) }
                LaunchedEffect(state.step == PracticeStep.Closed) {
                    if (state.step == PracticeStep.Closed) goHome()
                }
                PracticeScreen(state, viewModel, onBack = goHome)
            }
            composable(IMPORT_ROUTE) {
                val viewModel = viewModel { ImportViewModel(container.packFiles, container.packImport, container.starterDeckUpdate) }
                val state by viewModel.state.collectAsStateWithLifecycle()
                // Back to the section it was opened from. The name keeps a double tap from closing that one too.
                ImportScreen(state, viewModel, onBack = { navigation.popBackStack(IMPORT_ROUTE, inclusive = true) })
            }
            composable(UNDO_ROUTE) {
                val viewModel = viewModel { UndoViewModel(container.changeHistory) }
                val state by viewModel.state.collectAsStateWithLifecycle()
                UndoScreen(state, viewModel, onBack = { navigation.popBackStack(HOME_ROUTE, inclusive = false) })
            }
        }
    }
}
