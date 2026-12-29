package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.domain.learning.Memory
import io.github.maershal.spanigation.domain.learning.Rating
import io.github.maershal.spanigation.domain.learning.ReviewEvent
import io.github.maershal.spanigation.domain.learning.ReviewSchedule
import io.github.maershal.spanigation.domain.learning.ReviewState
import io.github.maershal.spanigation.domain.learning.ReviewStatus
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewScheduleTest {
    private fun day(text: String): LocalDate = LocalDate.parse(text)

    private fun hit(seq: Long, date: String, helped: Boolean = false, method: AnswerMethod = AnswerMethod.TYPED) =
        ReviewEvent(seq, day(date), isHit = true, helped, method)

    private fun miss(seq: Long, date: String, helped: Boolean = false) =
        ReviewEvent(seq, day(date), isHit = false, helped, AnswerMethod.TYPED)

    /** Without the memory, whose numbers belong to [FsrsTest]. */
    private fun state(step: Int, due: String, lastSeq: Long) = ReviewState(step, day(due), lastSeq)

    private fun ReviewState?.plain() = this?.copy(memory = null)

    private fun after(vararg events: ReviewEvent) = ReviewSchedule.replay(events.toList())

    /** The table "Symulacja i testy odbioru" from chapter D. */
    @Test
    fun simulationFromTheSpecification() {
        var state: ReviewState? = null
        fun after(event: ReviewEvent) = ReviewSchedule.next(state, event).also { state = it }.plain()

        assertEquals(state(0, "2027-03-26", 1), after(miss(1, "2027-03-26")))
        assertEquals(state(1, "2027-03-27", 2), after(hit(2, "2027-03-26")))
        assertEquals(state(1, "2027-03-29", 3), after(hit(3, "2027-03-27")))
        assertEquals(ReviewStatus.SCHEDULED, ReviewSchedule.status(state, day("2027-03-28")))
        assertEquals(ReviewStatus.DUE, ReviewSchedule.status(state, day("2027-03-29")))
        assertEquals(ReviewStatus.DUE, ReviewSchedule.status(state, day("2027-03-30")))
        assertEquals(state(3, "2027-04-09", 4), after(hit(4, "2027-03-31")))
        assertEquals(state(0, "2027-04-13", 5), after(hit(5, "2027-04-13", helped = true)))
        assertEquals(state(2, "2027-04-17", 6), after(hit(6, "2027-04-14")))
    }

    @Test
    fun ratingDependsOnResultHelpAndMethod() {
        for (method in AnswerMethod.entries) {
            val expected = if (method == AnswerMethod.MULTIPLE_CHOICE) Rating.WEAK_PROOF else Rating.REMEMBERED
            assertEquals("$method", expected, hit(1, "2027-01-01", method = method).rating)
            assertEquals("$method", Rating.FORGOTTEN, hit(1, "2027-01-01", helped = true, method = method).rating)
        }
        assertEquals(Rating.FORGOTTEN, miss(1, "2027-01-01").rating)
        assertEquals(Rating.FORGOTTEN, miss(1, "2027-01-01", helped = true).rating)
    }

    /** Series A from [FsrsTest]: 2, 11 and 46 days, then a mistake. */
    @Test
    fun stepIsReadFromTheInterval() {
        val events = listOf(
            hit(1, "2027-03-01"), hit(2, "2027-03-03"), hit(3, "2027-03-14"), miss(4, "2027-04-30"),
            hit(5, "2027-04-30"), hit(6, "2027-05-02"), hit(7, "2027-05-09"),
        )
        val expected = listOf(
            state(1, "2027-03-03", 1), state(3, "2027-03-14", 2), state(5, "2027-04-29", 3), state(0, "2027-04-30", 4),
            state(2, "2027-05-03", 5), state(3, "2027-05-09", 6), state(4, "2027-05-25", 7),
        )
        assertEquals(expected, events.indices.map { ReviewSchedule.replay(events.take(it + 1)).plain() })
    }

    @Test
    fun anythingButAnIndependentHitWaitsForCorrection() {
        val date = "2026-05-05"
        val learned = after(hit(1, "2026-04-01"), hit(2, "2026-04-20"))
        for (previous in listOf(null, after(miss(1, date)), learned)) {
            for (event in listOf(miss(3, date), miss(3, date, helped = true), hit(3, date, helped = true))) {
                assertEquals("$previous $event", state(0, date, 3), ReviewSchedule.next(previous, event).plain())
            }
        }
    }

    @Test
    fun hitNeverBringsTheDateCloser() {
        val learned = after(hit(1, "2027-03-01"), hit(2, "2027-03-03"), hit(3, "2027-03-14"))
        assertEquals(state(5, "2027-04-29", 3), learned.plain())
        // Counted from an earlier day, because the clock was turned back.
        assertEquals("2027-04-29", ReviewSchedule.next(learned, hit(4, "2027-03-01")).dueDay.toString())
        // After a mistake there is no date to keep.
        assertEquals("2027-03-16", after(miss(1, "2027-03-20"), hit(2, "2027-03-15"))?.dueDay.toString())
    }

    /** Series D from [FsrsTest]. */
    @Test
    fun clockTurnedBackKeepsTheLatestDay() {
        val first = hit(1, "2027-03-11")
        val back = after(first, hit(2, "2027-03-09"))
        assertEquals(state(1, "2027-03-13", 2), back.plain())
        assertEquals(day("2027-03-11"), back?.memory?.lastDay)
        assertEquals(state(4, "2027-03-31", 3), ReviewSchedule.next(back, hit(3, "2027-03-15")).plain())
    }

    @Test
    fun randomHistoriesKeepTheirPromises() {
        val random = Random(6)
        repeat(1000) {
            var date = day("2027-01-01")
            var state: ReviewState? = null
            val events = (1L..30L).map { seq ->
                date = date.plusDays(random.nextInt(40) - 3L)
                ReviewEvent(seq, date, random.nextInt(5) > 0, random.nextInt(10) == 0, AnswerMethod.entries[random.nextInt(5)])
            }
            for (event in events) {
                val before = state
                val next = ReviewSchedule.next(before, event)
                if (before != null && before.step > 0 && next.step > 0) {
                    assertTrue("$before $event", next.dueDay >= before.dueDay)
                    assertTrue("$before $event", next.memory!!.stability >= before.memory!!.stability)
                }
                state = next
            }
            assertEquals(state, ReviewSchedule.replay(events.shuffled(random)))
        }
    }

    @Test
    fun stateWithoutMemoryIsNeverGuessed() {
        for (event in listOf(hit(2, "2027-01-02"), miss(2, "2027-01-02"))) {
            assertThrows(IllegalStateException::class.java) { ReviewSchedule.next(state(3, "2027-01-01", 1), event) }
        }
    }

    @Test
    fun calendarDaysCrossYearEndAndLeapDay() {
        assertEquals(state(1, "2027-01-02", 1), after(hit(1, "2026-12-31")).plain())
        assertEquals(state(1, "2028-03-01", 1), after(hit(1, "2028-02-28")).plain())
    }

    @Test
    fun clockChangeDoesNotShiftTheDate() {
        // The night of 28 March 2027 has 23 hours in Madrid, so adding 48 hours would land on the 30th.
        val madrid = ZoneId.of("Europe/Madrid")
        val answered = Instant.parse("2027-03-27T22:30:00Z").atZone(madrid).toLocalDate()
        assertEquals(day("2027-03-27"), answered)
        assertEquals(state(1, "2027-03-29", 1), after(hit(1, answered.toString())).plain())
    }

    @Test
    fun timeZoneChangeOnlyChangesToday() {
        val state = after(hit(1, "2026-06-30"))
        assertEquals(state(1, "2026-07-02", 1), state.plain())
        val now = Instant.parse("2026-07-01T23:30:00Z")
        val today = { zone: String -> now.atZone(ZoneId.of(zone)).toLocalDate() }
        assertEquals(ReviewStatus.DUE, ReviewSchedule.status(state, today("Europe/Madrid")))
        assertEquals(ReviewStatus.SCHEDULED, ReviewSchedule.status(state, today("America/New_York")))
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
        val inOrder = events.sortedBy { it.seq }.fold(null as ReviewState?) { state, event -> ReviewSchedule.next(state, event) }
        assertEquals(inOrder, ReviewSchedule.replay(events))
        assertEquals(3L, inOrder?.lastSeq)
        assertNull(ReviewSchedule.replay(emptyList()))
    }

    @Test
    fun chanceDependsOnTheStatus() {
        val day = LocalDate.parse("2026-12-20")
        val memory = Memory(stability = 5000, difficulty = 5000, lastDay = day)
        assertEquals(0.5, ReviewSchedule.chance(null, day), 0.0)
        assertEquals(0.4, ReviewSchedule.chance(ReviewState(0, day, 1, memory), day), 0.0)
        assertEquals(0.9, ReviewSchedule.chance(ReviewState(2, day, 1, memory), day.plusDays(5)), 1e-9)
    }
}
