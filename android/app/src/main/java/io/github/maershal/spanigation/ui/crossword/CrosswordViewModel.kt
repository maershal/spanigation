package io.github.maershal.spanigation.ui.crossword

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.exercises.CROSSWORD_TENSES
import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.domain.exercises.CrosswordBoard
import io.github.maershal.spanigation.domain.exercises.CrosswordDirection
import io.github.maershal.spanigation.domain.exercises.CrosswordFill
import io.github.maershal.spanigation.domain.exercises.CrosswordForm
import io.github.maershal.spanigation.domain.exercises.CrosswordGame
import io.github.maershal.spanigation.domain.exercises.CrosswordGenerator
import io.github.maershal.spanigation.domain.exercises.CrosswordMark
import io.github.maershal.spanigation.domain.exercises.CrosswordMistake
import io.github.maershal.spanigation.domain.exercises.CrosswordPlace
import io.github.maershal.spanigation.domain.exercises.CrosswordPool
import io.github.maershal.spanigation.domain.exercises.CrosswordRepository
import io.github.maershal.spanigation.domain.exercises.CrosswordSlot
import io.github.maershal.spanigation.domain.exercises.DailyCrossword
import io.github.maershal.spanigation.domain.learning.ProgressRepository
import io.github.maershal.spanigation.domain.learning.SessionRepository
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.ui.confusion.SniperStart
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The board of the day and one of the player's own. Nothing here becomes an attempt; only a round started with [practise] is
 * ordinary practice. Wrong texts live only here and in [saved], never in the [repository].
 */
class CrosswordViewModel(
    private val library: LibraryRepository,
    private val progress: ProgressRepository,
    private val repository: CrosswordRepository,
    private val sessions: SessionRepository,
    private val starterDeck: StateFlow<StarterDeckState>,
    private val timeSignals: Flow<Unit>,
    private val clock: Clock,
    private val zone: () -> ZoneId,
    private val saved: SavedStateHandle,
    /** For writes that must finish even when the screen is gone. */
    private val storageScope: CoroutineScope,
    private val newSeed: () -> Long,
) : ViewModel(), CrosswordActions {
    private enum class Phase { LOADING, FAILED, READY }

    /** [day] is null for a board of the player's own. */
    private data class Play(
        val number: Int,
        val day: LocalDate?,
        val game: CrosswordGame,
        val selected: Int,
        val picks: Int = 0,
        val check: CrosswordCheck? = null,
    )

    private val screen = MutableStateFlow(
        CrosswordState(saved.get<String>(TAB)?.let { name -> CrosswordTab.entries.find { it.name == name } } ?: CrosswordTab.DAILY),
    )
    val state: StateFlow<CrosswordState> = screen.asStateFlow()

    private var phase = Phase.LOADING
    private var forms: List<CrosswordForm> = emptyList()
    private var daily: Play? = null
    private var custom: Play? = null
    private var played = 0
    private var loading: Job? = null
    private var isMaking = false
    private var isStarting = false

    @Volatile
    private var unsaved: DailyCrossword? = null
    private val writing = Mutex()

    private val tab: CrosswordTab get() = screen.value.tab
    private val current: Play? get() = if (tab == CrosswordTab.DAILY) daily else custom

    init {
        load()
    }

    /** Goes on for as long as the screen exists: the day may end and the library may change. */
    private fun load() {
        loading?.cancel()
        phase = Phase.LOADING
        show()
        loading = viewModelScope.launch {
            try {
                // Until the first packs are stored, the library only seems to be empty.
                starterDeck.first { it != StarterDeckState.Preparing }
                val days = timeSignals.onStart { emit(Unit) }.map { today() }.distinctUntilChanged()
                combine(library.changes, days) { _, day -> day }.collectLatest(::prepare)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                phase = Phase.FAILED
                show()
            }
        }
    }

    private fun today(): LocalDate = clock.instant().atZone(zone()).toLocalDate()

    /** The board of a day is laid once. It stays until the day ends or one of its forms is gone. */
    private suspend fun prepare(day: LocalDate) {
        val epochDay = day.toEpochDay()
        val read = library.crosswordForms(CROSSWORD_TENSES.toSet())
        val open = daily?.takeIf { it.day == day }?.relaid(read)
        val next = open
            ?: (saved.takeIf { it.get<Long>(DAY) == epochDay }?.game(DAILY, read) ?: repository.load()?.resume(epochDay, read))?.let { play(day, it) }
            ?: lay(read, epochDay, day)?.let { play(day, it) }
        val own = custom?.relaid(read) ?: if (phase == Phase.LOADING) saved.game(CUSTOM, read)?.let { play(null, it) } else null
        forms = read
        daily = next
        custom = own
        phase = Phase.READY
        if (open == null) keep(next)
        show()
        if (tab == CrosswordTab.CUSTOM && own == null) create()
    }

    /** The same game over the present content, or null when a form of it is gone or is spelled in another way now. */
    private fun Play.relaid(library: List<CrosswordForm>): Play? {
        val board = CrosswordBoard.restore(game.board.layout, library) ?: return null
        val isSame = board.entries.map { it.word } == game.board.entries.map { it.word }
        return if (isSame) copy(game = game.copy(board = board)) else null
    }

    private suspend fun lay(library: List<CrosswordForm>, seed: Long, day: LocalDate): CrosswordGame? {
        val weak = progress.weakForms(day)
        return withContext(Dispatchers.Default) {
            CrosswordGenerator.create(CrosswordPool.draw(library, weak, seed), seed)?.let { CrosswordGame(it) }
        }
    }

    private fun play(day: LocalDate?, game: CrosswordGame): Play {
        val first = game.board.entries.indices.firstOrNull { !game.isSolved(it) } ?: 0
        return Play(++played, day, game, first)
    }

    override fun openTab(tab: CrosswordTab) {
        if (tab == this.tab) return
        screen.value = screen.value.copy(tab = tab)
        saved[TAB] = tab.name
        show()
        if (tab == CrosswordTab.CUSTOM && custom == null) create()
    }

    private fun create() {
        if (isMaking || phase != Phase.READY) return
        isMaking = true
        show()
        viewModelScope.launch {
            try {
                custom = lay(forms, newSeed(), today())?.let { play(null, it) }
                keep(custom)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                phase = Phase.FAILED
            } finally {
                isMaking = false
            }
            show()
        }
    }

    override fun newBoard() {
        openTab(CrosswordTab.CUSTOM)
        create()
    }

    override fun select(word: Int) = update { it.copy(selected = word, picks = it.picks + 1) }

    override fun tap(cell: CellPos) {
        val play = current ?: return
        val words = play.game.board.byCell[cell] ?: return
        select(
            if (play.selected in words) {
                words.find { it != play.selected } ?: play.selected
            } else {
                words.find { !play.game.isSolved(it) } ?: words.first()
            },
        )
    }

    override fun put(text: String, isLast: Boolean): Boolean {
        val play = current ?: return false
        if (!play.game.fits(play.selected, text)) return false
        change { it.put(play.selected, text) }
        if (isLast && current?.game?.hasEmptyWords == false) check("")
        return true
    }

    override fun check(pending: String) {
        val play = current?.takeUnless { it.game.isFinished } ?: return
        val isNew = pending.isNotBlank() && play.game.put(play.selected, pending).fills[play.selected]?.text != play.game.fills[play.selected]?.text
        val old = if (isNew) play.game.put(play.selected, pending) else play.game
        val new = old.check()
        val graded = old.fills.filterValues { it.mark == CrosswordMark.TYPED }.keys.map { new.fills.getValue(it).mark }
        val found = CrosswordCheck(
            right = graded.count { it == CrosswordMark.RIGHT },
            accents = graded.count { it == CrosswordMark.ACCENT },
            wrong = graded.count { it == CrosswordMark.WRONG },
            number = (play.check?.number ?: 0) + 1,
        )
        change { new }
        update { it.copy(check = found) }
    }

    override fun showLetter() = change { it.showLetter(checkNotNull(current).selected) }

    override fun showForm() = change { it.showForm(checkNotNull(current).selected) }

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

    private fun change(action: (CrosswordGame) -> CrosswordGame) {
        val play = current ?: return
        replace(play.copy(game = action(play.game)))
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
            Phase.LOADING -> CrosswordContent.Loading
            Phase.FAILED -> CrosswordContent.Failed
            Phase.READY -> when {
                // The next board of one's own takes the place of the old one only once it is ready.
                play != null -> play.run { boardOf(game, number, day, selected, picks, check) }
                isMaking && tab == CrosswordTab.CUSTOM -> CrosswordContent.Loading
                else -> CrosswordContent.Unavailable
            }
        }
        screen.value = screen.value.copy(content = content)
    }

    /** Writes happen one after another and each takes the newest state, so an older one never wins. */
    private fun keep(play: Play?) {
        if (play == null) return
        saved.keepGame(if (play.day == null) CUSTOM else DAILY, play.game)
        val day = play.day?.toEpochDay() ?: return
        saved[DAY] = day
        unsaved = DailyCrossword.of(day, play.game)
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
        const val TAB = "crosswordTab"
        const val DAY = "crosswordDay"
        const val DAILY = "crosswordDaily"
        const val CUSTOM = "crosswordCustom"
    }
}

