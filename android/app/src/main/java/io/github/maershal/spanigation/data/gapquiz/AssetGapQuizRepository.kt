package io.github.maershal.spanigation.data.gapquiz

import io.github.maershal.spanigation.data.exercises.exerciseTrust
import io.github.maershal.spanigation.domain.exercises.APPROVED_EXERCISES
import io.github.maershal.spanigation.domain.gapquiz.GUIDES_WITH_GAPS
import io.github.maershal.spanigation.domain.gapquiz.GapQuestion
import io.github.maershal.spanigation.domain.gapquiz.GapQuiz
import io.github.maershal.spanigation.domain.gapquiz.GapQuizRepository
import io.github.maershal.spanigation.domain.grammar.TextSpan
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Reads the quizzes that come with the app, once. After a failure the next call tries again. */
class AssetGapQuizRepository(private val open: (fileName: String) -> InputStream) : GapQuizRepository {
    private val lock = Mutex()
    private var quizzes: List<GapQuiz>? = null

    override suspend fun quizzes(): List<GapQuiz> = lock.withLock {
        quizzes ?: withContext(Dispatchers.IO) {
            GUIDES_WITH_GAPS.map { guideId ->
                val text = open(fileName(guideId)).use { it.readBytes() }.decodeToString(throwOnInvalidSequence = true)
                parseGapQuiz(text).also { require(it.guideId == guideId) { "${it.id} is about another guide" } }
            }
        }.also { quizzes = it }
    }

    companion object {
        fun fileName(guideId: String) = "guide-quiz-$guideId.json"
    }
}

/** Fails on anything that the format does not know, because the file is a part of the app. */
internal fun parseGapQuiz(text: String, approved: Map<String, String> = APPROVED_EXERCISES): GapQuiz {
    val quiz = Json.decodeFromString<QuizDto>(text)
    require(quiz.schemaVersion == 1) { "Unknown version of ${quiz.id}" }
    return GapQuiz(quiz.id, quiz.guideId, quiz.questions.map { it.toDomain(quiz.guideId) }, exerciseTrust(quiz.id, text, approved))
}

@Serializable
private data class QuizDto(val schemaVersion: Int, val id: String, val guideId: String, val questions: List<QuestionDto>)

@Serializable
private data class QuestionDto(
    val id: String,
    val es: String,
    val answer: String,
    val distractors: List<String>,
    val pl: String,
    val whyPl: List<SpanDto>,
    /** Left out when no other answer fits. */
    val alsoRight: List<String> = emptyList(),
) {
    fun toDomain(guideId: String) =
        GapQuestion(id, guideId, es, answer, distractors, pl, whyPl.map { TextSpan(it.text, it.es, it.bold) }, alsoRight)
}

/** Fields with a default may be left out. */
@Serializable
private data class SpanDto(val text: String, val es: Boolean = false, val bold: Boolean = false)
