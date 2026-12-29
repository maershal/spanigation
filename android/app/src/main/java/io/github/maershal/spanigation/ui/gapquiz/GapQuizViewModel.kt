package io.github.maershal.spanigation.ui.gapquiz

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.gapquiz.AccentSlip
import io.github.maershal.spanigation.domain.gapquiz.GapAnswer
import io.github.maershal.spanigation.domain.gapquiz.GapCheck
import io.github.maershal.spanigation.domain.gapquiz.GapMethod
import io.github.maershal.spanigation.domain.gapquiz.GapQuestion
import io.github.maershal.spanigation.domain.gapquiz.GapQuiz
import io.github.maershal.spanigation.domain.gapquiz.GapQuizRepository
import io.github.maershal.spanigation.domain.gapquiz.GapRound
import io.github.maershal.spanigation.domain.gapquiz.GrammarReviewRepository
import io.github.maershal.spanigation.domain.gapquiz.GrammarReviewSchedule
import io.github.maershal.spanigation.domain.gapquiz.GrammarReviewState
import io.github.maershal.spanigation.domain.gapquiz.accentSlip
import io.github.maershal.spanigation.domain.gapquiz.check
import io.github.maershal.spanigation.domain.gapquiz.planGapRound
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.settings.AccentPolicy
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.ui.GUIDE_ID
import java.time.LocalDate
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GapQuizState(
    val step: GapQuizStep = GapQuizStep.Loading,
    /** Nobody has approved the text of some of these questions yet. */
    val isDraft: Boolean = false,
    /** The phone has a suitable voice. */
    val canListen: Boolean = false,
    /** Guides chosen for repetitions, or null until they are known. */
    val tracked: Set<String>? = null,
    /** The last command stored nothing, so it can be given again. */
    val saveFailed: Boolean = false,
)

sealed interface GapQuizStep {
    data object Loading : GapQuizStep

    data object Failed : GapQuizStep

    /** Repetitions of all chosen guides were opened before any has been chosen. */
    data class Topics(val guideIds: List<String>) : GapQuizStep

    /** Nothing waits today. [nextDueDay] is the closest day when something will. */
    data class CaughtUp(val nextDueDay: LocalDate?, val canUseAllTopics: Boolean) : GapQuizStep

    /** With an [answer] the question is over. Until then the screen must not show what is right. */
    data class Question(
        val question: GapQuestion,
        val options: List<String>,
        val position: Int,
        val total: Int,
        /** How the word is to be given now. */
        val method: GapMethod,
        val problem: GapProblem?,
        /** Tells apart two problems of the same kind. */
        val problemCount: Int,
        val answer: GapAnswer?,
        /** What was wrong with the accents of the typed answer. */
        val slip: AccentSlip?,
        /** Named after answering, unless the quiz was opened from it. */
        val guideId: String?,
        /** The cheat sheet was opened before the answer, so a right one proves nothing. */
        val isHelped: Boolean = false,
        val isCheatSheetOpen: Boolean = false,
    ) : GapQuizStep

    /** [guideId] is the guide that the quiz was opened from. */
    data class Finished(val right: Int, val total: Int, val wrong: List<GapQuestion>, val guideId: String?) : GapQuizStep
}

/** Why a typed text has not been graded. */
enum class GapProblem { BLANK, TOO_LONG, ACCENT_MISSING, ACCENT_MISPLACED }

/** Commands name the question they were meant for, so a late tap never reaches another one. */
interface GapQuizActions {
    fun choose(questionId: String, option: String)

    /** The chosen way stays for the next questions too. */
    fun setMethod(questionId: String, method: GapMethod)
    fun check(questionId: String, typed: String)
    fun dontKnow(questionId: String)
    fun refuseTooLong()

    /** The text has changed, so what was said about it no longer holds. */
    fun edited()
    fun next(questionId: String)
    fun listen(text: String)
    fun repeatWrong()
    fun newRound()
    fun extraRound()
    fun useAllTopics()
    fun setTracked(guideId: String, isTracked: Boolean)

    /** Before the answer it counts as help. */
    fun openCheatSheet(questionId: String)
    fun closeCheatSheet()
    fun retry()
}

