package io.github.maershal.spanigation.domain.learning

/** How well a form is known, told from its step in [ReviewSchedule]. A form without any step is [NEW]. */
enum class Mastery {
    NEW,
    LEARNING,

    /** Expected to be remembered for at least two weeks without a repetition. */
    SURE,
    ;

    companion object {
        /** The first step whose shortest interval is longer than a week. */
        private val SURE_STEP = ReviewSchedule.stepThresholds.indexOfFirst { it > 7 } + 1

        fun of(step: Int?): Mastery = when {
            step == null -> NEW
            step < SURE_STEP -> LEARNING
            else -> SURE
        }
    }
}
