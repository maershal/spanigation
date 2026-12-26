package io.github.maershal.spanigation.ui.sudoku

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.domain.exercises.DailySudokuProgress
import io.github.maershal.spanigation.domain.exercises.SUDOKU_TENSES
import io.github.maershal.spanigation.domain.exercises.SudokuBoard
import io.github.maershal.spanigation.domain.exercises.SudokuDifficulty
import io.github.maershal.spanigation.domain.exercises.SudokuEntry
import io.github.maershal.spanigation.domain.exercises.SudokuGame
import io.github.maershal.spanigation.domain.exercises.SudokuGenerator
import io.github.maershal.spanigation.domain.exercises.SudokuMark
import io.github.maershal.spanigation.domain.exercises.SudokuMistake
import io.github.maershal.spanigation.domain.exercises.SudokuMode
import io.github.maershal.spanigation.domain.exercises.SudokuOptions
import io.github.maershal.spanigation.domain.exercises.VerbSudokuRepository
import io.github.maershal.spanigation.domain.learning.SessionRepository
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.ExplainedAnswer
import io.github.maershal.spanigation.domain.library.FormChange
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.library.VerbEntry
import io.github.maershal.spanigation.domain.library.explains
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.ui.confusion.SniperStart
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The board of the day and one of the player's own, each with its own time. Nothing here becomes an attempt; only a round
 * started with [practise] is ordinary practice. Typed texts live only here and in [saved], never in the [repository].
 */
