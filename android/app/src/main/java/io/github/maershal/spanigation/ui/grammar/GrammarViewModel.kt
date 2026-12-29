package io.github.maershal.spanigation.ui.grammar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.gapquiz.GrammarOverview
import io.github.maershal.spanigation.domain.gapquiz.GrammarReviewRepository
import io.github.maershal.spanigation.domain.gapquiz.GuideReviews
import io.github.maershal.spanigation.domain.gapquiz.NoGrammarReviews
import io.github.maershal.spanigation.domain.grammar.GrammarBlock
import io.github.maershal.spanigation.domain.grammar.GrammarGuide
import io.github.maershal.spanigation.domain.grammar.GrammarRepository
import io.github.maershal.spanigation.domain.grammar.GuideProgressRepository
import io.github.maershal.spanigation.domain.grammar.NoGuideProgress
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.PracticeOverview
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionRepository
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.speech.Speaker
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GrammarGuideState(
    val content: GrammarContent = GrammarContent.Loading,
    /** The phone has a suitable voice. */
    val canListen: Boolean = false,
    /** Asks the screen to navigate once. */
    val opensQuiz: Boolean = false,
    /** The quiz could not be stored, so nothing has started. */
    val startFailed: Boolean = false,
    /** Marked by the owner. Scrolling to the end marks nothing. */
    val isRead: Boolean = false,
    /** The last change of [isRead] could not be stored. */
    val readSaveFailed: Boolean = false,
    /** Its questions "Jakie słowo pasuje?", or null without any or until they are known. */
    val reviews: GuideReviews? = null,
    /** Its questions come back in the repetitions of grammar. */
    val isTracked: Boolean = false,
    /** The last change of [isTracked] could not be stored. */
    val trackSaveFailed: Boolean = false,
)

sealed interface GrammarContent {
    data object Loading : GrammarContent

    data object Failed : GrammarContent

    /** [verbs] are those related ones that can be opened. */
    data class Ready(val guide: GrammarGuide, val verbs: List<Verb>, val quiz: QuizOffer) : GrammarContent
}

/** What the card at the sentences of a guide can do now. */
sealed interface QuizOffer {
    /** The guide was opened from a round, which has to be finished first. */
    data object AfterRound : QuizOffer

    /** The library has none of the sentences yet. */
    data object NotImported : QuizOffer

    /** The library has them, but every verb or form is switched off in practice. */
    data object SwitchedOff : QuizOffer

    data class Ready(val sentences: Int) : QuizOffer

    /** All have been answered and wait for their day. */
    data class Done(val nextDueDay: LocalDate) : QuizOffer

    /** Some quiz has been left open, maybe about another topic. Only one can be. */
    data class Open(val question: Int, val questions: Int) : QuizOffer
}

interface GrammarGuideActions {
    fun listen(text: String)

    /** A sentence has been replaced on the screen, so it must not be read any longer. */
    fun stopListening()

    fun startQuiz()

    fun setRead(isRead: Boolean)

    fun setTracked(isTracked: Boolean)

    fun retry()
}

