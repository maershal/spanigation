package io.github.maershal.spanigation.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.maershal.spanigation.AppContainer
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.VerbFilter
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
import io.github.maershal.spanigation.ui.progress.ProgressActions
import io.github.maershal.spanigation.ui.progress.ProgressScreen
import io.github.maershal.spanigation.ui.progress.ProgressViewModel
import io.github.maershal.spanigation.ui.quiz.QuizHomeActions
import io.github.maershal.spanigation.ui.quiz.QuizHomeScreen
import io.github.maershal.spanigation.ui.quiz.QuizHomeViewModel
import io.github.maershal.spanigation.ui.quiz.QuizPlayScreen
import io.github.maershal.spanigation.ui.quiz.QuizPlayViewModel
import io.github.maershal.spanigation.ui.quiz.QuizStep
import io.github.maershal.spanigation.ui.tenses.TenseGuideScreen
import io.github.maershal.spanigation.ui.tenses.TenseGuideViewModel
import io.github.maershal.spanigation.ui.tenses.TenseGuidesScreen
import io.github.maershal.spanigation.ui.undo.UndoScreen
import io.github.maershal.spanigation.ui.undo.UndoViewModel

private val HOME_ROUTE = Section.TODAY.route
private const val PRACTICE_ROUTE = "practice"
private const val VERB_ID = "verbId"
private const val TENSE = "tense"
private const val FORM = "form"

/** One verb opened from the list, within the section and maybe at a form that was found, and from the book, within the round. */
private val LIBRARY_VERB_ROUTE = "${Section.LIBRARY.route}/{$VERB_ID}?$TENSE={$TENSE}&$FORM={$FORM}"
private const val PRACTICE_VERB_ROUTE = "$PRACTICE_ROUTE/{$VERB_ID}/{$TENSE}"
private const val QUIZ_ROUTE = "quiz/play"
private const val QUIZ_VERB_ROUTE = "$QUIZ_ROUTE/{$VERB_ID}/{$TENSE}"
private val PROGRESS_VERB_ROUTE = "${Section.PROGRESS.route}/{$VERB_ID}?$TENSE={$TENSE}&$FORM={$FORM}"

/** Pages about tenses, opened from the library and still a part of it. */
private const val TENSES_ROUTE = "tenses"
private const val TENSE_GUIDE_ROUTE = "$TENSES_ROUTE/{$TENSE}"
private const val IMPORT_ROUTE = "import"
private const val UNDO_ROUTE = "undo"
private const val SET_ROUTE = "set"

/** Which verbs the list shows when it opens. */
private const val LIBRARY_FILTER = "startFilter"

