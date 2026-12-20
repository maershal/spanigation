package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.domain.learning.ReviewEvent
import io.github.maershal.spanigation.domain.learning.ReviewSchedule
import io.github.maershal.spanigation.domain.learning.ReviewState
import io.github.maershal.spanigation.domain.learning.ReviewStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReviewScheduleTest {
    private fun day(text: String): LocalDate = LocalDate.parse(text)

    private fun hit(seq: Long, date: String, helped: Boolean = false) = ReviewEvent(seq, day(date), isHit = true, helped)

    private fun miss(seq: Long, date: String, helped: Boolean = false) = ReviewEvent(seq, day(date), isHit = false, helped)

    private fun state(step: Int, due: String, lastSeq: Long) = ReviewState(step, day(due), lastSeq)

    /** The table "Symulacja i testy odbioru" from chapter D. */
    @Test
    fun simulationFromTheSpecification() {
        var state: ReviewState? = null
        fun after(event: ReviewEvent) = ReviewSchedule.next(state, event).also { state = it }

        assertEquals(state(0, "2027-03-26", 1), after(miss(1, "2027-03-26")))
        assertEquals(state(1, "2027-03-27", 2), after(hit(2, "2027-03-26")))
        assertEquals(state(2, "2027-03-30", 3), after(hit(3, "2027-03-27")))
        assertEquals(ReviewStatus.SCHEDULED, ReviewSchedule.status(state, day("2027-03-28")))
        assertEquals(ReviewStatus.SCHEDULED, ReviewSchedule.status(state, day("2027-03-29")))
        assertEquals(ReviewStatus.DUE, ReviewSchedule.status(state, day("2027-03-30")))
        assertEquals(state(3, "2027-04-07", 4), after(hit(4, "2027-03-31")))
        assertEquals(state(0, "2027-04-07", 5), after(hit(5, "2027-04-07", helped = true)))
        assertEquals(state(1, "2027-04-09", 6), after(hit(6, "2027-04-08")))
    }

    @Test
    fun everyStepHasItsInterval() {
        val date = "2026-01-10"
        val expected = listOf(
            "2026-01-11", "2026-01-13", "2026-01-17", "2026-01-24", "2026-02-09", "2026-03-11", "2026-05-10", "2026-05-10",
        )
        expected.forEachIndexed { step, due ->
            val previous = state(step, date, 1)
            assertEquals("from step $step", state(minOf(step + 1, 7), due, 2), ReviewSchedule.next(previous, hit(2, date)))
        }
        assertEquals(state(1, "2026-01-11", 1), ReviewSchedule.next(null, hit(1, date)))
    }

    @Test
    fun anythingButAnIndependentHitGoesBackToStepZero() {
        val date = "2026-05-05"
        for (previous in listOf(null, state(0, date, 1), state(4, "2026-05-01", 1), state(7, "2026-09-01", 1))) {
            for (event in listOf(miss(2, date), miss(2, date, helped = true), hit(2, date, helped = true))) {
                assertEquals("$previous $event", state(0, date, 2), ReviewSchedule.next(previous, event))
            }
        }
    }

    @Test
    fun earlyHitKeepsStepAndDateButCountsAsLastAttempt() {
        assertEquals(state(3, "2026-06-10", 9), ReviewSchedule.next(state(3, "2026-06-10", 8), hit(9, "2026-06-09")))
    }

    @Test
    fun lateHitRaisesOneStepCountedFromTheAnswerDay() {
        assertEquals(state(3, "2027-01-08", 9), ReviewSchedule.next(state(2, "2026-02-01", 8), hit(9, "2027-01-01")))
    }

    @Test
    fun calendarDaysCrossYearEndAndLeapDay() {
        assertEquals(state(7, "2028-03-15", 2), ReviewSchedule.next(state(7, "2027-11-16", 1), hit(2, "2027-11-16")))
        assertEquals(state(1, "2027-01-01", 1), ReviewSchedule.next(null, hit(1, "2026-12-31")))
        assertEquals(state(2, "2028-03-02", 2), ReviewSchedule.next(state(1, "2028-02-28", 1), hit(2, "2028-02-28")))
    }

    @Test
    fun clockChangeDoesNotShiftTheDate() {
        // The night of 28 March 2027 has 23 hours in Madrid, so adding 24 hours would land on the 29th.
        val madrid = ZoneId.of("Europe/Madrid")
        val answered = Instant.parse("2027-03-27T22:30:00Z").atZone(madrid).toLocalDate()
        assertEquals(day("2027-03-27"), answered)
        assertEquals(day("2027-03-28"), ReviewSchedule.next(null, ReviewEvent(1, answered, isHit = true, helped = false)).dueDay)
    }

    @Test
    fun timeZoneChangeOnlyChangesToday() {
        val state = state(1, "2026-07-02", 1)
        val now = Instant.parse("2026-07-01T23:30:00Z")
        val today = { zone: String -> now.atZone(ZoneId.of(zone)).toLocalDate() }
        assertEquals(ReviewStatus.DUE, ReviewSchedule.status(state, today("Europe/Madrid")))
        assertEquals(ReviewStatus.SCHEDULED, ReviewSchedule.status(state, today("America/New_York")))
        // An answer given after flying west counts as early and leaves the date alone.
        val event = ReviewEvent(2, today("America/New_York"), isHit = true, helped = false)
        assertEquals(state(1, "2026-07-02", 2), ReviewSchedule.next(state, event))
    }

    @Test
    fun statusFollowsFromStepAndDate() {
        val today = day("2026-04-10")
        assertEquals(ReviewStatus.NEW, ReviewSchedule.status(null, today))
        assertEquals(ReviewStatus.TO_FIX, ReviewSchedule.status(state(0, "2026-04-10", 1), today))
        assertEquals(ReviewStatus.TO_FIX, ReviewSchedule.status(state(0, "2026-04-11", 1), today))
        assertEquals(ReviewStatus.DUE, ReviewSchedule.status(state(1, "2026-04-10", 1), today))
        assertEquals(ReviewStatus.DUE, ReviewSchedule.status(state(5, "2020-01-01", 1), today))
        assertEquals(ReviewStatus.SCHEDULED, ReviewSchedule.status(state(1, "2026-04-11", 1), today))
    }

    @Test
    fun replayFollowsSeqAndNotTheOrderOrDatesOfEvents() {
        // Event 2 carries an earlier date than event 1, e.g. because the clock was corrected.
        val events = listOf(hit(3, "2026-03-05"), miss(1, "2026-03-04"), hit(2, "2026-03-03"))
        assertEquals(state(2, "2026-03-08", 3), ReviewSchedule.replay(events))
        assertNull(ReviewSchedule.replay(emptyList()))
    }
}
