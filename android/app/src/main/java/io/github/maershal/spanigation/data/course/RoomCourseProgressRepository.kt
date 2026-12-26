package io.github.maershal.spanigation.data.course

import androidx.room.withTransaction
import io.github.maershal.spanigation.data.db.CourseProgressEntity
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.domain.course.CourseMode
import io.github.maershal.spanigation.domain.course.CourseProgress
import io.github.maershal.spanigation.domain.course.CourseProgressRepository
import io.github.maershal.spanigation.domain.course.CourseScore
import io.github.maershal.spanigation.domain.learning.SessionRepository
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** [sessions] must use the same [database], so that a round and its result are stored in one transaction. */
class RoomCourseProgressRepository(
    private val database: SpanigationDatabase,
    private val sessions: SessionRepository,
    private val clock: Clock,
) : CourseProgressRepository {
    private val dao = database.courseProgressDao()

    override val progress: Flow<Map<String, CourseProgress>> =
        dao.observeAll().map { rows -> rows.associate { it.stepId to it.toDomain() } }.distinctUntilChanged()

    override suspend fun finish(sessionId: String, stepId: String, mode: CourseMode, score: CourseScore): Boolean =
        database.withTransaction {
            if (!sessions.close(sessionId)) return@withTransaction false
            val before = dao.get(stepId)?.toDomain() ?: CourseProgress()
            val after = before.after(mode, score, clock.instant())
            if (after != before) dao.upsert(after.toEntity(stepId))
            true
        }

    private fun CourseProgress.toEntity(stepId: String) = CourseProgressEntity(
        stepId = stepId,
        quizzesDone = quizzesDone,
        passedAt = passedAt?.toEpochMilli(),
        bestCorrect = best?.correct,
        bestTotal = best?.total,
        updatedAt = clock.millis(),
    )
}

private fun CourseProgressEntity.toDomain() = CourseProgress(
    quizzesDone = quizzesDone,
    passedAt = passedAt?.let(Instant::ofEpochMilli),
    best = bestCorrect?.let { correct -> bestTotal?.let { CourseScore(correct, it) } },
)
