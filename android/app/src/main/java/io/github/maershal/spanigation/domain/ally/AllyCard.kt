package io.github.maershal.spanigation.domain.ally

import io.github.maershal.spanigation.domain.grammar.TextSpan
import io.github.maershal.spanigation.domain.library.ContentTrust

/** Whether thinking in Polish leads to the right Spanish sentence or away from it. */
enum class AllyVerdict { ALLY, TRAITOR }

/**
 * A Polish sentence with a hint taken from Polish, e.g. "od", so only *desde*. Cards with the same [cueId] share the hint
 * [cuePl], but not always the [verdict]. The phrase to notice in [answerEs] stands at [highlightStart] until
 * [highlightEnd], exclusive.
 */
data class AllyCard(
    val id: String,
    val cueId: String,
    val cuePl: List<TextSpan>,
    val promptPl: List<TextSpan>,
    val verdict: AllyVerdict,
    val answerEs: String,
    val highlightStart: Int,
    val highlightEnd: Int,
    val whyPl: List<TextSpan>,
) {
    init {
        require(id.isNotBlank() && cueId.isNotBlank() && answerEs.isNotBlank()) { "Card $id has an empty field" }
        require(highlightStart in 0..<highlightEnd && highlightEnd <= answerEs.length) { "Wrong highlight in $id" }
        for (text in listOf(cuePl, promptPl, whyPl)) {
            val whole = text.joinToString("") { it.text }
            require(whole.isNotBlank() && whole.none { it in MARKUP } && "  " !in whole) { "Wrong text in $id: $whole" }
        }
    }

    private companion object {
        const val MARKUP = "<>*_{}[]\\`"
    }
}

/** All cards of the exercise. They come with the app and never change on the phone. */
data class AllyDeck(val schemaVersion: Int, val id: String, val cards: List<AllyCard>, val trust: ContentTrust) {
    init {
        require(schemaVersion == 1) { "Unknown version of $id" }
        require(cards.isNotEmpty() && cards.map { it.id }.toSet().size == cards.size) { "$id has no cards or repeats one" }
    }
}

interface AllyRepository {
    /** Fails when the file cannot be read or breaks the format. */
    suspend fun deck(): AllyDeck
}
