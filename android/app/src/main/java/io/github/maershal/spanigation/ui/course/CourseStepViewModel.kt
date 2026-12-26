package io.github.maershal.spanigation.ui.course

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.course.CoursePool
import io.github.maershal.spanigation.domain.course.CourseProgress
import io.github.maershal.spanigation.domain.course.CourseProgressRepository
import io.github.maershal.spanigation.domain.course.CourseStep
import io.github.maershal.spanigation.domain.speech.Speaker
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/** The short lesson of one [step] and what can be started from it. */
class CourseStepViewModel(
    private val step: CourseStep,
    progress: CourseProgressRepository,
    pool: CoursePool,
    private val speaker: Speaker,
) : ViewModel() {
    // Reading the forms of a tense for the first time takes a moment, and the lesson does not have to wait for it.
    private val practice = pool.content.map { content ->
        if (content.lacks(step)) StepPractice.LacksPack else StepPractice.Ready(pool.items(step).size)
    }.onStart<StepPractice> { emit(StepPractice.Loading) }

    val state: StateFlow<CourseStepState> =
        combine(progress.progress, practice, speaker.isAvailable) { stored, practice, canListen ->
            CourseStepState(step, stored[step.id] ?: CourseProgress(), practice, canListen)
        }.catch { emit(CourseStepState(step, failed = true)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CourseStepState(step))

    fun listen(text: String) = speaker.toggle(text)

    override fun onCleared() = speaker.stop()
}
