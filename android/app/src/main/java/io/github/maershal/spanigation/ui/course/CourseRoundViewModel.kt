package io.github.maershal.spanigation.ui.course

import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.content.Exercise
import io.github.maershal.spanigation.domain.content.FilledSentence
import io.github.maershal.spanigation.domain.course.CourseCatalog
import io.github.maershal.spanigation.domain.course.CourseMode
import io.github.maershal.spanigation.domain.course.CoursePool
import io.github.maershal.spanigation.domain.course.CourseProgressRepository
import io.github.maershal.spanigation.domain.course.CourseScore
import io.github.maershal.spanigation.domain.course.CourseSelector
import io.github.maershal.spanigation.domain.course.CourseStep
import io.github.maershal.spanigation.domain.grammar.GrammarRepository
import io.github.maershal.spanigation.domain.grammar.QuizCue
import io.github.maershal.spanigation.domain.grammar.quizCues
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.Attempt
import io.github.maershal.spanigation.domain.learning.DraftKeeper
import io.github.maershal.spanigation.domain.learning.Grade
import io.github.maershal.spanigation.domain.learning.GradingResult
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.OccurrencePhase
import io.github.maershal.spanigation.domain.learning.RefusalReason
import io.github.maershal.spanigation.domain.learning.ReviewRepository
import io.github.maershal.spanigation.domain.learning.Session
import io.github.maershal.spanigation.domain.learning.SessionQuestion
import io.github.maershal.spanigation.domain.learning.SessionRepository
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.FormTitle
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.settings.AccentPolicy
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.ui.practice.AnswerEditor
import io.github.maershal.spanigation.ui.practice.Mark
import io.github.maershal.spanigation.ui.practice.TypingProblem
import io.github.maershal.spanigation.ui.practice.feedback
import io.github.maershal.spanigation.ui.quiz.Hint
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * One round of the path. As in practice, every command is stored first and then the round is read again, so a restart at
 * any moment leads back to the same question. The result is stored together with closing the round, and only the screen
 * keeps it: [saved] remembers that it has been shown, so that a restart does not begin another round by itself.
 *
 * [drafts] outlives the screen and belongs to the path alone, because other rounds may be open at the same time.
 */
