package io.github.maershal.spanigation.domain.ally

/** What the user said about one card: whether to trust the Polish hint, and whether the Spanish sentence was right. */
data class AllyAnswer(val trusted: Boolean, val knewIt: Boolean)

/**
 * A round kept only in memory: it stores no attempts and changes no reviews. The cards before the current one have
 * their [answers]. [trusted] is the choice made on the current card, and only after it the card can be [isRevealed].
 */
data class AllyRound(
    val cards: List<AllyCard>,
    val answers: List<AllyAnswer> = emptyList(),
    val trusted: Boolean? = null,
    val isRevealed: Boolean = false,
) {
    init {
        require(cards.isNotEmpty() && answers.size <= cards.size) { "A round of ${cards.size} with ${answers.size} answers" }
        require(if (current == null) trusted == null else !isRevealed || trusted != null) { "Revealed before the choice" }
    }

    /** Null once every card has been rated. */
    val current: AllyCard? get() = cards.getOrNull(answers.size)

    /** Position of the last earlier card with the same hint as the current one. */
    val previousSameCue: Int?
        get() = current?.let { card -> cards.take(answers.size).indexOfLast { it.cueId == card.cueId } }?.takeIf { it >= 0 }

    val recognized: Int get() = answered.count { (card, answer) -> card.isRecognized(answer.trusted) }

    val known: Int get() = answers.count { it.knewIt }

    /** Cards worth repeating: the sentences not known, or if all were known, the hints judged wrongly. */
    val hard: List<AllyCard>
        get() {
            val unknown = answered.filter { (_, answer) -> !answer.knewIt }
            return unknown.ifEmpty { answered.filter { (card, answer) -> !card.isRecognized(answer.trusted) } }.map { it.first }
        }

    private val answered get() = cards.zip(answers)

    fun choose(trusts: Boolean): AllyRound = if (current == null || trusted != null) this else copy(trusted = trusts)

    fun reveal(): AllyRound = if (trusted == null) this else copy(isRevealed = true)

    fun rate(knewIt: Boolean): AllyRound {
        if (trusted == null || !isRevealed) return this
        return AllyRound(cards, answers + AllyAnswer(trusted, knewIt))
    }
}

/** Trusting an ally and not trusting a traitor are both right. */
fun AllyCard.isRecognized(trusted: Boolean): Boolean = trusted == (verdict == AllyVerdict.ALLY)
