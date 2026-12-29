package io.github.maershal.spanigation.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.maershal.spanigation.AppContainer
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.course.CourseCatalog
import io.github.maershal.spanigation.domain.course.CourseMode
import io.github.maershal.spanigation.domain.course.CourseSelector
import io.github.maershal.spanigation.domain.course.CourseStep
import io.github.maershal.spanigation.domain.exercises.GrammarExercise
import io.github.maershal.spanigation.domain.grammar.GrammarGuide
import io.github.maershal.spanigation.domain.grammar.GrammarGuideRef
import io.github.maershal.spanigation.domain.grammar.GuideCatalog
import io.github.maershal.spanigation.domain.grammar.GrammarLinks
import io.github.maershal.spanigation.domain.library.VerbFilter
import io.github.maershal.spanigation.domain.story.Story
import io.github.maershal.spanigation.ui.ally.AllyScreen
import io.github.maershal.spanigation.ui.ally.AllyViewModel
import io.github.maershal.spanigation.ui.cheatsheet.LocalCheatSheetGuides
import io.github.maershal.spanigation.ui.confusion.ConfusionActions
import io.github.maershal.spanigation.ui.confusion.ConfusionScreen
import io.github.maershal.spanigation.ui.confusion.ConfusionViewModel
import io.github.maershal.spanigation.ui.confusion.SniperStart
import io.github.maershal.spanigation.ui.course.CoursePathScreen
import io.github.maershal.spanigation.ui.course.CoursePathViewModel
import io.github.maershal.spanigation.ui.course.CourseRoundNavigation
import io.github.maershal.spanigation.ui.course.CourseRoundScreen
import io.github.maershal.spanigation.ui.course.CourseRoundViewModel
import io.github.maershal.spanigation.ui.course.CourseStepActions
import io.github.maershal.spanigation.ui.course.CourseStepScreen
import io.github.maershal.spanigation.ui.course.CourseStepViewModel
import io.github.maershal.spanigation.ui.course.RoundStep
import io.github.maershal.spanigation.ui.domino.DominoScreen
import io.github.maershal.spanigation.ui.domino.DominoStep
import io.github.maershal.spanigation.ui.domino.DominoViewModel
import io.github.maershal.spanigation.ui.gapquiz.GapQuizScreen
import io.github.maershal.spanigation.ui.gapquiz.GapQuizViewModel
import io.github.maershal.spanigation.ui.grammar.GrammarGuideScreen
import io.github.maershal.spanigation.ui.grammar.GrammarNavigation
import io.github.maershal.spanigation.ui.grammar.GrammarViewModel
import io.github.maershal.spanigation.ui.grammar.GuideHubNavigation
import io.github.maershal.spanigation.ui.grammar.GuideHubScreen
import io.github.maershal.spanigation.ui.grammar.GuideHubViewModel
import io.github.maershal.spanigation.ui.grammar.GuideLinks
import io.github.maershal.spanigation.ui.grammar.waitingQuestions
import io.github.maershal.spanigation.ui.home.HomeActions
import io.github.maershal.spanigation.ui.home.HomeScreen
import io.github.maershal.spanigation.ui.home.HomeViewModel
import io.github.maershal.spanigation.ui.importing.ImportScreen
import io.github.maershal.spanigation.ui.importing.ImportViewModel
import io.github.maershal.spanigation.ui.library.FocusStart
import io.github.maershal.spanigation.ui.library.LibraryScreen
import io.github.maershal.spanigation.ui.library.LibraryViewModel
import io.github.maershal.spanigation.ui.library.VerbFocus
import io.github.maershal.spanigation.ui.library.VerbFocusViewModel
import io.github.maershal.spanigation.ui.library.VerbLists
import io.github.maershal.spanigation.ui.library.VerbListsViewModel
import io.github.maershal.spanigation.ui.library.VerbScreen
import io.github.maershal.spanigation.ui.library.VerbViewModel
import io.github.maershal.spanigation.ui.practice.ListeningWhileResumed
import io.github.maershal.spanigation.ui.practice.PracticeScreen
import io.github.maershal.spanigation.ui.practice.PracticeStep
import io.github.maershal.spanigation.ui.practice.PracticeViewModel
import io.github.maershal.spanigation.ui.practice.SpeakingWhileResumed
import io.github.maershal.spanigation.ui.practice.rememberMicrophonePermission
import io.github.maershal.spanigation.ui.practiceset.PracticeSetScreen
import io.github.maershal.spanigation.ui.practiceset.PracticeSetViewModel
import io.github.maershal.spanigation.ui.progress.ProgressActions
import io.github.maershal.spanigation.ui.progress.ProgressScreen
import io.github.maershal.spanigation.ui.progress.ProgressViewModel
import io.github.maershal.spanigation.ui.progress.SmartPracticeActions
import io.github.maershal.spanigation.ui.progress.SmartPracticeScreen
import io.github.maershal.spanigation.ui.progress.SmartPracticeViewModel
import io.github.maershal.spanigation.ui.quiz.ExerciseEntry
import io.github.maershal.spanigation.ui.quiz.QuizHomeActions
import io.github.maershal.spanigation.ui.quiz.QuizHomeScreen
import io.github.maershal.spanigation.ui.quiz.QuizHomeViewModel
import io.github.maershal.spanigation.ui.quiz.QuizPlayScreen
import io.github.maershal.spanigation.ui.quiz.QuizPlayViewModel
import io.github.maershal.spanigation.ui.quiz.QuizStep
import io.github.maershal.spanigation.ui.settings.BackupCard
import io.github.maershal.spanigation.ui.settings.BackupViewModel
import io.github.maershal.spanigation.ui.settings.RestorePart
import io.github.maershal.spanigation.ui.settings.RestoreStep
import io.github.maershal.spanigation.ui.settings.RestoreViewModel
import io.github.maershal.spanigation.ui.settings.SettingsActions
import io.github.maershal.spanigation.ui.settings.SettingsScreen
import io.github.maershal.spanigation.ui.settings.SettingsViewModel
import io.github.maershal.spanigation.ui.settings.rememberNotificationAccess
import io.github.maershal.spanigation.ui.crossword.CrosswordScreen
import io.github.maershal.spanigation.ui.crossword.CrosswordViewModel
import io.github.maershal.spanigation.ui.story.StoryScreen
import io.github.maershal.spanigation.ui.story.StoryViewModel
import io.github.maershal.spanigation.ui.sudoku.VerbSudokuScreen
import io.github.maershal.spanigation.ui.sudoku.VerbSudokuViewModel
import io.github.maershal.spanigation.ui.tenses.TenseGuideScreen
import io.github.maershal.spanigation.ui.tenses.TenseGuideViewModel
import io.github.maershal.spanigation.ui.tenses.TenseGuidesScreen
import io.github.maershal.spanigation.ui.undo.UndoScreen
import io.github.maershal.spanigation.ui.undo.UndoViewModel
import java.time.Clock
import java.time.ZoneId
import kotlin.random.Random
import kotlin.system.exitProcess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.map

