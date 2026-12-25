package io.github.maershal.spanigation.grammar

import io.github.maershal.spanigation.domain.grammar.TimePosition
import io.github.maershal.spanigation.domain.grammar.TimeSliderOutcome
import io.github.maershal.spanigation.domain.grammar.TimeSliderPractice
import io.github.maershal.spanigation.domain.grammar.timeSliderTasks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeSliderTest {
    private val start = TimeSliderPractice(scenes = 10, seed = 7)
    private val target = checkNotNull(start.task).target
    private val other = TimePosition.entries.first { it != target }

    @Test
    fun seedDecidesTheOrder() {
        assertEquals(timeSliderTasks(10, 7), timeSliderTasks(10, 7))
        assertNotEquals(timeSliderTasks(10, 7), timeSliderTasks(10, 8))
    }

    @Test
    fun everySceneComesOnceAndEveryPositionAtLeastThreeTimes() {
        for (seed in 0L..200L) {
            val tasks = timeSliderTasks(10, seed)
            assertEquals((0..9).toList(), tasks.map { it.sceneIndex }.sorted())
            for (position in TimePosition.entries) assertTrue("$seed $position", tasks.count { it.target == position } >= 3)
        }
    }

    @Test
    fun rightPositionCountsOnlyAtTheFirstAttempt() {
        val right = start.select(target).check()
        assertEquals(TimeSliderOutcome.RIGHT, right.outcome)
        assertEquals(1, right.score)

        val wrong = start.select(other).check()
        assertEquals(TimeSliderOutcome.WRONG, wrong.outcome)
        val corrected = wrong.select(target)
        assertEquals("Moving the event hides the result", TimeSliderOutcome.OPEN, corrected.outcome)
        assertEquals(TimeSliderOutcome.RIGHT, corrected.check().outcome)
        assertEquals(0, corrected.check().score)
    }

    @Test
    fun nothingIsCheckedWithoutAPosition() {
        val unchosen = start.check()
        assertEquals(TimeSliderOutcome.NOTHING_CHOSEN, unchosen.outcome)
        assertEquals(false, unchosen.hasMissed)
        assertSame("The answer is offered only after a mistake", start, start.reveal())
    }

    @Test
    fun revealedAnswerIsNotScored() {
        val revealed = start.select(other).check().reveal()
        assertEquals(TimeSliderOutcome.REVEALED, revealed.outcome)
        assertEquals(target, revealed.selected)
        assertEquals(0, revealed.score)
        assertSame("Solved, so nothing moves any more", revealed, revealed.select(other))
    }

    @Test
    fun nextSceneStartsEmptyAndTheLastOneEndsThePractice() {
        assertSame("Not before the answer", start, start.next())
        var practice = start
        repeat(10) {
            assertNull(practice.selected)
            practice = practice.select(checkNotNull(practice.task).target).check().next()
        }
        assertNull(practice.task)
        assertEquals(10, practice.score)
    }
}
