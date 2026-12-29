package io.github.maershal.spanigation.ui.progress

import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.PracticeOverview
import io.github.maershal.spanigation.domain.learning.ProgressPeriod
import io.github.maershal.spanigation.domain.learning.ProgressRepository
import io.github.maershal.spanigation.domain.learning.ProgressStats
import io.github.maershal.spanigation.domain.learning.Score
import io.github.maershal.spanigation.domain.learning.SmartPracticeSummary
import io.github.maershal.spanigation.domain.learning.Streak
import io.github.maershal.spanigation.domain.learning.WeeklyInsight
import io.github.maershal.spanigation.domain.settings.Settings
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.ui.library.RoundStart
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

data class ProgressState(
    val content: ProgressContent = ProgressContent.Loading,
    val period: ProgressPeriod = ProgressPeriod.WEEK,
    val goal: Int = Settings().dailyGoal,
    /** Asks the screen to navigate once. */
    val opensPractice: Boolean = false,
    /** The last command stored nothing. */
    val failed: Boolean = false,
    val sort: TenseSort = TenseSort.ORDER,
    /** Null until it has been read, or when it cannot be read. */
    val smart: SmartPracticeSummary? = null,
    val readGuideIds: Set<String> = emptySet(),
    /** Null until it has been counted, or when it cannot be. */
    val insight: WeeklyInsight? = null,
    val start: RoundStart = RoundStart(),
)

/** How the tenses are listed: as everywhere, from the lowest share or from the longest unpractised. */
enum class TenseSort {
    ORDER,
    WEAKEST,
    OLDEST,
    ;

    fun sorted(tenses: Map<VerbCategory, Score>, lastDays: Map<VerbCategory, LocalDate>): List<Pair<VerbCategory, Score>> {
        val inOrder = tenses.toList().sortedBy { it.first }
        return when (this) {
            ORDER -> inOrder
            WEAKEST -> inOrder.sortedBy { (_, score) -> score.independent.toDouble() / score.total }
            OLDEST -> inOrder.sortedBy { (tense, _) -> lastDays[tense] ?: LocalDate.MIN }
        }
    }
}

sealed interface ProgressContent {
    data object Loading : ProgressContent

    data object Failed : ProgressContent

    /** [practice] describes the set chosen for practice. It takes longer to count and is null until then. */
    data class Ready(val stats: ProgressStats, val practice: PracticeOverview?) : ProgressContent
}

/** How much of the daily goal is done. */
data class DailyGoal(val answers: Int, val goal: Int) {
    val isReached: Boolean get() = answers >= goal

    /** How many of [TILES] the answers have laid. The first answer always lays one, the last is left for the whole goal. */
    val tiles: Int
        get() = when {
            isReached -> TILES
            answers <= 0 -> 0
            else -> (answers * TILES / goal).coerceAtLeast(1)
        }

    /** The same day before its last [count] answers. */
    fun before(count: Int): DailyGoal = copy(answers = (answers - count).coerceAtLeast(0))

    /**
     * A tense for each of the [tiles], in the order of answering. Answers stand for equal parts of the day when there
     * are more or fewer of them than tiles. Null for every tile when the tenses are not known.
     */
    fun tileCategories(todayTenses: List<VerbCategory>): List<VerbCategory?> =
        List(tiles) { if (todayTenses.isEmpty()) null else todayTenses[it * todayTenses.size / tiles] }

    companion object {
        const val TILES = 20
    }
}

/** The wall of the daily goal: how much of it is laid and which tense each tile shows. */
data class GoalWall(val goal: DailyGoal, val tileTenses: List<VerbCategory?>)

/** Emits again after every answer, change of the goal or of the date. Without the tenses the wall is still shown. */
fun goalWall(progress: ProgressRepository, settings: SettingsRepository): Flow<GoalWall> = combine(
    progress.answersToday,
    progress.tensesToday.catch { emit(emptyList()) },
    settings.settings.map { it.dailyGoal },
) { answers, tenses, goal -> DailyGoal(answers, goal).let { GoalWall(it, it.tileCategories(tenses)) } }

/** What stands above the results of a round. A part that cannot be read is null and the results are shown without it. */
data class TodayProgress(val wall: GoalWall? = null, val streak: Int? = null)

fun todayProgress(progress: ProgressRepository, settings: SettingsRepository): Flow<TodayProgress> = combine(
    goalWall(progress, settings).map<GoalWall, GoalWall?> { it }.catch { emit(null) },
    progress.streak.map<Streak, Int?> { it.current }.catch { emit(null) },
    ::TodayProgress,
)