private val HOME_ROUTE = Section.TODAY.route
private const val PRACTICE_ROUTE = "practice"
private const val VERB_ID = "verbId"
private const val TENSE = "tense"
private const val FORM = "form"

/** One verb opened from the list, within the section and maybe at a form that was found, and from the book or the summary, within the round. */
private val LIBRARY_VERB_ROUTE = "${Section.LIBRARY.route}/{$VERB_ID}?$TENSE={$TENSE}&$FORM={$FORM}"
private const val PRACTICE_VERB_ROUTE = "$PRACTICE_ROUTE/{$VERB_ID}/{$TENSE}?$FORM={$FORM}"
private const val QUIZ_ROUTE = "quiz/play"
private const val QUIZ_VERB_ROUTE = "$QUIZ_ROUTE/{$VERB_ID}/{$TENSE}?$FORM={$FORM}"

/** Put into the graph before [PROGRESS_VERB_ROUTE], whose pattern it fits too. No verb has this ID. */
private val SMART_ROUTE = "${Section.PROGRESS.route}/smart"
private val PROGRESS_VERB_ROUTE = "${Section.PROGRESS.route}/{$VERB_ID}?$TENSE={$TENSE}&$FORM={$FORM}"

/** Names a guide in its own route and in those of the exercises, whose view models find it in their saved state. */
internal const val GUIDE_ID = "guideId"

/**
 * Exercises opened from the quizzes, from "Dzisiaj", or from a guide, which they then name. They belong to no section, so the bar with
 * sections stays away.
 */
private const val ALLY_PATH = "quizzes/ally"
private const val ALLY_ROUTE = "$ALLY_PATH?$GUIDE_ID={$GUIDE_ID}"
private const val DOMINO_PATH = "quizzes/domino"
private const val DOMINO_ROUTE = "$DOMINO_PATH?$GUIDE_ID={$GUIDE_ID}"
private const val GAPS_PATH = "quizzes/gaps"
private const val GAPS_ROUTE = "$GAPS_PATH?$GUIDE_ID={$GUIDE_ID}"
private const val SUDOKU_ROUTE = "quizzes/sudoku"
private const val CROSSWORD_ROUTE = "quizzes/crossword"

/** Pages about tenses and the verbs opened from them, all a part of the guides. The list may start as a map. */
private const val TENSES_PATH = "tenses"
private const val TENSES_MAP = "map"
private const val TENSES_ROUTE = "$TENSES_PATH?$TENSES_MAP={$TENSES_MAP}"
private const val TENSE_GUIDE_ROUTE = "$TENSES_PATH/{$TENSE}"
private val GUIDE_VERB_ROUTE = "${Section.GUIDE.route}/verb/{$VERB_ID}?$TENSE={$TENSE}"

/**
 * Guides to grammar, and the verbs and tenses opened from them. [BASE] is the route of the section they were opened in,
 * or [ROUND] when a round lies below them and the bar with sections has to stay away.
 */
private const val BASE = "base"
private const val ROUND = "round"
private const val SECTION = "section"
private const val GRAMMAR_GUIDE_ROUTE = "{$BASE}/grammar/{$GUIDE_ID}?$SECTION={$SECTION}"
private const val GRAMMAR_VERB_ROUTE = "{$BASE}/grammar/verb/{$VERB_ID}?$TENSE={$TENSE}"
private const val GRAMMAR_TENSE_ROUTE = "{$BASE}/grammar/tense/{$TENSE}"
private val GRAMMAR_ROUTES = setOf(GRAMMAR_GUIDE_ROUTE, GRAMMAR_VERB_ROUTE, GRAMMAR_TENSE_ROUTE)
private const val SETTINGS_ROUTE = "settings"

/** The path opened from "Dzisiaj", one of its steps, and a round of that step. */
private const val STEP_ID = "stepId"
private const val MODE = "mode"
private const val COURSE_PATH_ROUTE = "today/path"
private const val COURSE_STEP_ROUTE = "$COURSE_PATH_ROUTE/{$STEP_ID}"
private const val COURSE_ROUND_ROUTE = "$COURSE_PATH_ROUTE/{$STEP_ID}/{$MODE}"
/** The story of a milestone. */
private const val STORY_PATH = "today/story"
private const val STORY_ROUTE = "$STORY_PATH/{$STEP_ID}"
private const val IMPORT_ROUTE = "import"
private const val UNDO_ROUTE = "undo"
private const val SET_ROUTE = "set"
private const val CONFUSION_ROUTE = "confusion"

/** Which verbs the list shows when it opens. */
private const val LIBRARY_FILTER = "startFilter"

