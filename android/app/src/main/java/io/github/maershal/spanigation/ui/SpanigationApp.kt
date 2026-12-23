package io.github.maershal.spanigation.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.maershal.spanigation.AppContainer
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.ui.home.HomeActions
import io.github.maershal.spanigation.ui.home.HomeScreen
import io.github.maershal.spanigation.ui.home.HomeViewModel
import io.github.maershal.spanigation.ui.importing.ImportScreen
import io.github.maershal.spanigation.ui.importing.ImportViewModel
import io.github.maershal.spanigation.ui.library.LibraryScreen
import io.github.maershal.spanigation.ui.library.LibraryViewModel
import io.github.maershal.spanigation.ui.library.VerbScreen
import io.github.maershal.spanigation.ui.library.VerbViewModel
import io.github.maershal.spanigation.ui.practice.ListeningWhileResumed
import io.github.maershal.spanigation.ui.practice.PracticeScreen
import io.github.maershal.spanigation.ui.practice.PracticeStep
import io.github.maershal.spanigation.ui.practice.PracticeViewModel
import io.github.maershal.spanigation.ui.practiceset.PracticeSetScreen
import io.github.maershal.spanigation.ui.practiceset.PracticeSetViewModel
import io.github.maershal.spanigation.ui.undo.UndoScreen
import io.github.maershal.spanigation.ui.undo.UndoViewModel

private val HOME_ROUTE = Section.TODAY.route
private const val PRACTICE_ROUTE = "practice"
private const val VERB_ID = "verbId"
private const val TENSE = "tense"

/** One verb opened from the list, within the section, and from the book, within the round. */
private val LIBRARY_VERB_ROUTE = "${Section.LIBRARY.route}/{$VERB_ID}"
private const val PRACTICE_VERB_ROUTE = "$PRACTICE_ROUTE/{$VERB_ID}/{$TENSE}"
private const val IMPORT_ROUTE = "import"
private const val UNDO_ROUTE = "undo"
private const val SET_ROUTE = "set"

/** Navigation root. Add destinations only once their screens really work. */
@Composable
fun SpanigationApp(container: AppContainer) {
    val navigation = rememberNavController()
    val route = navigation.currentBackStackEntryAsState().value?.destination?.route
    val section = if (route == LIBRARY_VERB_ROUTE) Section.LIBRARY else Section.entries.find { it.route == route }
    // The pattern of the navigation library for sections: each one keeps its state while another is open.
    val openSection: (Section) -> Unit = { target ->
        // Asked for only now: captured, it would make NavHost build its graph again after every navigation.
        val current = navigation.currentDestination?.route
        if (target == Section.LIBRARY && current == LIBRARY_VERB_ROUTE) {
            navigation.popBackStack(target.route, inclusive = false)
        } else if (target.route != current) {
            navigation.navigate(target.route) {
                popUpTo(HOME_ROUTE) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
    val openImport = { navigation.navigate(IMPORT_ROUTE) { launchSingleTop = true } }
    val openPractice = { navigation.navigate(PRACTICE_ROUTE) { launchSingleTop = true } }
    WithSections(section, openSection) { modifier ->
        NavHost(
            navController = navigation,
            startDestination = HOME_ROUTE,
            modifier = modifier,
        ) {
            composable(HOME_ROUTE) {
                val viewModel = viewModel {
                    HomeViewModel(
                        container.appInfo, container.library, container.starterDeck,
                        container.bundledPacks.availableUpdates,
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
                        onChangeSet = { navigation.navigate(SET_ROUTE) { launchSingleTop = true } },
                    ),
                )
            }
            composable(Section.LIBRARY.route) {
                val viewModel = viewModel {
                    LibraryViewModel(container.library, container.settings, container.starterDeck, createSavedStateHandle())
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                // Plain "back" would forget the query and the place in the list.
                BackHandler { openSection(Section.TODAY) }
                LibraryScreen(
                    state = state,
                    actions = viewModel,
                    onImport = openImport,
                    onOpenVerb = { navigation.navigate("${Section.LIBRARY.route}/$it") { launchSingleTop = true } },
                )
            }
            composable(LIBRARY_VERB_ROUTE) { entry ->
                VerbDestination(container, entry, R.string.tenses_back_to_list) {
                    navigation.popBackStack(LIBRARY_VERB_ROUTE, inclusive = true)
                }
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
                PracticeScreen(
                    state = state,
                    actions = viewModel,
                    onBack = goHome,
                    onAllTenses = { verbId, tense ->
                        navigation.navigate("$PRACTICE_ROUTE/$verbId/${tense.code}") { launchSingleTop = true }
                    },
                )
            }
            composable(PRACTICE_VERB_ROUTE) { entry ->
                VerbDestination(container, entry, R.string.tenses_back_to_book) {
                    navigation.popBackStack(PRACTICE_VERB_ROUTE, inclusive = true)
                }
            }
            composable(IMPORT_ROUTE) {
                val viewModel = viewModel { ImportViewModel(container.packFiles, container.packImport, container.bundledPacks) }
                val state by viewModel.state.collectAsStateWithLifecycle()
                // Back to the section it was opened from. The name keeps a double tap from closing that one too.
                ImportScreen(state, viewModel, onBack = { navigation.popBackStack(IMPORT_ROUTE, inclusive = true) })
            }
            composable(SET_ROUTE) {
                val viewModel = viewModel { PracticeSetViewModel(container.library, container.settings) }
                val state by viewModel.state.collectAsStateWithLifecycle()
                PracticeSetScreen(state, viewModel, onBack = { navigation.popBackStack(HOME_ROUTE, inclusive = false) })
            }
            composable(UNDO_ROUTE) {
                val viewModel = viewModel { UndoViewModel(container.changeHistory) }
                val state by viewModel.state.collectAsStateWithLifecycle()
                UndoScreen(state, viewModel, onBack = { navigation.popBackStack(HOME_ROUTE, inclusive = false) })
            }
        }
    }
}

/** It never touches a round, so nothing done here counts as help. */
@Composable
private fun VerbDestination(container: AppContainer, entry: NavBackStackEntry, @StringRes backLabel: Int, onBack: () -> Unit) {
    val verbId = checkNotNull(entry.arguments?.getString(VERB_ID))
    val tense = entry.arguments?.getString(TENSE)?.let(VerbCategory::fromCode)
    val viewModel = viewModel { VerbViewModel(verbId, tense, container.library, container.speaker, createSavedStateHandle()) }
    ListeningWhileResumed(container.speaker)
    val state by viewModel.state.collectAsStateWithLifecycle()
    VerbScreen(state, viewModel, backLabel, onBack)
}
