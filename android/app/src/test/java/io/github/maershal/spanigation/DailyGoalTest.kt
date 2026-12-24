package io.github.maershal.spanigation

import io.github.maershal.spanigation.ui.progress.DailyGoal
import org.junit.Assert.assertEquals
import org.junit.Test

class DailyGoalTest {
    @Test
    fun tilesGrowWithAnswersAndOnlyTheWholeGoalLaysTheLast() {
        fun tiles(goal: Int) = listOf(0, 1, goal / 2, goal - 1, goal, goal * 3).map { DailyGoal(it, goal).tiles }
        assertEquals(listOf(0, 1, 10, 19, 20, 20), tiles(goal = 20))
        assertEquals(listOf(0, 2, 10, 18, 20, 20), tiles(goal = 10))
        assertEquals(listOf(0, 1, 10, 19, 20, 20), tiles(goal = 200))
    }
}
