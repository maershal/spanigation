package io.github.maershal.spanigation.ui.ally

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.ally.AllyAnswer
import io.github.maershal.spanigation.domain.ally.AllyCard
import io.github.maershal.spanigation.domain.ally.AllyDeck
import io.github.maershal.spanigation.domain.ally.AllyRepository
import io.github.maershal.spanigation.domain.ally.AllyRound
import io.github.maershal.spanigation.domain.ally.isRecognized
import io.github.maershal.spanigation.domain.ally.planAllyRound
import io.github.maershal.spanigation.domain.exercises.ExerciseGuideLinks
import io.github.maershal.spanigation.domain.library.ContentTrust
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
class AllyViewModel(
    private val repository: AllyRepository,
    private val speaker: Speaker,
    private val saved: SavedStateHandle,
    private val newSeed: () -> Long,
) : ViewModel(), AllyActions {
    private val content = MutableStateFlow(AllyState())
    private var deck: AllyDeck? = null
    private var round: AllyRound? = null

    /** The guide that the exercise was opened from. Only the first round is about it. */
    private var focusGuide: String? = saved[GUIDE_ID]
    private var shownAt = TimeSource.Monotonic.markNow()

    val state: StateFlow<AllyState> = combine(content, speaker.isAvailable) { content, canListen ->
        content.copy(canListen = canListen)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AllyState())

    init {
        load()
    }

    override fun choose(cardId: String, trusts: Boolean) = onCard(cardId) { it.choose(trusts) }

    override fun reveal(cardId: String) = onCard(cardId) { it.reveal() }

    override fun rate(cardId: String, knewIt: Boolean) = onCard(cardId) { it.rate(knewIt) }

    /** Reads only the solution on the screen: a late tap may still carry the text of an earlier card. */
    override fun listen(text: String) {
        val current = round?.takeIf { it.isRevealed }?.current ?: return
        if (text == current.answerEs) speaker.toggle(text)
    }

    override fun repeatHard() {
        val hard = round?.takeIf { it.current == null }?.hard.orEmpty()
        if (hard.isNotEmpty() && isSettled()) show(AllyRound(planAllyRound(hard, newSeed(), hard.size)))
    }

    override fun newRound() {
        val cards = deck?.cards ?: return
        if (round?.current != null || !isSettled()) return
        focusGuide = null
        saved[GUIDE_ID] = null
        show(draw(cards))
    }

    override fun retry() {
        if (content.value.step == AllyStep.Failed) load()
    }

    override fun onCleared() = speaker.stop()

    private fun load() {
        content.value = AllyState()
        viewModelScope.launch {
            try {
                val read = repository.deck()
                deck = read
                show(restore(read) ?: draw(read.cards))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                content.value = AllyState(AllyStep.Failed)
            }
        }
    }

    private fun draw(cards: List<AllyCard>) = AllyRound(
        planAllyRound(cards, newSeed(), priorityCues = focusGuide?.let(ExerciseGuideLinks::allyCuesForGuide).orEmpty()),
    )

    private fun onCard(cardId: String, change: (AllyRound) -> AllyRound) {
        val old = round?.takeIf { it.current?.id == cardId } ?: return
        val new = change(old)
        if (new != old && isSettled()) show(new)
    }

    /** False for a tap that follows a change of screen too closely: it was aimed at what had been there before. */
    private fun isSettled() = shownAt.elapsedNow() >= DOUBLE_TAP

    private fun show(new: AllyRound) {
        if (new.current != round?.current) speaker.stop()
        round = new
        keep(new)
        shownAt = TimeSource.Monotonic.markNow()
        content.value = AllyState(new.toStep(), isDraft = deck?.trust != ContentTrust.APPROVED)
    }

    private fun keep(round: AllyRound) {
        saved[CARDS] = ArrayList(round.cards.map { it.id })
        saved[TRUSTED] = (round.answers.map { it.trusted } + listOfNotNull(round.trusted)).toBooleanArray()
        saved[KNOWN] = round.answers.map { it.knewIt }.toBooleanArray()
        saved[REVEALED] = round.isRevealed
    }

    /** Null without a kept round, or when another version of the app has other cards. */
    private fun restore(deck: AllyDeck): AllyRound? {
        val ids = saved.get<ArrayList<String>>(CARDS) ?: return null
        val trusted = saved.get<BooleanArray>(TRUSTED) ?: return null
        val known = saved.get<BooleanArray>(KNOWN) ?: return null
        val cards = ids.map { id -> deck.cards.find { it.id == id } ?: return null }
        return AllyRound(
            cards = cards,
            answers = known.mapIndexed { index, knewIt -> AllyAnswer(trusted[index], knewIt) },
            trusted = trusted.getOrNull(known.size),
            isRevealed = saved[REVEALED] ?: false,
        )
    }

    private companion object {
        const val CARDS = "allyCards"
        const val TRUSTED = "allyTrusted"
        const val KNOWN = "allyKnown"
        const val REVEALED = "allyRevealed"

        /** The same limit Android uses to tell a double tap from two taps. */
        val DOUBLE_TAP = 300.milliseconds
    }
}

private fun AllyRound.toStep(): AllyStep {
    val card = current ?: return AllyStep.Finished(recognized, known, cards.size, hard)
    val choice = trusted
    val stage = when {
        choice == null -> AllyStage.Choose
        !isRevealed -> AllyStage.Recall(choice)
        else -> AllyStage.Revealed(
            trusted = choice,
            isRecognized = card.isRecognized(choice),
            verdict = card.verdict,
            answerEs = card.answerEs,
            highlightStart = card.highlightStart,
            highlightEnd = card.highlightEnd,
            whyPl = card.whyPl,
            previousSameCue = previousSameCue?.let(cards::get),
            previousSameCueNumber = previousSameCue?.plus(1),
            guideIds = ExerciseGuideLinks.guidesForAllyCue(card.cueId),
        )
    }
    val marks = cards.indices.map { if (it < answers.size) Mark.GRADED else Mark.WAITING }
    return AllyStep.Card(card.id, answers.size, marks, card.cuePl, card.promptPl, stage)
}
