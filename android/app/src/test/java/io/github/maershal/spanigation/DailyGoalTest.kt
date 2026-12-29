package io.github.maershal.spanigation

import io.github.maershal.spanigation.domain.content.VerbCategory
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

    @Test
    fun everyLaidTileShowsATense() {
        fun tenses(count: Int) = List(count) { VerbCategory.entries[it % VerbCategory.entries.size] }
        fun tiles(answers: Int, goal: Int) = DailyGoal(answers, goal).tileCategories(tenses(answers))
        assertEquals(emptyList<VerbCategory?>(), tiles(0, goal = 20))
        assertEquals(List(2) { VerbCategory.entries.first() }, tiles(1, goal = 10))
        assertEquals("One answer for each", tenses(20), tiles(20, goal = 20))
        val more = tiles(34, goal = 20)
        assertEquals(20, more.size)
        assertEquals("Equal parts of the day", List(20) { tenses(34)[it * 34 / 20] }, more)
        for (goal in listOf(5, 20, 70)) for (answers in 0..80) assertEquals(DailyGoal(answers, goal).tiles, tiles(answers, goal).size)
    }

    @Test
    fun tilesWithoutKnownTensesStayPlain() {
        assertEquals(List(10) { null }, DailyGoal(10, 20).tileCategories(emptyList()))
    }

    @Test
    fun wallBeforeARoundHasTheTilesOfEarlierAnswers() {
        assertEquals(4, DailyGoal(14, 20).before(10).tiles)
        assertEquals("The round began yesterday", 0, DailyGoal(3, 20).before(10).tiles)
        assertEquals(20, DailyGoal(35, 20).before(10).tiles)
    }
}
