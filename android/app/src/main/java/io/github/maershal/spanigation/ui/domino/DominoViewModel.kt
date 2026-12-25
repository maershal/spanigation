package io.github.maershal.spanigation.ui.domino

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.domino.DominoCheck
import io.github.maershal.spanigation.domain.domino.DominoOutcome
import io.github.maershal.spanigation.domain.domino.DominoRepository
import io.github.maershal.spanigation.domain.domino.DominoRound
import io.github.maershal.spanigation.domain.domino.DominoTask
import io.github.maershal.spanigation.domain.domino.DominoTemplate
import io.github.maershal.spanigation.domain.domino.planDominoRound
import io.github.maershal.spanigation.domain.exercises.ExerciseGuideLinks
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.ui.GUIDE_ID
import io.github.maershal.spanigation.ui.practice.Mark
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One round after another. It lives only here and in [saved], so it never touches attempts, reviews or the daily goal. */
class DominoViewModel(
    private val repository: DominoRepository,
    private val library: LibraryRepository,
    private val speaker: Speaker,
    private val saved: SavedStateHandle,
    private val newSeed: () -> Long,
) : ViewModel(), DominoActions {
    private val content = MutableStateFlow(DominoState())
    private var isDraft = false
    private var round: DominoRound? = null

    /** The guide that the exercise was opened from. Only the first round is about it. */
    private var focusGuide: String? = saved[GUIDE_ID]
    private var openTile: Int? = null
    private var isTyping = saved[TYPING] ?: false
    private var notices = emptyList<DominoNotice>()
    private var noticeCount = 0
    private var stageShownAt = TimeSource.Monotonic.markNow()

    val state: StateFlow<DominoState> = combine(content, speaker.isAvailable) { content, canListen ->
        content.copy(canListen = canListen)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DominoState())

    init {
        load(saved[SEED])
    }

    override fun open(sentenceId: String, tile: Int) {
        val current = openRound(sentenceId) ?: return
        openTile = tile.takeIf { it != openTile && it in current.task.tiles.indices }
        show(current)
    }

    override fun setTyping(isTyping: Boolean) {
        this.isTyping = isTyping
        saved[TYPING] = isTyping
        round?.let(::show)
    }

    override fun put(sentenceId: String, tile: Int, word: String) {
        val old = openRound(sentenceId) ?: return
        val new = old.put(tile, word)
        if (new === old) return
        notices = emptyList()
        show(new)
    }

    override fun check(sentenceId: String) {
        val (new, check) = openRound(sentenceId)?.takeIf { isSettled() }?.check() ?: return
        settle(new, if (check is DominoCheck.NeedsWork) new.noticesAbout(check) else emptyList())
    }

    override fun hint(sentenceId: String) {
        val old = openRound(sentenceId) ?: return
        val (new, tile) = old.hint() ?: return settle(old, listOf(DominoNotice.NothingToHint))
        settle(new, listOf(DominoNotice.LookAt(new.wordOn(tile))))
    }

    override fun showAll(sentenceId: String) {
        val old = openRound(sentenceId)?.takeIf { isSettled() } ?: return
        settle(old.showAll(), emptyList())
    }

    override fun next(sentenceId: String) {
        val old = round?.takeIf { it.task.id == sentenceId && it.outcome != null && isSettled() } ?: return
        if (!old.isLast) settle(old.next(), emptyList())
    }

    /** Reads only the solution on the screen: a late tap may still carry the text of an earlier sentence. */
    override fun listen(text: String) {
        val current = round?.takeIf { it.outcome != null } ?: return
        if (text == current.task.targetEs) speaker.toggle(text)
    }

    override fun newRound() {
        val old = round
        if (old == null || !old.isLast || old.outcome == null || !isSettled()) return
        focusGuide = null
        saved[ROUND_GUIDE] = null
        saved[GUIDE_ID] = null
        load(null)
    }

    override fun finish() {
        if (!isSettled()) return
        speaker.stop()
        content.value = content.value.copy(step = DominoStep.Closed)
    }

    override fun retry() {
        if (content.value.step == DominoStep.Failed) load(saved[SEED])
    }

    override fun onCleared() = speaker.stop()

    /** With a [keptSeed] the kept round comes back, unless the sentences or the library have changed since. */
    private fun load(keptSeed: Long?) {
        speaker.stop()
        round = null
        openTile = null
        notices = emptyList()
        content.value = DominoState()
        viewModelScope.launch {
            try {
                val set = repository.sentences()
                isDraft = set.trust != ContentTrust.APPROVED
                val restored = keptSeed?.let { restore(draw(set.templates, it, saved[ROUND_GUIDE])) }
                if (restored != null) return@launch begin(restored)
                val seed = newSeed()
                val tasks = draw(set.templates, seed, focusGuide)
                saved[SEED] = seed
                saved[ROUND_GUIDE] = focusGuide
                if (tasks.isEmpty()) content.value = DominoState(DominoStep.Empty, isDraft) else begin(DominoRound(tasks))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                content.value = DominoState(DominoStep.Failed)
            }
        }
    }

    /** The same sentences come back only with the same [guideId], so it is kept together with the seed. */
    private suspend fun draw(templates: List<DominoTemplate>, seed: Long, guideId: String?): List<DominoTask> = planDominoRound(
        templates = templates,
        seed = seed,
        priorityTemplates = guideId?.let(ExerciseGuideLinks::dominoTemplatesForGuide).orEmpty(),
        preferUsted = guideId?.let(ExerciseGuideLinks::prefersUsted) ?: false,
        verb = library::verbEntry,
    )

    private fun begin(new: DominoRound) = settle(new, emptyList())

    /** The round when its sentence [sentenceId] can still be changed. */
    private fun openRound(sentenceId: String): DominoRound? = round?.takeIf { it.task.id == sentenceId && it.outcome == null }

    /** False for a tap that follows a change of screen too closely: it was aimed at what had been there before. */
    private fun isSettled() = stageShownAt.elapsedNow() >= DOUBLE_TAP

    /** Closes the tile and says what has been found. A tap that comes too soon after a new stage is then ignored. */
    private fun settle(new: DominoRound, found: List<DominoNotice>) {
        val old = round
        if (new.position != old?.position) speaker.stop()
        if (old == null || new.position != old.position || new.outcome != old.outcome) stageShownAt = TimeSource.Monotonic.markNow()
        openTile = null
        notices = found
        noticeCount++
        show(new)
    }

    private fun show(new: DominoRound) {
        round = new
        keep(new)
        content.value = DominoState(new.toStep(openTile, isTyping, notices, noticeCount), isDraft)
    }

    private fun keep(round: DominoRound) {
        saved[TASKS] = ArrayList(round.tasks.map { it.id })
        saved[POSITION] = round.position
        saved[OUTCOMES] = ArrayList(round.outcomes.map { it.name })
        saved[CHANGED] = round.changes.keys.toIntArray()
        saved[WORDS] = ArrayList(round.changes.values)
        saved[MARKED] = round.marked.toIntArray()
        saved[CHECKED] = round.isChecked
    }

    /** Null without a kept round, or when the same seed now gives other sentences. */
    private fun restore(tasks: List<DominoTask>): DominoRound? {
        val ids = saved.get<ArrayList<String>>(TASKS) ?: return null
        if (tasks.isEmpty() || tasks.map { it.id } != ids) return null
        val changed = saved.get<IntArray>(CHANGED) ?: return null
        val words = saved.get<ArrayList<String>>(WORDS) ?: return null
        return DominoRound(
            tasks = tasks,
            position = saved[POSITION] ?: return null,
            outcomes = saved.get<ArrayList<String>>(OUTCOMES).orEmpty().map(DominoOutcome::valueOf),
            changes = changed.toList().zip(words).toMap(),
            marked = saved.get<IntArray>(MARKED)?.toSet().orEmpty(),
            isChecked = saved[CHECKED] ?: false,
        )
    }

    private companion object {
        const val SEED = "dominoSeed"
        const val ROUND_GUIDE = "dominoRoundGuide"
        const val TASKS = "dominoTasks"
        const val POSITION = "dominoPosition"
        const val OUTCOMES = "dominoOutcomes"
        const val CHANGED = "dominoChanged"
        const val WORDS = "dominoWords"
        const val MARKED = "dominoMarked"
        const val CHECKED = "dominoChecked"
        const val TYPING = "dominoTyping"

        /** The same limit Android uses to tell a double tap from two taps. */
        val DOUBLE_TAP = 300.milliseconds
    }
}

