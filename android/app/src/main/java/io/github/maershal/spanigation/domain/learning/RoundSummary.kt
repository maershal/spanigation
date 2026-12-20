package io.github.maershal.spanigation.domain.learning

/** [independent] counts right answers given without help; [total] is every graded answer. */
data class Score(val independent: Int, val total: Int)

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
) {
    companion object {
        fun of(attempts: List<Attempt>): RoundSummary {
            val valid = attempts.filterNot { it.isVoided }.sortedBy { it.seq }
            return RoundSummary(
                overall = score(valid),
                bySource = valid.groupBy { it.source }.toSortedMap().mapValues { score(it.value) },
                helped = valid.count { it.helped },
                accentMistakes = valid.count { it.grade == Grade.Miss(Mistake.ACCENT) },
                toRepeat = valid.filterNot { it.isIndependent }.map { it.occurrence },
            )
        }

        private fun score(attempts: List<Attempt>) = Score(attempts.count { it.isIndependent }, attempts.size)

        private val Attempt.isIndependent get() = grade == Grade.Hit && !helped
    }
}
