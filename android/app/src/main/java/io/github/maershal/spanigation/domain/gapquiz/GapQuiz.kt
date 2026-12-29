package io.github.maershal.spanigation.domain.gapquiz

import io.github.maershal.spanigation.domain.grammar.TextSpan
import io.github.maershal.spanigation.domain.library.ContentTrust
import kotlin.random.Random

/** Stands for the missing words in [GapQuestion.es]. */
const val GAP = "___"

const val GAP_ROUND_SIZE = 10

/**
 * A Spanish sentence with one gap for a pronoun, a preposition or another word that the quizzes of verb forms cannot ask
 * for. Only [answer] fits the meaning [pl], which is shown from the beginning. None of the [distractors] does.
 */
data class GapQuestion(
    val id: String,
    val guideId: String,
    val es: String,
    val answer: String,
    val distractors: List<String>,
    val pl: String,
    val whyPl: List<TextSpan>,
) {
    init {
        require(id.isNotBlank() && pl.isNotBlank() && whyPl.isNotEmpty()) { "Question $id has an empty field" }
        require(es.split(GAP).size == 2) { "$id needs one gap" }
        val options = distractors + answer
        require(distractors.size in 1..3 && options.all { it.isNotBlank() && it == it.trim() }) { "Wrong options in $id" }
        require(options.toSet().size == options.size) { "$id repeats an option" }
    }

    val before: String get() = es.substringBefore(GAP)
    val after: String get() = es.substringAfter(GAP)
    val sentence: String get() = before + answer + after

    /**
     * All options in an order that depends only on the [seed]. The Kotlin generator, because the first numbers of the one
     * from Java are nearly the same for similar seeds, which would keep the answer in one place.
     */
    fun options(seed: Long): List<String> = (distractors + answer).shuffled(Random(seed xor id.hashCode().toLong()))
}

/** The questions about one guide. They come with the app and never change on the phone. */
data class GapQuiz(val id: String, val guideId: String, val questions: List<GapQuestion>, val trust: ContentTrust) {
    init {
        require(questions.isNotEmpty() && questions.map { it.id }.toSet().size == questions.size) { "$id has no questions or repeats one" }
    }
}

interface GapQuizRepository {
    /** Every quiz, in the order of [GUIDES_WITH_GAPS]. Fails when a file cannot be read or breaks the format. */
    suspend fun quizzes(): List<GapQuiz>
}

/**
 * Guides with a quiz of this kind. Kept here and not in the guides, because any change of their files would need a new
 * approval of the owner.
 */
val GUIDES_WITH_GAPS: List<String> = listOf(
    "zaimki-lo-la-le",
    "gustar-i-podobne",
    "przyimki-podstawowe",
    "czasowniki-z-przyimkami",
    "saber-vs-conocer",
    "muy-czy-mucho",
    "od-kiedy-hace-desde",
    "rozne-znaczenia-se",
    "zdania-z-si",
    "przymiotniki-i-stopniowanie",
    "rzeczowniki-rodzaj-liczba",
    "pytania-i-przeczenia",
    "zaimki-osobowe-i-ty",
    "falszywi-przyjaciele",
    "alfabet-sylaby-akcent",
)

/**
 * A round kept only in memory: it stores no attempts and changes no reviews. [picks] are the options chosen so far. The
 * last question with a pick stays the current one until [isMovingOn].
 */
data class GapRound(
    val questions: List<GapQuestion>,
    val seed: Long,
    val picks: List<String> = emptyList(),
    val isMovingOn: Boolean = true,
) {
    init {
        require(questions.isNotEmpty() && picks.size <= questions.size) { "A round of ${questions.size} with ${picks.size} answers" }
        require(isMovingOn || picks.isNotEmpty()) { "A result without an answer" }
    }

    val position: Int get() = if (isMovingOn) picks.size else picks.size - 1

    /** Null once every question has been answered and left. */
    val current: GapQuestion? get() = questions.getOrNull(position)

    /** The option chosen in the current question. */
    val pick: String? get() = if (isMovingOn) null else picks.last()

    val wrong: List<GapQuestion> get() = questions.zip(picks).filter { (question, pick) -> pick != question.answer }.map { it.first }

    val right: Int get() = picks.size - wrong.size

    fun choose(option: String): GapRound {
        val question = current ?: return this
        if (pick != null || option != question.answer && option !in question.distractors) return this
        return copy(picks = picks + option, isMovingOn = false)
    }

    fun next(): GapRound = if (pick == null) this else copy(isMovingOn = true)
}

/** Draws at most [size] of [questions], the same ones for the same [seed]. */
fun planGapRound(questions: List<GapQuestion>, seed: Long, size: Int = GAP_ROUND_SIZE): GapRound =
    GapRound(questions.shuffled(Random(seed)).take(size), seed)
