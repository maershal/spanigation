package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.ItemKey
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.PlanCandidate
import io.github.maershal.spanigation.domain.learning.PlanRequest
import io.github.maershal.spanigation.domain.learning.ReviewEvent
import io.github.maershal.spanigation.domain.learning.ReviewSchedule
import io.github.maershal.spanigation.domain.learning.ReviewState
import io.github.maershal.spanigation.domain.learning.ReviewStatus
import io.github.maershal.spanigation.domain.learning.SessionPlanner
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.time.LocalDate
import java.util.Random
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Two kinds of simulated students learn with the real planner, once with the current intervals and once with the fixed
 * ones used before. All constants of the students and the course of a day come from the owner's `powtorki.py`. Do not
 * tune them to make this test pass: the threshold would no longer mean anything.
 */
class StudySimulation {
    @Test
    fun studentWithAPowerCurveRemembersMore() = compare("A") { PowerCurveStudent(it) }

    @Test
    fun studentWithFadingTracesRemembersMore() = compare("B") { TraceStudent(it) }

    private fun compare(name: String, student: (Random) -> Student) {
        // Neighbouring seeds of Random begin with almost the same numbers, so all students would be alike.
        val seeds = Random(1000).let { random -> List(STUDENTS) { random.nextLong() } }
        fun results(next: (ReviewState?, ReviewEvent) -> ReviewState) = seeds.map { study(student, next, it) }
        val old = results(::fixedIntervals)
        val new = results(ReviewSchedule::next)
        val gain = new.map { it.remembered }.average() / old.map { it.remembered }.average() - 1
        val accuracy = new.map { it.accuracy }.average()
        val summary = "Student $name, old: ${old.summary()}; new: ${new.summary()}; gain %.1f%%".format(gain * 100)
        println(summary)
        assertTrue(summary, gain >= 0.05)
        assertTrue(summary, accuracy in 0.85..0.97)
    }

    private fun List<Result>.summary() = "remembered %.0f of %.0f, accuracy %.3f"
        .format(map { it.remembered }.average(), map { it.known }.average(), map { it.accuracy }.average())

    /** [remembered] is the expected number of cards the student would answer correctly on the day after the last one. */
    private class Result(val remembered: Double, val known: Int, val accuracy: Double)

    private fun study(newStudent: (Random) -> Student, next: (ReviewState?, ReviewEvent) -> ReviewState, seed: Long): Result {
        val random = Random(seed)
        val student = newStudent(random)
        val states = mutableListOf<ReviewState>()
        var seq = 0L
        var reviews = 0
        var hits = 0
        for (day in 0 until DAYS) {
            val today = START.plusDays(day.toLong())
            repeat(ROUNDS_A_DAY) { round ->
                // The planner takes cards that are not waiting only when they are new, so the others are left out for speed.
                val waiting = states.indices.filter { ReviewSchedule.status(states[it], today) != ReviewStatus.SCHEDULED }
                val known = states.size
                val fresh = known until known + SessionPlanner.MAX_QUESTIONS
                val candidates = (waiting + fresh).map { candidate(it, states.getOrNull(it)) }
                val plan = SessionPlanner.plan(
                    PlanRequest(ItemKind.FORM, candidates, correctionsOnly = false, today, seed + day * ROUNDS_A_DAY + round),
                )
                // New cards get their numbers in the order in which they are asked.
                for (question in plan) {
                    val card = question.item.id.toInt().takeIf { it < known } ?: states.size
                    val chance = student.chance(card, day)
                    val isHit = random.nextDouble() < (chance ?: NEW_CARD_CHANCE)
                    student.learn(card, day, isHit)
                    if (chance != null) {
                        reviews++
                        if (isHit) hits++
                    }
                    val event = ReviewEvent(++seq, today, isHit, helped = false, AnswerMethod.TYPED)
                    if (card == states.size) states += next(null, event) else states[card] = next(states[card], event)
                }
            }
        }
        return Result(states.indices.sumOf { student.chance(it, DAYS)!! }, states.size, hits.toDouble() / reviews)
    }

    /** Every card is another verb, and the persons take turns. */
    private fun candidate(card: Int, state: ReviewState?) = PlanCandidate(
        ItemKey(ItemKind.FORM, card.toString()),
        FormSlot("verb$card", VerbCategory.PRESENT, PERSONS[card % PERSONS.size]),
        revision = 1,
        pronouns = emptyList(),
        state = state,
    )

