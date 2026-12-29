package io.github.maershal.spanigation

import android.content.Context
import android.os.Build
import androidx.datastore.preferences.preferencesDataStoreFile
import io.github.maershal.spanigation.data.ally.AssetAllyRepository
import io.github.maershal.spanigation.data.backup.AndroidBackupDocuments
import io.github.maershal.spanigation.data.backup.DatabaseFiles
import io.github.maershal.spanigation.data.backup.PendingRestore
import io.github.maershal.spanigation.data.backup.RoomPersonalBackup
import io.github.maershal.spanigation.data.backup.RoomPersonalRestore
import io.github.maershal.spanigation.data.content.AndroidPackFiles
import io.github.maershal.spanigation.data.content.JsonContentPackReader
import io.github.maershal.spanigation.data.course.RoomCoursePool
import io.github.maershal.spanigation.data.course.RoomCourseProgressRepository
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.data.domino.AssetDominoRepository
import io.github.maershal.spanigation.data.exercises.DataStoreCrosswordRepository
import io.github.maershal.spanigation.data.exercises.DataStoreVerbSudokuRepository
import io.github.maershal.spanigation.data.exercises.FOLDER
import io.github.maershal.spanigation.data.gapquiz.AssetGapQuizRepository
import io.github.maershal.spanigation.data.gapquiz.RoomGrammarReviewRepository
import io.github.maershal.spanigation.data.grammar.AssetGrammarRepository
import io.github.maershal.spanigation.data.grammar.DataStoreGuideProgressRepository
import io.github.maershal.spanigation.data.learning.RoomProgressRepository
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.data.learning.rebuildOldStates
import io.github.maershal.spanigation.data.library.RoomChangeHistory
import io.github.maershal.spanigation.data.library.RoomLibraryRepository
import io.github.maershal.spanigation.data.library.RoomPackImport
import io.github.maershal.spanigation.data.library.RoomSavedSetsRepository
import io.github.maershal.spanigation.data.library.StarterDeckLoader
import io.github.maershal.spanigation.data.readBuildAppInfo
import io.github.maershal.spanigation.data.reminder.AndroidReminderAlarm
import io.github.maershal.spanigation.data.settings.DataStoreSettingsRepository
import io.github.maershal.spanigation.data.speech.AndroidRecognitionEngine
import io.github.maershal.spanigation.data.speech.AndroidSpeechEngine
import io.github.maershal.spanigation.data.speech.OfflineSpeaker
import io.github.maershal.spanigation.data.speech.OnDeviceSpeechInput
import io.github.maershal.spanigation.data.story.AssetStoryRepository
import io.github.maershal.spanigation.data.timeChanges
import io.github.maershal.spanigation.domain.AppInfo
import io.github.maershal.spanigation.domain.ally.AllyRepository
import io.github.maershal.spanigation.domain.backup.PersonalBackup
import io.github.maershal.spanigation.domain.backup.PersonalRestore
import io.github.maershal.spanigation.domain.backup.StartupRestoreState
import io.github.maershal.spanigation.domain.content.ContentPackReader
import io.github.maershal.spanigation.domain.course.CoursePool
import io.github.maershal.spanigation.domain.course.CourseProgressRepository
import io.github.maershal.spanigation.domain.domino.DominoRepository
import io.github.maershal.spanigation.domain.exercises.CrosswordRepository
import io.github.maershal.spanigation.domain.exercises.DailyGrammarPick
import io.github.maershal.spanigation.domain.exercises.GrammarExercise
import io.github.maershal.spanigation.domain.exercises.VerbSudokuRepository
import io.github.maershal.spanigation.domain.gapquiz.GapQuizRepository
import io.github.maershal.spanigation.domain.gapquiz.GrammarReviewRepository
import io.github.maershal.spanigation.domain.grammar.GrammarRepository
import io.github.maershal.spanigation.domain.grammar.GuideProgressRepository
import io.github.maershal.spanigation.domain.learning.DraftKeeper
import io.github.maershal.spanigation.domain.learning.ProgressRepository
import io.github.maershal.spanigation.domain.learning.ReviewRepository
import io.github.maershal.spanigation.domain.learning.SessionRepository
import io.github.maershal.spanigation.domain.library.APPROVED_LIBRARY
import io.github.maershal.spanigation.domain.library.BundledPacks
import io.github.maershal.spanigation.domain.library.ChangeHistory
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.PackFiles
import io.github.maershal.spanigation.domain.library.PackImport
import io.github.maershal.spanigation.domain.library.SavedSetsRepository
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.library.starterDeckTrust
import io.github.maershal.spanigation.domain.reminder.DailyReminder
import io.github.maershal.spanigation.domain.reminder.ReminderAlarm
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.domain.speech.NoSpeechInput
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.domain.speech.SpeechInput
import io.github.maershal.spanigation.domain.story.StoryRepository
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch

