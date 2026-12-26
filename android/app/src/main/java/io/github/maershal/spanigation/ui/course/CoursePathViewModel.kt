package io.github.maershal.spanigation.ui.course

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.course.CourseCatalog
import io.github.maershal.spanigation.domain.course.CoursePool
import io.github.maershal.spanigation.domain.course.CourseProgressRepository
import io.github.maershal.spanigation.domain.course.CourseSelector
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** The whole path. It only counts what the library has, and leaves reading it to the step that is opened. */
class CoursePathViewModel(progress: CourseProgressRepository, pool: CoursePool) : ViewModel() {
    val state: StateFlow<CoursePathState> = combine(progress.progress, pool.content) { stored, content ->
        val current = CourseSelector.current(stored)
        CoursePathState(
            steps = CourseCatalog.steps.map { step ->
                val own = stored[step.id]
                PathStep(
                    step = step,
                    status = when {
                        own?.isPassed == true -> StepStatus.PASSED
                        step == current -> StepStatus.CURRENT
                        else -> StepStatus.OPEN
                    },
                    best = own?.best,
                    lacksPack = content.lacks(step),
                )
            },
            passedLevels = CourseSelector.passedLevels(stored),
        )
    }.catch { emit(CoursePathState(failed = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CoursePathState())
}
