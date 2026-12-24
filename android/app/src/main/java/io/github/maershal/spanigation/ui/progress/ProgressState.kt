package io.github.maershal.spanigation.ui.progress

import io.github.maershal.spanigation.domain.learning.PracticeOverview
import io.github.maershal.spanigation.domain.learning.ProgressPeriod
import io.github.maershal.spanigation.domain.learning.ProgressStats
import io.github.maershal.spanigation.domain.settings.Settings

data class ProgressState(
    val content: ProgressContent = ProgressContent.Loading,
    val period: ProgressPeriod = ProgressPeriod.WEEK,
    val goal: Int = Settings().dailyGoal,
    /** Asks the screen to navigate once. */
    val opensPractice: Boolean = false,
    /** The last command stored nothing. */
    val failed: Boolean = false,
)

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

    companion object {
        const val TILES = 20
    }
}
