package io.github.maershal.spanigation.domain.domino

import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.library.ContentTrust

/** The gender of the thing owned, never of its owner. */
enum class PossessedGender { M, F }

/** The number of things owned, never of their owners. */
enum class PossessedNumber { SG, PL }

/** One tile of a sentence, before anybody is its subject. [prefix] and [suffix] are punctuation around the word. */
sealed interface DominoToken {
    val prefix: String
    val suffix: String

    /** The word opens the sentence. It is still stored and compared in small letters. */
    val isCapitalized: Boolean

    /** A word that stays. With [choices] it is a trap: it looks as if it depended on the subject. */
    data class Fixed(
        val text: String,
        val choices: List<String>,
        override val prefix: String,
        override val suffix: String,
        override val isCapitalized: Boolean,
    ) : DominoToken {
        init {
            require(text.isNotBlank()) { "An empty word" }
            require(choices.isEmpty() || choices.distinctBy(::answerKey).size == OPTIONS && choices.size == OPTIONS && text in choices) {
                "Wrong choices of $text: $choices"
            }
        }
    }

    /** The pronoun *me, te, se, nos, os* that belongs to the subject. */
    data class Reflexive(
        override val prefix: String,
        override val suffix: String,
        override val isCapitalized: Boolean,
    ) : DominoToken

    /** A form from the library. With [stripsReflexive] its pronoun has a tile of its own. */
    data class Verb(
        val verbId: String,
        val category: VerbCategory,
        val stripsReflexive: Boolean,
        override val prefix: String,
        override val suffix: String,
        override val isCapitalized: Boolean,
    ) : DominoToken

    data class Possessive(
        val gender: PossessedGender,
        val number: PossessedNumber,
        override val prefix: String,
        override val suffix: String,
        override val isCapitalized: Boolean,
    ) : DominoToken

    companion object {
        /** Every tile that can be changed offers this many words, so their number says nothing. */
        const val OPTIONS = 3
    }
}

/** Whom the sentence is about and whom it should be about. The labels are pronouns, because *él* and *usted* share a person. */
data class DominoPair(
    val from: Person,
    val fromLabel: String,
    val to: Person,
    val toLabel: String,
    val promptPl: String,
    val targetPl: String,
    val whyPl: String,
) {
    init {
        require(fromLabel in from.pronouns && toLabel in to.pronouns) { "$fromLabel → $toLabel is not $from → $to" }
        for (text in listOf(promptPl, targetPl, whyPl)) {
            require(text.isNotBlank() && text == text.trim() && text.none { it in MARKUP } && "  " !in text) { "Wrong text: $text" }
        }
    }

    private companion object {
        const val MARKUP = "<>*_{}[]\\`"
    }
}

data class DominoTemplate(val id: String, val tokens: List<DominoToken>, val pairs: List<DominoPair>) {
    init {
        require(id.isNotBlank() && tokens.isNotEmpty() && pairs.isNotEmpty()) { "$id is not complete" }
        require(tokens.first().isCapitalized && tokens.drop(1).none { it.isCapitalized }) { "Only the first word of $id has a capital" }
        require(pairs.distinctBy { it.fromLabel to it.toLabel }.size == pairs.size) { "$id repeats a pair" }
    }
}

/** All sentences of the exercise. They come with the app and never change on the phone. */
data class DominoSet(val schemaVersion: Int, val id: String, val templates: List<DominoTemplate>, val trust: ContentTrust) {
    init {
        require(schemaVersion == 1) { "Unknown version of $id" }
        require(templates.isNotEmpty() && templates.distinctBy { it.id }.size == templates.size) { "$id has no sentences or repeats one" }
    }
}

interface DominoRepository {
    /** Fails when the file cannot be read or breaks the format. */
    suspend fun sentences(): DominoSet
}
