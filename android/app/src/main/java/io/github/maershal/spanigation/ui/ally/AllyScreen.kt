package io.github.maershal.spanigation.ui.ally

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.ally.AllyCard
import io.github.maershal.spanigation.domain.ally.AllyVerdict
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
import io.github.maershal.spanigation.ui.practice.ProgressBar
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.practice.SelfAssessment
import io.github.maershal.spanigation.ui.practice.SideBySide
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.SpanigationTheme

/**
 * "Sojusznik czy zdrajca?": is the hint that Polish gives a good one, and how does the sentence really go. A solution
 * links to those of its guides that are among [guides].
 */
@Composable
fun AllyScreen(
    state: AllyState,
    actions: AllyActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    guides: List<GrammarGuideRef> = emptyList(),
    onOpenGuide: (guideId: String) -> Unit = {},
    @StringRes backLabel: Int = R.string.quiz_back,
) {
    val step = state.step
    // A new card and the summary start at the top of the page.
    key((step as? AllyStep.Card)?.position, step is AllyStep.Finished) {
        ScreenColumn(modifier, spacing = 12.dp) {
            ScreenHeader(stringResource(R.string.ally_title), backLabel, onBack) {
                // The guide of a card is named only with its solution.
                if (step is AllyStep.Card) CheatSheetButton(CheatTopic.Guides)
            }
            if (state.isDraft) DraftLabel()
            when (step) {
                AllyStep.Loading -> Unit
                AllyStep.Failed -> {
                    Text(
                        text = stringResource(R.string.ally_failed),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    SideButton(stringResource(R.string.practice_retry), actions::retry)
                }
                is AllyStep.Card -> Card(step, state.canListen, actions, guides, onOpenGuide)
                is AllyStep.Finished -> Summary(step, actions, onBack)
            }
        }
    }
}

@Composable
private fun Card(
    card: AllyStep.Card,
    canListen: Boolean,
    actions: AllyActions,
    guides: List<GrammarGuideRef>,
    onOpenGuide: (guideId: String) -> Unit,
) {
    val stage = card.stage
    val questionFocus = remember { FocusRequester() }
    val answerFocus = remember { FocusRequester() }

    Progress(card)
    CardWithBadge(
        badge = AnnotatedString(stringResource(R.string.ally_badge)),
        onClick = null,
        modifier = Modifier,
        arrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = card.cuePl.annotated(),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp).focusRequester(questionFocus).focusable(),
        )
        Text(card.promptPl.annotated(), textAlign = TextAlign.Center)
        when (stage) {
            AllyStage.Choose -> Unit
            is AllyStage.Recall -> {
                Text(yourChoice(stage.trusted), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(
                    text = stringResource(R.string.ally_recall),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.focusRequester(answerFocus).focusable(),
                )
            }
            is AllyStage.Revealed -> {
                Text(
                    text = highlighted(stage.answerEs, stage.highlightStart, stage.highlightEnd, LocalPalette.current.accent, isUnderlined = true),
                    style = if (LocalDensity.current.fontScale > STACKING_SCALE) {
                        // The larger title would break a long word in the middle.
                        MaterialTheme.typography.titleLarge
                    } else {
                        MaterialTheme.typography.headlineSmall
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.focusRequester(answerFocus).focusable(),
                )
                CardPanel { Result(stage, canListen, actions) }
            }
        }
    }
    when (stage) {
        AllyStage.Choose -> SideBySide { itemModifier ->
            TrustButton(R.string.ally_trust, itemModifier) { actions.choose(card.id, trusts = true) }
            TrustButton(R.string.ally_distrust, itemModifier) { actions.choose(card.id, trusts = false) }
        }
        is AllyStage.Recall -> MainButton(stringResource(R.string.ally_reveal), onClick = { actions.reveal(card.id) })
        is AllyStage.Revealed -> {
            val earlier = stage.previousSameCue
            val number = stage.previousSameCueNumber
            if (earlier != null && number != null) Comparison(earlier, number)
            SelfAssessment(question = R.string.ally_judge, onRate = { actions.rate(card.id, it) })
            // Below the buttons, which stay where they are whether there is a guide or not.
            RelatedGuides(guides.withIds(stage.guideIds), onOpenGuide)
        }
    }

    // A screen reader reads the new question first, and then what a tap has uncovered.
    LaunchedEffect(card.id, stage::class) {
        (if (stage == AllyStage.Choose) questionFocus else answerFocus).requestFocus()
    }
}

@Composable
private fun Progress(card: AllyStep.Card) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = stringResource(R.string.practice_position, card.position + 1, card.marks.size),
                style = MaterialTheme.typography.labelMedium,
            )
            Text(
                text = stringResource(R.string.practice_graded, card.marks.count { it == Mark.GRADED }),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ProgressBar(card.marks, card.position)
    }
}

@Composable
private fun TrustButton(label: Int, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
    ) { Text(stringResource(label), textAlign = TextAlign.Center) }
}

@Composable
private fun yourChoice(trusted: Boolean): String =
    stringResource(R.string.ally_choice, stringResource(if (trusted) R.string.ally_trust else R.string.ally_distrust))

/** Whether the choice was right, what the hint is and why. */
@Composable
private fun Result(stage: AllyStage.Revealed, canListen: Boolean, actions: AllyActions) {
    val palette = LocalPalette.current
    BadgeRow(stage.verdict, if (stage.isRecognized) palette.help else palette.error) {
        Column {
            Text(yourChoice(stage.trusted), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = stringResource(if (stage.isRecognized) R.string.ally_right else R.string.ally_wrong),
                color = if (stage.isRecognized) palette.success else palette.error,
                fontWeight = FontWeight.Bold,
            )
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stage.whyPl.annotated(), Modifier.weight(1f))
        ListenButton(stage.answerEs, stage.answerEs, if (canListen) actions::listen else null)
    }
}

