package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.domain.learning.AnswerPace
import io.github.maershal.spanigation.domain.learning.GradeMoment
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.TimedRound
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import org.junit.Assert.assertEquals
import org.junit.Test

class AnswerPaceTest {
    private val inMind = AnswerMethod.IN_MIND

    /** Grades of one round started at zero, given at these seconds. */
    private fun round(vararg seconds: Int, id: String = "a") =
        seconds.map { GradeMoment(id, 0, it * 1000L, ItemKind.FORM, inMind) }

    @Test
    fun emptyHistoryGivesTheAssumedPace() {
        val expected = mapOf(
            AnswerMethod.IN_MIND to 9.0, AnswerMethod.MULTIPLE_CHOICE to 10.0, AnswerMethod.AUDIO_ONLY to 11.0,
            AnswerMethod.SPOKEN to 12.0, AnswerMethod.TYPED to 15.0,
        )
        assertEquals(expected, AnswerMethod.entries.associateWith { AnswerPace.secondsPerCard(emptyList(), it) })
        assertEquals(listOf(20, 33, 40), AnswerPace.MINUTES.map { AnswerPace.cards(it, 9.0) })
    }

    @Test
    fun timeIsCountedFromTheGradeBeforeOrTheStartOfTheRound() {
        assertEquals(listOf(8.0, 12.0, 5.0), AnswerPace.times(round(8, 20, 25), inMind))
        // Rounds may be answered by turns.
        val mixed = listOf(round(8, 20), round(3, 9, id = "b")).let { (a, b) -> listOf(a[0], b[0], a[1], b[1]) }
        assertEquals(listOf(8.0, 3.0, 12.0, 6.0), AnswerPace.times(mixed, inMind))
    }

    @Test
    fun clockTurnedBackGivesNoTime() {
        assertEquals(listOf(10.0, 7.0), AnswerPace.times(round(10, 10, 4, 11), inMind))
        assertEquals(emptyList<Double>(), AnswerPace.times(round(0, -5), inMind))
    }

    @Test
    fun breakCountsAsNinetySecondsAndIsCutOff() {
        val seconds = IntArray(20) { if (it < 10) 8 * (it + 1) else 8 * it + 600 }
        val times = AnswerPace.times(round(*seconds), inMind)
        assertEquals(List(10) { 8.0 } + 90.0 + List(9) { 8.0 }, times)
        assertEquals((20 * 8.0 + 12 * 9) / 32, AnswerPace.secondsPerCard(times, inMind), 1e-9)
    }

    @Test
    fun shortestAndLongestTenthsAreCutOff() {
        fun pace(times: List<Double>) = AnswerPace.secondsPerCard(times, inMind)
        // Nine are too few to cut anything.
        val nine = List(8) { 10.0 } + 90.0
        assertEquals((170.0 + 108) / 21, pace(nine), 1e-9)
        // From ten on one goes at each end, whatever their order.
        assertEquals((10 * 10.0 + 108) / 22, pace(listOf(90.0) + List(8) { 10.0 } + 1.0), 1e-9)
        val many = List(19) { 90.0 } + List(162) { 10.0 } + List(19) { 1.0 }
        assertEquals((200 * 10.0 + 108) / 212, pace(many), 1e-9)
    }

    @Test
    fun cardAnsweredInAnotherWayIsNotAddedToTheNextOne() {
        val grades = round(8, 58, 65, 100, 106).toMutableList()
        grades[1] = grades[1].copy(method = AnswerMethod.TYPED)
        grades[3] = grades[3].copy(kind = ItemKind.EXERCISE)
        assertEquals(listOf(8.0, 7.0, 6.0), AnswerPace.times(grades, inMind))
        assertEquals(listOf(50.0), AnswerPace.times(grades, AnswerMethod.TYPED))
    }

    @Test
    fun onlyTheLatestAnswersCount() {
        val times = AnswerPace.times(round(*IntArray(250) { if (it < 50) 60 * (it + 1) else 3000 + 5 * (it - 49) }), inMind)
        assertEquals(List(200) { 5.0 }, times)
    }

    @Test
    fun numberOfCardsStaysWithinBounds() {
        assertEquals(3, AnswerPace.cards(3, 90.0))
        assertEquals(40, AnswerPace.cards(3, 1.0))
        assertEquals(20, AnswerPace.cards(5, 15.0))
    }

    @Test
    fun roundsOfOneLengthAreOfferedOnce() {
        assertEquals(listOf(TimedRound(3, 20), TimedRound(5, 33), TimedRound(10, 40)), AnswerPace.rounds(9.0, available = 500))
        assertEquals(listOf(TimedRound(3, 20), TimedRound(5, 25)), AnswerPace.rounds(9.0, available = 25))
        assertEquals(listOf(TimedRound(3, 1)), AnswerPace.rounds(9.0, available = 1))
        assertEquals(listOf(TimedRound(3, 40)), AnswerPace.rounds(1.0, available = 500))
        assertEquals(emptyList<TimedRound>(), AnswerPace.rounds(9.0, available = 0))
    }
}