/**
 * Rounds about the guide that the quiz was opened from, or repetitions of all guides chosen for them. Every answer is
 * stored in [reviews] before its result is shown. The round itself lives only here and in [saved], and it never touches
 * the attempts, the reviews of verbs or the daily goal.
 */
class GapQuizViewModel(
    private val repository: GapQuizRepository,
    private val reviews: GrammarReviewRepository,
    private val settings: SettingsRepository,
    private val speaker: Speaker,
    private val saved: SavedStateHandle,
    private val newSeed: () -> Long,
) : ViewModel(), GapQuizActions {
    private val content = MutableStateFlow(GapQuizState())
    private val guideId: String? = saved[GUIDE_ID]
    private var usesAllTopics = saved[ALL_TOPICS] ?: false
    private var quizzes: List<GapQuiz> = emptyList()
    private var states: Map<String, GrammarReviewState> = emptyMap()
    private var round: GapRound? = null

    /** Chosen by hand. Until then every question has a way of its own, see [methodOf]. */
    private var chosenMethod: GapMethod? = saved.get<String>(METHOD)?.let(GapMethod::valueOf)
    private var hasRetried = saved[RETRIED] ?: false
    private var isHelped = saved[HELPED] ?: false
    private var isCheatSheetOpen = saved[CHEAT_SHEET] ?: false
    private var problem: GapProblem? = null
    private var problemCount = 0
    private var isBusy = false
    private var shownAt = TimeSource.Monotonic.markNow()

    private val tracked: Flow<Set<String>?> = reviews.reviews.map<_, Set<String>?> { it.tracked }.catch { emit(null) }.onStart { emit(null) }

    val state: StateFlow<GapQuizState> = combine(content, speaker.isAvailable, tracked) { content, canListen, tracked ->
        content.copy(canListen = canListen, tracked = tracked)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GapQuizState())

    init {
        load()
    }

    override fun choose(questionId: String, option: String) {
        val old = openQuestion(questionId) ?: return
        val answer = old.choose(option).answer ?: return
        execute { grade(old, answer) }
    }

    override fun setMethod(questionId: String, method: GapMethod) {
        val current = openQuestion(questionId) ?: return
        chosenMethod = method
        saved[METHOD] = method.name
        problem = null
        show(current)
    }

    override fun check(questionId: String, typed: String) {
        val old = openQuestion(questionId) ?: return
        execute {
            val policy = settings.settings.first().accentPolicy
            // The second slip at the same question is a mistake.
            val accents = if (policy == AccentPolicy.RETRY_ONCE && hasRetried) AccentPolicy.STRICT else policy
            when (val check = checkNotNull(old.current).check(typed, accents)) {
                GapCheck.Blank -> report(GapProblem.BLANK)
                is GapCheck.AccentRetry -> {
                    hasRetried = true
                    saved[RETRIED] = true
                    report(if (check.slip == AccentSlip.MISSING) GapProblem.ACCENT_MISSING else GapProblem.ACCENT_MISPLACED)
                }
                is GapCheck.Graded -> grade(old, check.answer)
            }
        }
    }

    override fun dontKnow(questionId: String) {
        val old = openQuestion(questionId) ?: return
        execute { grade(old, GapAnswer(text = null, GapMethod.TYPED, isRight = false)) }
    }

    override fun refuseTooLong() = report(GapProblem.TOO_LONG)

    override fun edited() {
        if (problem == null) return
        problem = null
        round?.let(::show)
    }

    override fun next(questionId: String) {
        val old = round?.takeIf { it.current?.id == questionId && it.answer != null && isSettled() } ?: return
        settle(old.next())
    }

    /** Reads only the answered sentence on the screen: a late tap may still carry an earlier one. */
    override fun listen(text: String) {
        val current = round?.takeIf { it.answer != null }?.current ?: return
        if (text == current.sentence) speaker.toggle(text)
    }

    override fun repeatWrong() {
        val wrong = round?.takeIf { it.current == null }?.wrong.orEmpty()
        if (wrong.isNotEmpty() && isSettled()) settle(planGapRound(wrong, newSeed()))
    }

    override fun newRound() {
        val step = content.value.step
        if (step !is GapQuizStep.Topics && step !is GapQuizStep.Finished || !isSettled()) return
        execute { begin() }
    }

    override fun extraRound() {
        if (content.value.step !is GapQuizStep.CaughtUp || !isSettled()) return
        execute { begin(isExtra = true) }
    }

    override fun useAllTopics() {
        val step = content.value.step
        if (step !is GapQuizStep.Topics && step !is GapQuizStep.CaughtUp || !isSettled()) return
        execute {
            usesAllTopics = true
            saved[ALL_TOPICS] = true
            begin()
        }
    }

    override fun setTracked(guideId: String, isTracked: Boolean) = execute { reviews.setTracked(guideId, isTracked) }

    override fun openCheatSheet(questionId: String) {
        val current = round?.takeIf { it.current?.id == questionId && !isBusy && isSettled() } ?: return
        // Kept before anything is shown.
        if (current.answer == null) {
            isHelped = true
            saved[HELPED] = true
        }
        showCheatSheet(true)
        show(current)
    }

    override fun closeCheatSheet() {
        showCheatSheet(false)
        round?.let(::show)
    }

    private fun showCheatSheet(isOpen: Boolean) {
        isCheatSheetOpen = isOpen
        saved[CHEAT_SHEET] = isOpen
    }

    override fun retry() {
        if (content.value.step == GapQuizStep.Failed) load()
    }

    override fun onCleared() = speaker.stop()

    private fun load() {
        content.value = GapQuizState()
        viewModelScope.launch {
            try {
                quizzes = repository.quizzes().filter { guideId == null || it.guideId == guideId }
                val kept = restore()
                if (kept == null) {
                    begin()
                } else {
                    states = reviews.reviews.first().states
                    settle(kept, isKept = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                content.value = GapQuizState(GapQuizStep.Failed)
            }
        }
    }

    /** Plans from what is stored now, so a mistake made a moment ago comes first. */
    private suspend fun begin(isExtra: Boolean = false) {
        val now = reviews.reviews.first()
        states = now.states
        val isMixed = guideId == null && !usesAllTopics
        val used = if (isMixed) quizzes.filter { it.guideId in now.tracked } else quizzes
        if (used.isEmpty()) return showWithoutRound(GapQuizStep.Topics(quizzes.map { it.guideId }))
        val questions = used.flatMap { it.questions }
        val newLimit = if (isMixed) GrammarReviewSchedule.NEW_IN_MIXED_ROUND else questions.size
        val planned = if (isExtra) {
            GrammarReviewSchedule.planExtra(questions, states, now.today, newSeed())
        } else {
            GrammarReviewSchedule.plan(questions, states, now.today, newSeed(), newLimit)
        }
        if (planned != null) return settle(planned)
        val nextDueDay = questions.mapNotNull { states[it.id]?.dueDay }.minOrNull()
        showWithoutRound(GapQuizStep.CaughtUp(nextDueDay, canUseAllTopics = isMixed && used.size < quizzes.size))
    }

    /** Leaving the screen does not stop the write, and a failed one leaves the question open. */
    private suspend fun grade(old: GapRound, answer: GapAnswer) {
        val question = checkNotNull(old.current)
        val state = withContext(NonCancellable) { reviews.record(question, answer, isHelped) }
        states = states + (question.id to state)
        settle(old.give(answer))
    }

    private fun execute(action: suspend () -> Unit) {
        if (isBusy) return
        isBusy = true
        viewModelScope.launch {
            try {
                content.update { it.copy(saveFailed = false) }
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                content.update { it.copy(saveFailed = true) }
            } finally {
                isBusy = false
            }
        }
    }

    /** The round when its question [id] can still be answered. */
    private fun openQuestion(id: String): GapRound? =
        round?.takeIf { it.current?.id == id && it.answer == null && !isBusy && isSettled() }

    /** False for a tap that follows a change of screen too closely: it was aimed at what had been there before. */
    private fun isSettled() = shownAt.elapsedNow() >= DOUBLE_TAP

    private fun report(found: GapProblem) {
        val current = round?.takeIf { it.answer == null } ?: return
        problem = found
        problemCount++
        show(current)
    }

    /** A new question or a new result. A tap that comes too soon after it is ignored. */
    private fun settle(new: GapRound, isKept: Boolean = false) {
        if (new.current != round?.current) speaker.stop()
        if (!isKept && new.answer == null) {
            hasRetried = false
            saved[RETRIED] = false
            isHelped = false
            saved[HELPED] = false
            showCheatSheet(false)
        }
        problem = null
        shownAt = TimeSource.Monotonic.markNow()
        show(new)
    }

    private fun show(new: GapRound) {
        round = new
        keep(new)
        val drafts = quizzes.filter { it.trust != ContentTrust.APPROVED }.map { it.guideId }
        content.update { it.copy(step = new.toStep(), isDraft = new.questions.any { question -> question.guideId in drafts }) }
    }

    private fun showWithoutRound(step: GapQuizStep) {
        speaker.stop()
        round = null
        saved.remove<ArrayList<String>>(QUESTIONS)
        shownAt = TimeSource.Monotonic.markNow()
        content.update { it.copy(step = step, isDraft = false) }
    }

    /** A question that is remembered for days is better typed, because an option can be hit by chance. */
    private fun methodOf(question: GapQuestion): GapMethod = chosenMethod
        ?: if ((states[question.id]?.step ?: 0) >= GrammarReviewSchedule.LONG_STEP) GapMethod.TYPED else GapMethod.CHOICE

    private fun GapRound.toStep(): GapQuizStep {
        val question = current ?: return GapQuizStep.Finished(right, questions.size, wrong, guideId)
        val answer = answer
        return GapQuizStep.Question(
            question = question,
            options = question.options(seed),
            position = position,
            total = questions.size,
            method = answer?.method ?: methodOf(question),
            problem = problem,
            problemCount = problemCount,
            answer = answer,
            slip = answer?.takeIf { it.method == GapMethod.TYPED }?.text?.let(question::accentSlip),
            guideId = question.guideId.takeIf { guideId == null },
            isHelped = isHelped,
            isCheatSheetOpen = isCheatSheetOpen,
        )
    }

    private fun keep(round: GapRound) {
        saved[QUESTIONS] = ArrayList(round.questions.map { it.id })
        saved[SEED] = round.seed
        saved[TEXTS] = ArrayList(round.answers.map { it.text })
        saved[METHODS] = ArrayList(round.answers.map { it.method.name })
        saved[RIGHT] = round.answers.map { it.isRight }.toBooleanArray()
        saved[MOVING_ON] = round.isMovingOn
    }

    /** Null without a kept round, or when another version of the app has other questions. */
    private fun restore(): GapRound? {
        val ids = saved.get<ArrayList<String>>(QUESTIONS) ?: return null
        val seed = saved.get<Long>(SEED) ?: return null
        val texts = saved.get<ArrayList<String?>>(TEXTS) ?: return null
        val methods = saved.get<ArrayList<String>>(METHODS) ?: return null
        val right = saved.get<BooleanArray>(RIGHT) ?: return null
        val known = quizzes.flatMap { it.questions }.associateBy { it.id }
        val answers = texts.indices.map { GapAnswer(texts[it], GapMethod.valueOf(methods[it]), right[it]) }
        return GapRound(ids.map { known[it] ?: return null }, seed, answers, saved[MOVING_ON] ?: true)
    }

    private companion object {
        const val QUESTIONS = "gapQuestions"
        const val SEED = "gapSeed"
        const val TEXTS = "gapTexts"
        const val METHODS = "gapMethods"
        const val RIGHT = "gapRight"
        const val MOVING_ON = "gapMovingOn"
        const val METHOD = "gapMethod"
        const val RETRIED = "gapRetried"
        const val HELPED = "gapHelped"
        const val CHEAT_SHEET = "gapCheatSheet"
        const val ALL_TOPICS = "gapAllTopics"

        /** The same limit Android uses to tell a double tap from two taps. */
        val DOUBLE_TAP = 300.milliseconds
    }
}
