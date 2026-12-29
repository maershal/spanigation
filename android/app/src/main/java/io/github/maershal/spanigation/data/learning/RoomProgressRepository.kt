package io.github.maershal.spanigation.data.learning

import androidx.room.withTransaction
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.data.db.TenseCountRow
import io.github.maershal.spanigation.data.db.slotOf
import io.github.maershal.spanigation.data.db.toDomain
import io.github.maershal.spanigation.data.library.MAX_VARIABLES
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.ActivityMap
import io.github.maershal.spanigation.domain.learning.ChangedForm
import io.github.maershal.spanigation.domain.learning.ConfusionHistory
import io.github.maershal.spanigation.domain.learning.FormMistake
import io.github.maershal.spanigation.domain.learning.HardForm
import io.github.maershal.spanigation.domain.learning.Mastery
import io.github.maershal.spanigation.domain.learning.MistakenForm
import io.github.maershal.spanigation.domain.learning.PeriodResults
import io.github.maershal.spanigation.domain.learning.ProgressPeriod
import io.github.maershal.spanigation.domain.learning.ProgressRepository
import io.github.maershal.spanigation.domain.learning.ProgressStats
import io.github.maershal.spanigation.domain.learning.ReviewQueue
import io.github.maershal.spanigation.domain.learning.ReviewSchedule
import io.github.maershal.spanigation.domain.learning.Score
import io.github.maershal.spanigation.domain.learning.SmartPracticeSummary
import io.github.maershal.spanigation.domain.learning.Streak
import io.github.maershal.spanigation.domain.learning.TenseBandStep
import io.github.maershal.spanigation.domain.learning.WeekResults
import io.github.maershal.spanigation.domain.learning.WeeklyInsight
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/** [timeSignals] emits whenever the local date may have changed without any write to the database. */
class RoomProgressRepository(
    private val database: SpanigationDatabase,
    private val clock: Clock,
    private val zone: () -> ZoneId,
    private val timeSignals: Flow<Unit> = emptyFlow(),
) : ProgressRepository {
    private val dao = database.statsDao()

    override val answersToday: Flow<Int> =
        updates("attempts", "sessions").map { dao.answersOn(today().toEpochDay()) }.distinctUntilChanged()

    override val tensesToday: Flow<List<VerbCategory>> = updates("attempts", "sessions")
        .map { dao.tensesOn(today().toEpochDay()).mapNotNull(VerbCategory::fromCode) }.distinctUntilChanged()

    override val streak: Flow<Streak> = updates("attempts", "sessions")
        .map { Streak.of(dao.answersByDay().map { LocalDate.ofEpochDay(it.localDay) }, today()) }.distinctUntilChanged()

    override fun progress(period: ProgressPeriod): Flow<ProgressStats> = updates(*PROGRESS_TABLES).map { database.withTransaction { read(period, today()) } }.distinctUntilChanged()

    override fun hardestForm(period: ProgressPeriod): Flow<HardForm?> =
        updates(*PROGRESS_TABLES).map { hardForms(period.range(today()), limit = 1).firstOrNull() }.distinctUntilChanged()

    override fun mastery(verbId: String): Flow<Map<String, Mastery>> =
        database.invalidationTracker.createFlow("review_states", "forms")
            .map { dao.stepsOf(verbId).associate { it.id to Mastery.of(it.step) } }.distinctUntilChanged()

    override val confusions: Flow<ConfusionHistory> = updates(
        "attempts", "sessions", "forms", "verbs", "answers", "exercise_forms", "practice_exclusions",
    ).map { database.withTransaction { readConfusions(today()) } }.distinctUntilChanged()

    override val smartSummary: Flow<SmartPracticeSummary> =
        updates(*PROGRESS_TABLES).map { database.withTransaction { readSmartSummary(today()) } }.distinctUntilChanged()

    override suspend fun weakForms(today: LocalDate): List<String> =
        dao.weakForms(today.toEpochDay(), today.minusDays(LATELY_DAYS).toEpochDay())

    override val weeklyInsight: Flow<WeeklyInsight> =
        updates(*PROGRESS_TABLES).map { database.withTransaction { readInsight(today()) } }.distinctUntilChanged()

    override suspend fun changedForms(category: VerbCategory): List<ChangedForm> =
        // No verb has an empty ID, so none is left out.
        database.libraryDao().changedForms(category.code, category.persons.map { it.code }, verbId = "")
            .groupBy { it.block.formId to it.block.answer }
            .map { (_, rows) ->
                ChangedForm(slotOf(rows.first().verbId, category.code, rows.first().person), rows.map { it.block.toDomain() })
            }

    private suspend fun readSmartSummary(today: LocalDate): SmartPracticeSummary {
        val week = checkNotNull(ProgressPeriod.WEEK.range(today))
        val (steady, fresh) = dao.clearedMistakesSince(week.start.toEpochDay()).partition { it.isSteady }
        val forms = dao.formsByCategoryBandAndStep()
        return SmartPracticeSummary(
            today = today,
            toClearByTense = dao.mistakesByTense().byTense(),
            freshlyClearedByTense = fresh.map { TenseCountRow(it.category, it.count) }.byTense(),
            steadyClearedByTense = steady.map { TenseCountRow(it.category, it.count) }.byTense(),
            lastDayByTense = lastDays(),
            dueByTense = dao.dueByTense(today.toEpochDay()).byTense(),
            practisedTenses = forms.map { tenseOf(it.category) }.toSet(),
            top100Count = forms.filter { it.band == 100 }.sumOf { it.forms },
        )
    }

    private suspend fun readInsight(today: LocalDate): WeeklyInsight {
        val since = today.minusDays(WeeklyInsight.DAYS - 1)
        val now = weekResults(since)
        val before = weekResults(since.minusDays(WeeklyInsight.DAYS))
        val touched = dao.eventsOfStableForms(WeeklyInsight.MONTH, since.toEpochDay(), today.toEpochDay()).groupBy { it.itemId }
        return WeeklyInsight(
            forMonth = dao.formsAsStableAs(WeeklyInsight.MONTH),
            newForMonth = touched.values.count { rows -> WeeklyInsight.hasReachedMonth(rows.map { it.toEvent() }, since) },
            leap = WeeklyInsight.leap(now, before),
            accents = WeeklyInsight.accents(now, before),
            forWeek = dao.formsAsStableAs(WeeklyInsight.WEEK),
            activeDays = dao.answersByDay().count { it.localDay in since.toEpochDay()..today.toEpochDay() },
        )
    }

    /** Of the 7 days from [first] on. */
    private suspend fun weekResults(first: LocalDate): WeekResults {
        val rows = dao.practisedResults(first.toEpochDay(), first.plusDays(WeeklyInsight.DAYS - 1).toEpochDay())
        return WeekResults(
            byTense = rows.associate { tenseOf(it.category) to Score(it.independent, it.total) },
            typed = rows.sumOf { it.typed },
            accentMistakes = rows.sumOf { it.accents },
        )
    }

    private suspend fun lastDays() = dao.lastDayByTense().associate { tenseOf(it.category) to LocalDate.ofEpochDay(it.lastDay) }

    private fun List<TenseCountRow>.byTense(): Map<VerbCategory, Int> =
        groupingBy { tenseOf(it.category) }.fold(0) { sum, row -> sum + row.count }.toSortedMap()

    private fun tenseOf(code: String): VerbCategory = checkNotNull(VerbCategory.fromCode(code))

    private suspend fun readConfusions(today: LocalDate): ConfusionHistory {
        val learning = database.learningDao()
        val mistakes = learning.formMistakes().map {
            FormMistake(slotOf(it.verbId, it.category, it.person), it.typedForms(), LocalDate.ofEpochDay(it.localDay))
        }
        val slots = mistakes.flatMap { it.typed.orEmpty() + it.expected }.associateBy { it.formId }
        val forms = slots.keys.chunked(MAX_VARIABLES).flatMap { ids ->
            val answers = learning.answersOf(ids).groupBy({ it.formId }, { it.text })
            learning.mistakenForms(ids).map {
                MistakenForm(slots.getValue(it.id), it.lemma, answers[it.id].orEmpty(), it.isActive, it.isSwitchedOn)
            }
        }
        return ConfusionHistory(today, mistakes, forms.associateBy { it.slot.formId })
    }

    private fun updates(vararg tables: String): Flow<Unit> =
        combine(database.invalidationTracker.createFlow(*tables), timeSignals.onStart { emit(Unit) }) { _, _ -> }

    private fun today(): LocalDate = clock.instant().atZone(zone()).toLocalDate()

    private suspend fun read(period: ProgressPeriod, today: LocalDate): ProgressStats {
        val days = dao.answersByDay().associate { LocalDate.ofEpochDay(it.localDay) to it.answers }
        val range = period.range(today)
        return ProgressStats(
            period = period,
            answersToday = days[today] ?: 0,
            isEmpty = days.isEmpty(),
            streak = Streak.of(days.keys, today),
            activity = ActivityMap(today, days.filterKeys { it > today.minusDays(ActivityMap.DAYS.toLong()) }),
            results = results(range),
            queue = queue(),
            completedRounds = dao.completedRounds(),
            totalAnswers = days.values.sum(),
            lastDayByTense = lastDays(),
            dueByTense = dao.dueByTense(today.toEpochDay()).byTense(),
            coverageRows = dao.formsByCategoryBandAndStep().map { TenseBandStep(tenseOf(it.category), it.band, it.step, it.forms) },
        )
    }

    /** No range means the whole history. */
    private suspend fun results(range: ClosedRange<LocalDate>?): PeriodResults {
        val (from, to) = daysOf(range)
        val methods = dao.resultsByMethod(from, to)
        val bySource = methods.groupBy { sourceOf(it.kind, it.answerMethod) }.toSortedMap()
            .mapValues { (_, rows) -> rows.map { Score(it.independent, it.total) }.reduce(Score::plus) }
        return PeriodResults(
            overall = bySource.values.fold(Score(0, 0), Score::plus),
            bySource = bySource,
            helped = methods.sumOf { it.helped },
            accentMistakes = methods.sumOf { it.accents },
            byTense = dao.resultsByTense(from, to)
                .associate { tenseOf(it.category) to Score(it.independent, it.total) }
                .toSortedMap(),
            hardForms = hardForms(range, HARD_FORMS),
        )
    }

    private suspend fun hardForms(range: ClosedRange<LocalDate>?, limit: Int): List<HardForm> {
        val (from, to) = daysOf(range)
        return dao.hardForms(from, to, limit).map {
            HardForm(slotOf(it.verbId, it.category, it.person), it.lemma, Score(it.independent, it.total))
        }
    }

    private fun daysOf(range: ClosedRange<LocalDate>?): Pair<Long, Long> =
        (range?.start?.toEpochDay() ?: Long.MIN_VALUE) to (range?.endInclusive?.toEpochDay() ?: Long.MAX_VALUE)

    private suspend fun queue(): ReviewQueue {
        val forms = dao.formsByStep().associate { it.step to it.forms }
        return ReviewQueue(
            newForms = forms[null] ?: 0,
            formsToFix = forms[0] ?: 0,
            formsBySteps = ReviewSchedule.stepThresholds.indices.map { forms[it + 1] ?: 0 },
            sentencesToFix = dao.sentencesToFix(),
        )
    }

    private companion object {
        const val HARD_FORMS = 10
        const val LATELY_DAYS = 30L

        /** Everything that [progress], [smartSummary] and [weeklyInsight] are read from. */
        val PROGRESS_TABLES = arrayOf(
            "attempts", "sessions", "review_states", "forms", "verbs", "exercises", "exercise_forms", "practice_exclusions",
        )
    }
}
