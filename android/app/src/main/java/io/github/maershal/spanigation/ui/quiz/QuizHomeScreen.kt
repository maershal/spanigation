package io.github.maershal.spanigation.ui.quiz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.learning.PracticeOverview
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.library.ExerciseChoices
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.polishDay
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.practice.Choices
import io.github.maershal.spanigation.ui.practice.Section
import io.github.maershal.spanigation.ui.practice.SwitchRow
import io.github.maershal.spanigation.ui.theme.SpanigationTheme

class QuizHomeActions(
    val onStart: (correctionsOnly: Boolean) -> Unit = {},
    val onStartInSentence: () -> Unit = {},
    val onResume: () -> Unit = {},
    val onEndRound: (sessionId: String) -> Unit = {},
    val onChoose: (QuizPicks) -> Unit = {},
    val onChangeSet: () -> Unit = {},
    val onImport: () -> Unit = {},
)

/** "Quizy": what the next quiz should ask, or the way back to the one left open. Below it stand other [exercises]. */
@Composable
fun QuizHomeScreen(
    state: QuizHomeState,
    actions: QuizHomeActions,
    modifier: Modifier = Modifier,
    exercises: List<ExerciseEntry> = emptyList(),
) {
    ScreenColumn(modifier) {
        Text(
            text = stringResource(R.string.quiz_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.semantics { heading() },
        )
        when (val content = state.content) {
            QuizContent.Loading -> Unit
            QuizContent.Preparing -> InfoCard { Text(stringResource(R.string.library_preparing)) }
            QuizContent.Failed -> Text(
                text = stringResource(R.string.today_read_failed),
                color = MaterialTheme.colorScheme.error,
            )
            QuizContent.Empty -> {
                InfoCard(title = stringResource(R.string.quiz_empty_title)) {
                    Text(stringResource(R.string.quiz_empty))
                    MainButton(stringResource(R.string.library_import), actions.onImport)
                }
                if (exercises.isNotEmpty()) ExercisesCard(exercises)
            }
            is QuizContent.Ready -> {
                RoundCard(content, state.failed, actions)
                content.inSentence?.let { InSentenceCard(it, actions.onStartInSentence) }
                PicksCard(content, state.picks, actions.onChoose)
                if (exercises.isNotEmpty()) ExercisesCard(exercises)
            }
        }
    }
}

@Composable
private fun RoundCard(content: QuizContent.Ready, failed: Boolean, actions: QuizHomeActions) {
    val overview = content.overview
    InfoCard(title = stringResource(R.string.quiz_card_title)) {
        val open = overview.open
        if (open != null) {
            MainButton(
                text = stringResource(R.string.quiz_resume, open.position + 1, open.questions.size),
                onClick = actions.onResume,
            )
            SideButton(stringResource(R.string.today_end_round), onClick = { actions.onEndRound(open.id) })
            Secondary(stringResource(R.string.today_end_round_hint))
        } else {
            NewQuiz(content, actions)
        }
        if (content.filter.forms != FormFilter()) {
            Secondary(stringResource(R.string.quiz_uses_set))
            SideButton(stringResource(R.string.set_change), actions.onChangeSet)
        }
        if (failed) {
            Text(
                text = stringResource(R.string.today_save_failed),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/** The way back to an open quiz stands in the card above, because there is only one at a time. */
@Composable
private fun InSentenceCard(overview: PracticeOverview, onStart: () -> Unit) {
    InfoCard(title = stringResource(R.string.in_sentence_title)) {
        Text(stringResource(R.string.in_sentence_about))
        val nextDueDay = overview.nextDueDay
        val size = overview.nextRoundSize
        when {
            overview.open != null -> Secondary(stringResource(R.string.in_sentence_quiz_open))
            size > 0 -> {
                Secondary(stringResource(R.string.in_sentence_counts, overview.available, overview.toFix))
                MainButton(
                    text = stringResource(
                        polishPlural(size, R.string.in_sentence_start_one, R.string.in_sentence_start_few, R.string.in_sentence_start_many),
                        size,
                    ),
                    onClick = onStart,
                )
            }
            nextDueDay != null -> Text(stringResource(R.string.in_sentence_all_done, polishDay(nextDueDay)))
            else -> Text(stringResource(R.string.in_sentence_shortage))
        }
    }
}

@Composable
private fun NewQuiz(content: QuizContent.Ready, actions: QuizHomeActions) {
    val overview = content.overview
    val shortage = content.shortage
    val nextDueDay = overview.nextDueDay
    // Changes with every choice made below.
    Column(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when {
            shortage != null -> Text(stringResource(shortage.message))
            overview.available == 0 && nextDueDay != null ->
                Text(stringResource(R.string.quiz_all_done, polishDay(nextDueDay)))
            else -> Text(stringResource(R.string.quiz_available, overview.available))
        }
        if (shortage == null || overview.toFix > 0) Secondary(stringResource(R.string.quiz_to_fix, overview.toFix))
    }
    val size = overview.nextRoundSize
    if (size > 0) {
        MainButton(
            text = stringResource(
                polishPlural(size, R.string.quiz_start_one, R.string.quiz_start_few, R.string.quiz_start_many), size,
            ),
            onClick = { actions.onStart(false) },
        )
    }
    if (overview.toFix > 0) {
        SideButton(repeatSentencesText(overview.toFix, overview.roundSize), onClick = { actions.onStart(true) })
    }
}

private val Shortage.message: Int
    get() = when (this) {
        Shortage.PRONOUNS -> R.string.quiz_shortage_pronouns
        Shortage.SET -> R.string.quiz_shortage_set
        Shortage.CHOICE -> R.string.quiz_shortage_choice
    }

/** One round takes at most [roundSize] mistakes, so a longer queue is named as such. */
@Composable
internal fun repeatSentencesText(toFix: Int, roundSize: Int): String {
    if (toFix > roundSize) return stringResource(R.string.quiz_repeat_part, roundSize, toFix)
    return stringResource(
        polishPlural(toFix, R.string.quiz_repeat_one, R.string.quiz_repeat_few, R.string.quiz_repeat_many), toFix,
    )
}

/** Offers only what the library can satisfy. A single level or topic leaves nothing to choose. */
@Composable
private fun PicksCard(content: QuizContent.Ready, picks: QuizPicks, onChoose: (QuizPicks) -> Unit) {
    val choices = content.choices
    val any = stringResource(R.string.quiz_any)
    InfoCard(title = stringResource(R.string.quiz_picks_title)) {
        if (content.overview.open != null) Secondary(stringResource(R.string.quiz_picks_later))
        Section(R.string.quiz_method) {
            Choices(listOf(AnswerMethod.TYPED, AnswerMethod.IN_MIND), picks.method, { onChoose(picks.copy(method = it)) }) {
                stringResource(if (it == AnswerMethod.TYPED) R.string.practice_typed else R.string.practice_in_mind)
            }
        }
        if (choices.levels.size > 1) {
            Section(R.string.quiz_level) {
                Choices(listOf(null) + choices.levels, picks.level, { onChoose(picks.copy(level = it)) }) { it?.name ?: any }
            }
        }
        if (choices.topics.size > 1) {
            Section(R.string.quiz_topic) {
                Choices(listOf(null) + choices.topics, picks.topic, { onChoose(picks.copy(topic = it)) }) { it ?: any }
            }
        }
        if (choices.canHideCategory) {
            SwitchRow(R.string.quiz_hide_tense, picks.hideTense) { onChoose(picks.copy(hideTense = it)) }
        }
        if (choices.canHidePerson) {
            SwitchRow(R.string.quiz_hide_person, picks.hidePerson) { onChoose(picks.copy(hidePerson = it)) }
        }
        if (choices.canHideCategory || choices.canHidePerson) Secondary(stringResource(R.string.quiz_hide_scope))
    }
}

@Composable
private fun Secondary(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Preview(locale = "pl")
@Composable
private fun QuizHomeScreenPreview() {
    val overview = PracticeOverview(
        open = null, toFix = 3, due = 5, newCount = 64, nextDueDay = null, categories = emptyList(), nextRoundIsMixed = true,
    )
    val choices = ExerciseChoices(
        listOf(Level.A1, Level.A2), listOf("Codzienne sytuacje", "Podróże"), sentences = 72, canHideCategory = true,
        canHidePerson = false,
    )
    SpanigationTheme(darkTheme = false) {
        QuizHomeScreen(QuizHomeState(QuizContent.Ready(choices, SessionFilter(), overview)), QuizHomeActions())
    }
}
