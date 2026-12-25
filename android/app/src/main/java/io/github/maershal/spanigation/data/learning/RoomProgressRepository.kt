package io.github.maershal.spanigation.data.learning

import androidx.room.withTransaction
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.data.db.slotOf
import io.github.maershal.spanigation.data.library.MAX_VARIABLES
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.ActivityMap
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
import io.github.maershal.spanigation.domain.learning.Streak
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

    override fun progress(period: ProgressPeriod): Flow<ProgressStats> = updates(
        "attempts", "sessions", "review_states", "forms", "verbs", "exercises", "exercise_forms", "practice_exclusions",
    ).map { database.withTransaction { read(period, today()) } }.distinctUntilChanged()

    override fun mastery(verbId: String): Flow<Map<String, Mastery>> =
        database.invalidationTracker.createFlow("review_states", "forms")
            .map { dao.stepsOf(verbId).associate { it.id to Mastery.of(it.step) } }.distinctUntilChanged()

    override val confusions: Flow<ConfusionHistory> = updates(
        "attempts", "sessions", "forms", "verbs", "answers", "exercise_forms", "practice_exclusions",
    ).map { database.withTransaction { readConfusions(today()) } }.distinctUntilChanged()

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
            results = results(range?.start?.toEpochDay() ?: Long.MIN_VALUE, range?.endInclusive?.toEpochDay() ?: Long.MAX_VALUE),
            queue = queue(),
        )
    }

    private suspend fun results(from: Long, to: Long): PeriodResults {
        val methods = dao.resultsByMethod(from, to)
        val bySource = methods.groupBy { sourceOf(it.kind, it.answerMethod) }.toSortedMap()
            .mapValues { (_, rows) -> rows.map { Score(it.independent, it.total) }.reduce(Score::plus) }
        return PeriodResults(
            overall = bySource.values.fold(Score(0, 0), Score::plus),
            bySource = bySource,
            helped = methods.sumOf { it.helped },
            accentMistakes = methods.sumOf { it.accents },
            byTense = dao.resultsByTense(from, to)
                .associate { checkNotNull(VerbCategory.fromCode(it.category)) to Score(it.independent, it.total) }
                .toSortedMap(),
            hardForms = dao.hardForms(from, to, HARD_FORMS).map {
                HardForm(slotOf(it.verbId, it.category, it.person), it.lemma, Score(it.independent, it.total))
            },
        )
    }

    private suspend fun queue(): ReviewQueue {
        val forms = dao.formsByStep().associate { it.step to it.forms }
        return ReviewQueue(
            newForms = forms[null] ?: 0,
            formsToFix = forms[0] ?: 0,
            formsBySteps = ReviewSchedule.intervals.indices.map { forms[it + 1] ?: 0 },
            sentencesToFix = dao.sentencesToFix(),
        )
    }

    private companion object {
        const val HARD_FORMS = 10
    }
}
