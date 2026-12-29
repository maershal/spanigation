package io.github.maershal.spanigation.data.gapquiz

import androidx.room.withTransaction
import io.github.maershal.spanigation.data.db.GrammarReviewEntity
import io.github.maershal.spanigation.data.db.GrammarTrackedGuideEntity
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.domain.gapquiz.GapAnswer
import io.github.maershal.spanigation.domain.gapquiz.GapQuestion
import io.github.maershal.spanigation.domain.gapquiz.GapQuizRepository
import io.github.maershal.spanigation.domain.gapquiz.GrammarOverview
import io.github.maershal.spanigation.domain.gapquiz.GrammarReviewRepository
import io.github.maershal.spanigation.domain.gapquiz.GrammarReviewSchedule
import io.github.maershal.spanigation.domain.gapquiz.GrammarReviewState
import io.github.maershal.spanigation.domain.gapquiz.GrammarReviews
import io.github.maershal.spanigation.domain.learning.Memory
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/** [timeSignals] emits whenever the local date may have changed without any write to the database. */
class RoomGrammarReviewRepository(
    private val database: SpanigationDatabase,
    private val quizzes: GapQuizRepository,
    private val clock: Clock,
    private val zone: () -> ZoneId,
    private val timeSignals: Flow<Unit> = emptyFlow(),
) : GrammarReviewRepository {
    private val dao = database.grammarReviewDao()

    override val reviews: Flow<GrammarReviews> = combine(
        dao.reviews(), dao.trackedGuides(), timeSignals.onStart { emit(Unit) },
    ) { rows, tracked, _ ->
        GrammarReviews(today(), tracked.toSet(), rows.associate { it.questionId to it.toDomain() })
    }.distinctUntilChanged()

    override val overview: Flow<GrammarOverview> = combine(
        reviews, dao.exercisesFrom(GrammarReviewSchedule.LONG_STEP).map { it.toSet() },
    ) { reviews, exercises -> GrammarOverview.of(quizzes.quizzes(), reviews, exercises) }.distinctUntilChanged()

    override suspend fun setTracked(guideId: String, isTracked: Boolean) =
        if (isTracked) dao.track(GrammarTrackedGuideEntity(guideId, clock.millis())) else dao.untrack(guideId)

    override suspend fun record(question: GapQuestion, answer: GapAnswer, isHelped: Boolean): GrammarReviewState = database.withTransaction {
        val previous = dao.review(question.id)?.toDomain()
        GrammarReviewSchedule.next(previous, answer, today(), isHelped).also { dao.put(it.toEntity(question)) }
    }

    private fun today(): LocalDate = clock.instant().atZone(zone()).toLocalDate()
}

private fun GrammarReviewEntity.toDomain() = GrammarReviewState(
    step, LocalDate.ofEpochDay(dueDay), Memory(stability, difficulty, LocalDate.ofEpochDay(lastDay)), answers, hits,
)

private fun GrammarReviewState.toEntity(question: GapQuestion) = GrammarReviewEntity(
    question.id, question.guideId, step, dueDay.toEpochDay(), memory.stability, memory.difficulty, memory.lastDay.toEpochDay(),
    answers, hits,
)
