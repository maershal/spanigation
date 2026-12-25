package io.github.maershal.spanigation.ui.ally

import io.github.maershal.spanigation.domain.ally.AllyCard
import io.github.maershal.spanigation.domain.ally.AllyVerdict
import io.github.maershal.spanigation.domain.grammar.TextSpan
import io.github.maershal.spanigation.ui.practice.Mark

data class AllyState(
    val step: AllyStep = AllyStep.Loading,
    /** Nobody has approved the text of the cards yet. */
    val isDraft: Boolean = false,
    /** The phone has a suitable voice. */
    val canListen: Boolean = false,
)

sealed interface AllyStep {
    data object Loading : AllyStep

    data object Failed : AllyStep

    /** The solution is only in the [stage], and only once it has been revealed. */
    data class Card(
        val id: String,
        val position: Int,
        val marks: List<Mark>,
        val cuePl: List<TextSpan>,
        val promptPl: List<TextSpan>,
        val stage: AllyStage,
    ) : AllyStep

    data class Finished(val recognized: Int, val known: Int, val total: Int, val hard: List<AllyCard>) : AllyStep
}

/** Only the last stage carries the solution, so no screen can show it or read it out too early. */
sealed interface AllyStage {
    /** To trust the Polish hint or not. */
    data object Choose : AllyStage

    /** The sentence has to be said before it is shown, so guessing between two buttons is not enough. */
    data class Recall(val trusted: Boolean) : AllyStage

    data class Revealed(
        val trusted: Boolean,
        /** The choice was right. */
        val isRecognized: Boolean,
        val verdict: AllyVerdict,
        val answerEs: String,
        val highlightStart: Int,
        val highlightEnd: Int,
        val whyPl: List<TextSpan>,
        /** The last earlier card of the round with the same hint, and its number counted from 1. */
        val previousSameCue: AllyCard? = null,
        val previousSameCueNumber: Int? = null,
        /** Guides about the hint, maybe not all of them in the app. Their titles could give the verdict away, so they are only here. */
        val guideIds: List<String> = emptyList(),
    ) : AllyStage
}

/** Commands name the card they were meant for, so a late tap never reaches another one. */
interface AllyActions {
    fun choose(cardId: String, trusts: Boolean)
    fun reveal(cardId: String)
    fun rate(cardId: String, knewIt: Boolean)
    fun listen(text: String)
    fun repeatHard()
    fun newRound()
    fun retry()
}
