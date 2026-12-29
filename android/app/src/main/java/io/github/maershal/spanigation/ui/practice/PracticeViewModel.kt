package io.github.maershal.spanigation.ui.practice

import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.Attempt
import io.github.maershal.spanigation.domain.learning.DistractorPicker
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
import io.github.maershal.spanigation.domain.library.BookPage
import io.github.maershal.spanigation.domain.library.BookRow
import io.github.maershal.spanigation.domain.library.ExplainedAnswer
import io.github.maershal.spanigation.domain.library.FormHint
import io.github.maershal.spanigation.domain.library.FormTitle
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.library.ShownExample
import io.github.maershal.spanigation.domain.library.verbMarks
import io.github.maershal.spanigation.domain.settings.AccentPolicy
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.settings.Settings
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.domain.speech.Heard
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.domain.speech.SpeechInput
import io.github.maershal.spanigation.ui.progress.todayProgress
import java.io.IOException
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
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Shows the open practice round. The database is the only source of truth: every command is stored first
 * and then the round is read again, so a restart at any moment leads back to the same screen.
 *
 * [drafts] outlives the screen, so that the last keystrokes are stored even when the screen closes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PracticeViewModel(
    private val sessions: SessionRepository,
    private val reviews: ReviewRepository,
    private val library: LibraryRepository,
    private val settings: SettingsRepository,
    private val progress: ProgressRepository,
    private val drafts: DraftKeeper,
    private val speaker: Speaker,
    private val speech: SpeechInput,
    private val time: TimeSource = TimeSource.Monotonic,
) : ViewModel(), PracticeActions {
    private val mutableState = MutableStateFlow(
        PracticeState(
            canListen = speaker.isAvailable.value,
            isSearchingVoice = speaker.isSearching.value,
            speech = SpeechState(speech.support.value),
        ),
    )
    val state: StateFlow<PracticeState> = mutableState.flatMapLatest(::withCurrentOverview)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PracticeState())

    private var round: Session? = null
    private val editor = AnswerEditor(drafts)

    private var busy = false
    private var failedCommand: suspend () -> Unit = {}
    private var shownAt: TimeMark = time.markNow()

    // Not stored: after a restart the hint is folded again, while the help it gave stays recorded.
    private var hinted: Hinted? = null

    /** The question that has already had its chance to correct an accent. */
    private var accentRetried: OccurrenceKey? = null

    /** What "Kolejny przykład" has led to. Without it the round itself decides which sentence comes first. */
    private var chosenExample: ChosenExample? = null

    private data class ChosenExample(val question: OccurrenceKey, val index: Int)

    private data class Hinted(val question: OccurrenceKey, val withOpening: Boolean)

    /** The audio question that has been read aloud already. */
    private var heard: OccurrenceKey? = null

    /** Kept until the library changes, so that unfolding a person does not read the whole page again. */
    private var loadedBook: LoadedBook? = null

    /** Null while changes of the library are not followed; nothing may be kept then. */
    private var libraryVersion: Int? = null

    private class LoadedBook(val verbId: String, val page: BookPage, val hasOtherTenses: Boolean)

    init {
        // Read before the first card, which must not show for a moment what the options hide.
        execute { useOptions(settings.settings.first()) }
        viewModelScope.launch { settings.settings.collect(::useOptions) }
        viewModelScope.launch {
            // A library that cannot be read is reported by the commands.
            library.changes.catch { }.collect {
                libraryVersion = (libraryVersion ?: 0) + 1
                loadedBook = null
            }
            libraryVersion = null
            loadedBook = null
        }
        viewModelScope.launch {
            // Read together below, because one of them may be delivered with an old value of the other.
            combine(speaker.isAvailable, speaker.isSearching) { _, _ -> }.collect { useVoice() }
        }
        viewModelScope.launch {
            speech.support.collect { support ->
                mutableState.update { it.copy(speech = it.speech.copy(support = support)).withVoiceOnCard() }
            }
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
            mutableState.map { ((it.step as? PracticeStep.Card)?.stage as? CardStage.Typing)?.field }
                .distinctUntilChanged { old, new -> old === new }
                .collectLatest { field ->
                    if (field != null) {
                        snapshotFlow { field.text.toString() to field.selection.end }
                            .collect { keepTyped() }
                    }
                }
        }
    }

    override fun setMethod(method: AnswerMethod) {
        val session = round ?: return
        // Chosen again for the same question, it is read again.
        heard = null
        command {
            if (sessions.setAnswerMethod(session.id, method)) settings.setAnswerMethod(method)
        }
    }

    override fun reveal(question: OccurrenceKey) {
        stopMicrophone()
        val shownAs = (mutableState.value.step as? PracticeStep.Card)?.stage?.method ?: return
        command { sessions.reveal(question, shownAs) }
    }

    override fun rate(question: OccurrenceKey, knewIt: Boolean) =
        command { reviews.grade(question, Answer.SelfAssessed(knewIt)) }

    override fun choose(question: OccurrenceKey, option: String) = command { reviews.grade(question, Answer.Chosen(option)) }

    override fun undo(question: OccurrenceKey) = command { reviews.undoLast(question) }

    override fun speak(question: OccurrenceKey) {
        val card = mutableState.value.step as? PracticeStep.Card ?: return
        if (card.key != question || card.stage != CardStage.Speaking || busy) return
        if (mutableState.value.speech.isListening) return speech.finish()
        // The phone must not hear itself.
        speaker.stop()
        showSpeech(isListening = true)
        speech.listen { heard ->
            when (heard) {
                is Heard.Words -> {
                    showSpeech()
                    execute {
                        if (reviews.grade(question, Answer.Spoken(heard.candidates)) == GradingResult.NotHeard) {
                            showSpeech(SpeechProblem.NOT_HEARD, heard.candidates.first())
                        }
                    }
                }
                Heard.Nothing -> showSpeech(SpeechProblem.SILENCE)
                Heard.NoPermission -> showSpeech(SpeechProblem.NO_PERMISSION)
                Heard.Failed -> showSpeech(SpeechProblem.FAILED)
            }
        }
    }

    override fun confirmSpoken(question: OccurrenceKey) {
        val card = mutableState.value.step as? PracticeStep.Card ?: return
        val speech = mutableState.value.speech
        if (card.key != question || card.stage != CardStage.Speaking || speech.isListening) return
        if (speech.problem != SpeechProblem.NOT_HEARD || speech.heard == null) return
        command { reviews.grade(question, Answer.SpokenConfirmed) }
    }

    override fun refuseMicrophone(question: OccurrenceKey) {
        if ((mutableState.value.step as? PracticeStep.Card)?.key == question) showSpeech(SpeechProblem.NO_PERMISSION)
    }

    /** Also when the app goes to the background. */
    fun stopMicrophone() {
        speech.cancel()
        mutableState.update { it.copy(speech = it.speech.copy(isListening = false)) }
    }

    private fun showSpeech(problem: SpeechProblem? = null, heard: String? = null, isListening: Boolean = false) =
        mutableState.update { it.copy(speech = SpeechState(it.speech.support, isListening, problem, heard)) }

    override fun downloadSpeech() = speech.download()

    override fun hint(question: OccurrenceKey) {
        if (round?.current?.key != question) return
        // Decided before the command, because a repeated one must not go a step further.
        val next = Hinted(question, withOpening = hinted?.question == question)
        command {
            if (!next.withOpening || sessions.recordHelp(question)) hinted = next
        }
    }

    /** The table of endings nearly gives a regular form away, so the help is stored before anything is shown. */
    override fun openCheatSheet(question: OccurrenceKey) = command {
        stopMicrophone()
        sessions.recordHelp(question)
        mutableState.update { it.copy(cheatSheet = question) }
    }

    override fun closeCheatSheet() = mutableState.update { it.copy(cheatSheet = null) }

    override fun showMeaning(question: OccurrenceKey) = mutableState.update { it.copy(meaningShown = question) }

    override fun showInfinitive(question: OccurrenceKey) = mutableState.update { it.copy(infinitiveShown = question) }

    private fun useVoice() {
        mutableState.update {
            it.copy(canListen = speaker.isAvailable.value, isSearchingVoice = speaker.isSearching.value).withVoiceOnCard()
        }
        readQuestion()
    }

    /** While a voice is still being looked for, an audio card must not give its text away. Speech follows the same rule. */
    private fun PracticeState.withVoiceOnCard(): PracticeState =
        copy(step = (step as? PracticeStep.Card)?.withVoice(canListen || isSearchingVoice)?.withSpeech(speech.mayWork) ?: step)

    /** Once for every audio question, as soon as there is a voice. Coming back from the book does not repeat it. */
    private fun readQuestion() {
        val card = mutableState.value.step as? PracticeStep.Card ?: return
        // Asked directly, because the state may not know yet that the voice is being confirmed again.
        if (card.stage != CardStage.AudioOnly || !speaker.isAvailable.value || heard == card.key) return
        heard = card.key
        speaker.toggle(card.spoken)
    }

    private fun useOptions(options: Settings) = mutableState.update { it.copy(options = options) }

    override fun setHideTranslation(isHidden: Boolean) = store { setHideTranslation(isHidden) }

    override fun setAccentPolicy(policy: AccentPolicy) = store { setAccentPolicy(policy) }

    override fun setSpeechRate(rate: Float) = store { setSpeechRate(rate) }

    override fun setAutoPlayTts(isOn: Boolean) = store { setAutoPlayTts(isOn) }

    override fun setRoundSize(size: Int) = store { setRoundSize(size) }

    override fun setNewPerDay(limit: Int?) = store { setNewPerDay(limit) }

    private fun store(change: suspend SettingsRepository.() -> Unit) {
        viewModelScope.launch {
            val failed = try {
                settings.change()
                false
            } catch (_: IOException) {
                true
            }
            mutableState.update { it.copy(optionFailed = failed) }
        }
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

    override fun openBook(question: OccurrenceKey) = command {
        // The book covers the field, so the very last keystroke has to be stored first. If that fails,
        // the card stays with a notice of its own.
        keepTyped()
        if (drafts.save()) sessions.openBook(question)
    }

    override fun setUnfolded(question: OccurrenceKey, formId: String, isUnfolded: Boolean) =
        command { sessions.setUnfolded(question, formId, isUnfolded) }

    override fun closeBook(question: OccurrenceKey) = command { sessions.closeBook(question) }

    override fun setFormInPractice(formId: String, isIn: Boolean) =
        command { library.setInPractice(PracticeTarget.FORM, formId, isIn) }

    override fun setFavorite(verbId: String, isFavorite: Boolean) = command { library.setFavorite(verbId, isFavorite) }

    /** A late tap may still carry a text of the screen before. */
    override fun listen(text: String) {
        if (text !in mutableState.value.step.audible) return
        stopMicrophone()
        speaker.toggle(text)
    }

    override fun onCleared() {
        keepTyped()
        speaker.stop()
        speech.cancel()
    }

    override fun next(question: OccurrenceKey) = command { sessions.advance(question) }

    /** Nothing is stored, so this is no command: it neither waits for one nor holds back the next. */
    override fun nextExample(question: OccurrenceKey) {
        val card = mutableState.value.step as? PracticeStep.Card ?: return
        if (card.key != question || card.example == null) return
        val next = ChosenExample(question, (card.exampleIndex + 1) % card.examples.size)
        chosenExample = next
        speaker.stop()
        mutableState.update { it.copy(step = card.copy(exampleIndex = next.index)) }
    }

    /** Mistakes come from the set of the finished round; a new round takes the set chosen now. */
    override fun startAnother(correctionsOnly: Boolean) {
        val finished = round ?: return
        command {
            val chosen = settings.settings.first()
            val filter = if (correctionsOnly) finished.filter else SessionFilter(chosen.practiceSet)
            // A sniper round is typed whatever the user has chosen, so a new round goes back to that choice.
            val method = if (finished.filter.isSniper && !correctionsOnly) chosen.answerMethod else finished.answerMethod
            sessions.start(
                SessionRequest(ItemKind.FORM, filter, correctionsOnly, method, chosen.roundSize, chosen.newPerDay),
            )
        }
    }

    override fun finish() {
        val finished = round ?: return
        command { sessions.close(finished.id) }
    }

    override fun retry() = execute(failedCommand)

    override fun retryDraft(question: OccurrenceKey) = drafts.retry(question)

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

    private fun show(read: PracticeStep) {
        val previous = mutableState.value.step
        val step = mutableState.value.copy(step = read).withVoiceOnCard().step
        if (step != previous) {
            speaker.stop()
            stopMicrophone()
            if (step.isAnotherQuestionThan(previous)) showSpeech()
            // Persons in the book may be compared as fast as the user likes.
            val isSameBook = step is PracticeStep.Book && previous is PracticeStep.Book && step.key == previous.key
            if (!isSameBook) shownAt = time.markNow()
        }
        val state = mutableState.updateAndGet { it.copy(step = step, failed = false) }
        // Only the moment of answering counts. Coming back from the book or opening the screen again is not one.
        if (state.canListen && step is PracticeStep.Card && step.isAnswerTo(previous)) {
            // An audio card is made for listening, whatever the option says about the others.
            if (state.options.autoPlayTts || step.stage.method == AnswerMethod.AUDIO_ONLY) speaker.toggle(step.spoken)
        }
        readQuestion()
    }

    private fun PracticeStep.isAnotherQuestionThan(previous: PracticeStep): Boolean =
        (this as? PracticeStep.Card)?.let { it.key to it.stage::class } != (previous as? PracticeStep.Card)?.let { it.key to it.stage::class }

    private fun PracticeStep.Card.isAnswerTo(previous: PracticeStep): Boolean =
        previous is PracticeStep.Card && previous.key == key && !previous.stage.isAnswered && stage.isAnswered

    /** Hands over whatever has changed in the field since the last time. */
    private fun keepTyped() {
        if (editor.keep()) mutableState.update { it.copy(problem = null) }
    }

    private suspend fun readStep(): PracticeStep {
        // Text typed just before leaving may still be on its way, and the round must not be read without it.
        // A failure has its own notice.
        drafts.save()
        val session = sessions.resume(ItemKind.FORM)
        round = session
        val typing = session?.current?.takeIf { it.phase == OccurrencePhase.QUESTION }?.key
        editor.forgetOthers(typing)
        if (session == null) return PracticeStep.Closed
        val attempts = sessions.attempts(session.id)
        val titles = library.formTitles(session.questions.map { it.item.id })
        val undoable = session.undoable(attempts)
        val question = session.current ?: return finished(session, attempts, titles, undoable)
        val title = titles.getValue(question.item.id)
        if (question.openBookForms != null) {
            val book = readBook(title.verb.id, title.slot.category)
            return PracticeStep.Book(question.key, book.page, question.item.id, question.openBookForms, book.hasOtherTenses)
        }
        // Also after revealing, because a question without options is then stored as one asked in mind.
        val options = if (session.answerMethod == AnswerMethod.MULTIPLE_CHOICE) options(session, question, title) else null
        val stage = stage(question, attempts, title, options)
        val lacksOptions = session.answerMethod == AnswerMethod.MULTIPLE_CHOICE && options == null &&
            stage.method == AnswerMethod.IN_MIND
        val examples = if (stage.isAnswered) examples(question) else emptyList()
        return PracticeStep.Card(
            key = question.key,
            title = title,
            pronoun = question.pronoun,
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
            isSniper = session.filter.isSniper,
            helped = question.helped,
            variety = Variety.of(titles.values.map { it.slot }),
            hint = hint(question, title),
            undoable = undoable,
            chosenMethod = session.answerMethod,
            fallback = Fallback.NO_OPTIONS.takeIf { lacksOptions },
            examples = examples,
            exampleIndex = if (examples.isEmpty()) 0 else exampleIndex(session, question.key, examples.size),
        )
    }

    /** The answers of a question are kept since the start of the round, and no sentence may contradict them. */
    private suspend fun examples(question: SessionQuestion): List<ShownExample> =
        library.examplesForForm(question.item.id).filter { it.answer in question.answers }.map { ShownExample.of(it) }

    /** Follows the round, so that a resumed card shows the same sentence and another round may show another one. */
    private fun exampleIndex(session: Session, question: OccurrenceKey, count: Int): Int =
        chosenExample?.takeIf { it.question == question && it.index < count }?.index
            ?: (session.seed + question.position).mod(count)

    /** Null when the library has too few other forms. */
    private suspend fun options(session: Session, question: SessionQuestion, title: FormTitle): List<String>? =
        DistractorPicker.options(
            target = title.slot,
            answers = question.answers,
            sameVerb = library.verbEntry(title.verb.id)?.forms.orEmpty(),
            otherVerbs = library.formsLike(title.slot, SIMILAR_FORMS),
            random = DistractorPicker.random(session, question.key.position),
        )

    private suspend fun hint(question: SessionQuestion, title: FormTitle): FormHint? {
        val asked = hinted?.takeIf { it.question == question.key && question.phase != OccurrencePhase.CHECKED } ?: return null
        val answer = question.answers.first()
        return FormHint.of(title.verb.lemma, answer, explanation(title, answer)?.change, asked.withOpening)
    }

    /** From the page of the book, which leaves out explanations that do not lead to the answer. */
    private suspend fun explanation(title: FormTitle, answer: String): ExplainedAnswer? {
        val row = readBook(title.verb.id, title.slot.category).page.rows.find { it.slot == title.slot }
        return (row as? BookRow.Form)?.answers?.find { it.answer == answer }?.takeIf { it.build != null }
    }

    private suspend fun readBook(verbId: String, tense: VerbCategory): LoadedBook {
        loadedBook?.takeIf { it.verbId == verbId && it.page.category == tense }?.let { return it }
        val version = libraryVersion
        // The verb of a question stays in the library, at least as withdrawn.
        val page = checkNotNull(library.bookPage(verbId, tense))
        val tenses = library.verbEntry(verbId)?.tensesWithForms.orEmpty()
        return LoadedBook(verbId, page, hasOtherTenses = tenses.size > 1).also {
            // Something may have changed while it was being read.
            if (version != null && version == libraryVersion) loadedBook = it
        }
    }

    private suspend fun stage(
        question: SessionQuestion,
        attempts: List<Attempt>,
        title: FormTitle,
        options: List<String>?,
    ): CardStage =
        when (question.phase) {
            OccurrencePhase.QUESTION -> when (question.answerMethod) {
                AnswerMethod.IN_MIND -> CardStage.InMind
                AnswerMethod.TYPED -> CardStage.Typing(editor.fieldFor(question))
                AnswerMethod.MULTIPLE_CHOICE -> if (options == null) CardStage.InMind else CardStage.Choosing(options)
                // [PracticeStep.Card.withVoice] has the last word.
                AnswerMethod.AUDIO_ONLY -> CardStage.AudioOnly
                // As above, [PracticeStep.Card.withSpeech].
                AnswerMethod.SPOKEN -> CardStage.Speaking
            }
            OccurrencePhase.REVEALED -> CardStage.Revealed(
                question.answers, question.answerMethod, explanation(title, question.answers.first()),
            )
            OccurrencePhase.CHECKED -> CardStage.Checked(
                answers = question.answers,
                feedback = library.feedback(question, attempts.single { it.occurrence == question.key }, title),
                choice = question.draft.text.takeIf { question.answerMethod == AnswerMethod.MULTIPLE_CHOICE }
                    ?.let { picked -> choice(options.orEmpty(), picked, question.answers) },
                explanation = explanation(title, question.answers.first()),
                method = question.answerMethod,
            )
            OccurrencePhase.DONE, OccurrencePhase.SKIPPED -> error("The round stands at a finished question")
        }

    /** The library may have changed since the answer, but what was picked and what is right have to be there. */
    private fun choice(options: List<String>, picked: String, answers: List<String>): Choice {
        val needed = listOf(answers.first(), picked).distinct()
        return Choice(if (options.containsAll(needed)) options else needed, picked)
    }

    private suspend fun finished(
        session: Session,
        attempts: List<Attempt>,
        titles: Map<String, FormTitle>,
        undoable: OccurrenceKey?,
    ): PracticeStep.Finished {
        val questions = session.questions.associateBy { it.key }
        val summary = RoundSummary.of(attempts) { titles.getValue(questions.getValue(it).item.id).slot.category }
        return PracticeStep.Finished(
            summary = summary,
            toRepeat = summary.toRepeat.map { key ->
                val question = questions.getValue(key)
                CardName(titles.getValue(question.item.id), question.pronoun)
            },
            skipped = session.questions.count { it.phase == OccurrencePhase.SKIPPED },
            overview = overviewAfter(session.filter).first(),
            filter = session.filter,
            undoable = undoable,
            today = todayProgress(progress, settings).first(),
        )
    }

    /** A summary stays on screen for a long time, and what can be practised next may change under it. */
    private fun withCurrentOverview(state: PracticeState): Flow<PracticeState> {
        val step = state.step as? PracticeStep.Finished ?: return flowOf(state)
        // Numbers that cannot be read again stay as they were read with the results.
        return combine(overviewAfter(step.filter).catch { emit(step.overview) }, todayProgress(progress, settings)) { overview, today ->
            state.copy(step = step.copy(overview = overview, today = today))
        }
    }

    /** What [startAnother] can offer after a round with the [finished] filter. */
    private fun overviewAfter(finished: SessionFilter): Flow<PracticeOverview> =
        settings.settings.map { Triple(SessionFilter(it.practiceSet), it.roundSize, it.newPerDay) }.distinctUntilChanged()
            .flatMapLatest { (chosen, roundSize, newPerDay) ->
                val next = sessions.overview(ItemKind.FORM, chosen, roundSize, newPerDay)
                if (chosen == finished) {
                    next
                } else {
                    combine(next, sessions.overview(ItemKind.FORM, finished, roundSize)) { new, old -> new.copy(toFix = old.toFix) }
                }
            }

    private companion object {
        /** A few more than needed, because some may be spelled like the answer. */
        const val SIMILAR_FORMS = 8

        /** The same limit Android uses to tell a double tap from two taps. */
        val DOUBLE_TAP = 300.milliseconds
    }
}
