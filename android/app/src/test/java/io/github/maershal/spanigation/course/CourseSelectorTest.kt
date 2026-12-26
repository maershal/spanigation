package io.github.maershal.spanigation.course

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.course.CourseCatalog
import io.github.maershal.spanigation.domain.course.CourseContent
import io.github.maershal.spanigation.domain.course.CourseItem
import io.github.maershal.spanigation.domain.course.CourseMode
import io.github.maershal.spanigation.domain.course.CourseProgress
import io.github.maershal.spanigation.domain.course.CourseScore
import io.github.maershal.spanigation.domain.course.CourseSelector
import java.time.Instant
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseSelectorTest {
    private val now = Instant.parse("2026-12-25T10:00:00Z")
    private val passed = CourseProgress(passedAt = now)

    @Test
    fun currentStepIsTheFirstOneNotPassed() {
        assertEquals("L01", CourseSelector.current(emptyMap())?.id)
        assertEquals("Finished quizzes pass nothing", "L01", CourseSelector.current(mapOf("L01" to CourseProgress(quizzesDone = 9)))?.id)
        assertEquals("A later one may be passed first", "L01", CourseSelector.current(mapOf("L10" to passed))?.id)
        val first = CourseCatalog.steps.take(9).associate { it.id to passed }
        assertEquals("M1", CourseSelector.current(first)?.id)
        assertEquals(9, CourseSelector.passedLevels(first + ("M1" to passed)))
        assertNull(CourseSelector.current(CourseCatalog.steps.associate { it.id to passed }))
    }

    @Test
    fun fourOfFiveAnswersPass() {
        for ((correct, total) in listOf(8 to 10, 7 to 8, 4 to 5, 1 to 1, 10 to 10)) assertTrue("$correct/$total", CourseScore(correct, total).passes)
        for ((correct, total) in listOf(7 to 10, 6 to 8, 3 to 4, 0 to 0)) assertFalse("$correct/$total", CourseScore(correct, total).passes)
    }

    @Test
    fun onlyACheckPassesAndAWorseOneTakesNothingBack() {
        val quiz = CourseProgress().after(CourseMode.QUIZ, CourseScore(5, 5), now)
        assertEquals(CourseProgress(quizzesDone = 1), quiz)
        assertEquals(quiz, quiz.after(CourseMode.CHECK, CourseScore(7, 10), now))
        val best = quiz.after(CourseMode.CHECK, CourseScore(9, 10), now)
        assertEquals(CourseProgress(1, now, CourseScore(9, 10)), best)
        val later = now.plusSeconds(60)
        assertEquals(best, best.after(CourseMode.CHECK, CourseScore(8, 10), later))
        assertEquals(best, best.after(CourseMode.CHECK, CourseScore(2, 10), later))
        assertEquals(CourseProgress(1, now, CourseScore(10, 10)), best.after(CourseMode.CHECK, CourseScore(10, 10), later))
        // 7 of 8 is worse than 9 of 10, whatever the numbers of answers.
        assertEquals(CourseScore(9, 10), best.after(CourseMode.MILESTONE, CourseScore(7, 8), later).best)
    }

    @Test
    fun missingPacksAreNoticedByTheKindOfTheStep() {
        val older = CourseContent(forms = mapOf(VerbCategory.PRESENT to 5, VerbCategory.PRETERITE to 5), sentences = mapOf(VerbCategory.PRETERITE to 1))
        fun lacks(id: String) = older.lacks(checkNotNull(CourseCatalog.step(id)))
        assertEquals(listOf(false, true, true), listOf("L01", "L24", "M6").map(::lacks))
        assertTrue("Forms alone make no sentences", lacks("M1"))
        assertTrue("Sentences of one of its two tenses are not enough", lacks("M2"))
        assertFalse(CourseContent().hasForms)
    }

    @Test
    fun roundTakesBothTensesEquallyAndDifferentVerbs() {
        val slots = listOf(VerbCategory.CONDITIONAL, VerbCategory.PROHIBITION).flatMap { tense ->
            List(30) { verb -> tense.persons.map { FormSlot("verb$verb", tense, it) } }.flatten()
        }
        val items = slots.map { CourseItem(it.formId, it) }
        for (seed in 0L..20) {
            val round = CourseSelector.draw(items, 10, Random(seed)).map { it.slot }
            assertEquals(mapOf(VerbCategory.CONDITIONAL to 5, VerbCategory.PROHIBITION to 5), round.groupingBy { it.category }.eachCount())
            assertEquals(10, round.map { it.verbId }.toSet().size)
        }
        assertEquals("Fewer than wanted", 3, CourseSelector.draw(items.take(3), 10, Random(1)).toSet().size)
        assertEquals(emptyList<CourseItem>(), CourseSelector.draw(emptyList(), 10, Random(1)))
    }
}
