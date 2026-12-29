package io.github.maershal.spanigation.domain.gapquiz

import io.github.maershal.spanigation.domain.grammar.GrammarGuide
import io.github.maershal.spanigation.domain.learning.ReviewStatus
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Everything needed to plan a round. [states] are by the ID of the question, [tracked] are guides chosen for repetitions. */
data class GrammarReviews(
    val today: LocalDate,
    val tracked: Set<String> = emptySet(),
    val states: Map<String, GrammarReviewState> = emptyMap(),
)

/** The questions of one guide today. [nextDueDay] is the closest day after today, if any question waits for one. */
data class GuideReviews(val waiting: Int, val new: Int, val nextDueDay: LocalDate?, val isMastered: Boolean)

/** Sums of [GrammarReviews] for the screens. [guides] are those with questions "Jakie słowo pasuje?". */
data class GrammarOverview(
    val tracked: Set<String> = emptySet(),
    val guides: Map<String, GuideReviews> = emptyMap(),
    /** Sentences of the other quizzes that were remembered for at least three days. */
    val longExercises: Set<String> = emptySet(),
) {
    /** Questions of the chosen guides that wait today. Exactly these can be asked in the round about all of them. */
    val waiting: Int = tracked.sumOf { guides[it]?.waiting ?: 0 }

    fun isMastered(guide: GrammarGuide): Boolean {
        val exercises = guide.quiz?.exerciseIds ?: return guides[guide.id]?.isMastered == true
        return GrammarReviewSchedule.isMastered(exercises.count { it in longExercises }, exercises.size)
    }

    companion object {
        /** Questions that this version of the app does not have count nowhere. */
        fun of(quizzes: List<GapQuiz>, reviews: GrammarReviews, longExercises: Set<String>) = GrammarOverview(
            tracked = reviews.tracked,
            guides = quizzes.associate { quiz ->
                val states = quiz.questions.map { reviews.states[it.id] }
                val statuses = states.groupingBy { GrammarReviewSchedule.status(it, reviews.today) }.eachCount()
                quiz.guideId to GuideReviews(
                    waiting = (statuses[ReviewStatus.TO_FIX] ?: 0) + (statuses[ReviewStatus.DUE] ?: 0),
                    new = statuses[ReviewStatus.NEW] ?: 0,
                    nextDueDay = states.filterNotNull().map { it.dueDay }.filter { it > reviews.today }.minOrNull(),
                    isMastered = GrammarReviewSchedule.isMastered(
                        states.count { it != null && it.step >= GrammarReviewSchedule.LONG_STEP }, states.size,
                    ),
                )
            },
            longExercises = longExercises,
        )
    }
}

/** Only a guide with some quiz can be mastered. */
val GrammarGuide.canBeMastered: Boolean get() = quiz != null || id in GUIDES_WITH_GAPS

/** The memory of grammar. It never touches the attempts, the reviews of verbs or the goal of the day. */
interface GrammarReviewRepository {
    /** Emits again after every change and at midnight. */
    val reviews: Flow<GrammarReviews>

    /** Fails when the questions cannot be read. */
    val overview: Flow<GrammarOverview>

    /** A guide that is no longer [isTracked] keeps what is known about its questions. */
    suspend fun setTracked(guideId: String, isTracked: Boolean)

    /** Call it once for every answer. A right one given with help is no proof, see [GrammarReviewSchedule.next]. */
    suspend fun record(question: GapQuestion, answer: GapAnswer, isHelped: Boolean = false): GrammarReviewState
}

object NoGrammarReviews : GrammarReviewRepository {
    override val reviews: Flow<GrammarReviews> = flowOf(GrammarReviews(LocalDate.ofEpochDay(0)))
    override val overview: Flow<GrammarOverview> = flowOf(GrammarOverview())
    override suspend fun setTracked(guideId: String, isTracked: Boolean) = Unit
    override suspend fun record(question: GapQuestion, answer: GapAnswer, isHelped: Boolean): GrammarReviewState =
        GrammarReviewSchedule.next(null, answer, LocalDate.ofEpochDay(0), isHelped)
}
