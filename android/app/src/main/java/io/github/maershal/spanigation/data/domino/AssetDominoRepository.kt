package io.github.maershal.spanigation.data.domino

import io.github.maershal.spanigation.data.exercises.exerciseTrust
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.domino.DominoPair
import io.github.maershal.spanigation.domain.domino.DominoRepository
import io.github.maershal.spanigation.domain.domino.DominoSet
import io.github.maershal.spanigation.domain.domino.DominoTemplate
import io.github.maershal.spanigation.domain.domino.DominoToken
import io.github.maershal.spanigation.domain.domino.PossessedGender
import io.github.maershal.spanigation.domain.domino.PossessedNumber
import io.github.maershal.spanigation.domain.exercises.APPROVED_EXERCISES
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Reads the sentences that come with the app, once. After a failure the next call tries again. */
class AssetDominoRepository(private val open: () -> InputStream) : DominoRepository {
    private val lock = Mutex()
    private var sentences: DominoSet? = null

    override suspend fun sentences(): DominoSet = lock.withLock {
        sentences ?: withContext(Dispatchers.IO) {
            parseDominoSet(open().use { it.readBytes() }.decodeToString(throwOnInvalidSequence = true))
        }.also { sentences = it }
    }

    companion object {
        const val FILE_NAME = "domino.json"
    }
}

/** Fails on anything that the format does not know, because the file is a part of the app. */
internal fun parseDominoSet(text: String, approved: Map<String, String> = APPROVED_EXERCISES): DominoSet {
    val set = Json.decodeFromString<SetDto>(text)
    return DominoSet(set.schemaVersion, set.id, set.templates.map { it.toDomain() }, exerciseTrust(set.id, text, approved))
}

@Serializable
private data class SetDto(val schemaVersion: Int, val id: String, val templates: List<TemplateDto>)

@Serializable
private data class TemplateDto(val id: String, val tokens: List<TokenDto>, val pairs: List<PairDto>) {
    fun toDomain() = DominoTemplate(id, tokens.map { it.toDomain() }, pairs.map { it.toDomain() })
}

/** The field `type` says which one it is. Fields with a default may be left out. */
@Serializable
private sealed interface TokenDto {
    fun toDomain(): DominoToken

    @Serializable
    @SerialName("fixed")
    data class Fixed(
        val text: String,
        val choices: List<String> = emptyList(),
        val prefix: String = "",
        val suffix: String = "",
        val capitalized: Boolean = false,
    ) : TokenDto {
        override fun toDomain() = DominoToken.Fixed(text, choices, prefix, suffix, capitalized)
    }

    @Serializable
    @SerialName("reflexive")
    data class Reflexive(val prefix: String = "", val suffix: String = "", val capitalized: Boolean = false) : TokenDto {
        override fun toDomain() = DominoToken.Reflexive(prefix, suffix, capitalized)
    }

    @Serializable
    @SerialName("verb")
    data class Verb(
        val verbId: String,
        val category: String,
        val stripReflexive: Boolean = false,
        val prefix: String = "",
        val suffix: String = "",
        val capitalized: Boolean = false,
    ) : TokenDto {
        override fun toDomain() = DominoToken.Verb(
            verbId, requireNotNull(VerbCategory.fromCode(category)) { "No tense $category" }, stripReflexive, prefix, suffix, capitalized,
        )
    }

    @Serializable
    @SerialName("possessive")
    data class Possessive(
        val gender: String,
        val number: String,
        val prefix: String = "",
        val suffix: String = "",
        val capitalized: Boolean = false,
    ) : TokenDto {
        override fun toDomain() =
            DominoToken.Possessive(PossessedGender.valueOf(gender), PossessedNumber.valueOf(number), prefix, suffix, capitalized)
    }
}

@Serializable
private data class PairDto(
    val from: String,
    val fromLabel: String,
    val to: String,
    val toLabel: String,
    val promptPl: String,
    val targetPl: String,
    val whyPl: String,
) {
    fun toDomain() = DominoPair(person(from), fromLabel, person(to), toLabel, promptPl, targetPl, whyPl)

    private fun person(code: String) = requireNotNull(Person.fromCode(code)) { "No person $code" }
}
