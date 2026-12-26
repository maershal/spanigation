package io.github.maershal.spanigation.ui.gapquiz

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.gapquiz.GapQuestion
import io.github.maershal.spanigation.domain.gapquiz.GapQuiz
import io.github.maershal.spanigation.domain.gapquiz.GapQuizRepository
import io.github.maershal.spanigation.domain.gapquiz.GapRound
import io.github.maershal.spanigation.domain.gapquiz.planGapRound
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.ui.GUIDE_ID
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GapQuizState(
    val step: GapQuizStep = GapQuizStep.Loading,
    /** Nobody has approved the text of some of these questions yet. */
    val isDraft: Boolean = false,
    /** The phone has a suitable voice. */
    val canListen: Boolean = false,
)

sealed interface GapQuizStep {
    data object Loading : GapQuizStep

    data object Failed : GapQuizStep

    /** With a [pick] the question has been answered. Until then the screen must not show what is right. */
    data class Question(
        val question: GapQuestion,
        val options: List<String>,
        val position: Int,
        val total: Int,
        val pick: String?,
        /** Named after answering, unless the quiz was opened from it. */
        val guideId: String?,
    ) : GapQuizStep

    data class Finished(val right: Int, val total: Int, val wrong: List<GapQuestion>) : GapQuizStep
}

/** Commands name the question they were meant for, so a late tap never reaches another one. */
interface GapQuizActions {
    fun choose(questionId: String, option: String)
    fun next(questionId: String)
    fun listen(text: String)
    fun repeatWrong()
    fun newRound()
    fun retry()
}

/**
 * Rounds about the guide that the quiz was opened from, or about all of them. A round lives only here and in [saved], so
 * it never touches attempts, reviews or the daily goal.
 */
class GapQuizViewModel(
    private val repository: GapQuizRepository,
    private val speaker: Speaker,
    private val saved: SavedStateHandle,
    private val newSeed: () -> Long,
) : ViewModel(), GapQuizActions {
    private val content = MutableStateFlow(GapQuizState())
    private val guideId: String? = saved[GUIDE_ID]
    private var quizzes: List<GapQuiz> = emptyList()
    private var round: GapRound? = null
    private var shownAt = TimeSource.Monotonic.markNow()

    val state: StateFlow<GapQuizState> = combine(content, speaker.isAvailable) { content, canListen ->
        content.copy(canListen = canListen)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GapQuizState())

    init {
        load()
    }

    override fun choose(questionId: String, option: String) = onQuestion(questionId) { it.choose(option) }

    override fun next(questionId: String) = onQuestion(questionId) { it.next() }

    /** Reads only the answered sentence on the screen: a late tap may still carry an earlier one. */
    override fun listen(text: String) {
        val current = round?.takeIf { it.pick != null }?.current ?: return
        if (text == current.sentence) speaker.toggle(text)
    }

    override fun repeatWrong() {
        val wrong = round?.takeIf { it.current == null }?.wrong.orEmpty()
        if (wrong.isNotEmpty() && isSettled()) show(planGapRound(wrong, newSeed()))
    }

    override fun newRound() {
        if (round != null && round?.current == null && isSettled()) show(planGapRound(questions(), newSeed()))
    }

    override fun retry() {
        if (content.value.step == GapQuizStep.Failed) load()
    }

    override fun onCleared() = speaker.stop()

    private fun questions() = quizzes.flatMap { it.questions }

    private fun load() {
        content.value = GapQuizState()
        viewModelScope.launch {
            try {
                quizzes = repository.quizzes().filter { guideId == null || it.guideId == guideId }
                show(restore() ?: planGapRound(questions(), newSeed()))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                content.value = GapQuizState(GapQuizStep.Failed)
            }
        }
    }

    private fun onQuestion(id: String, change: (GapRound) -> GapRound) {
        val old = round?.takeIf { it.current?.id == id } ?: return
        val new = change(old)
        if (new != old && isSettled()) show(new)
    }

    /** False for a tap that follows a change of screen too closely: it was aimed at what had been there before. */
    private fun isSettled() = shownAt.elapsedNow() >= DOUBLE_TAP

    private fun show(new: GapRound) {
        if (new.current != round?.current) speaker.stop()
        round = new
        keep(new)
        shownAt = TimeSource.Monotonic.markNow()
        val drafts = quizzes.filter { it.trust != ContentTrust.APPROVED }.map { it.guideId }
        content.value = GapQuizState(new.toStep(), isDraft = new.questions.any { it.guideId in drafts })
    }

    private fun GapRound.toStep(): GapQuizStep {
        val question = current ?: return GapQuizStep.Finished(right, questions.size, wrong)
        return GapQuizStep.Question(
            question, question.options(seed), position, questions.size, pick, question.guideId.takeIf { guideId == null },
        )
    }

    private fun keep(round: GapRound) {
        saved[QUESTIONS] = ArrayList(round.questions.map { it.id })
        saved[SEED] = round.seed
        saved[PICKS] = ArrayList(round.picks)
        saved[MOVING_ON] = round.isMovingOn
    }

    /** Null without a kept round, or when another version of the app has other questions. */
    private fun restore(): GapRound? {
        val ids = saved.get<ArrayList<String>>(QUESTIONS) ?: return null
        val seed = saved.get<Long>(SEED) ?: return null
        val picks = saved.get<ArrayList<String>>(PICKS) ?: return null
        val known = questions().associateBy { it.id }
        return GapRound(ids.map { known[it] ?: return null }, seed, picks.toList(), saved[MOVING_ON] ?: true)
    }

    private companion object {
        const val QUESTIONS = "gapQuestions"
        const val SEED = "gapSeed"
        const val PICKS = "gapPicks"
        const val MOVING_ON = "gapMovingOn"

        /** The same limit Android uses to tell a double tap from two taps. */
        val DOUBLE_TAP = 300.milliseconds
    }
}