class VerbSudokuViewModel(
    private val library: LibraryRepository,
    private val repository: VerbSudokuRepository,
    private val sessions: SessionRepository,
    private val speaker: Speaker,
    private val starterDeck: StateFlow<StarterDeckState>,
    private val timeSignals: Flow<Unit>,
    private val clock: Clock,
    private val zone: () -> ZoneId,
    private val saved: SavedStateHandle,
    /** For writes that must finish even when the screen is gone. */
    private val storageScope: CoroutineScope,
    private val newSeed: () -> Long,
) : ViewModel(), VerbSudokuActions {
    private enum class Phase { LOADING, FAILED, READY }

    /** [day] is null for a board of the player's own. */
    private data class Play(
        val number: Int,
        val day: LocalDate?,
        val game: SudokuGame,
        val verbs: Map<String, VerbEntry>,
        val selected: CellPos? = null,
        val check: SudokuCheck? = null,
        val explanation: SudokuExplanation? = null,
    )

    private val screen = MutableStateFlow(VerbSudokuState())
    private var phase = Phase.LOADING
    private var tab = saved.enumOrNull<SudokuTab>(TAB) ?: SudokuTab.DAILY
    private var generator = SudokuGenerator(emptyList())
    private var daily: Play? = null
    private var custom: Play? = null
    private var options = saved.options(CHOICE) ?: SudokuOptions()
    private var isChoosing = false
    private var isTooSmall = false
    private var played = 0
    private var loading: Job? = null
    private var making: Job? = null
    private var ticking: Job? = null
    private var explaining: Job? = null
    private var isStarting = false

    @Volatile
    private var unsaved: DailySudokuProgress? = null
    private val writing = Mutex()

    val state: StateFlow<VerbSudokuState> = combine(screen, speaker.isAvailable) { shown, canListen -> shown.copy(canListen = canListen) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VerbSudokuState(tab))

    init {
        load()
    }

    private val current: Play? get() = if (tab == SudokuTab.DAILY) daily else custom.takeUnless { isChoosing }

    /** Goes on for as long as the screen exists: the day may end and the library may change. */
    private fun load() {
        loading?.cancel()
        phase = Phase.LOADING
        show()
        loading = viewModelScope.launch {
            try {
                // Until the first packs are stored, the library only seems to be empty.
                starterDeck.first { it != StarterDeckState.Preparing }
                val days = timeSignals.onStart { emit(Unit) }.map { clock.instant().atZone(zone()).toLocalDate() }.distinctUntilChanged()
                combine(library.changes, days) { _, day -> day }.collectLatest(::prepare)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                phase = Phase.FAILED
                show()
            }
        }
    }

    /** Keeps the open game unless it is another day or the content gives another board. */
    private suspend fun prepare(day: LocalDate) {
        val (made, board) = withContext(Dispatchers.Default) {
            val made = SudokuGenerator(library.sudokuColumns(SUDOKU_TENSES.toSet()))
            made to made.daily(day.toEpochDay())
        }
        val old = daily
        val next = when {
            board == null -> null
            old != null && old.day == day && old.game.board.id == board.id -> old
            else -> play(day, saved.game(DAILY, board) ?: repository.load()?.resume(day.toEpochDay(), board) ?: SudokuGame(board))
        }
        val restored = if (phase == Phase.LOADING && custom == null) restoreCustom(made) else null
        generator = made
        daily = next
        if (restored != null) custom = restored
        phase = Phase.READY
        show()
    }

    private suspend fun restoreCustom(made: SudokuGenerator): Play? {
        val seed = saved.get<Long>(SEED) ?: return null
        val options = saved.options(MADE) ?: return null
        val board = withContext(Dispatchers.Default) { made.create(options, seed) } ?: return null
        return saved.game(CUSTOM, board)?.let { play(null, it) }
    }

    private suspend fun play(day: LocalDate?, game: SudokuGame): Play {
        val verbs = game.board.columns.map { it.verbId }.distinct().mapNotNull { library.verbEntry(it) }.associateBy { it.verb.id }
        return Play(++played, day, game, verbs)
    }

    override fun openTab(tab: SudokuTab) {
        if (tab == this.tab) return
        keep(current)
        closeExplanation()
        this.tab = tab
        saved[TAB] = tab.name
        show()
    }

    override fun choose(options: SudokuOptions) {
        this.options = options
        saved.keepOptions(CHOICE, options)
        isTooSmall = false
        show()
    }

    override fun create() {
        if (making?.isActive == true || phase != Phase.READY) return
        val wanted = options.withTense()
        making = viewModelScope.launch {
            val seed = newSeed()
            val board = withContext(Dispatchers.Default) { generator.create(wanted, seed) }
            val made = try {
                board?.let { play(null, SudokuGame(it)) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                phase = Phase.FAILED
                show()
                return@launch
            }
            isTooSmall = made == null
            if (made != null) {
                closeExplanation()
                custom = made
                isChoosing = false
                saved[SEED] = seed
                saved.keepOptions(MADE, wanted)
                keep(custom)
            } else {
                isChoosing = true
            }
            show()
        }
    }

    override fun changeOptions() {
        keep(current)
        isChoosing = true
        show()
    }

    override fun returnToBoard() {
        isChoosing = false
        show()
    }

    override fun select(cell: CellPos) = update { it.copy(selected = cell) }

    override fun put(text: String, isLast: Boolean) {
        val cell = current?.selected ?: return
        change { it.put(cell, text) }
        if (isLast && current?.game?.hasEmptyCells == false) check("")
    }

    override fun check(pending: String) {
        val play = current?.takeUnless { it.game.isFinished } ?: return
        val cell = play.selected
        val isNew = pending.isNotBlank() && cell != null && pending.trim() != play.game.entries[cell]?.text
        val old = if (isNew) play.game.put(checkNotNull(cell), pending) else play.game
        val new = old.check(play.verbs.mapValues { it.value.forms })
        val graded = old.entries.filterValues { it.mark == SudokuMark.TYPED }.keys.map { new.entries.getValue(it).mark }
        val found = SudokuCheck(
            right = graded.count { it == SudokuMark.RIGHT },
            accents = graded.count { it == SudokuMark.ACCENT },
            wrong = graded.count { it == SudokuMark.WRONG },
            number = (play.check?.number ?: 0) + 1,
        )
        change { new }
        update { it.copy(check = found) }
    }

    override fun showRow(row: Int) = change { it.showRow(row) }

    override fun showColumn(column: Int) = change { it.showColumn(column) }

    override fun showLabel() {
        val cell = current?.selected ?: return
        change { if (it.isRowKnown(cell.row)) it.showColumn(cell.column) else it.showRow(cell.row) }
    }

    override fun showForm() {
        val cell = current?.selected ?: return
        change { it.showForm(cell) }
    }

    /** Explanations are read only now, one form at a time. A mistake is first shown as the right form, which costs time. */
    override fun explain() {
        val play = current ?: return
        val cell = play.selected ?: return
        val mark = play.game.entries[cell]?.mark
        if (!play.game.isSettled(cell) && mark != SudokuMark.ACCENT && mark != SudokuMark.WRONG) return
        change { it.showForm(cell) }
        val column = play.game.board.columns[cell.column]
        val form = play.game.board.form(cell)
        val plain = form.answers.map { ExplainedAnswer(it, null, null, emptyList()) }
        update { it.copy(explanation = SudokuExplanation(plain)) }
        explaining?.cancel()
        explaining = viewModelScope.launch {
            val explanation = try {
                val builds = library.builds(form.formId)
                val verb = play.verbs[column.verbId]?.verb
                val slot = FormSlot(column.verbId, column.category, play.game.board.rows[cell.row])
                val answers = form.answers.map { answer ->
                    val build = builds.find { verb != null && it.explains(answer, verb) }
                    ExplainedAnswer(answer, build, build?.let { FormChange.of(slot, it) }, emptyList())
                }
                SudokuExplanation(answers, ExplanationStep.READY)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                SudokuExplanation(plain, ExplanationStep.FAILED)
            }
            update { if (it.number == play.number && it.explanation != null) it.copy(explanation = explanation) else it }
        }
    }

    override fun closeExplanation() {
        explaining?.cancel()
        speaker.stop()
        update { it.copy(explanation = null) }
    }

    /** Reads only a form that is already explained on the screen. */
    override fun listen(text: String) {
        if (current?.explanation?.answers.orEmpty().any { it.answer == text }) speaker.toggle(text)
    }

    override fun newBoard() {
        if (tab == SudokuTab.CUSTOM) return create()
        if (custom?.game?.isFinished == true) isChoosing = true
        openTab(SudokuTab.CUSTOM)
    }

    /** Always typed, like the exercise itself. */
    override fun practise() {
        val ids = current?.game?.practiceIds.orEmpty()
        if (isStarting || ids.isEmpty()) return
        isStarting = true
        viewModelScope.launch {
            val start = try {
                when (sessions.startSniper(ids, AnswerMethod.TYPED)) {
                    is StartResult.Started -> SniperStart.OPENED
                    is StartResult.AlreadyOpen -> SniperStart.BLOCKED
                    is StartResult.NothingToAsk -> SniperStart.NOTHING
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                SniperStart.FAILED
            } finally {
                isStarting = false
            }
            screen.value = screen.value.copy(start = start)
        }
    }

    override fun settle() {
        screen.value = screen.value.copy(start = SniperStart.READY)
    }

    override fun save() = keep(daily)

    override fun retry() {
        if (phase == Phase.FAILED) load()
    }

    override fun resume() {
        if (ticking?.isActive == true) return
        ticking = viewModelScope.launch {
            while (true) {
                delay(1.seconds)
                val play = current?.takeUnless { it.game.isFinished } ?: continue
                replace(play.copy(game = play.game.tick()))
                screen.value = screen.value.copy(seconds = current?.game?.totalSeconds ?: 0)
            }
        }
    }

    override fun pause() {
        ticking?.cancel()
        keep(current)
    }

    override fun onCleared() = speaker.stop()

    private fun change(action: (SudokuGame) -> SudokuGame) {
        val play = current ?: return
        val game = action(play.game)
        if (game == play.game) return
        replace(play.copy(game = game))
        keep(current)
        show()
    }

    private fun update(action: (Play) -> Play) {
        replace(action(current ?: return))
        show()
    }

    private fun replace(play: Play) {
        if (play.day == null) custom = play else daily = play
    }

    private fun show() {
        val play = current
        val content = when (phase) {
            Phase.LOADING -> SudokuContent.Loading
            Phase.FAILED -> SudokuContent.Failed
            Phase.READY -> when {
                play != null -> play.run { boardOf(game, number, day, selected, check, explanation) }
                tab == SudokuTab.DAILY || daily == null -> SudokuContent.Unavailable
                else -> SudokuContent.Setup(
                    options.withTense(), generator.tenses(options.topOnly, options.columns), isTooSmall, canReturn = custom != null,
                )
            }
        }
        screen.value = screen.value.copy(tab = tab, content = content, seconds = play?.game?.totalSeconds ?: 0)
    }

    /** A tense that the chosen pool can fill. */
    private fun SudokuOptions.withTense(): SudokuOptions {
        val tenses = generator.tenses(topOnly, columns)
        return copy(tense = tense.takeIf { it in tenses } ?: tenses.firstOrNull())
    }

    /** Writes happen one after another and each takes the newest state, so an older one never wins. */
    private fun keep(play: Play?) {
        if (play == null) return
        saved.keepGame(if (play.day == null) CUSTOM else DAILY, play.game)
        val day = play.day ?: return
        unsaved = DailySudokuProgress.of(day.toEpochDay(), play.game)
        storageScope.launch {
            val failed = writing.withLock {
                val newest = unsaved ?: return@launch
                try {
                    repository.save(newest)
                    if (unsaved === newest) unsaved = null
                    false
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    true
                }
            }
            viewModelScope.launch { screen.value = screen.value.copy(saveFailed = failed) }
        }
    }

    private companion object {
        const val TAB = "sudokuTab"
        const val CHOICE = "sudokuChoice"
        const val MADE = "sudokuMade"
        const val SEED = "sudokuSeed"
        const val DAILY = "sudokuDaily"
        const val CUSTOM = "sudokuCustom"
    }
}

private inline fun <reified T : Enum<T>> SavedStateHandle.enumOrNull(key: String): T? =
    get<String>(key)?.let { name -> enumValues<T>().find { it.name == name } }

private fun SavedStateHandle.keepOptions(key: String, options: SudokuOptions) {
    this[key] = with(options) { arrayListOf(mode.name, "$columns", difficulty.name, "$topOnly", tense?.code.orEmpty()) }
}

private fun SavedStateHandle.options(key: String): SudokuOptions? = get<ArrayList<String>>(key)?.let { (mode, columns, difficulty, topOnly, tense) ->
    SudokuOptions(
        SudokuMode.valueOf(mode), columns.toInt(), SudokuDifficulty.valueOf(difficulty), topOnly.toBoolean(), VerbCategory.fromCode(tense),
    )
}

/** The whole game with its unchecked texts, for a process that the system ends in the background. */
private fun SavedStateHandle.keepGame(key: String, game: SudokuGame) {
    this[key] = game.board.id
    this["$key.cells"] = game.entries.keys.flatMap { listOf(it.row, it.column) }.toIntArray()
    this["$key.marks"] = ArrayList(game.entries.values.map { it.mark.name })
    this["$key.texts"] = ArrayList(game.entries.values.map { it.text })
    this["$key.rows"] = game.shownRows.toIntArray()
    this["$key.columns"] = game.shownColumns.toIntArray()
    this["$key.mistaken"] = ArrayList(game.mistakes.keys)
    this["$key.mistakes"] = ArrayList(game.mistakes.values.map { it.name })
    this["$key.time"] = intArrayOf(game.elapsedSeconds, game.penaltySeconds)
}

/** Null when nothing is kept for this very [board]. */
private fun SavedStateHandle.game(key: String, board: SudokuBoard): SudokuGame? {
    if (get<String>(key) != board.id) return null
    fun texts(part: String) = get<ArrayList<String>>("$key.$part").orEmpty()
    fun numbers(part: String) = get<IntArray>("$key.$part")?.toList().orEmpty()
    val entries = texts("marks").zip(texts("texts")) { mark, text -> SudokuEntry(SudokuMark.valueOf(mark), text) }
    val (elapsed, penalty) = numbers("time").ifEmpty { return null }
    return SudokuGame(
        board = board,
        entries = numbers("cells").chunked(2) { (row, column) -> CellPos(row, column) }.zip(entries).toMap(),
        shownRows = numbers("rows").toSet(),
        shownColumns = numbers("columns").toSet(),
        mistakes = texts("mistaken").zip(texts("mistakes").map(SudokuMistake::valueOf)).toMap(),
        elapsedSeconds = elapsed,
        penaltySeconds = penalty,
    )
}
