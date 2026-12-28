package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.AccentChange
import io.github.maershal.spanigation.domain.learning.ReviewEvent
import io.github.maershal.spanigation.domain.learning.ReviewSchedule
import io.github.maershal.spanigation.domain.learning.Score
import io.github.maershal.spanigation.domain.learning.TenseLeap
import io.github.maershal.spanigation.domain.learning.WeekResults
import io.github.maershal.spanigation.domain.learning.WeeklyInsight
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyInsightTest {
    private val today = LocalDate.parse("2026-12-28")
    private val since = today.minusDays(6)

    /** One answer on each of the days, counted back from today. */
    private fun answers(vararg daysAgo: Long, isHit: (Long) -> Boolean = { true }) = daysAgo.mapIndexed { index, ago ->
        ReviewEvent(index + 1L, today.minusDays(ago), isHit(ago), helped = false, AnswerMethod.TYPED)
    }

    private fun stability(events: List<ReviewEvent>) = ReviewSchedule.replay(events)?.memory?.stability ?: 0

    @Test
    fun onlyAFormThatCrossedTheLineThisWeekIsNew() {
        val crossed = answers(12, 10, 0)
        assertTrue(stability(crossed) >= WeeklyInsight.MONTH && stability(crossed.dropLast(1)) < WeeklyInsight.MONTH)
        assertTrue(WeeklyInsight.hasReachedMonth(crossed, since))
        assertTrue("On the first of the 7 days", WeeklyInsight.hasReachedMonth(answers(18, 16, 6), since))
        assertFalse("A day too early", WeeklyInsight.hasReachedMonth(answers(19, 17, 7), since))

        val known = answers(40, 38, 28, 2)
        assertTrue(stability(known.dropLast(1)) >= WeeklyInsight.MONTH)
        assertFalse("Already above it", WeeklyInsight.hasReachedMonth(known, since))
        assertFalse("Still below it", WeeklyInsight.hasReachedMonth(answers(2, 0), since))
        assertFalse("Forgotten since", WeeklyInsight.hasReachedMonth(answers(14, 12, 2, 0) { it != 0L }, since))
        assertFalse(WeeklyInsight.hasReachedMonth(emptyList(), since))
    }

    private fun tenses(vararg scores: Pair<VerbCategory, Score>) = WeekResults(byTense = mapOf(*scores))

    @Test
    fun biggestLeapNeedsEightGradesInBothWeeks() {
        val before = tenses(
            VerbCategory.PRESENT to Score(6, 10), VerbCategory.PRETERITE to Score(4, 8), VerbCategory.IMPERFECT to Score(0, 7),
        )
        val now = tenses(
            VerbCategory.PRESENT to Score(7, 10), VerbCategory.PRETERITE to Score(6, 8), VerbCategory.IMPERFECT to Score(8, 8),
            VerbCategory.FUTURE to Score(20, 20),
        )
        val leap = checkNotNull(WeeklyInsight.leap(now, before))
        assertEquals(TenseLeap(VerbCategory.PRETERITE, Score(6, 8), Score(4, 8)), leap)
        assertEquals(25, leap.points)
        assertNull("7 grades now", WeeklyInsight.leap(tenses(VerbCategory.PRETERITE to Score(7, 7)), before))
        assertNull(WeeklyInsight.leap(before, now))
    }

    @Test
    fun leapStartsAtFivePoints() {
        fun leap(now: Score, before: Score) =
            WeeklyInsight.leap(tenses(VerbCategory.PRESENT to now), tenses(VerbCategory.PRESENT to before))
        assertEquals(5, leap(Score(15, 20), Score(14, 20))?.points)
        assertNull("4.9 points", leap(Score(749, 1000), Score(14, 20)))
        assertNull(leap(Score(14, 20), Score(14, 20)))
    }

    @Test
    fun accentsAreComparedFromTenTypedAnswersAndThreePoints() {
        fun change(now: Pair<Int, Int>, before: Pair<Int, Int>) = WeeklyInsight.accents(
            WeekResults(typed = now.second, accentMistakes = now.first), WeekResults(typed = before.second, accentMistakes = before.first),
        )
        assertEquals(AccentChange(6, 13), change(6 to 100, 13 to 100))
        assertTrue(change(6 to 100, 13 to 100)!!.isBetter)
        val worse = change(2 to 10, 0 to 10)
        assertEquals(AccentChange(20, 0), worse)
        assertFalse(worse!!.isBetter)
        assertEquals(AccentChange(10, 7), change(10 to 100, 7 to 100))
        assertNull("2 points", change(9 to 100, 7 to 100))
        assertNull("No change", change(0 to 50, 0 to 50))
        assertNull(change(0 to 9, 5 to 10))
        assertNull(change(0 to 10, 5 to 9))
    }

    @Test
    fun firstWeekHasNothingToCompareWith() {
        val now = WeekResults(mapOf(VerbCategory.PRESENT to Score(30, 30)), typed = 30, accentMistakes = 3)
        assertNull(WeeklyInsight.leap(now, WeekResults()))
        assertNull(WeeklyInsight.accents(now, WeekResults()))
        val first = WeeklyInsight(forWeek = 5, activeDays = 3)
        assertFalse(first.hasChange || first.isEmpty)
        assertTrue(WeeklyInsight().isEmpty)
        assertFalse(WeeklyInsight(activeDays = 1).isEmpty)
    }
}
