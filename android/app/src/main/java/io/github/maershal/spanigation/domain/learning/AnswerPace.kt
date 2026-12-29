package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.settings.AnswerMethod
import kotlin.math.roundToInt

/** When a valid grade was given. Times are in milliseconds since 1970. */
data class GradeMoment(
    val sessionId: String,
    /** The start of the round. */
    val startedAt: Long,
    val gradedAt: Long,
    val kind: ItemKind,
    val method: AnswerMethod,
)

/** A round meant to take about [minutes]. It is never cut off, so this only decides how many [cards] it has. */
data class TimedRound(val minutes: Int, val cards: Int)

/** How long one form takes the user, learned from the latest answers, as described in chapter D. */
object AnswerPace {
    val MINUTES = listOf(3, 5, 10)

    /** How many latest answers count. */
    const val HISTORY = 200

    private const val LONGEST_SECONDS = 90.0

    /** The assumed pace weighs as much as this many answers. */
    private const val ASSUMED_ANSWERS = 12
    private const val FEWEST_CARDS = 3
    private const val MOST_CARDS = 40

    /** A starting point, not a measurement. */
    private fun assumed(method: AnswerMethod) = when (method) {
        AnswerMethod.IN_MIND -> 9.0
        AnswerMethod.MULTIPLE_CHOICE -> 10.0
        AnswerMethod.AUDIO_ONLY -> 11.0
        AnswerMethod.SPOKEN -> 12.0
        AnswerMethod.TYPED -> 15.0
    }

    /**
     * Seconds taken by the latest forms answered with [method]. [grades] are all valid grades of the rounds in question,
     * in the order they were given: a card takes the time since the grade before it, however that one was answered. After
     * a break only [LONGEST_SECONDS] count, and a clock that was turned back gives no time at all.
     */
    fun times(grades: List<GradeMoment>, method: AnswerMethod): List<Double> {
        val previous = mutableMapOf<String, Long>()
        return grades.mapNotNull { grade ->
            val since = previous.put(grade.sessionId, grade.gradedAt) ?: grade.startedAt
            val millis = grade.gradedAt - since
            if (grade.kind != ItemKind.FORM || grade.method != method || millis <= 0) return@mapNotNull null
            (millis / 1000.0).coerceAtMost(LONGEST_SECONDS)
        }.takeLast(HISTORY)
    }

    /** Seconds to expect for one card. Few [times] change the assumed pace only a little. */
    fun secondsPerCard(times: List<Double>, method: AnswerMethod): Double {
        val count = times.size
        if (count == 0) return assumed(method)
        val cut = count / 10
        val middle = times.sorted().subList(cut, count - cut).average()
        return (count * middle + ASSUMED_ANSWERS * assumed(method)) / (count + ASSUMED_ANSWERS)
    }

    fun cards(minutes: Int, secondsPerCard: Double): Int =
        (minutes * 60 / secondsPerCard).roundToInt().coerceIn(FEWEST_CARDS, MOST_CARDS)

    /** What to offer when a round could have [available] cards. Of two equally long rounds only the shorter time is left. */
    fun rounds(secondsPerCard: Double, available: Int): List<TimedRound> {
        if (available <= 0) return emptyList()
        return MINUTES.map { TimedRound(it, minOf(cards(it, secondsPerCard), available)) }.distinctBy { it.cards }
    }
}
