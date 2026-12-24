package io.github.maershal.spanigation.domain.learning

import kotlinx.coroutines.flow.Flow

/** Statistics of valid grades. Placement tests, voided grades and questions without a grade never count. */
interface ProgressRepository {
    /** Emits again after every change of grades, content, exclusions from practice or the local date. */
    fun progress(period: ProgressPeriod): Flow<ProgressStats>

    /** Only the number of answers graded today, for the daily goal. */
    val answersToday: Flow<Int>
}