/** One guide. With [isInRound] it offers no quiz, because it lies on top of a round. Reading it changes nothing but its own marks. */
@OptIn(ExperimentalCoroutinesApi::class)
class GrammarViewModel(
    private val guideId: String,
    private val isInRound: Boolean,
    private val grammar: GrammarRepository,
    private val library: LibraryRepository,
    private val sessions: SessionRepository,
    private val speaker: Speaker,
    private val progress: GuideProgressRepository = NoGuideProgress,
    private val reviews: GrammarReviewRepository = NoGrammarReviews,
) : ViewModel(), GrammarGuideActions {
    private data class Command(val opensQuiz: Boolean = false, val failed: Boolean = false)

    private val attempt = MutableStateFlow(0)
    private val command = MutableStateFlow(Command())
    private val readSaveFailed = MutableStateFlow(false)
    private val trackSaveFailed = MutableStateFlow(false)
    private var busy = false

    private val content: Flow<GrammarContent> = attempt.flatMapLatest {
        flow<GrammarContent> {
            val guide = grammar.guides().first { it.id == guideId }
            val verbs = library.changes.map { guide.relatedVerbs.mapNotNull { library.verbEntry(it)?.verb } }
            emitAll(combine(verbs, offers(guide.quiz)) { known, quiz -> GrammarContent.Ready(guide, known, quiz) })
        }.catch { emit(GrammarContent.Failed) }
    }

    /** The guide can be read before its repetitions are known, and also when they cannot be. */
    private val overview: Flow<GrammarOverview>
        get() = reviews.overview.onStart { emit(GrammarOverview()) }.catch { emit(GrammarOverview()) }

    val state: StateFlow<GrammarGuideState> = combine(
        content, speaker.isAvailable, command, progress.readIds, readSaveFailed,
    ) { content, canListen, command, readIds, readSaveFailed ->
        GrammarGuideState(content, canListen, command.opensQuiz, command.failed, guideId in readIds, readSaveFailed)
    }.combine(combine(overview, trackSaveFailed, ::Pair)) { state, (overview, failed) ->
        state.copy(reviews = overview.guides[guideId], isTracked = guideId in overview.tracked, trackSaveFailed = failed)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GrammarGuideState())

    private fun offers(quiz: GrammarBlock.InlineQuizRef?): Flow<QuizOffer> = when {
        quiz == null || isInRound -> flowOf(QuizOffer.AfterRound)
        else -> sessions.overview(ItemKind.EXERCISE, quiz.filter, quiz.exerciseIds.size).map { offer(quiz, it) }
    }

    private suspend fun offer(quiz: GrammarBlock.InlineQuizRef, overview: PracticeOverview): QuizOffer {
        val open = overview.open
        val nextDueDay = overview.nextDueDay
        return when {
            quiz.exerciseIds.none { library.exercise(it) != null } -> QuizOffer.NotImported
            open != null -> QuizOffer.Open(open.position + 1, open.questions.size)
            overview.available > 0 -> QuizOffer.Ready(overview.nextRoundSize)
            nextDueDay != null -> QuizOffer.Done(nextDueDay)
            else -> QuizOffer.SwitchedOff
        }
    }

    override fun startQuiz() {
        val quiz = (state.value.content as? GrammarContent.Ready)?.guide?.quiz ?: return
        if (busy || isInRound) return
        busy = true
        viewModelScope.launch {
            command.value = try {
                val request = SessionRequest(
                    ItemKind.EXERCISE, quiz.filter, answerMethod = AnswerMethod.TYPED, maxQuestions = quiz.exerciseIds.size,
                )
                Command(opensQuiz = sessions.start(request) !is StartResult.NothingToAsk)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Command(failed = true)
            } finally {
                busy = false
            }
        }
    }

    fun quizOpened() = command.update { it.copy(opensQuiz = false) }

    override fun setRead(isRead: Boolean) = store(readSaveFailed) { progress.setRead(guideId, isRead) }

    override fun setTracked(isTracked: Boolean) = store(trackSaveFailed) { reviews.setTracked(guideId, isTracked) }

    private fun store(failed: MutableStateFlow<Boolean>, change: suspend () -> Unit) {
        viewModelScope.launch {
            failed.value = try {
                change()
                false
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                true
            }
        }
    }

    /** A late tap may still carry a text that is not shown any more. */
    override fun listen(text: String) {
        val guide = (state.value.content as? GrammarContent.Ready)?.guide ?: return
        if (text in guide.audible) speaker.toggle(text)
    }

    override fun stopListening() = speaker.stop()

    override fun retry() {
        attempt.value++
    }

    override fun onCleared() = speaker.stop()
}

/**
 * The practice set does not count here: whoever reads about a tense wants its sentences. A tense is hidden only in
 * sentences for which the owner has allowed it, as in any quiz, and always where choosing it is the point: see QuizCue.
 */
private val GrammarBlock.InlineQuizRef.filter
    get() = SessionFilter(
        forms = FormFilter(withAdvanced = true),
        hideCategory = true,
        exerciseIds = exerciseIds.toSet(),
        verbChoice = verbChoice.toSet(),
    )