/** Navigation root. Add destinations only once their screens really work. */
@Composable
fun SpanigationApp(container: AppContainer) {
    val navigation = rememberNavController()
    val route = navigation.currentBackStackEntryAsState().value?.destination?.route
    val section = sectionOf(route)
    // The pattern of the navigation library for sections: each one keeps its state while another is open.
    val openSection: (Section) -> Unit = { target ->
        // Asked for only now: captured, it would make NavHost build its graph again after every navigation.
        val current = navigation.currentDestination?.route
        if (target.route != current && target == sectionOf(current)) {
            navigation.popBackStack(target.route, inclusive = false)
        } else if (target.route != current) {
            navigation.navigate(target.route) {
                popUpTo(HOME_ROUTE) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
    // A new list instead of the kept one, whose query could hide what is to be shown.
    val openSwitchedOff = {
        navigation.clearBackStack(Section.LIBRARY.route)
        navigation.navigate(Section.LIBRARY.route) {
            // Without it the way back to this section would open the list again.
            popUpTo(HOME_ROUTE) { saveState = true }
            launchSingleTop = true
        }
        navigation.getBackStackEntry(Section.LIBRARY.route).savedStateHandle[LIBRARY_FILTER] = VerbFilter.SWITCHED_OFF.name
    }
    val openImport = { navigation.navigate(IMPORT_ROUTE) { launchSingleTop = true } }
    val openSet = { navigation.navigate(SET_ROUTE) { launchSingleTop = true } }
    val openQuiz = { navigation.navigate(QUIZ_ROUTE) { launchSingleTop = true } }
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
                        container.sessions, container.settings, container.progress,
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
                        onChangeSet = openSet,
                        onShowSwitchedOff = openSwitchedOff,
                    ),
                )
            }
            composable(Section.QUIZZES.route) {
                val viewModel = viewModel {
                    QuizHomeViewModel(
                        container.library, container.sessions, container.settings, container.starterDeck, createSavedStateHandle(),
                    )
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                // Plain "back" would forget the choices.
                BackHandler { openSection(Section.TODAY) }
                LaunchedEffect(state.opensQuiz) {
                    if (state.opensQuiz) {
                        viewModel.quizOpened()
                        openQuiz()
                    }
                }
                QuizHomeScreen(
                    state = state,
                    actions = QuizHomeActions(
                        onStart = viewModel::start,
                        onResume = openQuiz,
                        onEndRound = viewModel::endRound,
                        onChoose = viewModel::choose,
                        onChangeSet = openSet,
                        onImport = openImport,
                    ),
                )
            }
            composable(QUIZ_ROUTE) {
                val viewModel = viewModel {
                    QuizPlayViewModel(
                        container.sessions, container.reviews, container.library, container.settings, container.quizDrafts,
                        container.speaker,
                    )
                }
                ListeningWhileResumed(container.speaker)
                val state by viewModel.state.collectAsStateWithLifecycle()
                val goBack: () -> Unit = { navigation.popBackStack(Section.QUIZZES.route, inclusive = false) }
                LaunchedEffect(state.step == QuizStep.Closed) {
                    if (state.step == QuizStep.Closed) goBack()
                }
                QuizPlayScreen(
                    state = state,
                    actions = viewModel,
                    onBack = goBack,
                    onAllTenses = { verbId, tense ->
                        navigation.navigate("$QUIZ_ROUTE/$verbId/${tense.code}") { launchSingleTop = true }
                    },
                )
            }
            composable(QUIZ_VERB_ROUTE) { entry ->
                VerbDestination(container, entry, R.string.tenses_back_to_book) {
                    navigation.popBackStack(QUIZ_VERB_ROUTE, inclusive = true)
                }
            }
            composable(Section.LIBRARY.route) { entry ->
                val viewModel = viewModel {
                    LibraryViewModel(
                        container.library, container.settings, container.starterDeck, createSavedStateHandle(),
                        startFilter = entry.savedStateHandle.get<String>(LIBRARY_FILTER)?.let(VerbFilter::valueOf),
                    )
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                // Plain "back" would forget the query and the place in the list.
                BackHandler { openSection(Section.TODAY) }
                LibraryScreen(
                    state = state,
                    actions = viewModel,
                    onImport = openImport,
                    onTenseGuides = { navigation.navigate(TENSES_ROUTE) { launchSingleTop = true } },
                    onOpenVerb = { verbId, tense, formId ->
                        // An argument left out is null. IDs and codes hold only characters that need no escaping.
                        val found = listOfNotNull(tense?.let { "$TENSE=${it.code}" }, formId?.let { "$FORM=$it" })
                        val query = if (found.isEmpty()) "" else found.joinToString("&", prefix = "?")
                        navigation.navigate("${Section.LIBRARY.route}/$verbId$query") { launchSingleTop = true }
                    },
                )
            }
            composable(LIBRARY_VERB_ROUTE, listOf(optional(TENSE), optional(FORM))) { entry ->
                val isFromGuide = remember { navigation.previousBackStackEntry?.destination?.route == TENSE_GUIDE_ROUTE }
                VerbDestination(container, entry, if (isFromGuide) R.string.guide_back else R.string.tenses_back_to_list) {
                    navigation.popBackStack(LIBRARY_VERB_ROUTE, inclusive = true)
                }
            }
            composable(TENSES_ROUTE) {
                TenseGuidesScreen(
                    onOpen = { navigation.navigate("$TENSES_ROUTE/${it.code}") { launchSingleTop = true } },
                    onBack = { navigation.popBackStack(TENSES_ROUTE, inclusive = true) },
                )
            }
            composable(TENSE_GUIDE_ROUTE) { entry ->
                val tense = checkNotNull(entry.arguments?.getString(TENSE)?.let(VerbCategory::fromCode))
                val viewModel = viewModel { TenseGuideViewModel(tense, container.library, container.speaker) }
                ListeningWhileResumed(container.speaker)
                val state by viewModel.state.collectAsStateWithLifecycle()
                TenseGuideScreen(
                    state = state,
                    actions = viewModel,
                    onOpenVerb = { verbId, shown ->
                        navigation.navigate("${Section.LIBRARY.route}/$verbId?$TENSE=${shown.code}") { launchSingleTop = true }
                    },
                    onBack = { navigation.popBackStack(TENSE_GUIDE_ROUTE, inclusive = true) },
                )
            }
            composable(Section.PROGRESS.route) {
                val viewModel = viewModel {
                    ProgressViewModel(container.progress, container.sessions, container.settings, createSavedStateHandle())
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                // Plain "back" would forget the period and the place on the screen.
                BackHandler { openSection(Section.TODAY) }
                LaunchedEffect(state.opensPractice) {
                    if (state.opensPractice) {
                        viewModel.practiceOpened()
                        openPractice()
                    }
                }
                ProgressScreen(
                    state = state,
                    actions = ProgressActions(
                        onPeriod = viewModel::choosePeriod,
                        onGoal = viewModel::setGoal,
                        onRepeat = viewModel::repeatMistakes,
                        onResume = openPractice,
                        onOpenForm = { slot ->
                            navigation.navigate(
                                "${Section.PROGRESS.route}/${slot.verbId}?$TENSE=${slot.category.code}&$FORM=${slot.formId}",
                            ) { launchSingleTop = true }
                        },
                        onToday = { openSection(Section.TODAY) },
                    ),
                )
            }
            composable(PROGRESS_VERB_ROUTE, listOf(optional(TENSE), optional(FORM))) { entry ->
                VerbDestination(container, entry, R.string.progress_back) {
                    navigation.popBackStack(PROGRESS_VERB_ROUTE, inclusive = true)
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
                // Back to the section it was opened from. The name keeps a double tap from closing that one too.
                val isFromQuizzes = remember { navigation.previousBackStackEntry?.destination?.route == Section.QUIZZES.route }
                PracticeSetScreen(
                    state = state,
                    actions = viewModel,
                    onBack = { navigation.popBackStack(SET_ROUTE, inclusive = true) },
                    backLabel = if (isFromQuizzes) R.string.quiz_back else R.string.practice_back,
                )
            }
            composable(UNDO_ROUTE) {
                val viewModel = viewModel { UndoViewModel(container.changeHistory) }
                val state by viewModel.state.collectAsStateWithLifecycle()
                UndoScreen(state, viewModel, onBack = { navigation.popBackStack(HOME_ROUTE, inclusive = false) })
            }
        }
    }
}

/** A verb or a guide opened inside a section still belongs to it. */
private fun sectionOf(route: String?): Section? = when (route) {
    LIBRARY_VERB_ROUTE, TENSES_ROUTE, TENSE_GUIDE_ROUTE -> Section.LIBRARY
    PROGRESS_VERB_ROUTE -> Section.PROGRESS
    else -> Section.entries.find { it.route == route }
}

private fun optional(name: String) = navArgument(name) {
    type = NavType.StringType
    nullable = true
    defaultValue = null
}

/** It never touches a round, so nothing done here counts as help. */
@Composable
private fun VerbDestination(container: AppContainer, entry: NavBackStackEntry, @StringRes backLabel: Int, onBack: () -> Unit) {
    val verbId = checkNotNull(entry.arguments?.getString(VERB_ID))
    val tense = entry.arguments?.getString(TENSE)?.let(VerbCategory::fromCode)
    val formId = entry.arguments?.getString(FORM)
    val viewModel = viewModel {
        VerbViewModel(verbId, tense, container.library, container.speaker, createSavedStateHandle(), formId)
    }
    ListeningWhileResumed(container.speaker)
    val state by viewModel.state.collectAsStateWithLifecycle()
    VerbScreen(state, viewModel, backLabel, onBack)
}
