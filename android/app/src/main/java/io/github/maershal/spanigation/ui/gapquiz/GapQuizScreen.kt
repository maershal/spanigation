package io.github.maershal.spanigation.ui.gapquiz

import androidx.annotation.StringRes
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.FilledSentence
import io.github.maershal.spanigation.domain.gapquiz.GapQuestion
import io.github.maershal.spanigation.domain.grammar.GrammarGuideRef
import io.github.maershal.spanigation.domain.grammar.TextSpan
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.cheatsheet.CheatSheetButton
import io.github.maershal.spanigation.ui.cheatsheet.CheatTopic
import io.github.maershal.spanigation.ui.grammar.DraftLabel
import io.github.maershal.spanigation.ui.grammar.RelatedGuides
import io.github.maershal.spanigation.ui.grammar.annotated
import io.github.maershal.spanigation.ui.grammar.withIds
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.practice.CardPanel
import io.github.maershal.spanigation.ui.practice.CardWithBadge
import io.github.maershal.spanigation.ui.practice.ListenButton
import io.github.maershal.spanigation.ui.practice.Mark
import io.github.maershal.spanigation.ui.practice.Options
import io.github.maershal.spanigation.ui.practice.OptionsResult
import io.github.maershal.spanigation.ui.practice.ProgressBar
import io.github.maershal.spanigation.ui.practice.optionColumns
import io.github.maershal.spanigation.ui.quiz.SentenceWithGap
import io.github.maershal.spanigation.ui.quiz.WholeSentence
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.SpanigationTheme