/** The word now on a tile, without punctuation. */
private fun DominoRound.wordOn(tile: Int): String = task.tiles[tile].run { capitalized(changes[tile] ?: from) }

private fun DominoRound.noticesAbout(check: DominoCheck.NeedsWork): List<DominoNotice> = buildList {
    when (check.missingIndexes.size) {
        0 -> Unit
        1 -> add(DominoNotice.OneLeft(wordOn(check.missingIndexes.single())))
        else -> add(DominoNotice.ManyLeft(check.missingIndexes.size))
    }
    for (index in check.wrongIndexes) {
        val tile = task.tiles[index]
        add(
            when {
                !tile.mustChange -> DominoNotice.Stays(tile.capitalized(tile.from))
                index in check.accentIndexes -> DominoNotice.WrongAccent(wordOn(index))
                else -> DominoNotice.WrongForm(wordOn(index))
            },
        )
    }
}

private fun DominoRound.toStep(openTile: Int?, isTyping: Boolean, notices: List<DominoNotice>, noticeCount: Int): DominoStep.Sentence {
    val pair = task.pair
    return DominoStep.Sentence(
        id = task.id,
        position = position,
        marks = tasks.indices.map { if (it < outcomes.size) Mark.GRADED else Mark.WAITING },
        from = pair.from,
        fromLabel = pair.fromLabel,
        to = pair.to,
        toLabel = pair.toLabel,
        promptPl = pair.promptPl,
        tiles = task.tiles.mapIndexed { index, tile ->
            TileState(tile.shown(tile.from), changes[index]?.let(tile::shown), index in marked, index == openTile)
        },
        changed = changes.size,
        panel = openTile?.takeIf { outcome == null }?.let { index ->
            val tile = task.tiles[index]
            TilePanel(
                tile = index,
                word = tile.capitalized(tile.from),
                options = tile.options.map { TileOption(it, tile.capitalized(it)) },
                current = changes[index] ?: tile.from,
                canBeTyped = tile.canBeTyped,
                isTyping = tile.canBeTyped && isTyping,
            )
        },
        notices = notices,
        noticeCount = noticeCount,
        isChecked = isChecked,
        solution = outcome?.let {
            DominoSolution(
                outcome = it,
                sentenceEs = task.targetEs,
                targetPl = pair.targetPl,
                whyPl = pair.whyPl,
                result = if (!isLast) null else DominoResult(
                    outcomes.count { it == DominoOutcome.SOLVED }, outcomes.count { it == DominoOutcome.SHOWN }, tasks.size,
                ),
                guideIds = ExerciseGuideLinks.guidesForDominoTemplate(task.templateId),
            )
        },
    )
}
