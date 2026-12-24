package io.github.maershal.spanigation.data.ally

import io.github.maershal.spanigation.data.exercises.exerciseTrust
import io.github.maershal.spanigation.domain.ally.AllyCard
import io.github.maershal.spanigation.domain.ally.AllyDeck
import io.github.maershal.spanigation.domain.ally.AllyRepository
import io.github.maershal.spanigation.domain.ally.AllyVerdict
import io.github.maershal.spanigation.domain.exercises.APPROVED_EXERCISES
import io.github.maershal.spanigation.domain.grammar.TextSpan
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Reads the cards that come with the app, once. After a failure the next call tries again. */
class AssetAllyRepository(private val open: () -> InputStream) : AllyRepository {
    private val lock = Mutex()
    private var deck: AllyDeck? = null

    override suspend fun deck(): AllyDeck = lock.withLock {
        deck ?: withContext(Dispatchers.IO) {
            parseAllyDeck(open().use { it.readBytes() }.decodeToString(throwOnInvalidSequence = true))
        }.also { deck = it }
    }

    companion object {
        const val FILE_NAME = "ally-or-traitor.json"
    }
}

/** Fails on anything that the format does not know, because the file is a part of the app. */
internal fun parseAllyDeck(text: String, approved: Map<String, String> = APPROVED_EXERCISES): AllyDeck {
    val deck = Json.decodeFromString<DeckDto>(text)
    return AllyDeck(deck.schemaVersion, deck.id, deck.cards.map { it.toDomain() }, exerciseTrust(deck.id, text, approved))
}

@Serializable
private data class DeckDto(val schemaVersion: Int, val id: String, val cards: List<CardDto>)

@Serializable
private data class CardDto(
    val id: String,
    val cueId: String,
    val cuePl: List<SpanDto>,
    val promptPl: List<SpanDto>,
    val verdict: String,
    val answerEs: String,
    val highlightStart: Int,
    val highlightEnd: Int,
    val whyPl: List<SpanDto>,
) {
    fun toDomain() = AllyCard(
        id, cueId, cuePl.toDomain(), promptPl.toDomain(), AllyVerdict.valueOf(verdict), answerEs, highlightStart, highlightEnd,
        whyPl.toDomain(),
    )
}

/** Fields with a default may be left out. */
@Serializable
private data class SpanDto(val text: String, val es: Boolean = false, val bold: Boolean = false)

private fun List<SpanDto>.toDomain() = map { TextSpan(it.text, it.es, it.bold) }