/** Sentences with a gap for a pronoun, a preposition or another word, chosen from a few options. */
@Composable
fun GapQuizScreen(
    state: GapQuizState,
    actions: GapQuizActions,
    onBack: () -> Unit,
    guides: List<GrammarGuideRef> = emptyList(),
    onOpenGuide: (guideId: String) -> Unit = {},
    @StringRes backLabel: Int = R.string.quiz_back,
) {
    val step = state.step
    // A new question and the summary start at the top of the page.
    key((step as? GapQuizStep.Question)?.position, step is GapQuizStep.Finished) {
        ScreenColumn(spacing = 12.dp) {
            ScreenHeader(stringResource(R.string.gap_quiz_title), backLabel, onBack) {
                if (step is GapQuizStep.Question) CheatSheetButton(CheatTopic.Guide(step.question.guideId))
            }
            if (state.isDraft) DraftLabel()
            when (step) {
                GapQuizStep.Loading -> Unit
                GapQuizStep.Failed -> {
                    Text(
                        text = stringResource(R.string.gap_quiz_failed),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    SideButton(stringResource(R.string.practice_retry), actions::retry)
                }
                is GapQuizStep.Question -> Question(step, state.canListen, actions, guides, onOpenGuide)
                is GapQuizStep.Finished -> Summary(step, actions, onBack)
            }
        }
    }
}

@Composable
private fun Question(
    step: GapQuizStep.Question,
    canListen: Boolean,
    actions: GapQuizActions,
    guides: List<GrammarGuideRef>,
    onOpenGuide: (guideId: String) -> Unit,
) {
    val question = step.question
    val pick = step.pick
    val questionFocus = remember { FocusRequester() }
    val answerFocus = remember { FocusRequester() }

    Text(stringResource(R.string.quiz_position, step.position + 1, step.total), style = MaterialTheme.typography.labelMedium)
    val answered = if (pick == null) step.position else step.position + 1
    ProgressBar(List(step.total) { if (it < answered) Mark.GRADED else Mark.WAITING }, step.position)
    CardWithBadge(
        badge = AnnotatedString(stringResource(R.string.gap_quiz_badge)),
        onClick = null,
        modifier = Modifier,
        arrangement = Arrangement.spacedBy(16.dp),
    ) {
        val sentence = Modifier.padding(top = 8.dp).focusRequester(questionFocus).focusable()
        if (pick == null) {
            SentenceWithGap(question.before, question.after, sentence)
        } else {
            WholeSentence(FilledSentence(question.before, question.answer, question.after), sentence)
        }
        Text(question.pl, textAlign = TextAlign.Center)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val result = pick?.let { OptionsResult(right = question.answer, picked = it) }
        Options(step.options, optionColumns(step.options, maxWidth), result) { actions.choose(question.id, it) }
    }
    if (pick != null) {
        val isRight = pick == question.answer
        CardPanel {
            Text(
                text = stringResource(if (isRight) R.string.result_right else R.string.result_wrong),
                color = if (isRight) LocalPalette.current.success else LocalPalette.current.error,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.focusRequester(answerFocus).focusable(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(question.whyPl.annotated(), Modifier.weight(1f))
                ListenButton(question.sentence, question.sentence, if (canListen) actions::listen else null)
            }
        }
        MainButton(stringResource(R.string.practice_next), onClick = { actions.next(question.id) })
        RelatedGuides(guides.withIds(listOfNotNull(step.guideId)), onOpenGuide)
    }

    // A screen reader reads the new sentence first, and then whether the answer was right.
    LaunchedEffect(question.id, pick != null) {
        (if (pick == null) questionFocus else answerFocus).requestFocus()
    }
}

@Composable
private fun Summary(result: GapQuizStep.Finished, actions: GapQuizActions, onFinish: () -> Unit) {
    val focus = remember { FocusRequester() }
    InfoCard(title = stringResource(R.string.ally_summary_title)) {
        Text(
            text = stringResource(R.string.gap_quiz_result, result.right, result.total),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.focusRequester(focus).focusable(),
        )
        if (result.wrong.isNotEmpty()) {
            Text(
                text = stringResource(R.string.summary_to_repeat),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            result.wrong.forEachIndexed { index, question ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
                    Text(spanish(question.sentence), fontWeight = FontWeight.Bold)
                    Text(question.whyPl.annotated())
                }
            }
        }
    }
    if (result.wrong.isNotEmpty()) {
        val count = result.wrong.size
        MainButton(
            text = stringResource(polishPlural(count, R.string.quiz_repeat_one, R.string.quiz_repeat_few, R.string.quiz_repeat_many), count),
            onClick = actions::repeatWrong,
        )
    }
    SideButton(stringResource(R.string.summary_new_round), actions::newRound)
    SideButton(stringResource(R.string.summary_finish), onFinish)

    LaunchedEffect(Unit) { focus.requestFocus() }
}

private object NoActions : GapQuizActions {
    override fun choose(questionId: String, option: String) = Unit
    override fun next(questionId: String) = Unit
    override fun listen(text: String) = Unit
    override fun repeatWrong() = Unit
    override fun newRound() = Unit
    override fun retry() = Unit
}

private val PreviewQuestion = GapQuestion(
    id = "a", guideId = "zaimki-lo-la-le", es = "El libro es buenísimo, ___ leí en dos días.", answer = "lo",
    distractors = listOf("la", "le", "se"), pl = "Książka jest świetna, przeczytałem ją w dwa dni.",
    whyPl = listOf(TextSpan("El libro", isSpanish = true, isBold = true), TextSpan(" jest męski.")),
)

@Preview(locale = "pl", heightDp = 800)
@Composable
private fun GapQuizPreview() {
    val step = GapQuizStep.Question(PreviewQuestion, listOf("la", "lo", "se", "le"), 3, 10, pick = "la", guideId = null)
    SpanigationTheme(darkTheme = false) { GapQuizScreen(GapQuizState(step, isDraft = true, canListen = true), NoActions, onBack = {}) }
}

@Preview(locale = "pl", widthDp = 320, heightDp = 1200, fontScale = 2f)
@Composable
private fun GapQuizLargeTextPreview() {
    val step = GapQuizStep.Question(PreviewQuestion, listOf("la", "lo", "se", "le"), 3, 10, pick = null, guideId = null)
    SpanigationTheme(darkTheme = true) { GapQuizScreen(GapQuizState(step), NoActions, onBack = {}) }
}
