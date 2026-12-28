package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.content.VerbCategory
import java.time.LocalDate

/** Valid answers of 7 days, without forms switched off in practice. Accents can only be missed in [typed] answers. */
data class WeekResults(val byTense: Map<VerbCategory, Score> = emptyMap(), val typed: Int = 0, val accentMistakes: Int = 0)

/** Results of one tense in the last 7 days and in the 7 days before. */
data class TenseLeap(val tense: VerbCategory, val now: Score, val before: Score) {
    /** The difference of the percents as they are shown. */
    val points: Int get() = checkNotNull(now.percent) - checkNotNull(before.percent)
}

/** Percents of typed answers that lacked only an accent. */
data class AccentChange(val now: Int, val before: Int) {
    val isBetter: Boolean get() = now < before
}

/** What the last 7 days gave, compared with the 7 days before. A change that is too small or too uncertain is null. */
data class WeeklyInsight(
    /** Forms whose chance of a right answer stays above 90% for at least [MONTH] days. */
    val forMonth: Int = 0,
    /** Those of [forMonth] that were below it when the 7 days began. */
    val newForMonth: Int = 0,
    val leap: TenseLeap? = null,
    val accents: AccentChange? = null,
    /** As [forMonth], but for at least [WEEK] days. */
    val forWeek: Int = 0,
    /** Of the last 7 days. */
    val activeDays: Int = 0,
) {
    /** Without any change there are only [forMonth], [forWeek] and [activeDays] to show. */
    val hasChange: Boolean get() = newForMonth > 0 || leap != null || accents != null
    val isEmpty: Boolean get() = !hasChange && forMonth == 0 && forWeek == 0 && activeDays == 0

    companion object {
        const val DAYS = 7L

        /** Values of [Memory.stability]. */
        const val MONTH = 30_000L
        const val WEEK = 7_000L

        private const val MIN_GRADES = 8
        private const val MIN_LEAP = 5
        private const val MIN_TYPED = 10
        private const val MIN_ACCENT_CHANGE = 3

        /**
         * Whether one form has passed [MONTH] since the day [since] and is still above it. [events] are all its valid
         * attempts. The memory at that time is stored nowhere, so it is counted again exactly as the schedule counted it.
         */
        fun hasReachedMonth(events: List<ReviewEvent>, since: LocalDate): Boolean =
            isForMonth(events) && !isForMonth(events.filter { it.day < since })

        private fun isForMonth(events: List<ReviewEvent>) = (ReviewSchedule.replay(events)?.memory?.stability ?: 0) >= MONTH

        /** The tense that has improved most, if any has by enough. The first one of equals. */
        fun leap(now: WeekResults, before: WeekResults): TenseLeap? =
            now.byTense.toSortedMap().mapNotNull { (tense, score) -> before.byTense[tense]?.let { TenseLeap(tense, score, it) } }
                .filter { minOf(it.now.total, it.before.total) >= MIN_GRADES }
                .filter { isAtLeast(MIN_LEAP, it.now, it.before) }
                .maxByOrNull { it.now.share - it.before.share }

        fun accents(now: WeekResults, before: WeekResults): AccentChange? {
            if (minOf(now.typed, before.typed) < MIN_TYPED) return null
            val (newer, older) = listOf(now, before).map { Score(it.accentMistakes, it.typed) }
            if (!isAtLeast(MIN_ACCENT_CHANGE, newer, older) && !isAtLeast(MIN_ACCENT_CHANGE, older, newer)) return null
            return AccentChange(checkNotNull(newer.percent), checkNotNull(older.percent))
        }

        /** In whole numbers, so that a rise of exactly [points] percentage points is never lost in rounding. */
        private fun isAtLeast(points: Int, higher: Score, lower: Score): Boolean =
            100L * (higher.independent.toLong() * lower.total - lower.independent.toLong() * higher.total) >=
                points.toLong() * higher.total * lower.total

        private val Score.share: Double get() = independent.toDouble() / total
    }
}
