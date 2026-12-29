package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.content.VerbCategory
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** Statistics of valid grades. Placement tests, voided grades and questions without a grade never count. */
interface ProgressRepository {
    /** Emits again after every change of grades, content, exclusions from practice or the local date. */
    fun progress(period: ProgressPeriod): Flow<ProgressStats>

    /** The first of [PeriodResults.hardForms] alone, without reading the rest of [progress]. Emits again as [progress]. */
    fun hardestForm(period: ProgressPeriod): Flow<HardForm?>

    /** Only the number of answers graded today, for the daily goal. */
    val answersToday: Flow<Int>

    /** The tense of every answer graded today, from the first one. A sentence counts for the tense of its target form. */
    val tensesToday: Flow<List<VerbCategory>>

    /** Days in a row with an answer. Emits again as [answersToday]. */
    val streak: Flow<Streak>

    /** Forms of one verb by their ID, without the ones never answered. Emits again after every change of grades. */
    fun mastery(verbId: String): Flow<Map<String, Mastery>>

    /** Emits again after every change of grades, content, exclusions from practice or the local date. */
    val confusions: Flow<ConfusionHistory>

    /** Emits again as [progress]. */
    val smartSummary: Flow<SmartPracticeSummary>

    /**
     * IDs of forms worth asking again [today]: those waiting for correction, then those due, then those missed lately and
     * corrected since. Each comes once. Forms switched off in practice are left out.
     */
    suspend fun weakForms(today: LocalDate): List<String>

    /** Emits again as [progress]. */
    val weeklyInsight: Flow<WeeklyInsight>

    /** Forms of one tense that change something besides the ending, those switched off in practice too. */
    suspend fun changedForms(category: VerbCategory): List<ChangedForm>
}
