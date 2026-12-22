package io.github.maershal.spanigation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.maershal.spanigation.AppContainer
import io.github.maershal.spanigation.ui.home.HomeActions
import io.github.maershal.spanigation.ui.home.HomeScreen
import io.github.maershal.spanigation.ui.home.HomeViewModel
import io.github.maershal.spanigation.ui.importing.ImportScreen
import io.github.maershal.spanigation.ui.importing.ImportViewModel
import io.github.maershal.spanigation.ui.practice.ListeningWhileResumed
import io.github.maershal.spanigation.ui.practice.PracticeScreen
import io.github.maershal.spanigation.ui.practice.PracticeStep
import io.github.maershal.spanigation.ui.practice.PracticeViewModel
import io.github.maershal.spanigation.ui.undo.UndoScreen
import io.github.maershal.spanigation.ui.undo.UndoViewModel

private const val HOME_ROUTE = "home"
private const val PRACTICE_ROUTE = "practice"
private const val IMPORT_ROUTE = "import"
private const val UNDO_ROUTE = "undo"

/** Navigation root. Add destinations only once their screens really work. */
@Composable
fun SpanigationApp(container: AppContainer) {
    val navigation = rememberNavController()
    val openPractice = { navigation.navigate(PRACTICE_ROUTE) { launchSingleTop = true } }
    NavHost(navController = navigation, startDestination = HOME_ROUTE) {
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
                    onImport = { navigation.navigate(IMPORT_ROUTE) { launchSingleTop = true } },
                    onUndo = { navigation.navigate(UNDO_ROUTE) { launchSingleTop = true } },
                ),
            )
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
            ImportScreen(state, viewModel, onBack = { navigation.popBackStack(HOME_ROUTE, inclusive = false) })
        }
        composable(UNDO_ROUTE) {
            val viewModel = viewModel { UndoViewModel(container.changeHistory) }
            val state by viewModel.state.collectAsStateWithLifecycle()
            UndoScreen(state, viewModel, onBack = { navigation.popBackStack(HOME_ROUTE, inclusive = false) })
        }
    }
}