    /** Schedule version 1: a hit on or after the due day climbs one step, a mistake goes back to the start. */
    private fun fixedIntervals(previous: ReviewState?, event: ReviewEvent): ReviewState = when {
        !event.isHit -> ReviewState(0, event.day, event.seq)
        previous != null && previous.step > 0 && event.day < previous.dueDay -> previous.copy(lastSeq = event.seq)
        else -> {
            val step = min((previous?.step ?: 0) + 1, FIXED.size)
            ReviewState(step, event.day.plusDays(FIXED[step - 1]), event.seq)
        }
    }

    private interface Student {
        /** Of a correct answer, or null for a card never seen. */
        fun chance(card: Int, day: Int): Double?
        fun learn(card: Int, day: Int, isHit: Boolean)
    }

    /** A: forgets along a power curve like the one in FSRS, but every student and card differ from its defaults. */
    private class PowerCurveStudent(private val random: Random) : Student {
        private class Card(var stability: Double, val difficulty: Double, var lastDay: Int)

        private val talent = exp(random.gauss(0.0, 0.35))
        private val cards = mutableMapOf<Int, Card>()

        override fun chance(card: Int, day: Int) = cards[card]?.let { curve(max((day - it.lastDay).toDouble(), 0.02), it.stability) }

        override fun learn(card: Int, day: Int, isHit: Boolean) {
            val known = cards[card]
            if (known == null) {
                val difficulty = random.gauss(5.0, 2.0).coerceIn(1.0, 10.0)
                val stability = (if (isHit) 2.3 else 0.4) * talent * exp(random.gauss(0.0, 0.4))
                cards[card] = Card(stability, difficulty, day)
                return
            }
            val s = known.stability
            val d = known.difficulty
            val forgotten = 1 - curve((day - known.lastDay).toDouble(), s)
            val changed = when {
                day == known.lastDay -> s * (if (isHit) 1.05 else 0.6)
                isHit -> s * (1 + exp(1.8722) * 0.8 * (11 - d) * s.pow(-0.1666) * (exp(forgotten * 0.796) - 1))
                else -> min(1.4835 * d.pow(-0.0614) * ((s + 1).pow(0.2629) - 1) * exp(forgotten * 1.6483), s)
            }
            known.stability = max(changed, 0.05)
            known.lastDay = day
        }

        private fun curve(days: Double, stability: Double) = (1 + FACTOR * days / stability).pow(DECAY)

        private companion object {
            const val DECAY = -0.1542
            val FACTOR = 0.9.pow(1 / DECAY) - 1
        }
    }

    /** B: activation as in ACT-R, where the trace of every answer fades on its own. It shares nothing with FSRS. */
    private class TraceStudent(private val random: Random) : Student {
        private class Trace(val day: Int, val weight: Double)
        private class Card(val decay: Double, val hardness: Double, val traces: MutableList<Trace> = mutableListOf())

        private val threshold = random.gauss(-1.1, 0.2)
        private val cards = mutableMapOf<Int, Card>()

        override fun chance(card: Int, day: Int) = cards[card]?.let { known ->
            val activation = ln(known.traces.sumOf { it.weight * (day - it.day + 0.05).pow(-known.decay) })
            1 / (1 + exp(-(activation - threshold - known.hardness) / 0.35))
        }

        override fun learn(card: Int, day: Int, isHit: Boolean) {
            val known = cards.getOrPut(card) { Card(random.gauss(0.42, 0.08).coerceIn(0.2, 0.7), random.gauss(0.0, 0.4)) }
            known.traces += Trace(day, if (known.traces.any { it.day == day }) 0.25 else 1.0)
        }
    }

    private companion object {
        const val STUDENTS = 15
        const val DAYS = 150
        const val ROUNDS_A_DAY = 2
        const val NEW_CARD_CHANCE = 0.45
        val FIXED = listOf(1L, 3L, 7L, 14L, 30L, 60L, 120L)
        val START: LocalDate = LocalDate.parse("2027-01-01")
        val PERSONS = Person.entries - Person.NONE

        fun Random.gauss(mean: Double, deviation: Double) = mean + deviation * nextGaussian()
    }
}