/** The single place where dependencies are created and wired by hand. Create it once per process. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    init {
        DatabaseFiles(appContext, SpanigationDatabase.FILE_NAME).completeSwap()
    }

    private val database = SpanigationDatabase.open(appContext)
    private val packReader: ContentPackReader = JsonContentPackReader()
    private val starterDeckState = MutableStateFlow<StarterDeckState>(StarterDeckState.Preparing)

    /** For work, mostly writes, that must finish even when the screen that asked for them is gone. */
    val storageScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val resumes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    val appInfo: AppInfo = readBuildAppInfo()
    val library: LibraryRepository = RoomLibraryRepository(database, Clock.systemUTC())
    val savedSets: SavedSetsRepository = RoomSavedSetsRepository(database.savedSetsDao(), Clock.systemUTC())
    val grammar: GrammarRepository = AssetGrammarRepository(
        list = { appContext.assets.list(AssetGrammarRepository.FOLDER).orEmpty().toList() },
        open = { appContext.assets.open("${AssetGrammarRepository.FOLDER}/$it") },
    )
    val allyDeck: AllyRepository = AssetAllyRepository { appContext.assets.open("$FOLDER/${AssetAllyRepository.FILE_NAME}") }
    val domino: DominoRepository = AssetDominoRepository { appContext.assets.open("$FOLDER/${AssetDominoRepository.FILE_NAME}") }
    val gapQuizzes: GapQuizRepository = AssetGapQuizRepository { appContext.assets.open("$FOLDER/$it") }
    val stories: StoryRepository = AssetStoryRepository(
        list = { appContext.assets.list(AssetStoryRepository.FOLDER).orEmpty().toList() },
        open = { appContext.assets.open("${AssetStoryRepository.FOLDER}/$it") },
    )
    val packFiles: PackFiles = AndroidPackFiles(appContext.contentResolver, packReader)
    val packImport: PackImport = RoomPackImport(database, library, packReader, Clock.systemUTC())
    val changeHistory: ChangeHistory = RoomChangeHistory(database, Clock.systemUTC())
    val reviews: ReviewRepository = RoomReviewRepository(database, Clock.systemUTC(), ZoneId::systemDefault)

    // A broadcast can be late or missed in the background, so returning to the app checks the date again.
    internal val timeSignals = merge(resumes, appContext.timeChanges())
    val sessions: SessionRepository = RoomSessionRepository(
        database, library, Clock.systemUTC(), ZoneId::systemDefault, timeSignals, newSeed = Random.Default::nextLong,
    )
    val progress: ProgressRepository =
        RoomProgressRepository(database, Clock.systemUTC(), ZoneId::systemDefault, timeSignals)
    val grammarReviews: GrammarReviewRepository =
        RoomGrammarReviewRepository(database, gapQuizzes, Clock.systemUTC(), ZoneId::systemDefault, timeSignals)
    val drafts = DraftKeeper(sessions::saveDraft, storageScope)

    /** Separate, because an open quiz, a step of the path and a practice round may all have a text on its way. */
    val quizDrafts = DraftKeeper(sessions::saveDraft, storageScope)
    val courseDrafts = DraftKeeper(sessions::saveDraft, storageScope)
    val coursePool: CoursePool = RoomCoursePool(database, library, storageScope)
    val courseProgress: CourseProgressRepository = RoomCourseProgressRepository(database, sessions, Clock.systemUTC())
    private val dataStoreSettings = DataStoreSettingsRepository(
        DataStoreSettingsRepository.createStore(storageScope) { appContext.preferencesDataStoreFile("settings") },
    )
    val settings: SettingsRepository = dataStoreSettings

    /** A file of its own, because the one with settings holds only the few types that they need. */
    private val dataStoreGuideProgress = DataStoreGuideProgressRepository(
        DataStoreSettingsRepository.createStore(storageScope) { appContext.preferencesDataStoreFile("guide_progress") },
    )
    val guideProgress: GuideProgressRepository = dataStoreGuideProgress

    /** Also a file of its own, which the private backup deliberately leaves out. */
    val verbSudoku: VerbSudokuRepository = DataStoreVerbSudokuRepository(
        DataStoreSettingsRepository.createStore(storageScope) { appContext.preferencesDataStoreFile("verb_sudoku") },
    )

    /** Left out of the private backup too. */
    val crossword: CrosswordRepository = DataStoreCrosswordRepository(
        DataStoreSettingsRepository.createStore(storageScope) { appContext.preferencesDataStoreFile("verb_crossword") },
    )

    /** Questions of the guides chosen for repetitions that wait today. Nothing waits when they cannot be read. */
    val waitingGrammar: Flow<Int> = grammarReviews.overview.map { it.waiting }.catch { emit(0) }.distinctUntilChanged()

    /** The short exercise that "Dzisiaj" proposes. */
    val dailyGrammar: Flow<GrammarExercise> = DailyGrammarPick.of(
        timeSignals.onStart { emit(Unit) }.map { LocalDate.now().toEpochDay() }, verbSudoku.progress, crossword.daily,
        waitingGrammar.map { it > 0 },
    )
    private val roomBackup = RoomPersonalBackup(
        database, dataStoreSettings, dataStoreGuideProgress, listOf(drafts, quizDrafts, courseDrafts),
        AndroidBackupDocuments(appContext.contentResolver), appContext.cacheDir.resolve("backup"),
        appInfo, Clock.systemUTC(), ZoneId::systemDefault,
    )
    val backup: PersonalBackup = roomBackup
    private val pendingRestore = PendingRestore(
        database.restoreDao(), dataStoreSettings, dataStoreGuideProgress, prepareStates = database::rebuildOldStates,
    )

    /**
     * Until it is [StartupRestoreState.READY], the preferences may not belong to what is in the database, and the days of
     * repetitions may still come from an older schedule.
     */
    val restoreState: StateFlow<StartupRestoreState> = pendingRestore.state
    private val roomRestore = RoomPersonalRestore(
        appContext, database, SpanigationDatabase.FILE_NAME, dataStoreSettings, dataStoreGuideProgress,
        listOf(drafts, quizDrafts, courseDrafts), pendingRestore, AndroidBackupDocuments(appContext.contentResolver), appContext.cacheDir.resolve("backup"),
        appInfo.isTrialBuild, Clock.systemUTC(), storageScope,
    )
    val restore: PersonalRestore = roomRestore
    val reminderAlarm: ReminderAlarm = AndroidReminderAlarm(appContext, Clock.systemUTC(), ZoneId::systemDefault)

    @Volatile
    private var isInFront = false
    val reminder = DailyReminder(settings.settings, progress.answersToday, reminderAlarm, isInUse = { isInFront })
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val speaker: Speaker = OfflineSpeaker(
        main = mainScope,
        background = Dispatchers.IO.limitedParallelism(1),
        connect = { events -> AndroidSpeechEngine(appContext, events) },
    )
    val speechInput: SpeechInput = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        OnDeviceSpeechInput { events -> AndroidRecognitionEngine.connect(appContext, events) }
    } else {
        NoSpeechInput
    }
    private val starterDeckLoader = StarterDeckLoader(
        database, packReader, Clock.systemUTC(),
        trustOf = { starterDeckTrust(it, appInfo.isTrialBuild) },
        openDeck = { appContext.assets.open(StarterDeckLoader.ASSET_PATH) },
        library = APPROVED_LIBRARY,
        openPack = { appContext.assets.open(StarterDeckLoader.assetPath(it)) },
    )
    val starterDeck: StateFlow<StarterDeckState> = starterDeckState

    /** Approved packs of the app that the library lacks. Only the importer may store them, after the user agrees. */
    val bundledPacks: BundledPacks = starterDeckLoader

    /** Call it whenever the app returns to the front. */
    fun onResume() {
        isInFront = true
        reminderAlarm.hide()
        resumes.tryEmit(Unit)
        // Here and not in init, which also runs when a reminder wakes the process in the background.
        speechInput.warmUp()
    }

    fun onPause() {
        isInFront = false
        // Also ends a check that has not been answered yet. Known support stays.
        speechInput.release()
    }

    /** Waits for the first answer, [StartupRestoreState.READY] or [StartupRestoreState.FAILED]. */
    suspend fun awaitStartupRestore(): StartupRestoreState = restoreState.first { it != StartupRestoreState.CHECKING }

    fun retryRestore() {
        storageScope.launch { pendingRestore.finish() }
    }

    init {
        storageScope.launch { pendingRestore.finish() }
        // For every screen that reads aloud, not only for the one where the speed is chosen.
        mainScope.launch { settings.settings.map { it.speechRate }.distinctUntilChanged().collect(speaker::setRate) }
        storageScope.launch {
            restoreState.first { it == StartupRestoreState.READY }
            // Also plans again when a restore changes the reminder.
            reminder.keepPlanned()
        }
        storageScope.launch { roomBackup.deleteOld() }
        storageScope.launch { roomRestore.deleteOld() }
        storageScope.launch {
            restoreState.first { it == StartupRestoreState.READY }
            starterDeckState.value = starterDeckLoader.load()
            starterDeckLoader.lookForUpdates()
        }
    }
}
