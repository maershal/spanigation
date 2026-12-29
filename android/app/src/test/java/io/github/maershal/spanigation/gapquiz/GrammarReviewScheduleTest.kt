package io.github.maershal.spanigation.gapquiz

import io.github.maershal.spanigation.domain.gapquiz.AccentSlip
import io.github.maershal.spanigation.domain.gapquiz.GapAnswer
import io.github.maershal.spanigation.domain.gapquiz.GapCheck
import io.github.maershal.spanigation.domain.gapquiz.GapMethod
import io.github.maershal.spanigation.domain.gapquiz.GapQuestion
import io.github.maershal.spanigation.domain.gapquiz.GapQuiz
import io.github.maershal.spanigation.domain.gapquiz.GrammarOverview
import io.github.maershal.spanigation.domain.gapquiz.GrammarReviewSchedule
import io.github.maershal.spanigation.domain.gapquiz.GrammarReviewState
import io.github.maershal.spanigation.domain.gapquiz.GrammarReviews
import io.github.maershal.spanigation.domain.gapquiz.accentSlip
import io.github.maershal.spanigation.domain.gapquiz.check
import io.github.maershal.spanigation.domain.gapquiz.rightAnswer
import io.github.maershal.spanigation.domain.grammar.TextSpan
import io.github.maershal.spanigation.domain.learning.Memory
import io.github.maershal.spanigation.domain.learning.ReviewStatus
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.settings.AccentPolicy
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GrammarReviewScheduleTest {
    private val today = LocalDate.parse("2026-12-20")
    private val rightChoice = GapAnswer("a", GapMethod.CHOICE, isRight = true)
    private val rightTyped = GapAnswer("a", GapMethod.TYPED, isRight = true)
    private val wrong = GapAnswer("en", GapMethod.CHOICE, isRight = false)

    private fun question(id: String, answer: String = "a", vararg distractors: String = arrayOf("en", "de")) =
        GapQuestion(id, "guide", "Voy ___ casa.", answer, distractors.toList(), "Idę do domu.", listOf(TextSpan("Kierunek.")))

    private fun state(step: Int, due: LocalDate) = GrammarReviewState(step, due, Memory(5_000, 5_000, today.minusDays(9)), 1, 1)

    // The day of the next repetition

    @Test
    fun firstChoiceComesBackAfterOneDayAndATypedWordAfterTwo() {
        val chosen = GrammarReviewSchedule.next(null, rightChoice, today)
        assertEquals(today.plusDays(1) to 1, chosen.dueDay to chosen.step)
        val typed = GrammarReviewSchedule.next(null, rightTyped, today)
        assertEquals(today.plusDays(2) to 1, typed.dueDay to typed.step)
        assertEquals(1 to 1, typed.answers to typed.hits)
    }

    @Test
    fun mistakeComesBackToday() {
        val long = state(4, today.plusDays(20))
        for (previous in listOf(null, long)) for (method in GapMethod.entries) {
            val next = GrammarReviewSchedule.next(previous, GapAnswer(null, method, isRight = false), today)
            assertEquals(0 to today, next.step to next.dueDay)
            assertEquals(ReviewStatus.TO_FIX, GrammarReviewSchedule.status(next, today.minusDays(1)))
            assertEquals(previous?.hits ?: 0, next.hits)
            assertEquals((previous?.answers ?: 0) + 1, next.answers)
        }
        val corrected = GrammarReviewSchedule.next(GrammarReviewSchedule.next(long, wrong, today), rightChoice, today)
        assertTrue("The day from before the mistake no longer counts", corrected.dueDay < long.dueDay)
        assertTrue(corrected.dueDay > today)
    }

    @Test
    fun rightAnswerWithHelpComesBackLikeAMistake() {
        val long = state(4, today.plusDays(20))
        for (previous in listOf(null, long)) for (answer in listOf(rightChoice, rightTyped, wrong)) {
            assertEquals(GrammarReviewSchedule.next(previous, wrong, today), GrammarReviewSchedule.next(previous, answer, today, isHelped = true))
        }
    }

    @Test
    fun rightAnswerNeverBringsTheDayCloser() {
        val far = state(5, today.plusDays(90))
        for (answer in listOf(rightChoice, rightTyped)) {
            assertEquals(far.dueDay, GrammarReviewSchedule.next(far, answer, today).dueDay)
        }
    }

    @Test
    fun answersInTimeLeadToLongerAndLongerBreaks() {
        var state = GrammarReviewSchedule.next(null, rightTyped, today)
        val breaks = List(4) {
            val day = state.dueDay
            state = GrammarReviewSchedule.next(state, rightTyped, day)
            state.dueDay.toEpochDay() - day.toEpochDay()
        }
        assertEquals(breaks.sorted().distinct(), breaks)
        assertTrue(state.step >= GrammarReviewSchedule.LONG_STEP)
    }

    // The order of a round

    private val pool = List(30) { question("q$it") }

    @Test
    fun mistakesComeFirstThenTheOldestDayThenNewQuestions() {
        val states = mapOf(
            "q3" to state(2, today), "q4" to state(1, today.minusDays(5)), "q5" to state(0, today), "q6" to state(0, today.minusDays(1)),
            "q7" to state(3, today.plusDays(1)),
        )
        val round = GrammarReviewSchedule.plan(pool, states, today, 7)!!
        assertEquals(listOf("q6", "q5", "q4", "q3"), round.questions.take(4).map { it.id })
        assertEquals(10, round.questions.toSet().size)
        assertTrue("Six new ones", round.questions.drop(4).none { it.id in states })
        assertEquals(round, GrammarReviewSchedule.plan(pool, states, today, 7))
        assertEquals(9, GrammarReviewSchedule.plan(pool, states, today, 7, GrammarReviewSchedule.NEW_IN_MIXED_ROUND)!!.questions.size)
    }

    @Test
    fun moreThanARoundIsLeftForTheNextOne() {
        val states = pool.associate { it.id to state(1, today) } + ("q29" to state(0, today))
        val round = GrammarReviewSchedule.plan(pool, states, today, 3)!!
        assertEquals(10, round.questions.size)
        assertEquals("q29", round.questions.first().id)
    }

    @Test
    fun whatIsPlannedForLaterComesOnlyInAnExtraRound() {
        val few = pool.take(12)
        val states = few.withIndex().associate { (index, it) -> it.id to state(2, today.plusDays(12L - index)) }
        assertNull(GrammarReviewSchedule.plan(few, states, today, 7))
        val extra = GrammarReviewSchedule.planExtra(few, states, today, 7)!!
        assertEquals((11 downTo 2).map { "q$it" }, extra.questions.map { it.id })
        assertNull(GrammarReviewSchedule.planExtra(few, emptyMap(), today, 7))
    }

    // "Opanowany" and the counters

    @Test
    fun masteredMeansFourOfFiveRememberedForLong() {
        fun isMastered(long: Int, short: Int, all: Int = 12): Boolean {
            val quiz = GapQuiz("q", "guide", pool.take(all), ContentTrust.APPROVED)
            val states = List(long) { "q$it" to state(2, today) } + List(short) { "q${long + it}" to state(1, today) }
            return GrammarOverview.of(listOf(quiz), GrammarReviews(today, states = states.toMap()), emptySet()).guides.getValue("guide").isMastered
        }
        assertTrue(isMastered(long = 10, short = 0))
        assertFalse("75%", isMastered(long = 9, short = 3))
        assertTrue("Exactly 80%", isMastered(long = 8, short = 0, all = 10))
        assertFalse(isMastered(long = 0, short = 0))
        assertFalse(GrammarReviewSchedule.isMastered(0, 0))
    }

    @Test
    fun onlyChosenGuidesWaitTogether() {
        val quizzes = listOf(
            GapQuiz("a", "one", pool.take(4), ContentTrust.APPROVED), GapQuiz("b", "two", pool.subList(4, 8), ContentTrust.APPROVED),
        )
        val states = mapOf(
            "q0" to state(0, today), "q1" to state(1, today), "q2" to state(3, today.plusDays(4)),
            "q4" to state(1, today.minusDays(2)), "gone" to state(0, today),
        )
        val overview = GrammarOverview.of(quizzes, GrammarReviews(today, setOf("one", "unknown"), states), emptySet())
        assertEquals(2, overview.waiting)
        with(overview.guides.getValue("one")) { assertEquals(listOf(2, 1, today.plusDays(4)), listOf(waiting, new, nextDueDay)) }
        assertEquals(1, overview.guides.getValue("two").waiting)
    }

    // Typed words

    @Test
    fun accentPolicyDecidesAboutASlip() {
        val question = question("accent", "Qué", "Cuál", "Cómo")
        fun check(typed: String, policy: AccentPolicy) = question.check(typed, policy)
        assertEquals(GapCheck.Graded(GapAnswer("que", GapMethod.TYPED, isRight = false)), check("que", AccentPolicy.STRICT))
        assertEquals(GapCheck.AccentRetry(AccentSlip.MISSING), check("que", AccentPolicy.RETRY_ONCE))
        assertEquals(GapCheck.Graded(GapAnswer("que", GapMethod.TYPED, isRight = true)), check(" que ", AccentPolicy.LENIENT))
        for (policy in AccentPolicy.entries) {
            assertEquals(GapCheck.Graded(GapAnswer("QUÉ", GapMethod.TYPED, isRight = true)), check("QUÉ", policy))
            assertEquals(GapCheck.Graded(GapAnswer("cual", GapMethod.TYPED, isRight = false)), check("cual", policy))
            assertEquals(GapCheck.Blank, check("  ", policy))
        }
    }

    @Test
    fun otherRightAnswersAreGradedLikeTheMainOne() {
        val question = question("other", "supe", "conocí").copy(alsoRight = listOf("me enteré de"))
        fun graded(typed: String, isRight: Boolean) = GapCheck.Graded(GapAnswer(typed, GapMethod.TYPED, isRight))
        for (policy in AccentPolicy.entries) {
            assertEquals(graded("Me enteré de", true), question.check("Me enteré de", policy))
            assertEquals(graded("supe", true), question.check("supe", policy))
            assertEquals(graded("conoci", false), question.copy(distractors = listOf("conoci")).check("conoci", policy))
        }
        assertEquals(GapCheck.AccentRetry(AccentSlip.MISSING), question.check("me entere de", AccentPolicy.RETRY_ONCE))
        assertEquals(graded("me entere de", false), question.check("me entere de", AccentPolicy.STRICT))
        assertEquals("me enteré de", question.rightAnswer("me entere de"))
        assertEquals("supe", question.rightAnswer("supé"))
        assertNull(question.rightAnswer("conocí"))
        assertNull(question.rightAnswer("me entero de"))
    }

    @Test
    fun slipIsNamedOnlyWhenTheLettersAreRight() {
        val question = question("accent", "está", "esta", "éste")
        assertNull("The accent is the whole question here", question.accentSlip("esta"))
        assertEquals(AccentSlip.MISPLACED, question.accentSlip("ésta"))
        assertNull(question.accentSlip("está"))
        assertNull(question.accentSlip("este"))
        assertEquals(
            GapCheck.Graded(GapAnswer("esta", GapMethod.TYPED, isRight = false)), question.check("esta", AccentPolicy.LENIENT),
        )
    }
}
