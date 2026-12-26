package io.github.maershal.spanigation.ui.progress

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.PatternPool
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SmartPattern
import io.github.maershal.spanigation.domain.learning.SmartPracticeSummary
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.library.ReplaceRoundDialog
import io.github.maershal.spanigation.ui.library.RoundStart
import io.github.maershal.spanigation.ui.library.RoundTarget
import io.github.maershal.spanigation.ui.library.StartNotice
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.LocalDate

class SmartPracticeActions(
    val onPractise: (RoundTarget) -> Unit = {},
    /** The user agreed to end the open round for the one just asked for. */
    val onReplaceRound: () -> Unit = {},
    /** The question about the open round was answered with no. */
    val onSettled: () -> Unit = {},
    val onBack: () -> Unit = {},
)

private val TOP_100 = RoundTarget(SessionFilter(FormFilter(maxRank = 100, withAdvanced = true)))

/** "Mądre powtórki". Every button starts a round at once, and none is shown without any form behind it. */
@Composable
fun SmartPracticeScreen(state: SmartPracticeState, actions: SmartPracticeActions, modifier: Modifier = Modifier) {
    ScreenColumn(modifier) {
        ScreenHeader(stringResource(R.string.smart_title), R.string.progress_back, actions.onBack)
        when (val content = state.content) {
            SmartContent.Loading -> Unit
            SmartContent.Failed -> Text(
                text = stringResource(R.string.today_read_failed),
                color = MaterialTheme.colorScheme.error,
            )
            is SmartContent.Ready -> {
                MistakesCard(content.summary, state.start, actions.onPractise)
                FadingCard(content.summary, state.start, actions.onPractise)
                if (content.summary.top100Count > 0 || content.patterns.isNotEmpty()) {
                    PatternsCard(content.summary.top100Count, content.patterns, state.start, actions.onPractise)
                }
            }
        }
    }
    ReplaceRoundDialog(state.start.state, actions.onReplaceRound, actions.onSettled)
}

@Composable
private fun MistakesCard(summary: SmartPracticeSummary, start: RoundStart, onPractise: (RoundTarget) -> Unit) {
    InfoCard(title = stringResource(R.string.smart_mistakes_title)) {
        if (summary.toClear + summary.cleared == 0) {
            Text(stringResource(R.string.smart_mistakes_empty))
            return@InfoCard
        }
        Text(stringResource(R.string.smart_mistakes_summary, summary.toClear, summary.cleared), fontWeight = FontWeight.Bold)
        ThreePartBar(summary.toClear, summary.freshlyCleared, summary.steadyCleared)
        Secondary(stringResource(R.string.smart_mistakes_about))
        if (summary.toClear > 0) {
            val all = RoundTarget.of(emptySet(), correctionsOnly = true)
            MainButton(stringResource(R.string.smart_mistakes_all), onClick = { onPractise(all) })
            StartNotice(start.of(all), R.string.smart_nothing)
        }
        for ((tense, count) in summary.toClearByTense) {
            val target = RoundTarget.of(setOf(tense), correctionsOnly = true)
            TargetRow(target, start, onPractise, tense) {
                Text(spanish(tense.nameEs))
                Secondary(stringResource(R.string.smart_part_to_clear, count))
            }
        }
    }
}

@Composable
private fun FadingCard(summary: SmartPracticeSummary, start: RoundStart, onPractise: (RoundTarget) -> Unit) {
    val fading = summary.fading
    InfoCard(title = stringResource(R.string.smart_fresh_title)) {
        if (fading.isEmpty()) {
            Text(stringResource(R.string.smart_fresh_empty))
            return@InfoCard
        }
        Secondary(stringResource(R.string.smart_fresh_about, SmartPracticeSummary.FADING_DAYS))
        // With one tense its own row does the same.
        if (fading.size > 1) {
            val all = RoundTarget.of(fading.map { it.tense }.toSet())
            SideButton(stringResource(R.string.smart_fresh_all), onClick = { onPractise(all) })
            StartNotice(start.of(all), R.string.smart_nothing)
        }
        for ((tense, daysAgo, due) in fading) {
            TargetRow(RoundTarget.of(setOf(tense)), start, onPractise, tense) {
                Text(spanish(tense.nameEs))
                Secondary(stringResource(R.string.smart_fresh_tense_meta, lastDayText(daysAgo), due))
            }
        }
    }
}