/** An earlier card of this round with the same hint. It appears only together with the solution. */
@Composable
private fun Comparison(card: AllyCard, number: Int) {
    val palette = LocalPalette.current
    InfoCard {
        BadgeRow(card.verdict, palette.help) {
            Text(stringResource(R.string.ally_same_cue, number), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(card.promptPl.annotated())
        Text(
            text = highlighted(card.answerEs, card.highlightStart, card.highlightEnd, palette.primary),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(card.whyPl.annotated())
    }
}

/** The badge stands at the right edge, or below [content] when they do not fit in one row. */
@Composable
private fun BadgeRow(verdict: AllyVerdict, traitorColor: Color, content: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        content()
        val isAlly = verdict == AllyVerdict.ALLY
        val color = if (isAlly) LocalPalette.current.success else traitorColor
        Row(
            modifier = Modifier.border(1.dp, color, MaterialTheme.shapes.small).padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(if (isAlly) R.drawable.ic_check else R.drawable.ic_change),
                contentDescription = null,
                modifier = Modifier.padding(end = 6.dp).size(18.dp),
                tint = color,
            )
            Text(
                text = stringResource(if (isAlly) R.string.ally_ally else R.string.ally_traitor),
                color = color,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

private fun highlighted(sentence: String, start: Int, end: Int, color: Color, isUnderlined: Boolean = false): AnnotatedString =
    buildAnnotatedString {
        append(spanish(sentence))
        val decoration = if (isUnderlined) TextDecoration.Underline else null
        addStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold, textDecoration = decoration), start, end)
    }

@Composable
private fun Summary(result: AllyStep.Finished, actions: AllyActions, onFinish: () -> Unit) {
    val focus = remember { FocusRequester() }
    InfoCard(title = stringResource(R.string.ally_summary_title)) {
        Column(Modifier.focusRequester(focus).focusable(), Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.ally_recognized, result.recognized, result.total), fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.ally_known, result.known, result.total), fontWeight = FontWeight.Bold)
        }
        if (result.hard.isNotEmpty()) {
            Text(
                text = stringResource(R.string.summary_to_repeat),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            result.hard.forEachIndexed { index, card ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
                    Text(card.promptPl.annotated())
                    Text(spanish(card.answerEs), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    if (result.hard.isNotEmpty()) {
        val count = result.hard.size
        MainButton(
            text = stringResource(polishPlural(count, R.string.ally_repeat_one, R.string.ally_repeat_few, R.string.ally_repeat_many), count),
            onClick = actions::repeatHard,
        )
    }
    SideButton(stringResource(R.string.summary_new_round), actions::newRound)
    SideButton(stringResource(R.string.summary_finish), onFinish)

    LaunchedEffect(Unit) { focus.requestFocus() }
}

private object NoActions : AllyActions {
    override fun choose(cardId: String, trusts: Boolean) = Unit
    override fun reveal(cardId: String) = Unit
    override fun rate(cardId: String, knewIt: Boolean) = Unit
    override fun listen(text: String) = Unit
    override fun repeatHard() = Unit
    override fun newRound() = Unit
    override fun retry() = Unit
}

private val PreviewCue = listOf(TextSpan("„od”, więc samo "), TextSpan("desde", isSpanish = true, isBold = true))

private val PreviewEarlier = AllyCard(
    id = "desde-01", cueId = "desde", cuePl = PreviewCue,
    promptPl = listOf(TextSpan("Mieszkam tu "), TextSpan("od", isBold = true), TextSpan(" pięciu lat.")),
    verdict = AllyVerdict.TRAITOR, answerEs = "Vivo aquí desde hace cinco años.", highlightStart = 10, highlightEnd = 20,
    whyPl = listOf(TextSpan("Przy długości czasu potrzebne jest "), TextSpan("desde hace", isSpanish = true, isBold = true), TextSpan(".")),
)

private val PreviewStep = AllyStep.Card(
    id = "desde-02", position = 5, marks = List(10) { if (it < 5) Mark.GRADED else Mark.WAITING }, cuePl = PreviewCue,
    promptPl = listOf(TextSpan("Mieszkam tu "), TextSpan("od", isBold = true), TextSpan(" 2019 roku.")),
    stage = AllyStage.Revealed(
        trusted = true, isRecognized = true, verdict = AllyVerdict.ALLY, answerEs = "Vivo aquí desde 2019.",
        highlightStart = 10, highlightEnd = 15,
        whyPl = listOf(TextSpan("Przy dacie wystarcza "), TextSpan("desde", isSpanish = true, isBold = true), TextSpan(".")),
        previousSameCue = PreviewEarlier, previousSameCueNumber = 2,
    ),
)

@Preview(locale = "pl", heightDp = 1000)
@Composable
private fun AllyScreenPreview() {
    SpanigationTheme(darkTheme = false) { AllyScreen(AllyState(PreviewStep, isDraft = true, canListen = true), NoActions, onBack = {}) }
}

@Preview(locale = "pl", widthDp = 320, heightDp = 1800, fontScale = 2f)
@Composable
private fun AllyScreenLargeTextPreview() {
    SpanigationTheme(darkTheme = true) { AllyScreen(AllyState(PreviewStep), NoActions, onBack = {}) }
}
