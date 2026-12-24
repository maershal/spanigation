package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.domain.learning.ActivityMap
import io.github.maershal.spanigation.domain.learning.ProgressPeriod
import io.github.maershal.spanigation.domain.learning.Score
import io.github.maershal.spanigation.domain.learning.Streak
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressStatsTest {
    /** A Thursday. */
    private val today = LocalDate.parse("2026-12-24")

    private fun streak(vararg daysAgo: Long) = Streak.of(daysAgo.map(today::minusDays), today)

    @Test
    fun streakOfYesterdayIsStillGoingOn() {
        assertEquals(Streak(current = 3, best = 3), streak(1, 2, 3))
        assertEquals(Streak(current = 4, best = 4), streak(0, 1, 2, 3))
        assertEquals(Streak(current = 1, best = 1), streak(0))
    }

    @Test
    fun twoDaysWithoutAnswersEndTheStreak() {
        assertEquals(Streak(current = 0, best = 3), streak(2, 3, 4))
        assertEquals(Streak(current = 1, best = 2), streak(0, 3, 4))
    }

    @Test
    fun bestStreakMayBeAnOldOne() {
        assertEquals(Streak(current = 2, best = 4), streak(0, 1, 10, 11, 12, 13, 20))
        assertEquals("Order and repeated days do not matter", Streak(2, 4), streak(13, 0, 11, 1, 1, 12, 20, 10))
        assertEquals("Across the end of a year", 40, Streak.of(List(40) { LocalDate.parse("2026-12-01").plusDays(it.toLong()) }, today).best)
    }

    @Test
    fun noDaysGiveNoStreak() = assertEquals(Streak(current = 0, best = 0), streak())

    /** After a flight to the west the last answers may carry tomorrow's date. */
    @Test
    fun dayInTheFutureDoesNotBreakTheStreak() = assertEquals(Streak(current = 2, best = 3), streak(-1, 0, 1))

    @Test
    fun periodsIncludeTodayAndNothingAfterIt() {
        assertEquals(today..today, ProgressPeriod.TODAY.range(today))
        assertEquals(LocalDate.parse("2026-12-18")..today, ProgressPeriod.WEEK.range(today))
        assertEquals(LocalDate.parse("2026-11-25")..today, ProgressPeriod.MONTH.range(today))
        assertNull(ProgressPeriod.ALL.range(today))
    }

    @Test
    fun percentIsHonestAtBothEnds() {
        assertNull("No answers are not 0%", Score(0, 0).percent)
        assertEquals(60, Score(6, 10).percent)
        assertEquals(listOf(0, 100), listOf(Score(0, 5).percent, Score(5, 5).percent))
        assertEquals(listOf(1, 99), listOf(Score(1, 1000).percent, Score(999, 1000).percent))
    }

    @Test
    fun activityCoversTwelveWeeksFromMonday() {
        val first = today.minusDays(83)
        val map = ActivityMap(today, mapOf(today to 5, first to 7, first.minusDays(1) to 100, today.plusDays(1) to 100))
        assertEquals(listOf(2, 12), listOf(map.activeDays, map.answers))
        val shown = map.weeks.flatten().filterNotNull()
        assertEquals(List(84) { first.plusDays(it.toLong()) }, shown)
        for (week in map.weeks) {
            assertEquals(7, week.size)
            week.forEachIndexed { index, day -> if (day != null) assertEquals(DayOfWeek.of(index + 1), day.dayOfWeek) }
        }
        assertEquals("Full weeks need no extra column", 12, ActivityMap(LocalDate.parse("2026-12-27"), emptyMap()).weeks.size)
        assertTrue(map.weeks.size == 13)
    }

    @Test
    fun levelsFollowTheGoal() {
        val answers = listOf(0, 1, 9, 10, 19, 20, 39, 40, 500)
        val map = ActivityMap(today, answers.withIndex().associate { (index, count) -> today.minusDays(index.toLong()) to count })
        assertEquals(listOf(0, 1, 1, 2, 2, 3, 3, 4, 4), answers.indices.map { map.level(today.minusDays(it.toLong()), goal = 20) })
    }
}
