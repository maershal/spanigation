package io.github.maershal.spanigation.ui.progress

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.AccentChange
import io.github.maershal.spanigation.domain.learning.ActivityMap
import io.github.maershal.spanigation.domain.learning.AnswerSource
import io.github.maershal.spanigation.domain.learning.CefrEstimate
import io.github.maershal.spanigation.domain.learning.HardForm
import io.github.maershal.spanigation.domain.learning.PeriodResults
import io.github.maershal.spanigation.domain.learning.PracticeOverview
import io.github.maershal.spanigation.domain.learning.ProgressPeriod
import io.github.maershal.spanigation.domain.learning.ProgressStats
import io.github.maershal.spanigation.domain.learning.ReviewQueue
import io.github.maershal.spanigation.domain.learning.ReviewSchedule
import io.github.maershal.spanigation.domain.learning.Score
import io.github.maershal.spanigation.domain.learning.SmartPracticeSummary
import io.github.maershal.spanigation.domain.learning.Streak
import io.github.maershal.spanigation.domain.learning.TenseBandStep
import io.github.maershal.spanigation.domain.learning.TenseLeap
import io.github.maershal.spanigation.domain.learning.WeeklyInsight
import io.github.maershal.spanigation.domain.learning.daysSince
import io.github.maershal.spanigation.domain.settings.Settings
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.WithTenseTile
import io.github.maershal.spanigation.ui.library.ReplaceRoundDialog
import io.github.maershal.spanigation.ui.library.RoundTarget
import io.github.maershal.spanigation.ui.library.StartNotice
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.practice.Choices
import io.github.maershal.spanigation.ui.practice.ResultRow
import io.github.maershal.spanigation.ui.practice.Section
import io.github.maershal.spanigation.ui.practice.label
import io.github.maershal.spanigation.ui.repeatMistakesText
import io.github.maershal.spanigation.ui.slotLabel
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.LocalDate

class ProgressActions(
    val onPeriod: (ProgressPeriod) -> Unit = {},
    val onGoal: (Int) -> Unit = {},
    val onRepeat: () -> Unit = {},
    /** Goes on with the round left open. */
    val onResume: () -> Unit = {},
    val onOpenForm: (FormSlot) -> Unit = {},
    val onToday: () -> Unit = {},
    val onConfusions: () -> Unit = {},
    val onSmart: () -> Unit = {},
    val onSort: (TenseSort) -> Unit = {},
    val onPractiseTense: (VerbCategory) -> Unit = {},
    /** The user agreed to end the open round for the one just asked for. */
    val onReplaceRound: () -> Unit = {},
    /** The question about the open round was answered with no. */
    val onSettled: () -> Unit = {},
)

/**
 * "Postępy". Every number comes from stored grades and follows G01a. [guideLevels] names the level of every guide, once
 * they have been read.
 */
