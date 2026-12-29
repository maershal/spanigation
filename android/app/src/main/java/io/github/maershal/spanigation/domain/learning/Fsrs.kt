package io.github.maershal.spanigation.domain.learning

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** What one valid attempt says about the memory of an item. */
enum class Rating(internal val grade: Int) {
    FORGOTTEN(1),

    /** Right, but a weak proof: one of four options can be hit by chance. */
    WEAK_PROOF(2),
    REMEMBERED(3),
}

/**
 * The memory of one item after its latest attempt. Both numbers are whole thousandths, so that replaying the history
 * gives exactly what counting attempt by attempt gave, and so that a private backup can hold them.
 */
data class Memory(
    /** After so many thousandths of a day the chance of a right answer falls to 90%. At least 1. */
    val stability: Long,
    /** From 1000, the easiest, to 10000. */
    val difficulty: Long,
    /** The latest day of any attempt, so a clock that was turned back changes nothing. */
    val lastDay: LocalDate,
)

/**
 * FSRS-6 with whole local days and a target of 90%. The formulas and the default weights come from
 * https://github.com/open-spaced-repetition/py-fsrs (MIT licence).
 *
 * Only [StrictMath] is used: the last bit of [Math] may differ between phones, and then a restore would refuse a good
 * backup, because its numbers would not match its grades.
 */
object Fsrs {
    const val MAX_INTERVAL = 365L

    private val w = doubleArrayOf(
        0.212, 1.2931, 2.3065, 8.2956, 6.4133, 0.8334, 3.0194, 0.001, 1.8722, 0.1666, 0.796,
        1.4835, 0.0614, 0.2629, 1.6483, 0.6014, 1.8729, 0.5425, 0.0912, 0.0658, 0.1542,
    )
    private val decay = -w[20]
    private val factor = StrictMath.pow(0.9, 1 / decay) - 1

    fun next(previous: Memory?, rating: Rating, day: LocalDate): Memory {
        val grade = rating.grade
        if (previous == null) return Memory(thousandths(w[grade - 1]), thousandths(firstDifficulty(grade).inRange()), day)
        val stability = previous.stability / 1000.0
        val difficulty = previous.difficulty / 1000.0
        val days = ChronoUnit.DAYS.between(previous.lastDay, day).coerceAtLeast(0)
        val newStability = when {
            days == 0L -> onTheSameDay(stability, grade)
            rating == Rating.FORGOTTEN -> afterForgetting(stability, difficulty, recall(days, stability))
            else -> afterRecall(stability, difficulty, recall(days, stability), rating)
        }
        return Memory(
            stability = thousandths(newStability).coerceAtLeast(1),
            difficulty = thousandths(nextDifficulty(difficulty, grade)),
            lastDay = maxOf(previous.lastDay, day),
        )
    }

    /** Whole days until the chance of a right answer falls to 90%, which is what [Memory.stability] says. */
    fun interval(memory: Memory): Long = ((memory.stability + 500) / 1000).coerceIn(1, MAX_INTERVAL)

    /** The chance of a right answer on [day]. A day before the latest attempt counts as the day of that attempt. */
    fun chance(memory: Memory, day: LocalDate): Double =
        recall(ChronoUnit.DAYS.between(memory.lastDay, day).coerceAtLeast(0), memory.stability / 1000.0)

    /** The chance of a right answer. */
    private fun recall(days: Long, stability: Double) = StrictMath.pow(1 + factor * days / stability, decay)

    private fun onTheSameDay(stability: Double, grade: Int): Double {
        val change = StrictMath.exp(w[17] * (grade - 3 + w[18])) * StrictMath.pow(stability, -w[19])
        return stability * if (grade > 1) maxOf(change, 1.0) else change
    }

    private fun afterForgetting(stability: Double, difficulty: Double, recall: Double) = minOf(
        w[11] * StrictMath.pow(difficulty, -w[12]) * (StrictMath.pow(stability + 1, w[13]) - 1) *
            StrictMath.exp((1 - recall) * w[14]),
        stability / StrictMath.exp(w[17] * w[18]),
    )

    private fun afterRecall(stability: Double, difficulty: Double, recall: Double, rating: Rating): Double {
        val gain = StrictMath.exp(w[8]) * (11 - difficulty) * StrictMath.pow(stability, -w[9]) *
            (StrictMath.exp((1 - recall) * w[10]) - 1)
        return stability * (1 + gain * if (rating == Rating.WEAK_PROOF) w[15] else 1.0)
    }

    /** Not limited here: for grade 4, to which difficulty slowly returns, it is below zero and has to stay so. */
    private fun firstDifficulty(grade: Int) = w[4] - StrictMath.exp(w[5] * (grade - 1)) + 1

    private fun nextDifficulty(difficulty: Double, grade: Int): Double {
        val moved = difficulty + (10 - difficulty) * (-w[6] * (grade - 3)) / 9
        return (w[7] * firstDifficulty(4) + (1 - w[7]) * moved).inRange()
    }

    private fun Double.inRange() = coerceIn(1.0, 10.0)

    private fun thousandths(value: Double) = StrictMath.floor(value * 1000 + 0.5).toLong()
}
