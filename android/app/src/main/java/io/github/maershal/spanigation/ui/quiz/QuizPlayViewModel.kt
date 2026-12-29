package io.github.maershal.spanigation.ui.quiz

import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.content.Exercise
import io.github.maershal.spanigation.domain.content.FilledSentence
import io.github.maershal.spanigation.domain.exercises.InSentence
import io.github.maershal.spanigation.domain.grammar.GrammarRepository
import io.github.maershal.spanigation.domain.grammar.QuizCue
import io.github.maershal.spanigation.domain.grammar.quizCues
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.Attempt
import io.github.maershal.spanigation.domain.learning.DraftKeeper
import io.github.maershal.spanigation.domain.learning.GradingResult
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.OccurrencePhase
import io.github.maershal.spanigation.domain.learning.PracticeOverview
import io.github.maershal.spanigation.domain.learning.ProgressRepository
import io.github.maershal.spanigation.domain.learning.RefusalReason
import io.github.maershal.spanigation.domain.learning.ReviewRepository
import io.github.maershal.spanigation.domain.learning.RoundSummary
import io.github.maershal.spanigation.domain.learning.Session
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionQuestion
import io.github.maershal.spanigation.domain.learning.SessionRepository
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.library.FormTitle
import io.github.maershal.spanigation.domain.library.HintPermission
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.library.explains
import io.github.maershal.spanigation.domain.library.verbMarks
import io.github.maershal.spanigation.domain.settings.AccentPolicy
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.ui.practice.AnswerEditor
import io.github.maershal.spanigation.ui.practice.CardName
import io.github.maershal.spanigation.ui.practice.Mark
import io.github.maershal.spanigation.ui.practice.PracticeStep
import io.github.maershal.spanigation.ui.practice.TypingProblem
import io.github.maershal.spanigation.ui.practice.feedback
import io.github.maershal.spanigation.ui.progress.todayProgress
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Shows the open quiz. As in practice, the database is the only source of truth: every command is stored first and
 * then the round is read again, so a restart at any moment leads back to the same screen.
 *
 * [drafts] outlives the screen and belongs to quizzes alone, because a practice round may be open at the same time.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QuizPlayViewModel(
    private val sessions: SessionRepository,
    private val reviews: ReviewRepository,
    private val library: LibraryRepository,
    private val settings: SettingsRepository,
    private val progress: ProgressRepository,
    private val grammar: GrammarRepository,
    private val drafts: DraftKeeper,
    private val speaker: Speaker,
    private val time: TimeSource = TimeSource.Monotonic,
) : ViewModel(), QuizPlayActions {
    private val mutableState = MutableStateFlow(QuizPlayState(canListen = speaker.isAvailable.value))
    val state: StateFlow<QuizPlayState> = mutableState.flatMapLatest(::withCurrentOverview)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QuizPlayState())

    private var round: Session? = null

    /** Null until the guides have been read. They are a part of the app, so once is enough. */
    private var cues: Map<String, QuizCue>? = null
    private val editor = AnswerEditor(drafts)

    private var busy = false
    private var failedCommand: suspend () -> Unit = {}
    private var shownAt: TimeMark = time.markNow()

    /** The question that has already had its chance to correct an accent. */
    private var accentRetried: OccurrenceKey? = null

    init {
        execute {}
        viewModelScope.launch {
            speaker.isAvailable.collect { isAvailable -> mutableState.update { it.copy(canListen = isAvailable) } }
        }
        viewModelScope.launch {
            // Also after a visit to the table of tenses, which has the same switches.
            library.changes.map { library.verbMarks() }.catch { }.collect { marks -> mutableState.update { it.copy(marks = marks) } }
        }
        viewModelScope.launch {
            drafts.unsaved.collect { unsaved ->
                mutableState.update { it.copy(unsavedDraft = unsaved?.takeIf { it.failed }?.question) }
            }
        }
        viewModelScope.launch {
            mutableState.map { ((it.step as? QuizStep.Question)?.stage as? QuizStage.Typing)?.field }
                .distinctUntilChanged { old, new -> old === new }
                .collectLatest { field ->
                    if (field != null) {
                        snapshotFlow { field.text.toString() to field.selection.end }
                            .collect { keepTyped() }
                    }
                }
        }
    }

    override fun reveal(question: OccurrenceKey) = command { sessions.reveal(question) }

    override fun rate(question: OccurrenceKey, knewIt: Boolean) =
        command { reviews.grade(question, Answer.SelfAssessed(knewIt)) }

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

    override fun undo(question: OccurrenceKey) = command { reviews.undoLast(question) }

    override fun next(question: OccurrenceKey) = command { sessions.advance(question) }

    /** The help is stored before anything is shown, as with the book. */
    override fun openCheatSheet(question: OccurrenceKey) = command {
        sessions.recordHelp(question)
        mutableState.update { it.copy(cheatSheet = question) }
    }

    override fun closeCheatSheet() = mutableState.update { it.copy(cheatSheet = null) }

    override fun openBook(question: OccurrenceKey) = command {
        // The book covers the field, so the very last keystroke has to be stored first. If that fails,
        // the question stays with a notice of its own.
        keepTyped()
        if (drafts.save()) sessions.openBook(question)
    }

    override fun setUnfolded(question: OccurrenceKey, formId: String, isUnfolded: Boolean) =
        command { sessions.setUnfolded(question, formId, isUnfolded) }

    override fun closeBook(question: OccurrenceKey) = command { sessions.closeBook(question) }

    override fun setFormInPractice(formId: String, isIn: Boolean) =
        command { library.setInPractice(PracticeTarget.FORM, formId, isIn) }

    override fun setFavorite(verbId: String, isFavorite: Boolean) = command { library.setFavorite(verbId, isFavorite) }

    override fun setPermission(question: OccurrenceKey, permission: HintPermission) {
        val exerciseId = round?.current?.takeIf { it.key == question }?.item?.id ?: return
        command {
            library.exercise(exerciseId)?.let { library.setHintPermission(exerciseId, it.revision, permission) }
        }
    }

    /** A late tap may still carry a text of the screen before. */
    override fun listen(text: String) {
        if (text in mutableState.value.step.audible) speaker.toggle(text)
    }

    /** With the choices of the finished quiz. Others can be made on the first screen of quizzes. */
    override fun startAnother(correctionsOnly: Boolean) {
        val finished = round ?: return
        command {
            val size = settings.settings.first().roundSize
            sessions.start(SessionRequest(ItemKind.EXERCISE, finished.filter, correctionsOnly, finished.answerMethod, size))
        }
    }

    override fun finish() {
        val finished = round ?: return
        command { sessions.close(finished.id) }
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

    private suspend fun show(step: QuizStep) {
        val previous = mutableState.value.step
        // Persons in the book may be compared, and hints allowed, as fast as the user likes.
        if (step.place != previous.place) {
            speaker.stop()
            shownAt = time.markNow()
        }
        mutableState.update { it.copy(step = step, failed = false) }
        // Only the moment of answering counts. Coming back from the book or opening the screen again is not one.
        val question = step as? QuizStep.Question ?: return
        val answered = question.stage as? QuizStage.Answered ?: return
        val isAnswer = previous is QuizStep.Question && previous.key == question.key && previous.stage !is QuizStage.Answered
        if (isAnswer && settings.settings.first().autoPlayTts && speaker.isAvailable.value) speaker.toggle(answered.sentence.text)
    }

    /** Equal for steps that differ only in details of the same screen. */
    private val QuizStep.place: Any
        get() = when (this) {
            is QuizStep.Question -> Triple(key, stage::class, helped)
            is QuizStep.Book -> QuizStep.Book::class to book.key
            is QuizStep.Finished -> this
            QuizStep.Loading, QuizStep.Closed -> this
        }

    /** Hands over whatever has changed in the field since the last time. */
    private fun keepTyped() {
        if (editor.keep()) mutableState.update { it.copy(problem = null) }
    }

    private suspend fun readStep(): QuizStep {
        // Text typed just before leaving may still be on its way, and the round must not be read without it.
        // A failure has its own notice.
        drafts.save()
        val session = sessions.resume(ItemKind.EXERCISE)
        round = session
        editor.forgetOthers(session?.current?.takeIf { it.phase == OccurrencePhase.QUESTION }?.key)
        if (session == null) return QuizStep.Closed
        val attempts = sessions.attempts(session.id)
        val undoable = session.undoable(attempts)
        val question = session.current ?: return QuizStep.Finished(finished(session, attempts, undoable))
        // A graded sentence stays on the screen even if it has been withdrawn since.
        val (exercise, revision) = library.exercisesById(listOf(question.item.id)).getValue(question.item.id)
        val target = exercise.formIds.first()
        val title = library.formTitles(listOf(target)).getValue(target)
        val unfolded = question.openBookForms
        if (unfolded != null) return QuizStep.Book(book(question.key, title, unfolded))

        val permission = library.hintPermission(exercise.id, revision)
        val stage = stage(question, attempts, exercise, title)
        val isAnswered = stage is QuizStage.Answered
        val cue = cues()[exercise.id]
        val tenseChoice = cue?.tenseChoice
        val asksForTense = tenseChoice != null || InSentence.hidesTense(exercise.id)
        val hidesTense = asksForTense || session.filter.hideCategory && permission.canHideCategory
        val hidesPerson = session.filter.hidePerson && permission.canHidePerson && !isAnswered
        val (before, after) = exercise.sentenceEs.split(Exercise.GAP, limit = 2)
        val verbChoice = session.filter.verbChoice.ifEmpty { cue?.verbChoice.orEmpty() }
            .takeIf { title.verb.lemma in it && !isAnswered }
        return QuizStep.Question(
            key = question.key,
            pl = exercise.pl,
            before = before,
            after = after,
            lemma = verbChoice?.joinToString(" / ") ?: title.verb.lemma,
            isPronominal = title.verb.pronominal == true,
            tense = when {
                isAnswered -> Hint.Shown(title.slot.category)
                tenseChoice != null -> Hint.Choice(tenseChoice)
                hidesTense -> Hint.Hidden
                else -> Hint.Shown(title.slot.category)
            },
            person = if (hidesPerson) Hint.Hidden else Hint.Shown(title.slot.category.pronouns(title.slot.person)),
            marks = session.questions.map {
                when (it.phase) {
                    OccurrencePhase.QUESTION, OccurrencePhase.REVEALED -> Mark.WAITING
                    OccurrencePhase.CHECKED, OccurrencePhase.DONE -> Mark.GRADED
                    OccurrencePhase.SKIPPED -> Mark.SKIPPED
                }
            },
            graded = attempts.size,
            correctionsOnly = session.correctionsOnly,
            stage = stage,
            helped = question.helped,
            undoable = undoable,
            permission = permission,
            asksForTense = asksForTense,
            guideId = cue?.guideId,
        )
    }

    /** Without the guides a quiz still works, only with the hints of any other sentence. */
    private suspend fun cues(): Map<String, QuizCue> = cues ?: try {
        quizCues(grammar.guides()).also { cues = it }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyMap()
    }

    private suspend fun stage(question: SessionQuestion, attempts: List<Attempt>, exercise: Exercise, title: FormTitle): QuizStage {
        val isGraded = when (question.phase) {
            OccurrencePhase.QUESTION -> return when (question.answerMethod) {
                AnswerMethod.TYPED -> QuizStage.Typing(editor.fieldFor(question))
                // Quizzes offer no other method.
                else -> QuizStage.InMind
            }
            OccurrencePhase.REVEALED -> false
            OccurrencePhase.CHECKED -> true
            OccurrencePhase.DONE, OccurrencePhase.SKIPPED -> error("The quiz stands at a finished question")
        }
        return QuizStage.Answered(
            sentence = FilledSentence.of(exercise.sentenceEs, question.answers.first()),
            answers = question.answers,
            whyPl = exercise.whyPl,
            feedback = if (isGraded) {
                library.feedback(question, attempts.single { it.occurrence == question.key }, title)
            } else {
                null
            },
            hasBuild = isGraded && library.builds(title.slot.formId).any { build ->
                question.answers.any { build.explains(it, title.verb) }
            },
        )
    }

    private suspend fun book(question: OccurrenceKey, title: FormTitle, unfolded: Set<String>): PracticeStep.Book {
        val tenses = library.verbEntry(title.verb.id)?.tensesWithForms.orEmpty()
        return PracticeStep.Book(
            key = question,
            // The verb of a question stays in the library, at least as withdrawn.
            page = checkNotNull(library.bookPage(title.verb.id, title.slot.category)),
            questionForm = title.slot.formId,
            openForms = unfolded,
            hasOtherTenses = tenses.size > 1,
        )
    }

    private suspend fun finished(session: Session, attempts: List<Attempt>, undoable: OccurrenceKey?): PracticeStep.Finished {
        val questions = session.questions.associateBy { it.key }
        val answered = attempts.map { it.item.id }.distinct()
        val targets = library.exercisesById(answered).mapValues { it.value.exercise.formIds.first() }
        val titles = library.formTitles(targets.values)
        val summary = RoundSummary.of(attempts) { titles.getValue(targets.getValue(questions.getValue(it).item.id)).slot.category }
        val missed = summary.toRepeat.map { questions.getValue(it).item.id }
        return PracticeStep.Finished(
            summary = summary,
            toRepeat = missed.map { CardName(titles.getValue(targets.getValue(it)), pronoun = null) },
            skipped = session.questions.count { it.phase == OccurrencePhase.SKIPPED },
            overview = overviewAfter(session.filter).first(),
            filter = session.filter,
            undoable = undoable,
            today = todayProgress(progress, settings).first(),
        )
    }

    /** A summary stays on screen for a long time, and what can be asked next may change under it. */
    private fun withCurrentOverview(state: QuizPlayState): Flow<QuizPlayState> {
        val step = state.step as? QuizStep.Finished ?: return flowOf(state)
        val result = step.result
        // Numbers that cannot be read again stay as they were read with the results.
        return combine(overviewAfter(result.filter).catch { emit(result.overview) }, todayProgress(progress, settings)) { overview, today ->
            state.copy(step = QuizStep.Finished(result.copy(overview = overview, today = today)))
        }
    }

    private fun overviewAfter(finished: SessionFilter): Flow<PracticeOverview> =
        settings.settings.map { it.roundSize }.distinctUntilChanged()
            .flatMapLatest { size -> sessions.overview(ItemKind.EXERCISE, finished, size) }

    private companion object {
        /** The same limit Android uses to tell a double tap from two taps. */
        val DOUBLE_TAP = 300.milliseconds
    }
}