/** Navigation root. Add destinations only once their screens really work. */
@Composable
fun SpanigationApp(container: AppContainer) {
    val navigation = rememberNavController()
    val section = sectionOf(navigation.currentBackStackEntryAsState().value)
    // The pattern of the navigation library for sections: each one keeps its state while another is open.
    val openSection: (Section) -> Unit = { target ->
        // Asked for only now: captured, it would make NavHost build its graph again after every navigation.
        val current = navigation.currentDestination?.route
        if (target.route != current && target == sectionOf(navigation.currentBackStackEntry)) {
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
    // Part of the app, so they are read once. Until then, and if they are broken, other screens have no links to them.
    val shelf by produceState(GuideShelf(), container) {
        value = try {
            GuideShelf(container.grammar.guides())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            GuideShelf(failed = true)
        }
    }
    // As the guides: without them the path only has no links to stories.
    val stories by produceState(emptyList<Story>(), container) {
        value = try {
            container.stories.stories()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }
    // Verbs and guides lead to each other without end, so above one guide the next replaces it with all that it opened.
    // A guide that has to show another section than it was opened at is opened anew too.
    val openGuide = { base: String, guideId: String, sectionId: String? ->
        val isAboveGuide = navigation.currentDestination?.route in GRAMMAR_ROUTES
        val below = if (isAboveGuide) navigation.getBackStackEntry(GRAMMAR_GUIDE_ROUTE).arguments else null
        if (below?.getString(GUIDE_ID) == guideId && (sectionId == null || below.getString(SECTION) == sectionId)) {
            navigation.popBackStack(GRAMMAR_GUIDE_ROUTE, inclusive = false)
        } else {
            val section = sectionId?.let { "?$SECTION=${Uri.encode(it)}" }.orEmpty()
            navigation.navigate("$base/grammar/$guideId$section") {
                if (isAboveGuide) popUpTo(GRAMMAR_GUIDE_ROUTE) { inclusive = true }
                launchSingleTop = true
            }
        }
    }
    // Above a guide the next one stays in its section, or without any over a round. The quizzes may not even be open there.
    val openGuideFromExercise = { exercise: NavBackStackEntry, guideId: String ->
        val base = when {
            exercise.isFromGuide -> navigation.getBackStackEntry(GRAMMAR_GUIDE_ROUTE).base
            navigation.isAboveHub -> Section.GUIDE.route
            navigation.isAboveHome -> HOME_ROUTE
            else -> Section.QUIZZES.route
        }
        openGuide(base, guideId, null)
    }
    val guidesIn = { base: String -> GuideLinks(shelf.links) { openGuide(base, it, null) } }
    WithSectionsAndGuides(section, openSection, shelf.guides.orEmpty()) { modifier ->
        NavHost(
            navController = navigation,
            startDestination = HOME_ROUTE,
            modifier = modifier,
        ) {
            composable(HOME_ROUTE) {
                val viewModel = viewModel {
                    HomeViewModel(
                        container.library, container.starterDeck, container.bundledPacks.availableUpdates,
                        container.sessions, container.settings, container.progress,
                        CourseSelector.summary(container.courseProgress, container.coursePool), container.dailyGrammar,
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
                        onStartTimed = viewModel::startTimed,
                        onMoreNew = viewModel::startBeyondLimit,
                        onResume = openPractice,
                        onEndRound = viewModel::endRound,
                        onSettings = { navigation.navigate(SETTINGS_ROUTE) { launchSingleTop = true } },
                        onImport = openImport,
                        onChangeSet = openSet,
                        onShowSwitchedOff = openSwitchedOff,
                        onCoursePath = { navigation.navigate(COURSE_PATH_ROUTE) { launchSingleTop = true } },
                        onGrammar = { navigation.navigate(it.path) { launchSingleTop = true } },
                        onProgress = { openSection(Section.PROGRESS) },
                    ),
                )
            }
            composable(COURSE_PATH_ROUTE) {
                val viewModel = viewModel { CoursePathViewModel(container.courseProgress, container.coursePool) }
                val state by viewModel.state.collectAsStateWithLifecycle()
                CoursePathScreen(
                    state = state,
                    onOpen = { navigation.navigate("$COURSE_PATH_ROUTE/${it.id}") { launchSingleTop = true } },
                    onBack = { navigation.popBackStack(COURSE_PATH_ROUTE, inclusive = true) },
                    storyMilestones = stories.map { it.milestone }.toSet(),
                )
            }
            composable(COURSE_STEP_ROUTE) { entry ->
                val step = entry.courseStep
                val viewModel = viewModel {
                    CourseStepViewModel(step, container.courseProgress, container.coursePool, container.speaker)
                }
                ListeningWhileResumed(container.speaker)
                val state by viewModel.state.collectAsStateWithLifecycle()
                CourseStepScreen(
                    state = state,
                    guide = shelf.refs.find { it.id == step.guideId },
                    actions = CourseStepActions(
                        onStart = { navigation.navigate("$COURSE_PATH_ROUTE/${step.id}/${it.code}") { launchSingleTop = true } },
                        onImport = openImport,
                        onOpenGuide = { openGuide(ROUND, it, null) },
                        onListen = viewModel::listen,
                        onBack = { navigation.popBackStack(COURSE_STEP_ROUTE, inclusive = true) },
                        onOpenStory = { navigation.navigate("$STORY_PATH/${step.id}") { launchSingleTop = true } },
                    ),
                    story = stories.find { step is CourseStep.Milestone && it.milestone == step.number },
                    picture = container.stories::picture,
                )
            }
            composable(STORY_ROUTE) { entry ->
                val viewModel = viewModel {
                    StoryViewModel(entry.courseStep.number, container.stories, container.library, container.speaker, createSavedStateHandle())
                }
                ListeningWhileResumed(container.speaker)
                val state by viewModel.state.collectAsStateWithLifecycle()
                StoryScreen(state, viewModel, viewModel::picture, onBack = { navigation.popBackStack(STORY_ROUTE, inclusive = true) })
            }
            composable(COURSE_ROUND_ROUTE) { entry ->
                val mode = checkNotNull(CourseMode.fromCode(entry.arguments?.getString(MODE)))
                val viewModel = viewModel {
                    CourseRoundViewModel(
                        entry.courseStep, mode, container.sessions, container.reviews, container.library, container.settings,
                        container.grammar, container.coursePool, container.courseProgress, container.courseDrafts, container.speaker,
                        createSavedStateHandle(),
                    )
                }
                ListeningWhileResumed(container.speaker)
                val state by viewModel.state.collectAsStateWithLifecycle()
                val goBack: () -> Unit = { navigation.popBackStack(COURSE_ROUND_ROUTE, inclusive = true) }
                LaunchedEffect(state.step == RoundStep.Closed) {
                    if (state.step == RoundStep.Closed) goBack()
                }
                CourseRoundScreen(
                    state = state,
                    actions = viewModel,
                    navigation = CourseRoundNavigation(
                        onBack = goBack,
                        onPath = { navigation.popBackStack(COURSE_PATH_ROUTE, inclusive = false) },
                        onOpenStep = {
                            navigation.navigate("$COURSE_PATH_ROUTE/${it.id}") {
                                popUpTo(COURSE_PATH_ROUTE)
                                launchSingleTop = true
                            }
                        },
                    ),
                )
            }
            composable(SETTINGS_ROUTE) {
                val viewModel = viewModel {
                    SettingsViewModel(
                        container.appInfo, container.library, container.starterDeck, container.bundledPacks.availableUpdates,
                        container.settings, container.reminderAlarm::canNotify,
                    )
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                val notifications = rememberNotificationAccess(viewModel::checkNotifications)
                SettingsScreen(
                    state = state,
                    actions = SettingsActions(
                        onThemeChange = viewModel::setTheme,
                        onEffectsChange = viewModel::setEffects,
                        onReminderChange = {
                            viewModel.setReminder(it)
                            if (it.isOn && !state.reminder.reminder.isOn && state.reminder.isBlocked) notifications.ask()
                        },
                        onNotificationSettings = notifications.openSettings,
                        onImport = openImport,
                        onUndo = { navigation.navigate(UNDO_ROUTE) { launchSingleTop = true } },
                    ),
                    onBack = { navigation.popBackStack(SETTINGS_ROUTE, inclusive = true) },
                    backup = {
                        val backup = viewModel { BackupViewModel(container.backup) }
                        val backupState by backup.state.collectAsStateWithLifecycle()
                        val restore = viewModel { RestoreViewModel(container.restore, createSavedStateHandle(), container.storageScope) }
                        val restoreStep by restore.step.collectAsStateWithLifecycle()
                        val activity = LocalActivity.current
                        LaunchedEffect(restoreStep) {
                            // Kept screens of other sections may show what is no longer there.
                            if (restoreStep == RestoreStep.Done) Section.entries.forEach { navigation.clearBackStack(it.route) }
                        }
                        BackupCard(backupState, backup, isRestoring = restoreStep.isBusy) {
                            RestorePart(
                                restoreStep, restore,
                                isSaving = backupState.step.isWorking,
                                onSaveFirst = backup::prepare,
                                onReplace = backup::forgetResult,
                                onCloseApp = {
                                    activity?.finishAndRemoveTask()
                                    exitProcess(0)
                                },
                            )
                        }
                    },
                )
            }
            composable(Section.QUIZZES.route) {
                val viewModel = viewModel {
                    QuizHomeViewModel(
                        container.library, container.sessions, container.settings, container.starterDeck, createSavedStateHandle(),
                    )
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                val waiting by container.waitingGrammar.collectAsStateWithLifecycle(initialValue = 0)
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
                        onStartInSentence = viewModel::startInSentence,
                        onResume = openQuiz,
                        onEndRound = viewModel::endRound,
                        onChoose = viewModel::choose,
                        onChangeSet = openSet,
                        onImport = openImport,
                    ),
                    exercises = listOf(
                        ExerciseEntry("ally-or-traitor", R.string.ally_title, R.string.ally_summary) {
                            navigation.navigate(ALLY_PATH) { launchSingleTop = true }
                        },
                        ExerciseEntry("domino", R.string.domino_title, R.string.domino_summary) {
                            navigation.navigate(DOMINO_PATH) { launchSingleTop = true }
                        },
                        ExerciseEntry(
                            "gaps", R.string.gap_quiz_title, R.string.gap_quiz_summary,
                            note = waiting.takeIf { it > 0 }?.let { waitingQuestions(it) },
                        ) {
                            navigation.navigate(GAPS_PATH) { launchSingleTop = true }
                        },
                        ExerciseEntry("sudoku", R.string.sudoku_title, R.string.sudoku_summary) {
                            navigation.navigate(SUDOKU_ROUTE) { launchSingleTop = true }
                        },
                        ExerciseEntry("crossword", R.string.crossword_title, R.string.crossword_summary) {
                            navigation.navigate(CROSSWORD_ROUTE) { launchSingleTop = true }
                        },
                    ),
                )
            }
            composable(ALLY_ROUTE, listOf(optional(GUIDE_ID))) { entry ->
                val backLabel = remember { navigation.backFromExercise(entry) }
                val viewModel = viewModel {
                    AllyViewModel(container.allyDeck, container.speaker, createSavedStateHandle(), Random.Default::nextLong)
                }
                ListeningWhileResumed(container.speaker)
                val state by viewModel.state.collectAsStateWithLifecycle()
                AllyScreen(
                    state = state,
                    actions = viewModel,
                    onBack = { navigation.popBackStack(ALLY_ROUTE, inclusive = true) },
                    guides = shelf.refs,
                    onOpenGuide = { openGuideFromExercise(entry, it) },
                    backLabel = backLabel,
                )
            }
            composable(GAPS_ROUTE, listOf(optional(GUIDE_ID))) { entry ->
                val backLabel = remember { navigation.backFromExercise(entry) }
                val viewModel = viewModel {
                    GapQuizViewModel(
                        container.gapQuizzes, container.grammarReviews, container.settings, container.speaker,
                        createSavedStateHandle(), Random.Default::nextLong,
                    )
                }
                ListeningWhileResumed(container.speaker)
                val state by viewModel.state.collectAsStateWithLifecycle()
                GapQuizScreen(
                    state = state,
                    actions = viewModel,
                    onBack = { navigation.popBackStack(GAPS_ROUTE, inclusive = true) },
                    guides = shelf.refs,
                    onOpenGuide = { openGuideFromExercise(entry, it) },
                    backLabel = backLabel,
                )
            }
            composable(DOMINO_ROUTE, listOf(optional(GUIDE_ID))) { entry ->
                val backLabel = remember { navigation.backFromExercise(entry) }
                val viewModel = viewModel {
                    DominoViewModel(
                        container.domino, container.library, container.speaker, createSavedStateHandle(), Random.Default::nextLong,
                    )
                }
                ListeningWhileResumed(container.speaker)
                val state by viewModel.state.collectAsStateWithLifecycle()
                val goBack: () -> Unit = { navigation.popBackStack(DOMINO_ROUTE, inclusive = true) }
                LaunchedEffect(state.step == DominoStep.Closed) {
                    if (state.step == DominoStep.Closed) goBack()
                }
                DominoScreen(
                    state = state,
                    actions = viewModel,
                    onBack = goBack,
                    guides = shelf.refs,
                    onOpenGuide = { openGuideFromExercise(entry, it) },
                    backLabel = backLabel,
                )
            }
            composable(SUDOKU_ROUTE) { entry ->
                val backLabel = remember { navigation.backFromExercise(entry) }
                val viewModel = viewModel {
                    VerbSudokuViewModel(
                        container.library, container.verbSudoku, container.sessions, container.speaker, container.starterDeck,
                        container.timeSignals, Clock.systemUTC(), ZoneId::systemDefault, createSavedStateHandle(),
                        container.storageScope, Random.Default::nextLong,
                    )
                }
                ListeningWhileResumed(container.speaker)
                LifecycleResumeEffect(viewModel) {
                    viewModel.resume()
                    onPauseOrDispose { viewModel.pause() }
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                LaunchedEffect(state.start) {
                    if (state.start == SniperStart.OPENED) {
                        viewModel.settle()
                        openPractice()
                    }
                }
                VerbSudokuScreen(
                    state = state,
                    actions = viewModel,
                    onBack = { navigation.popBackStack(SUDOKU_ROUTE, inclusive = true) },
                    onImport = openImport,
                    onResumeRound = openPractice,
                    backLabel = backLabel,
                )
            }
            composable(CROSSWORD_ROUTE) { entry ->
                val backLabel = remember { navigation.backFromExercise(entry) }
                val viewModel = viewModel {
                    CrosswordViewModel(
                        container.library, container.progress, container.crossword, container.sessions, container.starterDeck,
                        container.timeSignals, Clock.systemUTC(), ZoneId::systemDefault, createSavedStateHandle(),
                        container.storageScope, Random.Default::nextLong,
                    )
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                LaunchedEffect(state.start) {
                    if (state.start == SniperStart.OPENED) {
                        viewModel.settle()
                        openPractice()
                    }
                }
                CrosswordScreen(
                    state = state,
                    actions = viewModel,
                    onBack = { navigation.popBackStack(CROSSWORD_ROUTE, inclusive = true) },
                    onImport = openImport,
                    onResumeRound = openPractice,
                    backLabel = backLabel,
                )
            }
            composable(QUIZ_ROUTE) {
                val viewModel = viewModel {
                    QuizPlayViewModel(
                        container.sessions, container.reviews, container.library, container.settings, container.progress,
                        container.grammar, container.quizDrafts, container.speaker,
                    )
                }
                ListeningWhileResumed(container.speaker)
                val state by viewModel.state.collectAsStateWithLifecycle()
                val goBack: () -> Unit = { navigation.popBackStack(QUIZ_ROUTE, inclusive = true) }
                val isFromGuide = remember { navigation.previousBackStackEntry?.destination?.route == GRAMMAR_GUIDE_ROUTE }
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
                    onOpenForm = { navigation.navigate("$QUIZ_ROUTE/${it.path}") { launchSingleTop = true } },
                    backLabel = if (isFromGuide) R.string.guide_back else R.string.quiz_back,
                    guides = guidesIn(ROUND),
                )
            }
            composable(QUIZ_VERB_ROUTE, listOf(optional(FORM))) { entry ->
                VerbDestination(container, entry, entry.backToRound, guidesIn(ROUND), null) {
                    navigation.popBackStack(QUIZ_VERB_ROUTE, inclusive = true)
                }
            }
            composable(Section.GUIDE.route) {
                val viewModel = viewModel { GuideHubViewModel(container.guideProgress, createSavedStateHandle(), container.grammarReviews) }
                val state by viewModel.state.collectAsStateWithLifecycle()
                // Plain "back" would forget the query and the choices.
                BackHandler { openSection(Section.TODAY) }
                GuideHubScreen(
                    state = state,
                    actions = viewModel,
                    guides = shelf.guides,
                    failed = shelf.failed,
                    navigation = GuideHubNavigation(
                        onOpenGuide = { openGuide(Section.GUIDE.route, it, null) },
                        onOpenGuideSection = { guideId, sectionId -> openGuide(Section.GUIDE.route, guideId, sectionId) },
                        onOpenMap = { navigation.navigate("$TENSES_PATH?$TENSES_MAP=true") { launchSingleTop = true } },
                        onOpenTenses = { navigation.navigate("$TENSES_PATH?$TENSES_MAP=false") { launchSingleTop = true } },
                        onOpenTense = { navigation.navigate("$TENSES_PATH/${it.code}") { launchSingleTop = true } },
                        onOpenLibrary = { openSection(Section.LIBRARY) },
                        onRepeatGrammar = { navigation.navigate(GAPS_PATH) { launchSingleTop = true } },
                    ),
                )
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
                    onOpenVerb = { verbId, tense, formId ->
                        // An argument left out is null. IDs and codes hold only characters that need no escaping.
                        val found = listOfNotNull(tense?.let { "$TENSE=${it.code}" }, formId?.let { "$FORM=$it" })
                        val query = if (found.isEmpty()) "" else found.joinToString("&", prefix = "?")
                        navigation.navigate("${Section.LIBRARY.route}/$verbId$query") { launchSingleTop = true }
                    },
                )
            }
            composable(LIBRARY_VERB_ROUTE, listOf(optional(TENSE), optional(FORM))) { entry ->
                VerbDestination(container, entry, R.string.tenses_back_to_list, guidesIn(Section.LIBRARY.route), openPractice) {
                    navigation.popBackStack(LIBRARY_VERB_ROUTE, inclusive = true)
                }
            }
            composable(
                TENSES_ROUTE,
                listOf(navArgument(TENSES_MAP) {
                    type = NavType.BoolType
                    defaultValue = false
                }),
            ) { entry ->
                val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
                TenseGuidesScreen(
                    onOpen = { navigation.navigate("$TENSES_PATH/${it.code}") { launchSingleTop = true } },
                    onBack = { navigation.popBackStack(TENSES_ROUTE, inclusive = true) },
                    activeCategories = settings?.practiceSet?.categories.orEmpty(),
                    startsWithMap = entry.arguments?.getBoolean(TENSES_MAP) == true,
                    backLabel = R.string.guide_hub_back,
                )
            }
            composable(TENSE_GUIDE_ROUTE) { entry ->
                val isFromHub = remember { navigation.isAboveHub }
                TenseGuideDestination(
                    container, entry, if (isFromHub) R.string.guide_hub_back else R.string.guides_back, guidesIn(Section.GUIDE.route),
                    onOpenVerb = { verbId, shown ->
                        navigation.navigate("${Section.GUIDE.route}/verb/$verbId?$TENSE=${shown.code}") { launchSingleTop = true }
                    },
                    onBack = { navigation.popBackStack(TENSE_GUIDE_ROUTE, inclusive = true) },
                )
            }
            composable(GUIDE_VERB_ROUTE, listOf(optional(TENSE))) { entry ->
                VerbDestination(container, entry, R.string.guide_back, guidesIn(Section.GUIDE.route), openPractice) {
                    navigation.popBackStack(GUIDE_VERB_ROUTE, inclusive = true)
                }
            }
            composable(GRAMMAR_GUIDE_ROUTE, listOf(optional(SECTION))) { entry ->
                val base = entry.base
                val guideId = checkNotNull(entry.arguments?.getString(GUIDE_ID))
                val viewModel = viewModel {
                    GrammarViewModel(
                        guideId, isInRound = base == ROUND, container.grammar, container.library, container.sessions, container.speaker,
                        container.guideProgress, container.grammarReviews,
                    )
                }
                ListeningWhileResumed(container.speaker)
                val state by viewModel.state.collectAsStateWithLifecycle()
                val isFromHub = remember { navigation.isAboveHub }
                LaunchedEffect(state.opensQuiz) {
                    if (state.opensQuiz) {
                        viewModel.quizOpened()
                        openQuiz()
                    }
                }
                // Nothing is offered until it is known what has been read.
                val readIds by container.guideProgress.readIds.collectAsStateWithLifecycle(initialValue = null)
                val next = readIds?.let { GuideCatalog.nextUnreadInTopic(shelf.guides.orEmpty(), guideId, it) }
                GrammarGuideScreen(
                    state = state,
                    actions = viewModel,
                    navigation = GrammarNavigation(
                        onBack = { navigation.popBackStack(GRAMMAR_GUIDE_ROUTE, inclusive = true) },
                        onOpenVerb = { navigation.navigate("$base/grammar/verb/$it") { launchSingleTop = true } },
                        onOpenTense = { navigation.navigate("$base/grammar/tense/${it.code}") { launchSingleTop = true } },
                        onOpenGuide = { openGuide(base, it, null) },
                        onResumeQuiz = openQuiz,
                        onImport = openImport,
                        onOpenGaps = { navigation.navigate("$GAPS_PATH?$GUIDE_ID=$it") { launchSingleTop = true } },
                        onOpenAlly = { navigation.navigate("$ALLY_PATH?$GUIDE_ID=$it") { launchSingleTop = true } },
                        onOpenDomino = { navigation.navigate("$DOMINO_PATH?$GUIDE_ID=$it") { launchSingleTop = true } },
                    ),
                    titles = shelf.refs,
                    backLabel = if (isFromHub) R.string.guide_hub_back else R.string.grammar_back,
                    initialSectionId = entry.arguments?.getString(SECTION),
                    nextGuide = next?.let { GrammarGuideRef(it.id, it.titlePl) },
                )
            }
            composable(GRAMMAR_VERB_ROUTE, listOf(optional(TENSE))) { entry ->
                VerbDestination(container, entry, R.string.guide_back, guidesIn(entry.base), openPractice.takeIf { entry.base != ROUND }) {
                    navigation.popBackStack(GRAMMAR_VERB_ROUTE, inclusive = true)
                }
            }
            composable(GRAMMAR_TENSE_ROUTE) { entry ->
                TenseGuideDestination(
                    container, entry, R.string.guide_back, guidesIn(entry.base),
                    onOpenVerb = { verbId, shown ->
                        navigation.navigate("${entry.base}/grammar/verb/$verbId?$TENSE=${shown.code}") { launchSingleTop = true }
                    },
                    onBack = { navigation.popBackStack(GRAMMAR_TENSE_ROUTE, inclusive = true) },
                )
            }
            composable(Section.PROGRESS.route) {
                val viewModel = viewModel {
                    ProgressViewModel(
                        container.progress, container.sessions, container.settings, createSavedStateHandle(), container.guideProgress,
                    )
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
                LaunchedEffect(state.start.state) {
                    if (state.start.state == FocusStart.Opened) {
                        viewModel.settle()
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
                        onConfusions = { navigation.navigate(CONFUSION_ROUTE) { launchSingleTop = true } },
                        onSmart = { navigation.navigate(SMART_ROUTE) { launchSingleTop = true } },
                        onSort = viewModel::chooseSort,
                        onPractiseTense = viewModel::practiseTense,
                        onReplaceRound = viewModel::replaceOpenRound,
                        onSettled = viewModel::settle,
                    ),
                    guideLevels = remember(shelf) { shelf.guides.orEmpty().associate { it.id to it.level } },
                )
            }
            composable(SMART_ROUTE) {
                val viewModel = viewModel {
                    SmartPracticeViewModel(container.progress, container.library, container.sessions, container.settings)
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                LaunchedEffect(state.start.state) {
                    if (state.start.state == FocusStart.Opened) {
                        viewModel.settle()
                        openPractice()
                    }
                }
                SmartPracticeScreen(
                    state = state,
                    actions = SmartPracticeActions(
                        onPractise = viewModel::practise,
                        onReplaceRound = viewModel::replaceOpenRound,
                        onSettled = viewModel::settle,
                        onBack = { navigation.popBackStack(SMART_ROUTE, inclusive = true) },
                    ),
                )
            }
            composable(PROGRESS_VERB_ROUTE, listOf(optional(TENSE), optional(FORM))) { entry ->
                VerbDestination(container, entry, R.string.progress_back, guidesIn(Section.PROGRESS.route), openPractice) {
                    navigation.popBackStack(PROGRESS_VERB_ROUTE, inclusive = true)
                }
            }
            composable(CONFUSION_ROUTE) {
                val viewModel = viewModel { ConfusionViewModel(container.progress, container.sessions, createSavedStateHandle()) }
                val state by viewModel.state.collectAsStateWithLifecycle()
                LaunchedEffect(state.start) {
                    if (state.start == SniperStart.OPENED) {
                        viewModel.settle()
                        openPractice()
                    }
                }
                ConfusionScreen(
                    state = state,
                    actions = ConfusionActions(
                        onPeriod = viewModel::choosePeriod,
                        onPractise = viewModel::practise,
                        onResume = openPractice,
                        onSettled = viewModel::settle,
                        onBack = { navigation.popBackStack(CONFUSION_ROUTE, inclusive = true) },
                    ),
                    guides = guidesIn(Section.PROGRESS.route),
                )
            }
            composable(PRACTICE_ROUTE) {
                val viewModel = viewModel {
                    PracticeViewModel(
                        container.sessions, container.reviews, container.library, container.settings, container.progress,
                        container.drafts, container.speaker, container.speechInput,
                    )
                }
                ListeningWhileResumed(container.speaker)
                SpeakingWhileResumed(container.speechInput, onPause = viewModel::stopMicrophone)
                val state by viewModel.state.collectAsStateWithLifecycle()
                // A round returns to the verb, the confusions, the progress, the sudoku or the crossword it was started from, every other one to "Dzisiaj".
                val isFromVerb = remember { navigation.previousBackStackEntry?.arguments?.getString(VERB_ID) != null }
                val isFromConfusions = remember { navigation.previousBackStackEntry?.destination?.route == CONFUSION_ROUTE }
                val isFromProgress = remember { navigation.previousBackStackEntry?.destination?.route == Section.PROGRESS.route }
                val isFromSudoku = remember { navigation.previousBackStackEntry?.destination?.route == SUDOKU_ROUTE }
                val isFromCrossword = remember { navigation.previousBackStackEntry?.destination?.route == CROSSWORD_ROUTE }
                val isFromSmart = remember { navigation.previousBackStackEntry?.destination?.route == SMART_ROUTE }
                // Names the target, so a double tap cannot leave the app without any screen.
                val leave: () -> Unit = {
                    if (isFromVerb || isFromConfusions || isFromProgress || isFromSmart || isFromSudoku || isFromCrossword) {
                        navigation.popBackStack(PRACTICE_ROUTE, inclusive = true)
                    } else {
                        navigation.popBackStack(HOME_ROUTE, inclusive = false)
                    }
                }
                LaunchedEffect(state.step == PracticeStep.Closed) {
                    if (state.step == PracticeStep.Closed) leave()
                }
                PracticeScreen(
                    state = state,
                    actions = viewModel,
                    onBack = leave,
                    backLabel = when {
                        isFromVerb -> R.string.focus_back
                        isFromConfusions -> R.string.confusion_back
                        isFromSmart -> R.string.smart_back
                        isFromSudoku -> R.string.sudoku_back
                        isFromCrossword -> R.string.crossword_back
                        isFromProgress -> R.string.progress_back
                        else -> R.string.practice_back
                    },
                    onAllTenses = { verbId, tense ->
                        navigation.navigate("$PRACTICE_ROUTE/$verbId/${tense.code}") { launchSingleTop = true }
                    },
                    onOpenForm = { navigation.navigate("$PRACTICE_ROUTE/${it.path}") { launchSingleTop = true } },
                    guides = guidesIn(ROUND),
                    withMicrophone = rememberMicrophonePermission(),
                )
            }
            composable(PRACTICE_VERB_ROUTE, listOf(optional(FORM))) { entry ->
                VerbDestination(container, entry, entry.backToRound, guidesIn(ROUND), null) {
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
                val viewModel = viewModel {
                    PracticeSetViewModel(container.library, container.settings, container.sessions, container.savedSets)
                }
                // Decide which ways of answering are offered, also after a voice or a language has been installed meanwhile.
                ListeningWhileResumed(container.speaker)
                SpeakingWhileResumed(container.speechInput, onPause = {})
                val canListen by container.speaker.isAvailable.collectAsStateWithLifecycle()
                val speechSupport by container.speechInput.support.collectAsStateWithLifecycle()
                val state by viewModel.state.collectAsStateWithLifecycle()
                // Back to the section it was opened from. The name keeps a double tap from closing that one too.
                val isFromQuizzes = remember { navigation.previousBackStackEntry?.destination?.route == Section.QUIZZES.route }
                PracticeSetScreen(
                    state = state,
                    actions = viewModel,
                    onBack = { navigation.popBackStack(SET_ROUTE, inclusive = true) },
                    backLabel = if (isFromQuizzes) R.string.quiz_back else R.string.practice_back,
                    isFromQuizzes = isFromQuizzes,
                    canListen = canListen,
                    speechSupport = speechSupport,
                    onOpenPractice = {
                        navigation.navigate(PRACTICE_ROUTE) {
                            popUpTo(SET_ROUTE) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(UNDO_ROUTE) {
                val viewModel = viewModel { UndoViewModel(container.changeHistory) }
                val state by viewModel.state.collectAsStateWithLifecycle()
                UndoScreen(state, viewModel, onBack = { navigation.popBackStack(UNDO_ROUTE, inclusive = true) })
            }
        }
    }
}

/** Every exercise finds the [guides] for its cheat sheet without passing them on. */
@Composable
private fun WithSectionsAndGuides(
    section: Section?,
    onSelect: (Section) -> Unit,
    guides: List<GrammarGuide>,
    screen: @Composable (Modifier) -> Unit,
) = CompositionLocalProvider(LocalCheatSheetGuides provides guides) { WithSections(section, onSelect, screen) }

/** What is known about the guides, for all screens. No [guides] means that they are still being read, or have [failed]. */
private class GuideShelf(val guides: List<GrammarGuide>? = null, val failed: Boolean = false) {
    val refs: List<GrammarGuideRef> = guides.orEmpty().map { GrammarGuideRef(it.id, it.titlePl) }
    val links = GrammarLinks(guides.orEmpty())
}

private val NavBackStackEntry.courseStep: CourseStep get() = checkNotNull(CourseCatalog.step(arguments?.getString(STEP_ID)))

private val NavBackStackEntry.base: String get() = checkNotNull(arguments?.getString(BASE))

/** Only the card in a guide names one in the route of an exercise. */
private val NavBackStackEntry.isFromGuide: Boolean get() = arguments?.getString(GUIDE_ID) != null

/** The current screen was opened from "Dzisiaj" itself. */
private val NavController.isAboveHome: Boolean get() = previousBackStackEntry?.destination?.route == HOME_ROUTE

/** The current screen was opened from "Poradnik" itself. */
private val NavController.isAboveHub: Boolean get() = previousBackStackEntry?.destination?.route == Section.GUIDE.route

/** Ask only while the [exercise] is the current screen. */
private fun NavController.backFromExercise(exercise: NavBackStackEntry): Int = when {
    exercise.isFromGuide -> R.string.guide_back
    isAboveHome -> R.string.practice_back
    isAboveHub -> R.string.guide_hub_back
    else -> R.string.quiz_back
}

private val GrammarExercise.path: String
    get() = when (this) {
        GrammarExercise.GAPS -> GAPS_PATH
        GrammarExercise.DOMINO -> DOMINO_PATH
        GrammarExercise.ALLY -> ALLY_PATH
        GrammarExercise.SUDOKU -> SUDOKU_ROUTE
        GrammarExercise.CROSSWORD -> CROSSWORD_ROUTE
    }

/** Within a round only the summary names the form, and the book only its tense. */
private val NavBackStackEntry.backToRound: Int
    get() = if (arguments?.getString(FORM) == null) R.string.tenses_back_to_book else R.string.summary_back

/** Within the route of a round. */
private val FormSlot.path: String get() = "$verbId/${category.code}?$FORM=$formId"

/** A verb or a guide opened inside a section still belongs to it. */
private fun sectionOf(entry: NavBackStackEntry?): Section? = when (val route = entry?.destination?.route) {
    LIBRARY_VERB_ROUTE -> Section.LIBRARY
    TENSES_ROUTE, TENSE_GUIDE_ROUTE, GUIDE_VERB_ROUTE -> Section.GUIDE
    in GRAMMAR_ROUTES -> Section.entries.find { it.route == entry?.base }
    COURSE_PATH_ROUTE -> Section.TODAY
    SMART_ROUTE, PROGRESS_VERB_ROUTE, CONFUSION_ROUTE -> Section.PROGRESS
    else -> Section.entries.find { it.route == route }
}

private fun optional(name: String) = navArgument(name) {
    type = NavType.StringType
    nullable = true
    defaultValue = null
}

/** It never touches a round, so nothing done here counts as help. */
@Composable
private fun VerbDestination(
    container: AppContainer,
    entry: NavBackStackEntry,
    @StringRes backLabel: Int,
    guides: GuideLinks,
    /** Null inside a round, which another one would have to replace. */
    onPractise: (() -> Unit)?,
    onBack: () -> Unit,
) {
    val verbId = checkNotNull(entry.arguments?.getString(VERB_ID))
    val tense = entry.arguments?.getString(TENSE)?.let(VerbCategory::fromCode)
    val formId = entry.arguments?.getString(FORM)
    val viewModel = viewModel {
        VerbViewModel(verbId, tense, container.library, container.speaker, createSavedStateHandle(), formId)
    }
    ListeningWhileResumed(container.speaker)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focusModel = viewModel { VerbFocusViewModel(verbId, container.progress, container.sessions, container.settings) }
    val focus by focusModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(focus.start) {
        if (focus.start == FocusStart.Opened) {
            focusModel.settle()
            onPractise?.invoke()
        }
    }
    val listsModel = viewModel { VerbListsViewModel(verbId, container.savedSets) }
    val lists by listsModel.state.collectAsStateWithLifecycle()
    VerbScreen(
        state, viewModel, backLabel, onBack,
        guides = guides,
        focus = VerbFocus(focus, onPractise?.let { focusModel::practise }, focusModel::settle),
        lists = VerbLists(lists, listsModel::setInList, listsModel::create),
    )
}

@Composable
private fun TenseGuideDestination(
    container: AppContainer,
    entry: NavBackStackEntry,
    @StringRes backLabel: Int,
    guides: GuideLinks,
    onOpenVerb: (verbId: String, tense: VerbCategory) -> Unit,
    onBack: () -> Unit,
) {
    val tense = checkNotNull(entry.arguments?.getString(TENSE)?.let(VerbCategory::fromCode))
    val viewModel = viewModel { TenseGuideViewModel(tense, container.library, container.speaker) }
    ListeningWhileResumed(container.speaker)
    val state by viewModel.state.collectAsStateWithLifecycle()
    TenseGuideScreen(state, viewModel, onOpenVerb, onBack, backLabel, guides)
}
