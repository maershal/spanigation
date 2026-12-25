package io.github.maershal.spanigation.ui.domino

import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.domino.DominoOutcome
import io.github.maershal.spanigation.ui.practice.Mark

data class DominoState(
    val step: DominoStep = DominoStep.Loading,
    /** Nobody has approved the text of the sentences yet. */
    val isDraft: Boolean = false,
    /** The phone has a suitable voice. */
    val canListen: Boolean = false,
)

sealed interface DominoStep {
    data object Loading : DominoStep

    data object Failed : DominoStep

    /** The library lacks the verbs of every sentence. */
    data object Empty : DominoStep

    /** The round has been left. */
    data object Closed : DominoStep

    /** The right words are only in the [solution], and only once the sentence is over. */
    data class Sentence(
        val id: String,
        val position: Int,
        val marks: List<Mark>,
        val from: Person,
        val fromLabel: String,
        val to: Person,
        val toLabel: String,
        val promptPl: String,
        val tiles: List<TileState>,
        /** Tiles with another word than at the start. It never says how many of them there should be. */
        val changed: Int,
        val panel: TilePanel?,
        val notices: List<DominoNotice>,
        /** Counts checks and hints, so that the same notice is noticed again. */
        val noticeCount: Int,
        val isChecked: Boolean,
        val solution: DominoSolution?,
    ) : DominoStep
}

/** [original] and [changed] are words as they stand in the sentence, with their punctuation. */
data class TileState(val original: String, val changed: String? = null, val needsWork: Boolean = false, val isOpen: Boolean = false)

/** What can be done with the tapped tile. Without [options] the word has no other form. */
data class TilePanel(
    val tile: Int,
    val word: String,
    val options: List<TileOption>,
    val current: String,
    val canBeTyped: Boolean,
    val isTyping: Boolean,
)

/** [shown] may begin with a capital, unlike [word]. */
data class TileOption(val word: String, val shown: String)

/** What a check or a hint has found. The words are those on the tiles, never the right ones. */
sealed interface DominoNotice {
    data class OneLeft(val word: String) : DominoNotice

    data class ManyLeft(val count: Int) : DominoNotice

    data class Stays(val word: String) : DominoNotice

    data class WrongForm(val word: String) : DominoNotice

    data class WrongAccent(val word: String) : DominoNotice

    data class LookAt(val word: String) : DominoNotice

    data object NothingToHint : DominoNotice
}

data class DominoSolution(
    val outcome: DominoOutcome,
    val sentenceEs: String,
    val targetPl: String,
    val whyPl: String,
    /** Only after the last sentence. */
    val result: DominoResult?,
    /** Guides about the sentence, maybe not all of them in the app. Their titles could point at a trap, so they are only here. */
    val guideIds: List<String> = emptyList(),
)

data class DominoResult(val solved: Int, val shown: Int, val total: Int)

/** Commands about a sentence name it, so a late tap never reaches another one. */
interface DominoActions {
    fun open(sentenceId: String, tile: Int)
    fun setTyping(isTyping: Boolean)
    fun put(sentenceId: String, tile: Int, word: String)
    fun check(sentenceId: String)
    fun hint(sentenceId: String)
    fun showAll(sentenceId: String)
    fun next(sentenceId: String)
    fun listen(text: String)
    fun newRound()
    fun finish()
    fun retry()
}
