package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.content.VerbCategory
import kotlin.math.roundToInt

/** [independent] counts right answers given without help; [total] is every graded answer. */
data class Score(val independent: Int, val total: Int) {
    /**
     * Whole percents, or null without any answer, which is not the same as 0%. Rounding never claims a perfect or a
     * hopeless result that is not one.
     */
    val percent: Int?
        get() = when {
            total == 0 -> null
            independent == 0 -> 0
            independent == total -> 100
            else -> (100.0 * independent / total).roundToInt().coerceIn(1, 99)
        }

    operator fun plus(other: Score) = Score(independent + other.independent, total + other.total)
}

/**
 * Results of graded answers following G01a. Help and an accent mistake are marks on an answer, not
 * separate answers, so the numbers may overlap and must never be added up.
 */
data class RoundSummary(
    val overall: Score,
    /** Only the ways of answering that were used. */
    val bySource: Map<AnswerSource, Score>,
    val helped: Int,
    val accentMistakes: Int,
    /** Questions that were not answered independently, in the order of answering. */
    val toRepeat: List<OccurrenceKey>,
    /** Only tenses with an answer, in display order. */
    val byTense: Map<VerbCategory, Score> = emptyMap(),
) {
    companion object {
        /** [categoryOf] names the tense of a question. One without a tense is left out of [byTense] alone. */
        fun of(attempts: List<Attempt>, categoryOf: (OccurrenceKey) -> VerbCategory? = { null }): RoundSummary {
            val valid = attempts.filterNot { it.isVoided }.sortedBy { it.seq }
            return RoundSummary(
                overall = score(valid),
                bySource = valid.groupBy { it.source }.toSortedMap().mapValues { score(it.value) },
                helped = valid.count { it.helped },
                accentMistakes = valid.count { it.grade == Grade.Miss(Mistake.ACCENT) },
                toRepeat = valid.filterNot { it.isIndependent }.map { it.occurrence },
                byTense = valid.mapNotNull { attempt -> categoryOf(attempt.occurrence)?.let { it to attempt } }
                    .groupBy({ it.first }, { it.second }).toSortedMap().mapValues { score(it.value) },
            )
        }

        private fun score(attempts: List<Attempt>) = Score(attempts.count { it.isIndependent }, attempts.size)

        private val Attempt.isIndependent get() = grade == Grade.Hit && !helped
    }
}
