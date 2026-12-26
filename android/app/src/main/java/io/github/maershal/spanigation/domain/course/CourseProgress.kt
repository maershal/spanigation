package io.github.maershal.spanigation.domain.course

import java.time.Instant
import kotlinx.coroutines.flow.Flow

/** What is stored about one step. No row means that nothing has been finished there. */
data class CourseProgress(
    /** Finished short quizzes. */
    val quizzesDone: Int = 0,
    /** The first time the step was passed. A worse result later never takes it back. */
    val passedAt: Instant? = null,
    /** The best result that passed the step. */
    val best: CourseScore? = null,
) {
    val isPassed: Boolean get() = passedAt != null

    /** The progress after a finished round. A round that does not pass changes nothing but the number of quizzes. */
    fun after(mode: CourseMode, score: CourseScore, now: Instant): CourseProgress = when {
        !mode.canPass -> copy(quizzesDone = quizzesDone + 1)
        !score.passes -> this
        else -> copy(passedAt = passedAt ?: now, best = listOfNotNull(best, score).maxWith(CourseScore.BY_SHARE))
    }
}

/** [correct] counts only right answers without help. */
data class CourseScore(val correct: Int, val total: Int) {
    val passes: Boolean get() = total > 0 && correct * 100 >= total * PASS_PERCENT

    companion object {
        const val PASS_PERCENT = 80

        /** Fractions compared without rounding; of equal ones the longer round counts more. */
        val BY_SHARE: Comparator<CourseScore> =
            Comparator<CourseScore> { a, b -> (a.correct * b.total).compareTo(b.correct * a.total) }.thenBy { it.total }
    }
}

interface CourseProgressRepository {
    /** By the ID of the step. Emits again after every change. */
    val progress: Flow<Map<String, CourseProgress>>

    /**
     * Closes the round and stores its result together or not at all, so that no round can count twice. Returns false and
     * changes nothing when the round is not open any more.
     */
    suspend fun finish(sessionId: String, stepId: String, mode: CourseMode, score: CourseScore): Boolean
}
