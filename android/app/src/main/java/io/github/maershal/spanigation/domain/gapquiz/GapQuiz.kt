package io.github.maershal.spanigation.domain.gapquiz

import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.grammar.TextSpan
import io.github.maershal.spanigation.domain.learning.AnswerCheck
import io.github.maershal.spanigation.domain.learning.AnswerGrader
import io.github.maershal.spanigation.domain.learning.Grade
import io.github.maershal.spanigation.domain.learning.Rating
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.settings.AccentPolicy
import kotlin.random.Random

/** Stands for the missing words in [GapQuestion.es]. */
const val GAP = "___"

const val GAP_ROUND_SIZE = 10

/**
 * A Spanish sentence with one gap for a pronoun, a preposition or another word that the quizzes of verb forms cannot ask
 * for. [answer] fits the meaning [pl], which is shown from the beginning. None of the [distractors] does. [alsoRight] are
 * other answers that fit it too. They are never shown as options, only accepted when typed.
 */
data class GapQuestion(
    val id: String,
    val guideId: String,
    val es: String,
    val answer: String,
    val distractors: List<String>,
    val pl: String,
    val whyPl: List<TextSpan>,
    val alsoRight: List<String> = emptyList(),
) {
    init {
        require(id.isNotBlank() && pl.isNotBlank() && whyPl.isNotEmpty()) { "Question $id has an empty field" }
        require(es.split(GAP).size == 2) { "$id needs one gap" }
        val options = distractors + answer
        require(distractors.size in 1..3 && options.all { it.isNotBlank() && it == it.trim() }) { "Wrong options in $id" }
        require(options.toSet().size == options.size) { "$id repeats an option" }
        require(alsoRight.all { it.isNotBlank() && it == it.trim() }) { "Wrong other answers in $id" }
        val others = alsoRight.map(::answerKey)
        require(others.toSet().size == others.size && options.none { answerKey(it) in others }) { "$id repeats another answer" }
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

/** How the word was given. */
enum class GapMethod(val rating: Rating) {
    /** One of a few options, which can be hit by chance. */
    CHOICE(Rating.WEAK_PROOF),
    TYPED(Rating.REMEMBERED),
}

/** One graded answer. [text] is null for "Nie wiem". A right one may lack an accent, see [AccentPolicy.LENIENT]. */
data class GapAnswer(val text: String?, val method: GapMethod, val isRight: Boolean)

/** What is wrong with a typed word whose letters are right. */
enum class AccentSlip { MISSING, MISPLACED }

sealed interface GapCheck {
    /** Nothing was typed, which is no answer. */
    data object Blank : GapCheck

    /** Only an accent is wrong and it may still be corrected. */
    data class AccentRetry(val slip: AccentSlip) : GapCheck

    data class Graded(val answer: GapAnswer) : GapCheck
}

/** The right answer that [typed] stands for, also when only its accents are wrong. Null for a mistake. */
fun GapQuestion.rightAnswer(typed: String): String? {
    val given = answerKey(typed)
    val accepted = listOf(answer) + alsoRight
    accepted.firstOrNull { answerKey(it) == given }?.let { return it }
    if (distractors.any { answerKey(it) == given }) return null
    val bare = AnswerGrader.withoutAcute(given)
    return accepted.firstOrNull { AnswerGrader.withoutAcute(answerKey(it)) == bare }
}

/** Grades a typed word. A wrong option is always a mistake, even when only its accent tells it from the right one. */
fun GapQuestion.check(typed: String, accents: AccentPolicy): GapCheck {
    fun graded(isRight: Boolean) = GapCheck.Graded(GapAnswer(typed.trim(), GapMethod.TYPED, isRight))
    val slip = accentSlip(typed)
    val policy = if (slip == null) AccentPolicy.STRICT else accents
    return when (val check = AnswerGrader.check(typed, listOf(answer) + alsoRight, emptyList(), policy)) {
        AnswerCheck.Blank -> GapCheck.Blank
        AnswerCheck.AccentRetry -> GapCheck.AccentRetry(checkNotNull(slip))
        is AnswerCheck.Graded -> graded(check.grade == Grade.Hit)
    }
}

/** Null unless [typed] differs from a right answer in nothing but accents and is none of the wrong options. */
fun GapQuestion.accentSlip(typed: String): AccentSlip? {
    val (given, right) = answerKey(typed) to answerKey(rightAnswer(typed) ?: return null)
    if (given == right) return null
    val bare = AnswerGrader.withoutAcute(right)
    fun accents(key: String) = key.indices.count { key[it] != bare[it] }
    return if (accents(given) < accents(right)) AccentSlip.MISSING else AccentSlip.MISPLACED
}

/**
 * A round kept only in memory; what its answers say about memory is stored by [GrammarReviewRepository]. The last question
 * with an answer stays the current one until [isMovingOn].
 */
data class GapRound(
    val questions: List<GapQuestion>,
    val seed: Long,
    val answers: List<GapAnswer> = emptyList(),
    val isMovingOn: Boolean = true,
) {
    init {
        require(questions.isNotEmpty() && answers.size <= questions.size) { "A round of ${questions.size} with ${answers.size} answers" }
        require(isMovingOn || answers.isNotEmpty()) { "A result without an answer" }
    }

    val position: Int get() = if (isMovingOn) answers.size else answers.size - 1

    /** Null once every question has been answered and left. */
    val current: GapQuestion? get() = questions.getOrNull(position)

    /** The answer to the current question. */
    val answer: GapAnswer? get() = if (isMovingOn) null else answers.last()

    val wrong: List<GapQuestion> get() = questions.zip(answers).filter { (_, answer) -> !answer.isRight }.map { it.first }

    val right: Int get() = answers.count { it.isRight }

    fun choose(option: String): GapRound {
        val question = current ?: return this
        if (option != question.answer && option !in question.distractors) return this
        return give(GapAnswer(option, GapMethod.CHOICE, option == question.answer))
    }

    /** Only the first answer to a question counts. */
    fun give(answer: GapAnswer): GapRound =
        if (current == null || !isMovingOn) this else copy(answers = answers + answer, isMovingOn = false)

    fun next(): GapRound = if (answer == null) this else copy(isMovingOn = true)
}

/** Draws at most [size] of [questions], the same ones for the same [seed]. */
fun planGapRound(questions: List<GapQuestion>, seed: Long, size: Int = GAP_ROUND_SIZE): GapRound =
    GapRound(questions.shuffled(Random(seed)).take(size), seed)
