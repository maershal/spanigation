package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.VerbCategory
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** [days] include today; null means the whole history. */
enum class ProgressPeriod(val days: Int?) {
    TODAY(1),
    WEEK(7),
    MONTH(30),
    ALL(null);

    /** The first and the last day that count, or null when every day does, even one that a changed clock put in the future. */
    fun range(today: LocalDate): ClosedRange<LocalDate>? = days?.let { today.minusDays(it - 1L)..today }
}

/** Days in a row with at least one graded answer. */
data class Streak(val current: Int, val best: Int) {
    companion object {
        /** A streak that reached yesterday is still going on: today is not over yet. */
        fun of(days: Collection<LocalDate>, today: LocalDate): Streak {
            val practised = days.toSet()
            val last = if (today in practised) today else today.minusDays(1)
            return Streak(
                current = lengthUpTo(last, practised),
                // Measured only at the last day of each run, so the work grows with the number of days alone.
                best = practised.filter { it.plusDays(1) !in practised }.maxOfOrNull { lengthUpTo(it, practised) } ?: 0,
            )
        }

        private fun lengthUpTo(last: LocalDate, days: Set<LocalDate>): Int =
            generateSequence(last) { it.minusDays(1) }.takeWhile { it in days }.count()
    }
}

/** Graded answers of the last [DAYS] days. */
data class ActivityMap(val today: LocalDate, val answersByDay: Map<LocalDate, Int>) {
    val firstDay: LocalDate = today.minusDays(DAYS - 1L)

    private val shown = answersByDay.filter { (day, answers) -> day in firstDay..today && answers > 0 }

    val activeDays: Int = shown.size
    val answers: Int = shown.values.sum()

    /** Weeks from Monday to Sunday, oldest first. A day outside of the [DAYS] days is null. */
    val weeks: List<List<LocalDate?>> =
        generateSequence(firstDay.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))) { it.plusWeeks(1) }
            .takeWhile { it <= today }
            .map { monday -> List(7) { monday.plusDays(it.toLong()).takeIf { day -> day in firstDay..today } } }
            .toList()

    /** From 0 for a day without answers to [LEVELS]. The daily [goal] is reached from level 3 on. */
    fun level(day: LocalDate, goal: Int): Int {
        val answers = shown[day] ?: return 0
        return when {
            answers >= goal * 2 -> 4
            answers >= goal -> 3
            answers * 2 >= goal -> 2
            else -> 1
        }
    }

    companion object {
        const val DAYS = 84
        const val LEVELS = 4
    }
}

/** A form that was often answered wrong or with help. */
data class HardForm(val slot: FormSlot, val lemma: String, val score: Score)

/** Results of one period following G01a. Marks such as help may overlap, so the numbers must never be added up. */
data class PeriodResults(
    val overall: Score,
    /** Only the ways of answering that were used. */
    val bySource: Map<AnswerSource, Score>,
    val helped: Int,
    val accentMistakes: Int,
    /** Only tenses with an answer, in display order. A sentence counts for the tense of its target form. */
    val byTense: Map<VerbCategory, Score>,
    /** The hardest first. Without withdrawn forms and those switched off in practice. */
    val hardForms: List<HardForm>,
)

/** Where the forms that can be practised stand in the schedule, and what waits for correction. */
data class ReviewQueue(
    val newForms: Int,
    val formsToFix: Int,
    /** Forms at the steps 1, 2, … of [ReviewSchedule]. */
    val formsBySteps: List<Int>,
    val sentencesToFix: Int,
) {
    val started: Int get() = formsToFix + formsBySteps.sum()
    val forms: Int get() = newForms + started
}

data class ProgressStats(
    val period: ProgressPeriod,
    /** Graded answers today, of every kind. */
    val answersToday: Int,
    /** Nothing has ever been graded. */
    val isEmpty: Boolean,
    val streak: Streak,
    val activity: ActivityMap,
    val results: PeriodResults,
    val queue: ReviewQueue,
    /** Rounds answered to the end, of every kind. */
    val completedRounds: Int = 0,
    val totalAnswers: Int = 0,
    /** Over the whole history, whatever the [period]. */
    val lastDayByTense: Map<VerbCategory, LocalDate> = emptyMap(),
    val dueByTense: Map<VerbCategory, Int> = emptyMap(),
    val coverageRows: List<TenseBandStep> = emptyList(),
)

/**
 * How many forms of one tense stand at one [step], null for new ones, among verbs of one [band]: the highest place in the
 * ranking that it takes in.
 */
data class TenseBandStep(val tense: VerbCategory, val band: Int, val step: Int?, val forms: Int)