/** The whole game with its unchecked and wrong texts, for a process that the system ends in the background. */
private fun SavedStateHandle.keepGame(key: String, game: CrosswordGame) {
    val layout = game.board.layout
    this["$key.forms"] = ArrayList(layout.map { it.formId })
    this["$key.places"] = layout.flatMap { listOf(it.place.row, it.place.column, it.place.direction.ordinal) }.toIntArray()
    this["$key.words"] = game.fills.keys.toIntArray()
    this["$key.marks"] = ArrayList(game.fills.values.map { it.mark.name })
    this["$key.texts"] = ArrayList(game.fills.values.map { it.text })
    this["$key.shown"] = game.shownCells.flatMap { listOf(it.row, it.column) }.toIntArray()
    this["$key.mistaken"] = ArrayList(game.mistakes.keys)
    this["$key.mistakes"] = ArrayList(game.mistakes.values.map { it.name })
}

/** Null when nothing is kept, or when the content has changed so that it does not fit. */
private fun SavedStateHandle.game(key: String, library: List<CrosswordForm>): CrosswordGame? {
    fun texts(part: String) = get<ArrayList<String>>("$key.$part").orEmpty()
    fun numbers(part: String) = get<IntArray>("$key.$part")?.toList().orEmpty()
    val places = numbers("places").chunked(3) { (row, column, direction) -> CrosswordPlace(row, column, CrosswordDirection.entries[direction]) }
    val board = CrosswordBoard.restore(texts("forms").zip(places, ::CrosswordSlot).ifEmpty { return null }, library) ?: return null
    val fills = texts("marks").zip(texts("texts")) { mark, text -> CrosswordFill(CrosswordMark.valueOf(mark), text) }
    return CrosswordGame(
        board = board,
        fills = numbers("words").zip(fills).toMap().takeIf { kept -> kept.all { (word, fill) -> fill.text.length == board.entries[word].word.length } } ?: return null,
        shownCells = numbers("shown").chunked(2) { (row, column) -> CellPos(row, column) }.toSet(),
        mistakes = texts("mistaken").zip(texts("mistakes").map(CrosswordMistake::valueOf)).toMap(),
    )
}
