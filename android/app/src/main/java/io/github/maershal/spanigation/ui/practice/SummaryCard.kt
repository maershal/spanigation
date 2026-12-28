package io.github.maershal.spanigation.ui.practice

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.learning.AnswerSource
import io.github.maershal.spanigation.domain.learning.Score
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.LocalEffects
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.WithTenseTile
import io.github.maershal.spanigation.ui.home.GoalMosaic
import io.github.maershal.spanigation.ui.home.NewLimitText
import io.github.maershal.spanigation.ui.polishDay
import io.github.maershal.spanigation.ui.progress.BarRow
import io.github.maershal.spanigation.ui.progress.GoalWall
import io.github.maershal.spanigation.ui.repeatMistakesText
import io.github.maershal.spanigation.ui.slotLabel
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.LocalPalette

/**
 * Every number comes from stored grades. Rows may overlap, so they are never added up.
 * [repeatText] names the button for mistakes, because a quiz counts sentences and not forms.
 */
@Composable
fun SummaryCard(
    step: PracticeStep.Finished,
    actions: SummaryActions,
    onOpenForm: (FormSlot) -> Unit = {},
    repeatText: String = repeatMistakesText(step.overview.toFix, step.overview.roundSize),
) {
    val focus = remember { FocusRequester() }
    step.today.wall?.let { Wall(it, step.today.streak, step.summary.overall.total) }
    Results(step, focus)
    if (step.toRepeat.isNotEmpty()) ToRepeat(step.toRepeat, onOpenForm)
    step.undoable?.let { last -> UndoButton(onClick = { actions.undo(last) }, Modifier.fillMaxWidth()) }
    val overview = step.overview
    if (overview.toFix > 0) {
        // The list above covers this round only; the button takes from every mistake still open.
        Text(stringResource(R.string.summary_all_mistakes, overview.toFix))
        MainButton(
            text = repeatText,
            onClick = { actions.startAnother(correctionsOnly = true) },
        )
    } else {
        Text(stringResource(R.string.no_mistakes))
    }
    val nextDueDay = overview.nextDueDay
    if (overview.available > 0) {
        SideBySide { itemModifier ->
            SideButton(stringResource(R.string.summary_new_round), onClick = { actions.startAnother(correctionsOnly = false) }, itemModifier)
            SideButton(stringResource(R.string.summary_finish), actions::finish, itemModifier)
        }
    } else {
        if (overview.isNewLimitReached) NewLimitText(nextDueDay)
        else if (nextDueDay != null) Text(stringResource(R.string.today_all_done, polishDay(nextDueDay)))
        SideButton(stringResource(R.string.summary_finish), actions::finish)
    }

    // Only once: coming back from a form must not lose the place in the list.
    var isStarted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!isStarted) focus.requestFocus()
        isStarted = true
    }
}

@Composable
private fun Wall(wall: GoalWall, streak: Int?, answers: Int) {
    val palette = LocalPalette.current
    Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.large, palette.hero, palette.onHero) {
        Column(Modifier.padding(18.dp), Arrangement.spacedBy(12.dp)) {
            GoalMosaic(wall.goal, streak, wall.tileTenses, laidBefore = wall.goal.before(answers).tiles)
            if (wall.tileTenses.any { it != null }) {
                Text(stringResource(R.string.goal_tiles_about), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun Results(step: PracticeStep.Finished, focus: FocusRequester) {
    val summary = step.summary
    InfoCard(title = stringResource(R.string.summary_title)) {
        val result = @Composable {
            Text(
                text = if (summary.overall.total == 0) {
                    stringResource(R.string.summary_no_answers)
                } else {
                    stringResource(R.string.summary_score, summary.overall.independent, summary.overall.total)
                },
                fontWeight = FontWeight.Bold,
                modifier = Modifier.focusRequester(focus).focusable(),
            )
        }
        if (summary.overall.total > 0 && LocalEffects.current) Strongman(summary.overall, result) else result()
        for ((tense, score) in summary.byTense) {
            WithTenseTile(tense, 36.dp) {
                BarRow(
                    spanish(tense.nameEs), stringResource(R.string.summary_ratio, score.independent, score.total),
                    score.independent, score.total,
                )
            }
        }
        if (summary.overall.total > 0) {
            for ((source, score) in summary.bySource) {
                ResultRow(stringResource(source.label), stringResource(R.string.summary_ratio, score.independent, score.total))
            }
            ResultRow(stringResource(R.string.summary_helped), summary.helped.toString())
            ResultRow(stringResource(R.string.summary_accents), summary.accentMistakes.toString())
        }
        if (step.skipped > 0) ResultRow(stringResource(R.string.summary_skipped), step.skipped.toString())
    }
}

/** The picture of the app greets the user after a round, beside the [result] or, with enlarged text, above it. */
@Composable
private fun Strongman(score: Score, result: @Composable () -> Unit) {
    val isStacked = LocalDensity.current.fontScale > STACKING_SCALE
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.splash_picture), contentDescription = null, Modifier.size(88.dp).clip(MaterialTheme.shapes.small))
        Column {
            val isStrong = score.independent * 100 >= STRONG_PERCENT * score.total
            Text(
                stringResource(if (isStrong) R.string.summary_strong else R.string.summary_done),
                style = MaterialTheme.typography.titleLarge,
            )
            if (!isStacked) result()
        }
    }
    if (isStacked) result()
}

/** The share of answers without mistakes and help that makes a round a strong one. */
private const val STRONG_PERCENT = 80

@Composable
private fun ToRepeat(names: List<CardName>, onOpenForm: (FormSlot) -> Unit) {
    InfoCard(title = stringResource(R.string.summary_to_repeat)) {
        names.forEachIndexed { index, name ->
            if (index > 0) HorizontalDivider()
            val slot = name.title.slot
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onOpenForm(slot) }
                    .heightIn(min = 48.dp)
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WithTenseTile(slot.category, 32.dp, Modifier.weight(1f)) {
                    Text(spanish("${name.title.verb.lemma} · ${slotLabel(slot, name.pronoun)}"))
                }
                // With large text the long names of tenses need this width, or they break in the middle of a word.
                if (LocalDensity.current.fontScale <= STACKING_SCALE) {
                    Icon(
                        painterResource(R.drawable.ic_chevron_right), contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

internal val AnswerSource.label: Int
    get() = when (this) {
        AnswerSource.SELF_ASSESSED -> R.string.summary_self_assessed
        AnswerSource.AUDIO_ONLY -> R.string.summary_audio
        AnswerSource.SPOKEN -> R.string.summary_spoken
        AnswerSource.TYPED -> R.string.summary_typed
        AnswerSource.MULTIPLE_CHOICE -> R.string.summary_choice
        AnswerSource.QUIZ -> R.string.summary_quiz
    }

@Composable
internal fun ResultRow(label: String, value: String) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Bold)
    }
}
