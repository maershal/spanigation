package io.github.maershal.spanigation.domain.grammar

import java.util.Random

/** A sentence to place: the one of the scene at [sceneIndex] in which the event lies at [target]. */
data class TimeSliderTask(val sceneIndex: Int, val target: TimePosition)

/** Every scene once, in an order that depends only on [seed]. All positions come equally often, give or take one. */
fun timeSliderTasks(scenes: Int, seed: Long): List<TimeSliderTask> {
    val random = Random(seed)
    val order = (0..<scenes).shuffled(random)
    val targets = TimePosition.entries.shuffled(random).let { some -> List(scenes) { some[it % some.size] } }.shuffled(random)
    return order.zip(targets, ::TimeSliderTask)
}

enum class TimeSliderOutcome {
    /** Nothing has been checked since the event was moved. */
    OPEN,

    /** Checked before any position was chosen. */
    NOTHING_CHOSEN,
    WRONG,
    RIGHT,

    /** The answer was shown on request. */
    REVEALED,
}

/** Practice with the scenes of one block. It lives only on the screen and never changes reviews or the goal of the day. */
data class TimeSliderPractice(
    val scenes: Int,
    val seed: Long,
    val step: Int = 0,
    val selected: TimePosition? = null,
    val outcome: TimeSliderOutcome = TimeSliderOutcome.OPEN,
    /** This sentence has already been placed wrongly. */
    val hasMissed: Boolean = false,
    /** Sentences placed rightly at the first attempt. */
    val score: Int = 0,
) {
    val tasks: List<TimeSliderTask> = timeSliderTasks(scenes, seed)

    /** Null after the last sentence. */
    val task: TimeSliderTask? get() = tasks.getOrNull(step)
    val isSolved: Boolean get() = outcome == TimeSliderOutcome.RIGHT || outcome == TimeSliderOutcome.REVEALED

    fun select(position: TimePosition): TimeSliderPractice =
        if (isSolved || task == null || position == selected) this else copy(selected = position, outcome = TimeSliderOutcome.OPEN)

    fun check(): TimeSliderPractice {
        val target = task?.target
        return when {
            isSolved || target == null -> this
            selected == null -> copy(outcome = TimeSliderOutcome.NOTHING_CHOSEN)
            selected == target -> copy(outcome = TimeSliderOutcome.RIGHT, score = if (hasMissed) score else score + 1)
            else -> copy(outcome = TimeSliderOutcome.WRONG, hasMissed = true)
        }
    }

    /** Only after a mistake. */
    fun reveal(): TimeSliderPractice {
        val target = task?.target
        return if (isSolved || !hasMissed || target == null) this else copy(selected = target, outcome = TimeSliderOutcome.REVEALED)
    }

    fun next(): TimeSliderPractice =
        if (isSolved) copy(step = step + 1, selected = null, outcome = TimeSliderOutcome.OPEN, hasMissed = false) else this
}