@Composable
private fun PatternsCard(top100: Int, patterns: List<PatternPool>, start: RoundStart, onPractise: (RoundTarget) -> Unit) {
    InfoCard(title = stringResource(R.string.smart_sharpen_title)) {
        Secondary(stringResource(R.string.smart_sharpen_about))
        if (top100 > 0) {
            TargetRow(TOP_100, start, onPractise) {
                Text(stringResource(R.string.smart_sharpen_top100))
                Secondary(stringResource(R.string.smart_forms_count, top100))
            }
        }
        for ((pattern, formIds, verbs) in patterns) {
            val filter = SessionFilter(FormFilter(setOf(pattern.tense), withAdvanced = true), formIds = formIds)
            TargetRow(RoundTarget(filter), start, onPractise, pattern.tense) {
                Text(spanish(stringResource(pattern.label)), fontWeight = FontWeight.Bold)
                Text(spanish(pattern.tense.nameEs), style = MaterialTheme.typography.bodyMedium)
                Secondary(stringResource(R.string.smart_pattern_count, verbs, formIds.size))
            }
        }
    }
}

private val SmartPattern.label: Int
    get() = when (this) {
        SmartPattern.E_IE -> R.string.smart_pattern_e_ie
        SmartPattern.O_UE -> R.string.smart_pattern_o_ue
        SmartPattern.E_I -> R.string.smart_pattern_e_i
        SmartPattern.C_ZC -> R.string.smart_pattern_c_zc
        SmartPattern.PLUS_G -> R.string.smart_pattern_plus_g
        SmartPattern.CAR_GAR_ZAR -> R.string.smart_pattern_car_gar_zar
    }

/** A row that starts a round with [target], and below it why the round has not started. */
@Composable
private fun TargetRow(
    target: RoundTarget,
    start: RoundStart,
    onPractise: (RoundTarget) -> Unit,
    tense: VerbCategory? = null,
    content: @Composable () -> Unit,
) {
    RoundRow({ onPractise(target) }, stringResource(R.string.smart_practise), tense) { content() }
    StartNotice(start.of(target), R.string.smart_nothing)
}

private val PreviewState = LocalDate.of(2026, 12, 24).let { today ->
    SmartPracticeState(
        SmartContent.Ready(
            SmartPracticeSummary(
                today,
                toClearByTense = mapOf(VerbCategory.PRETERITE to 3, VerbCategory.SUBJUNCTIVE_PRESENT to 2),
                freshlyClearedByTense = mapOf(VerbCategory.PRESENT to 3),
                steadyClearedByTense = mapOf(VerbCategory.PRESENT to 4),
                lastDayByTense = mapOf(VerbCategory.IMPERFECT to today.minusDays(8), VerbCategory.PERFECT to today.minusDays(1)),
                dueByTense = mapOf(VerbCategory.PERFECT to 6),
                practisedTenses = VerbCategory.entries.toSet(),
                top100Count = 6035,
            ),
            SmartPattern.entries.map { PatternPool(it, setOf("tener.pres.1sg"), 1) },
        ),
    )
}

@Preview(locale = "pl", heightDp = 1900)
@Composable
private fun SmartPracticeScreenPreview() {
    SpanigationTheme(darkTheme = false) { SmartPracticeScreen(PreviewState, SmartPracticeActions()) }
}

@Preview(locale = "pl", widthDp = 320, heightDp = 4200, fontScale = 2f)
@Composable
private fun SmartPracticeScreenDarkLargeTextPreview() {
    SpanigationTheme(darkTheme = true) { SmartPracticeScreen(PreviewState, SmartPracticeActions()) }
}