class CourseRoundViewModel(
    private val wantedStep: CourseStep,
    private val wantedMode: CourseMode,
    private val sessions: SessionRepository,
    private val reviews: ReviewRepository,
    private val library: LibraryRepository,
    private val settings: SettingsRepository,
    private val grammar: GrammarRepository,
    private val pool: CoursePool,
    private val progress: CourseProgressRepository,
    private val drafts: DraftKeeper,
    private val speaker: Speaker,
    private val saved: SavedStateHandle,
    private val random: Random = Random.Default,
    private val time: TimeSource = TimeSource.Monotonic,
) : ViewModel(), CourseRoundActions {
    private val mutableState = MutableStateFlow(CourseRoundState(canListen = speaker.isAvailable.value))
    val state: StateFlow<CourseRoundState> = mutableState.asStateFlow()

    /** What the screen shows instead of a question. Null while a round is being answered. */
    private var outcome: RoundStep? = null

    /** Null until the guides have been read. They are a part of the app, so once is enough. */
    private var cues: Map<String, QuizCue>? = null
    private val editor = AnswerEditor(drafts)

    private var busy = false
    private var failedCommand: suspend () -> Unit = {}
    private var shownAt: TimeMark = time.markNow()

    /** The question that has already had its chance to correct an accent. */
    private var accentRetried: OccurrenceKey? = null

    init {
        execute { if (saved.get<Boolean>(FINISHED) == true) outcome = RoundStep.Closed else enter() }
        viewModelScope.launch {
            speaker.isAvailable.collect { isAvailable -> mutableState.update { it.copy(canListen = isAvailable) } }
        }
        viewModelScope.launch {
            drafts.unsaved.collect { unsaved ->
                mutableState.update { it.copy(unsavedDraft = unsaved?.takeIf { it.failed }?.question) }
            }
        }
        viewModelScope.launch {
            mutableState.map { ((it.step as? RoundStep.Question)?.stage as? RoundStage.Typing)?.field }
                .distinctUntilChanged { old, new -> old === new }
                .collectLatest { field ->
                    if (field != null) {
                        snapshotFlow { field.text.toString() to field.selection.end }
                            .collect { keepTyped() }
                    }
                }
        }
    }

    /** Goes on with the open round, asks what to do with one of another step, or starts the wanted one. */
    private suspend fun enter() {
        val open = sessions.resumeCourse()
        val openStep = open?.let(::stepOf)
        when {
            open == null -> start(wantedStep, wantedMode)
            // Left by a version of the app that knew more steps.
            openStep == null -> {
                sessions.close(open.id)
                start(wantedStep, wantedMode)
            }
            openStep == wantedStep && modeOf(open) == wantedMode -> outcome = null
            // Answered to the end, so only its result is still missing.
            open.current == null -> {
                conclude(open, isEarly = false)
                start(wantedStep, wantedMode)
            }
            else -> outcome = RoundStep.Conflict(openStep, wantedStep)
        }
    }

    private suspend fun start(step: CourseStep, mode: CourseMode) {
        val items = CourseSelector.draw(pool.items(step), mode.questions, random)
        val started = if (items.isEmpty()) {
            null
        } else {
            sessions.startCourse(
                step.itemKind, items.map { it.id }, step.id, AnswerMethod.TYPED, isCheck = mode == CourseMode.CHECK,
            )
        }
        outcome = if (started == null || started is StartResult.NothingToAsk) RoundStep.Empty else null
        saved[FINISHED] = false
    }

    private fun stepOf(session: Session): CourseStep? = CourseCatalog.step(session.filter.courseStepId)

    private fun modeOf(session: Session): CourseMode = when {
        stepOf(session) is CourseStep.Milestone -> CourseMode.MILESTONE
        session.filter.isCourseCheck -> CourseMode.CHECK
        else -> CourseMode.QUIZ
    }

    override fun resumeOpen() = command { outcome = null }

    override fun startWanted() = command {
        sessions.resumeCourse()?.let { sessions.close(it.id) }
        start(wantedStep, wantedMode)
    }

    override fun startAgain() {
        val result = (outcome as? RoundStep.Finished)?.result ?: return
        command { start(result.step, result.mode) }
    }

    override fun finishEarly() = command {
        sessions.resumeCourse()?.let { outcome = conclude(it, isEarly = true) }
    }

    override fun insert(char: Char) {
        if (!editor.insert(char)) refuseTooLong()
    }

    /** An accent makes no answer longer, so a refusal only means that the text has changed since the tap. */
    override fun toggleAccent(index: Int) {
        editor.toggleAccent(index)
    }

    override fun refuseTooLong() {
        // Keystrokes accepted just before must not clear the notice when they are noticed later.
        keepTyped()
        report(TypingProblem.TOO_LONG)
    }

    private fun report(problem: TypingProblem) =
        mutableState.update { it.copy(problem = problem, problemCount = it.problemCount + 1) }

    override fun check(question: OccurrenceKey) {
        val field = editor.fieldOf(question) ?: return
        // Decided before the command, because a repeated one must not use up the chance by itself.
        val hadRetry = accentRetried == question
        command {
            val policy = settings.settings.first().accentPolicy
            val accents = if (policy == AccentPolicy.RETRY_ONCE && hadRetry) AccentPolicy.STRICT else policy
            // Read when the command runs: after a failed save the text may have been corrected.
            when (reviews.grade(question, Answer.Typed(field.text.toString()), accents)) {
                GradingResult.Refused(RefusalReason.BLANK_ANSWER) -> report(TypingProblem.BLANK)
                GradingResult.AccentRetry -> {
                    accentRetried = question
                    report(TypingProblem.ACCENT)
                }
                else -> Unit
            }
        }
    }

    override fun dontKnow(question: OccurrenceKey) = command { reviews.grade(question, Answer.DontKnow) }

    override fun next(question: OccurrenceKey) = command { sessions.advance(question) }

    override fun openCheatSheet(question: OccurrenceKey) {
        if ((mutableState.value.step as? RoundStep.Question)?.hasCheatSheet != true) return
        command {
            // Stored before anything is shown.
            sessions.recordHelp(question)
            mutableState.update { it.copy(cheatSheet = question) }
        }
    }

    override fun closeCheatSheet() = mutableState.update { it.copy(cheatSheet = null) }

    /** A late tap may still carry a text of the screen before. */
    override fun listen(text: String) {
        if (text == mutableState.value.step.audible) speaker.toggle(text)
    }

    override fun retry() = execute(failedCommand)

    override fun retryDraft(question: OccurrenceKey) = drafts.retry(question)

    override fun onCleared() {
        keepTyped()
        speaker.stop()
    }

    /** Ignores a tap that follows a change of screen too closely: it was aimed at what had been there before. */
    private fun command(action: suspend () -> Unit) {
        if (shownAt.elapsedNow() >= DOUBLE_TAP) execute(action)
    }

    /** One at a time. Every action may be repeated, because the repositories recognise what is already stored. */
    private fun execute(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        mutableState.update { it.copy(problem = null) }
        viewModelScope.launch {
            try {
                // A grade given just before leaving the screen still has to be stored.
                withContext(NonCancellable) { action() }
                show(readStep())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failedCommand = action
                mutableState.update { it.copy(failed = true) }
            } finally {
                busy = false
            }
        }
    }

    private suspend fun show(step: RoundStep) {
        val previous = mutableState.value.step
        if (step.place != previous.place) {
            speaker.stop()
            shownAt = time.markNow()
        }
        mutableState.update { it.copy(step = step, failed = false) }
        // Only the moment of answering counts. Opening the screen again is not one.
        val isAnswer = step is RoundStep.Question && step.stage is RoundStage.Checked &&
            previous is RoundStep.Question && previous.key == step.key && previous.stage is RoundStage.Typing
        val text = step.audible
        if (isAnswer && text != null && settings.settings.first().autoPlayTts && speaker.isAvailable.value) speaker.toggle(text)
    }

    /** Equal for steps that differ only in details of the same screen. */
    private val RoundStep.place: Any get() = if (this is RoundStep.Question) key to stage::class else this

    private val RoundStep.audible: String?
        get() = ((this as? RoundStep.Question)?.stage as? RoundStage.Checked)?.solution?.spoken

    /** Hands over whatever has changed in the field since the last time. */
    private fun keepTyped() {
        if (editor.keep()) mutableState.update { it.copy(problem = null) }
    }

    private suspend fun readStep(): RoundStep {
        // Text typed just before leaving may still be on its way, and the round must not be read without it.
        // A failure has its own notice.
        drafts.save()
        outcome?.let {
            editor.forgetOthers(null)
            return it
        }
        val session = sessions.resumeCourse()
        val question = session?.current
        editor.forgetOthers(question?.takeIf { it.phase == OccurrencePhase.QUESTION }?.key)
        if (session == null) return RoundStep.Closed
        if (question == null) {
            return withContext(NonCancellable) { conclude(session, isEarly = false).also { outcome = it } }
        }
        return question(session, question)
    }

    private suspend fun question(session: Session, question: SessionQuestion): RoundStep.Question {
        val attempts = sessions.attempts(session.id)
        val exercise = exerciseOf(question)
        val title = titleOf(question, exercise)
        val attempt = attempts.find { it.occurrence == question.key }
        val isChecked = question.phase == OccurrencePhase.CHECKED
        val cue = if (exercise == null) null else cues()[exercise.id]
        val tenseChoice = cue?.tenseChoice
        return RoundStep.Question(
            key = question.key,
            step = checkNotNull(stepOf(session)),
            cue = if (exercise == null) {
                Cue.Form(title.verb, question.pronoun)
            } else {
                val (before, after) = exercise.sentenceEs.split(Exercise.GAP, limit = 2)
                val verbs = cue?.verbChoice?.takeIf { title.verb.lemma in it && !isChecked }
                Cue.Sentence(before, after, verbs?.joinToString(" / ") ?: title.verb.lemma, title.slot.category.pronouns(title.slot.person))
            },
            tense = if (tenseChoice != null && !isChecked) Hint.Choice(tenseChoice) else Hint.Shown(title.slot.category),
            isPronominal = title.verb.pronominal == true,
            marks = session.questions.map {
                when (it.phase) {
                    OccurrencePhase.QUESTION, OccurrencePhase.REVEALED -> Mark.WAITING
                    OccurrencePhase.CHECKED, OccurrencePhase.DONE -> Mark.GRADED
                    OccurrencePhase.SKIPPED -> Mark.SKIPPED
                }
            },
            graded = attempts.size,
            stage = if (isChecked) {
                RoundStage.Checked(
                    solution = solution(question, exercise, title),
                    answers = question.answers,
                    feedback = library.feedback(question, checkNotNull(attempt), title),
                )
            } else {
                RoundStage.Typing(editor.fieldFor(question))
            },
            helped = question.helped,
            hasCheatSheet = !modeOf(session).canPass,
        )
    }

    /** A graded sentence stays on the screen even if it has been withdrawn since. */
    private suspend fun exerciseOf(question: SessionQuestion): Exercise? =
        if (question.item.kind == ItemKind.FORM) {
            null
        } else {
            library.exercisesById(listOf(question.item.id)).getValue(question.item.id).exercise
        }

    private suspend fun titleOf(question: SessionQuestion, exercise: Exercise?): FormTitle {
        val formId = exercise?.formIds?.first() ?: question.item.id
        return library.formTitles(listOf(formId)).getValue(formId)
    }

    private suspend fun solution(question: SessionQuestion, exercise: Exercise?, title: FormTitle): RightAnswer {
        val answer = question.answers.first()
        val rule = library.builds(title.slot.formId).find { it.answer == answer }?.rulePl
        return if (exercise == null) {
            RightAnswer.Form(answer, rule)
        } else {
            RightAnswer.Sentence(FilledSentence.of(exercise.sentenceEs, answer), exercise.pl, exercise.whyPl, rule)
        }
    }

    /** Without the guides the sentences still work, only with the hints of any other one. */
    private suspend fun cues(): Map<String, QuizCue> = cues ?: try {
        quizCues(grammar.guides()).also { cues = it }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyMap()
    }

    /**
     * Ends the round, and stores its result unless it [isEarly]. Everything that is shown is read before, so that a
     * failure leaves the round open and the command can be repeated.
     */
    private suspend fun conclude(session: Session, isEarly: Boolean): RoundStep.Finished {
        val step = checkNotNull(stepOf(session))
        val mode = modeOf(session)
        val attempts = sessions.attempts(session.id)
        val questions = session.questions.associateBy { it.key }
        val (hits, misses) = attempts.partition { it.isIndependentHit }
        val score = CourseScore(hits.size, attempts.size)
        val mistakes = misses.map { attempt ->
            val question = questions.getValue(attempt.occurrence)
            val exercise = exerciseOf(question)
            val title = titleOf(question, exercise)
            CourseMistake(title, question.pronoun, solution(question, exercise, title))
        }
        // Without a single answer, because everything has just been withdrawn, there is nothing to count.
        if (isEarly || attempts.isEmpty()) sessions.close(session.id) else progress.finish(session.id, step.id, mode, score)
        saved[FINISHED] = true
        return RoundStep.Finished(
            CourseResult(step, mode, score, mistakes, isEarly = isEarly || attempts.isEmpty(), CourseCatalog.after(step)),
        )
    }

    private val Attempt.isIndependentHit: Boolean get() = grade is Grade.Hit && !helped

    private companion object {
        const val FINISHED = "finished"

        /** The same limit Android uses to tell a double tap from two taps. */
        val DOUBLE_TAP = 300.milliseconds
    }
}
