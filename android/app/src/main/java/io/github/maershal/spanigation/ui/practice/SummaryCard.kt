package io.github.maershal.spanigation.ui.practice

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.learning.AnswerSource
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.polishDay
import io.github.maershal.spanigation.ui.repeatMistakesText
import io.github.maershal.spanigation.ui.slotLabel
import io.github.maershal.spanigation.ui.spanish

/**
 * Every number comes from stored grades. Rows may overlap, so they are never added up.
 * [repeatText] names the button for mistakes, because a quiz counts sentences and not forms.
 */
@Composable
fun SummaryCard(
    step: PracticeStep.Finished,
    actions: SummaryActions,
    repeatText: String = repeatMistakesText(step.overview.toFix, step.overview.roundSize),
) {
    val summary = step.summary
    val focus = remember { FocusRequester() }
    InfoCard(title = stringResource(R.string.summary_title)) {
        Text(
            text = if (summary.overall.total == 0) {
                stringResource(R.string.summary_no_answers)
            } else {
                stringResource(R.string.summary_score, summary.overall.independent, summary.overall.total)
            },
            fontWeight = FontWeight.Bold,
            modifier = Modifier.focusRequester(focus).focusable(),
        )
        if (summary.overall.total > 0) {
            for ((source, score) in summary.bySource) {
                ResultRow(stringResource(source.label), stringResource(R.string.summary_ratio, score.independent, score.total))
            }
            ResultRow(stringResource(R.string.summary_helped), summary.helped.toString())
            ResultRow(stringResource(R.string.summary_accents), summary.accentMistakes.toString())
        }
        if (step.skipped > 0) ResultRow(stringResource(R.string.summary_skipped), step.skipped.toString())
        if (step.toRepeat.isNotEmpty()) {
            Text(
                text = stringResource(R.string.summary_to_repeat),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            for (name in step.toRepeat) {
                Text(spanish("${name.title.verb.lemma} · ${slotLabel(name.title.slot, name.pronoun)}"))
            }
        }
    }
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
        SideButton(stringResource(R.string.summary_new_round), onClick = { actions.startAnother(correctionsOnly = false) })
    } else if (nextDueDay != null) {
        Text(stringResource(R.string.today_all_done, polishDay(nextDueDay)))
    }
    SideButton(stringResource(R.string.summary_finish), actions::finish)

    LaunchedEffect(Unit) { focus.requestFocus() }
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