@Composable
fun ProgressScreen(
    state: ProgressState,
    actions: ProgressActions,
    modifier: Modifier = Modifier,
    guideLevels: Map<String, Level> = emptyMap(),
) {
    ScreenColumn(modifier) {
        Text(
            text = stringResource(R.string.progress_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.semantics { heading() },
        )
        when (val content = state.content) {
            ProgressContent.Loading -> Unit
            ProgressContent.Failed -> Text(
                text = stringResource(R.string.today_read_failed),
                color = MaterialTheme.colorScheme.error,
            )
            is ProgressContent.Ready -> if (content.stats.isEmpty) {
                InfoCard(title = stringResource(R.string.summary_no_answers)) {
                    Text(stringResource(R.string.progress_empty))
                    MainButton(stringResource(R.string.progress_go_today), actions.onToday)
                }
            } else {
                val stats = content.stats
                KeyNumbers(stats, state.period)
                state.insight?.takeUnless { it.isEmpty }?.let { InsightCard(it) }
                SmartCard(state.smart, actions.onSmart)
                CefrCard(
                    remember(stats.coverageRows, state.readGuideIds, guideLevels) {
                        CefrEstimate.of(stats.coverageRows, state.readGuideIds, guideLevels)
                    },
                )
                GoalCard(DailyGoal(stats.answersToday, state.goal), stats.streak, actions.onGoal)
                if (state.failed) {
                    Text(
                        text = stringResource(R.string.today_save_failed),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                InfoCard(title = stringResource(R.string.activity_title)) { ActivityHeatmap(stats.activity, state.goal) }
                Section(R.string.progress_period) {
                    Choices(ProgressPeriod.entries, state.period, actions.onPeriod) { stringResource(it.label) }
                }
                ResultsCard(stats.results)
                if (stats.results.byTense.isNotEmpty()) TensesCard(stats, state, actions)
                if (stats.results.hardForms.isNotEmpty()) HardFormsCard(stats.results.hardForms, actions.onOpenForm)
                InfoCard(title = stringResource(R.string.confusion_title)) {
                    Text(stringResource(R.string.confusion_about))
                    SideButton(stringResource(R.string.confusion_open), actions.onConfusions)
                }
                QueueCard(stats.queue, content.practice, actions)
            }
        }
    }
    ReplaceRoundDialog(state.start.state, actions.onReplaceRound, actions.onSettled)
}

@Composable
private fun SmartCard(summary: SmartPracticeSummary?, onOpen: () -> Unit) {
    InfoCard(title = stringResource(R.string.smart_card_title)) {
        if (summary != null) {
            Secondary(stringResource(R.string.smart_card_about, summary.toClear, summary.fading.size))
            if (summary.toClear + summary.cleared > 0) {
                ThreePartBar(summary.toClear, summary.freshlyCleared, summary.steadyCleared)
            }
        }
        SideButton(stringResource(R.string.smart_open), onOpen)
    }
}

internal val ProgressPeriod.label: Int
    get() = when (this) {
        ProgressPeriod.TODAY -> R.string.period_today
        ProgressPeriod.WEEK -> R.string.period_week
        ProgressPeriod.MONTH -> R.string.period_month
        ProgressPeriod.ALL -> R.string.period_all
    }

@Composable
private fun GoalCard(goal: DailyGoal, streak: Streak, onGoal: (Int) -> Unit) {
    InfoCard(title = stringResource(R.string.goal_title)) {
        val label = if (goal.isReached) R.string.goal_progress_reached else R.string.goal_progress
        Text(stringResource(label, goal.answers, goal.goal), fontWeight = FontWeight.Bold)
        ShareBar(goal.answers, goal.goal)
        ResultRow(stringResource(R.string.streak_current), daysText(streak.current))
        ResultRow(stringResource(R.string.streak_best), daysText(streak.best))
        if (streak.current > 0 && goal.answers == 0) Secondary(stringResource(R.string.streak_continues))
        Section(R.string.goal_change) {
            Choices(Settings.DAILY_GOALS, goal.goal, onGoal) { it.toString() }
        }
    }
}

/** The genitive after "od", unlike [daysText]. */
@Composable
private fun stepText(step: Int, days: Int): String =
    stringResource(if (days == 1) R.string.queue_step_one else R.string.queue_step_many, step, days)

@Composable
private fun daysText(days: Int): String =
    stringResource(polishPlural(days, R.string.days_one, R.string.days_many, R.string.days_many), days)

@Composable
private fun shareText(score: Score): String = when (val percent = score.percent) {
    null -> stringResource(R.string.summary_no_answers)
    else -> stringResource(R.string.progress_share, percent, score.independent, score.total)
}

@Composable
private fun ResultsCard(results: PeriodResults) {
    InfoCard(title = stringResource(R.string.progress_results)) {
        if (results.overall.total == 0) {
            Text(stringResource(R.string.progress_period_empty))
        } else {
            ScoreRow(AnnotatedString(stringResource(R.string.progress_overall)), results.overall)
            for ((source, score) in results.bySource) ScoreRow(AnnotatedString(stringResource(source.label)), score)
            ResultRow(stringResource(R.string.summary_helped), results.helped.toString())
            ResultRow(stringResource(R.string.summary_accents), results.accentMistakes.toString())
            Secondary(stringResource(R.string.progress_results_note))
        }
    }
}

@Composable
private fun ScoreRow(label: AnnotatedString, score: Score) = BarRow(label, shareText(score), score.independent, score.total)

/** The share of answers without mistakes and help that a tense should reach. */
private const val TARGET_PERCENT = 80

@Composable
private fun TensesCard(stats: ProgressStats, state: ProgressState, actions: ProgressActions) {
    InfoCard(title = stringResource(R.string.progress_tenses)) {
        Secondary(stringResource(R.string.progress_tenses_note, TARGET_PERCENT))
        Choices(TenseSort.entries, state.sort, actions.onSort) { stringResource(it.label) }
        for ((tense, score) in state.sort.sorted(stats.results.byTense, stats.lastDayByTense)) {
            val isReached = score.independent * 100 >= TARGET_PERCENT * score.total
            RoundRow(
                onClick = { actions.onPractiseTense(tense) },
                clickLabel = stringResource(R.string.progress_tense_practise),
                tense = tense,
                state = stringResource(
                    if (isReached) R.string.progress_tense_target_reached else R.string.progress_tense_target_spoken, TARGET_PERCENT,
                ),
            ) {
                BarRow(
                    label = spanish(tense.nameEs), value = shareText(score), part = score.independent, whole = score.total,
                    target = TARGET_PERCENT / 100f, isInRow = true,
                )
                Secondary(lastDayText(stats.lastDayByTense[tense], stats.activity.today))
            }
            StartNotice(state.start.of(RoundTarget.of(setOf(tense))), R.string.smart_nothing)
        }
    }
}

private val TenseSort.label: Int
    get() = when (this) {
        TenseSort.ORDER -> R.string.progress_sort_order
        TenseSort.WEAKEST -> R.string.progress_sort_weakest
        TenseSort.OLDEST -> R.string.progress_sort_oldest
    }

/** E.g. *Ostatnio: wczoraj*. */
@Composable
internal fun lastDayText(day: LocalDate?, today: LocalDate): String =
    if (day == null) stringResource(R.string.progress_last_never) else lastDayText(daysSince(day, today))

@Composable
internal fun lastDayText(daysAgo: Int): String = when (daysAgo) {
    0 -> stringResource(R.string.progress_last_today)
    1 -> stringResource(R.string.progress_last_yesterday)
    else -> stringResource(R.string.progress_last_days, daysAgo)
}

/** Starts a round when tapped. A screen reader hears [content], then [state], and what a tap does as [clickLabel]. */
@Composable
internal fun RoundRow(
    onClick: () -> Unit,
    clickLabel: String,
    tense: VerbCategory? = null,
    state: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = clickLabel, role = Role.Button, onClick = onClick)
            .semantics { if (state != null) stateDescription = state }
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val column = @Composable { modifier: Modifier -> Column(modifier, Arrangement.spacedBy(4.dp), content = content) }
        if (tense == null) column(Modifier.weight(1f)) else WithTenseTile(tense, 32.dp, Modifier.weight(1f)) { column(Modifier) }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HardFormsCard(forms: List<HardForm>, onOpen: (FormSlot) -> Unit) {
    InfoCard(title = stringResource(R.string.progress_hard)) {
        Secondary(stringResource(R.string.progress_hard_note))
        for (form in forms) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { onOpen(form.slot) },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WithTenseTile(form.slot.category, 32.dp, Modifier.weight(1f)) {
                    Column {
                        Text(spanish("${form.lemma} · ${slotLabel(form.slot)}"))
                        Secondary(stringResource(R.string.progress_hard_score, form.score.independent, form.score.total))
                    }
                }
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** New forms are named but not drawn: in a big library they would leave nothing to see of the other bars. */
@Composable
private fun QueueCard(queue: ReviewQueue, practice: PracticeOverview?, actions: ProgressActions) {
    InfoCard(title = stringResource(R.string.queue_title)) {
        BarRow(
            label = AnnotatedString(stringResource(R.string.queue_started)),
            value = stringResource(R.string.summary_ratio, queue.started, queue.forms),
            part = queue.started,
            whole = queue.forms,
        )
        ResultRow(stringResource(R.string.queue_new), queue.newForms.toString())
        val longest = maxOf(queue.formsToFix, queue.formsBySteps.max())
        BarRow(AnnotatedString(stringResource(R.string.queue_to_fix)), queue.formsToFix.toString(), queue.formsToFix, longest)
        queue.formsBySteps.forEachIndexed { index, forms ->
            val label = stepText(index + 1, ReviewSchedule.stepThresholds[index].toInt())
            BarRow(AnnotatedString(label), forms.toString(), forms, longest)
        }
        Secondary(stringResource(R.string.queue_note))
        if (queue.sentencesToFix > 0) ResultRow(stringResource(R.string.queue_sentences), queue.sentencesToFix.toString())
        val open = practice?.open
        when {
            practice == null || queue.formsToFix == 0 -> Unit
            open != null -> MainButton(
                text = stringResource(R.string.today_resume, open.position + 1, open.questions.size),
                onClick = actions.onResume,
            )
            practice.toFix > 0 -> MainButton(repeatMistakesText(practice.toFix, practice.roundSize), actions.onRepeat)
            else -> Secondary(stringResource(R.string.queue_outside_set))
        }
    }
}

private val PreviewStats = LocalDate.of(2026, 12, 24).let { today ->
    val days = (0L..60L).filter { it % 7 != 3L }.associate { today.minusDays(it) to (it * 7 % 45).toInt() + 1 }
    ProgressStats(
        period = ProgressPeriod.WEEK,
        answersToday = 12,
        isEmpty = false,
        streak = Streak(current = 3, best = 12),
        activity = ActivityMap(today, days),
        results = PeriodResults(
            overall = Score(60, 100),
            bySource = mapOf(
                AnswerSource.SELF_ASSESSED to Score(40, 50), AnswerSource.TYPED to Score(15, 40), AnswerSource.QUIZ to Score(5, 10),
            ),
            helped = 7,
            accentMistakes = 4,
            byTense = mapOf(VerbCategory.PRESENT to Score(45, 60), VerbCategory.PRETERITE to Score(15, 40)),
            hardForms = listOf(HardForm(FormSlot("hacer", VerbCategory.PRETERITE, Person.THIRD_SINGULAR), "hacer", Score(1, 5))),
        ),
        completedRounds = 24,
        totalAnswers = 240,
        lastDayByTense = mapOf(VerbCategory.PRESENT to today, VerbCategory.PRETERITE to today.minusDays(9)),
        coverageRows = listOf(TenseBandStep(VerbCategory.PRESENT, 100, 4, 400), TenseBandStep(VerbCategory.PRETERITE, 100, 2, 600)),
        queue = ReviewQueue(newForms = 14_500, formsToFix = 8, formsBySteps = listOf(20, 30, 25, 12, 8, 2, 1), sentencesToFix = 2),
    )
}

private val PreviewSmart = SmartPracticeSummary(
    LocalDate.of(2026, 12, 24),
    toClearByTense = mapOf(VerbCategory.PRETERITE to 5),
    freshlyClearedByTense = mapOf(VerbCategory.PRESENT to 3),
    steadyClearedByTense = mapOf(VerbCategory.PRESENT to 4),
)

private val PreviewInsight = WeeklyInsight(
    forMonth = 120, newForMonth = 14, leap = TenseLeap(VerbCategory.PRETERITE, Score(39, 50), Score(20, 29)), accents = AccentChange(6, 13),
)

private val PreviewOverview = PracticeOverview(
    open = null, toFix = 8, due = 5, newCount = 64, nextDueDay = null, categories = emptyList(),
)

@Preview(locale = "pl", heightDp = 3000)
@Composable
private fun ProgressScreenPreview() {
    SpanigationTheme(darkTheme = false) {
        ProgressScreen(ProgressState(ProgressContent.Ready(PreviewStats, PreviewOverview), smart = PreviewSmart, insight = PreviewInsight), ProgressActions())
    }
}

@Preview(locale = "pl", widthDp = 320, heightDp = 6000, fontScale = 2f)
@Composable
private fun ProgressScreenDarkLargeTextPreview() {
    SpanigationTheme(darkTheme = true) {
        ProgressScreen(ProgressState(ProgressContent.Ready(PreviewStats, PreviewOverview), smart = PreviewSmart, insight = PreviewInsight), ProgressActions())
    }
}
