package io.github.maershal.spanigation.progress

import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.learning.ActivityMap
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.progress.dayAt
import java.io.File
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ActivityHeatmapTest {
    /** A Friday, so that the first and the last week of the map both lack some days. */
    private val today = LocalDate.parse("2026-12-25")
    private val map = ActivityMap(today, emptyMap())

    /** Days of 20 pixels every 24 pixels, after 5 pixels of space around the grid. */
    private fun at(x: Float, y: Float) = dayAt(map.weeks, x, y, cellPx = 20f, gapPx = 4f, insetPx = 5f)

    @Test
    fun middleOfEveryDayIsThatDay() {
        map.weeks.forEachIndexed { column, week ->
            week.forEachIndexed { row, day -> assertEquals(day, at(5f + column * 24 + 10, 5f + row * 24 + 10)) }
        }
        assertEquals("Without any space around", map.weeks[1][0], dayAt(map.weeks, 24f, 0f, cellPx = 20f, gapPx = 4f))
    }

    @Test
    fun edgesOfADayFollowTheSpaceAroundTheGrid() {
        val day = map.weeks[1][2]
        assertEquals(day, at(29f, 53f))
        assertEquals(day, at(48.9f, 72.9f))
        assertNull(at(28.9f, 53f))
        assertNull(at(29f, 52.9f))
    }

    @Test
    fun nothingIsBetweenTheDaysNorOutsideOfTheGrid() {
        assertNull("Between weeks", at(5f + 22, 5f + 34))
        assertNull("Between days of a week", at(5f + 34, 5f + 22))
        assertNull(at(-1f, 40f))
        assertNull(at(40f, -30f))
        assertNull("The space around", at(4f, 40f))
        assertNull(at(5f + map.weeks.size * 24 + 1, 40f))
        assertNull(at(40f, 5f + 7 * 24 + 1))
    }

    @Test
    fun placesOfDaysOutsideOfTheMapAreEmpty() {
        assertNull("Before the first day", map.weeks.first().first())
        assertNull(at(15f, 15f))
        val last = 5f + map.weeks.lastIndex * 24 + 10
        assertEquals(today, at(last, 5f + 4 * 24 + 10))
        assertNull("Tomorrow", at(last, 5f + 5 * 24 + 10))
    }

    @Test
    fun answersAreCountedInPolish() {
        val file = File(checkNotNull(System.getProperty("spanigation.repository")), "android/app/src/main/res/values/strings.xml").readText()
        fun string(name: String) = checkNotNull(Regex("""<string name="$name">(.*?)</string>""").find(file)).groupValues[1]
        val strings = mapOf(
            R.string.activity_answers_one to string("activity_answers_one"),
            R.string.activity_answers_few to string("activity_answers_few"),
            R.string.activity_answers_many to string("activity_answers_many"),
        )
        val expected = mapOf(
            0 to "0 odpowiedzi", 1 to "1 odpowiedź", 2 to "2 odpowiedzi", 4 to "4 odpowiedzi", 5 to "5 odpowiedzi",
            12 to "12 odpowiedzi", 22 to "22 odpowiedzi",
        )
        val counted = expected.mapValues { (count, _) ->
            val label = polishPlural(count, R.string.activity_answers_one, R.string.activity_answers_few, R.string.activity_answers_many)
            strings.getValue(label).format(count)
        }
        assertEquals(expected, counted)
    }
}
