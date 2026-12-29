package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.domain.learning.Fsrs
import io.github.maershal.spanigation.domain.learning.Memory
import io.github.maershal.spanigation.domain.learning.Rating
import java.time.LocalDate
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FsrsTest {
    private val start: LocalDate = LocalDate.parse("2027-03-01")

    /** What [Fsrs] should give after a grade on a day, counted from the first one. */
    private class Expected(val day: Long, val grade: Int, val stability: Long, val difficulty: Long, val interval: Long)

    private fun check(series: String, vararg expected: Expected) {
        var memory: Memory? = null
        var last = 0L
        for ((index, answer) in expected.withIndex()) {
            last = maxOf(last, answer.day)
            memory = Fsrs.next(memory, Rating.entries[answer.grade - 1], start.plusDays(answer.day))
            val name = "$series, answer ${index + 1}"
            assertEquals(name, Memory(answer.stability, answer.difficulty, start.plusDays(last)), memory)
            assertEquals(name, answer.interval, Fsrs.interval(memory))
        }
    }

    /** Counted outside the app and compared with py-fsrs. The interval after a mistake is counted, but never used. */
    @Test
    fun knownSeriesGiveKnownNumbers() {
        check(
            "A",
            Expected(0, 3, 2307, 2118, 2), Expected(2, 3, 10965, 2111, 11), Expected(13, 3, 46282, 2104, 46),
            Expected(60, 1, 2940, 7390, 3), Expected(60, 3, 2940, 7378, 3), Expected(62, 3, 6537, 7366, 7),
            Expected(69, 3, 16363, 7354, 16),
        )
        check(
            "B",
            Expected(0, 1, 212, 6413, 1), Expected(0, 3, 247, 6402, 1), Expected(1, 3, 2023, 6391, 2),
            Expected(3, 3, 6454, 6380, 6), Expected(9, 1, 1077, 8795, 1), Expected(9, 1, 381, 9589, 1),
            Expected(10, 3, 1007, 9575, 1),
        )
        check(
            "C",
            Expected(0, 2, 1293, 5112, 1), Expected(1, 2, 3249, 6740, 3), Expected(4, 2, 6728, 7821, 7),
            Expected(11, 3, 15356, 7808, 15),
        )
        check("D", Expected(10, 3, 2307, 2118, 2), Expected(8, 3, 2307, 2111, 2), Expected(14, 3, 16189, 2104, 16))
    }

    @Test
    fun intervalStaysBetweenADayAndAYear() {
        fun interval(stability: Long) = Fsrs.interval(Memory(stability, 5000, start))
        assertEquals(listOf(1L, 1, 1, 2, 365, 365), listOf(1L, 499, 1499, 1500, 365_499, 9_000_000).map(::interval))
    }

    @Test
    fun numbersStayInTheirRangeAndAHitNeverWeakensMemory() {
        val random = Random(20261227)
        repeat(2000) { series ->
            var memory: Memory? = null
            var day = start
            repeat(40) {
                day = day.plusDays(if (random.nextInt(3) == 0) 0 else random.nextInt(200) - 5L)
                val rating = Rating.entries[random.nextInt(3)]
                val next = Fsrs.next(memory, rating, day)
                assertTrue("$series: $next", next.stability >= 1 && next.difficulty in 1000..10_000)
                val before = memory
                if (before != null) {
                    assertTrue("$series: $before $next", rating == Rating.FORGOTTEN || next.stability >= before.stability)
                    assertTrue(next.lastDay >= before.lastDay)
                }
                memory = next
            }
        }
    }

    @Test
    fun chanceIsNinetyPercentAfterTheStabilityAndFallsWithTime() {
        val memory = Memory(stability = 10_000, difficulty = 5000, lastDay = start)
        assertEquals(1.0, Fsrs.chance(memory, start), 0.0)
        assertEquals("A clock turned back", 1.0, Fsrs.chance(memory, start.minusDays(3)), 0.0)
        assertEquals(0.9, Fsrs.chance(memory, start.plusDays(10)), 1e-9)
        val later = (0L..400L).map { Fsrs.chance(memory, start.plusDays(it)) }
        assertEquals(later.sortedDescending(), later)
        assertTrue(later.last() in 0.0..0.9)
    }
}
