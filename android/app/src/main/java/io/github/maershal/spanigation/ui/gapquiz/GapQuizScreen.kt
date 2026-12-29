package io.github.maershal.spanigation.ui.gapquiz

import android.view.accessibility.AccessibilityManager
import androidx.annotation.StringRes
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.FilledSentence
import io.github.maershal.spanigation.domain.content.MAX_ANSWER_LENGTH
import io.github.maershal.spanigation.domain.gapquiz.AccentSlip
import io.github.maershal.spanigation.domain.gapquiz.GapAnswer
import io.github.maershal.spanigation.domain.gapquiz.GapMethod
import io.github.maershal.spanigation.domain.gapquiz.GapQuestion
import io.github.maershal.spanigation.domain.gapquiz.rightAnswer
import io.github.maershal.spanigation.domain.grammar.GrammarGuideRef
import io.github.maershal.spanigation.domain.grammar.TextSpan
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.SpanishLocale
import io.github.maershal.spanigation.ui.cheatsheet.CheatSheet
import io.github.maershal.spanigation.ui.cheatsheet.CheatSheetButton
import io.github.maershal.spanigation.ui.cheatsheet.CheatTopic
import io.github.maershal.spanigation.ui.grammar.DraftLabel
import io.github.maershal.spanigation.ui.grammar.RelatedGuides
import io.github.maershal.spanigation.ui.grammar.annotated
import io.github.maershal.spanigation.ui.grammar.withIds
import io.github.maershal.spanigation.ui.polishDay
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.practice.AboveKeyboard
import io.github.maershal.spanigation.ui.practice.AccentBar
import io.github.maershal.spanigation.ui.practice.CardPanel
import io.github.maershal.spanigation.ui.practice.CardWithBadge
import io.github.maershal.spanigation.ui.practice.Choices
import io.github.maershal.spanigation.ui.practice.ListenButton
import io.github.maershal.spanigation.ui.practice.Mark
import io.github.maershal.spanigation.ui.practice.Options
import io.github.maershal.spanigation.ui.practice.OptionsResult
import io.github.maershal.spanigation.ui.practice.ProgressBar
import io.github.maershal.spanigation.ui.practice.SwitchRow
import io.github.maershal.spanigation.ui.practice.TypingButtons
import io.github.maershal.spanigation.ui.practice.WithoutSuggestions
import io.github.maershal.spanigation.ui.practice.insert
import io.github.maershal.spanigation.ui.practice.keepWithinLimit
import io.github.maershal.spanigation.ui.practice.optionColumns
import io.github.maershal.spanigation.ui.practice.spanishInPolish
import io.github.maershal.spanigation.ui.practice.toggleAccent
import io.github.maershal.spanigation.ui.quiz.SentenceWithGap
import io.github.maershal.spanigation.ui.quiz.WholeSentence
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import kotlinx.coroutines.flow.drop

/** Sentences with a gap for a pronoun, a preposition or another word, chosen from a few options or typed. */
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
    // A new question and the summary start at the top of the page, and a new question with an empty field.
    key((step as? GapQuizStep.Question)?.question?.id, step::class) {
        ScreenColumn(spacing = 12.dp) {
            ScreenHeader(stringResource(R.string.gap_quiz_title), backLabel, onBack) {
                if (step is GapQuizStep.Question) CheatSheetButton { actions.openCheatSheet(step.question.id) }
            }
            if (step is GapQuizStep.Question && step.isCheatSheetOpen) {
                CheatSheet(CheatTopic.Guide(step.question.guideId), countsAsHelp = step.answer == null, onClose = actions::closeCheatSheet)
            }
            if (state.isDraft) DraftLabel()
            // At the top, where it is also seen above an open keyboard.
            if (state.saveFailed) SaveFailed()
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
                is GapQuizStep.Topics -> Topics(step, state.tracked, actions, guides)
                is GapQuizStep.CaughtUp -> CaughtUp(step, actions)
                is GapQuizStep.Finished -> Summary(step, state.tracked, actions, onBack)
            }
        }
    }
}

@Composable
private fun SaveFailed() = Text(
    text = stringResource(R.string.today_save_failed),
    color = MaterialTheme.colorScheme.error,
    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
)

/** The first choice of guides for repetitions. A round can start from any one of them, or from all without choosing. */
@Composable
private fun Topics(step: GapQuizStep.Topics, tracked: Set<String>?, actions: GapQuizActions, guides: List<GrammarGuideRef>) {
    val topics = guides.withIds(step.guideIds)
    InfoCard(title = stringResource(R.string.gap_quiz_topics_title)) {
        Text(stringResource(R.string.gap_quiz_topics_about))
        if (tracked != null) {
            for (topic in topics) {
                SwitchRow(AnnotatedString(topic.titlePl), topic.id in tracked) { actions.setTracked(topic.id, it) }
            }
        }
    }
    if (tracked != null && step.guideIds.any { it in tracked }) {
        MainButton(stringResource(R.string.gap_quiz_start_reviews), actions::newRound)
    }
    SideButton(stringResource(R.string.gap_quiz_all_topics), actions::useAllTopics)
}

@Composable
private fun CaughtUp(step: GapQuizStep.CaughtUp, actions: GapQuizActions) {
    val focus = remember { FocusRequester() }
    InfoCard(title = stringResource(R.string.gap_quiz_caught_up)) {
        Text(
            text = step.nextDueDay?.let { stringResource(R.string.gap_quiz_next_day, polishDay(it)) }.orEmpty(),
            modifier = Modifier.focusRequester(focus).focusable(),
        )
        Text(stringResource(R.string.gap_quiz_extra_about))
    }
    MainButton(stringResource(R.string.gap_quiz_extra), actions::extraRound)
    if (step.canUseAllTopics) SideButton(stringResource(R.string.gap_quiz_all_topics), actions::useAllTopics)
    LaunchedEffect(Unit) { focus.requestFocus() }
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
    val answer = step.answer
    val isTyping = step.method == GapMethod.TYPED
    val questionFocus = remember { FocusRequester() }
    val answerFocus = remember { FocusRequester() }
    val fieldFocus = remember { FocusRequester() }
    // Kept here and not next to the field, so that a look at the options loses nothing.
    val field = rememberTextFieldState()

    Text(stringResource(R.string.quiz_position, step.position + 1, step.total), style = MaterialTheme.typography.labelMedium)
    val answered = if (answer == null) step.position else step.position + 1
    ProgressBar(List(step.total) { if (it < answered) Mark.GRADED else Mark.WAITING }, step.position)
    if (answer == null) {
        Choices(GapMethod.entries, step.method, { actions.setMethod(question.id, it) }) {
            stringResource(if (it == GapMethod.TYPED) R.string.gap_quiz_typed else R.string.gap_quiz_choice)
        }
    }
    CardWithBadge(
        badge = AnnotatedString(stringResource(if (isTyping) R.string.gap_quiz_badge_typed else R.string.gap_quiz_badge)),
        onClick = null,
        modifier = Modifier,
        arrangement = Arrangement.spacedBy(16.dp),
    ) {
        val sentence = Modifier.padding(top = 8.dp).focusRequester(questionFocus).focusable()
        if (answer == null) {
            SentenceWithGap(question.before, question.after, sentence)
        } else {
            WholeSentence(FilledSentence(question.before, question.answer, question.after), sentence)
        }
        Text(question.pl, textAlign = TextAlign.Center)
    }
    if (step.isHelped) {
        Text(
            text = stringResource(R.string.practice_helped),
            color = LocalPalette.current.help,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (!isTyping) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val result = answer?.text?.let { OptionsResult(right = question.answer, picked = it) }
            Options(step.options, optionColumns(step.options, maxWidth), result) { actions.choose(question.id, it) }
        }
    } else if (answer == null) {
        TypedWord(step, field, actions, Modifier.focusRequester(fieldFocus))
    }
    if (answer != null) {
        CardPanel {
            Text(
                text = stringResource(if (answer.isRight) R.string.result_right else R.string.result_wrong),
                color = if (answer.isRight) LocalPalette.current.success else LocalPalette.current.error,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.focusRequester(answerFocus).focusable(),
            )
            TypedResult(step, answer)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(question.whyPl.annotated(), Modifier.weight(1f))
                ListenButton(question.sentence, question.sentence, if (canListen) actions::listen else null)
            }
        }
        MainButton(stringResource(R.string.practice_next), onClick = { actions.next(question.id) })
        RelatedGuides(guides.withIds(listOfNotNull(step.guideId)), onOpenGuide)
    }

    // A screen reader reads the new sentence first, and then whether the answer was right. Everyone else can start typing
    // at once.
    val accessibility = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    LaunchedEffect(question.id, answer != null, isTyping) {
        val focus = when {
            answer != null -> answerFocus
            isTyping && accessibility?.isTouchExplorationEnabled != true -> fieldFocus
            else -> questionFocus
        }
        focus.requestFocus()
    }
}

/** What was typed, unless it is the word that stands in the sentence above. */
@Composable
private fun TypedResult(step: GapQuizStep.Question, answer: GapAnswer) {
    val typed = answer.text.takeIf { answer.method == GapMethod.TYPED } ?: return
    val right = step.question.rightAnswer(typed)
    val slip = when (step.slip) {
        AccentSlip.MISSING -> R.string.gap_quiz_accent_missing
        AccentSlip.MISPLACED -> R.string.gap_quiz_accent_misplaced
        null -> null
    }
    if (slip != null) {
        Text(stringResource(slip), color = LocalPalette.current.help, fontWeight = FontWeight.Bold)
        Text(spanishInPolish(R.string.gap_quiz_right_spelling, right ?: step.question.answer))
    }
    if (slip != null || !answer.isRight) Text(spanishInPolish(R.string.result_typed, typed))
    if (answer.isRight && right != null && right != step.question.answer) Text(spanishInPolish(R.string.gap_quiz_also_right, right))
}

/** The field with the accents and both buttons, as everywhere where a word is typed. */
@Composable
private fun TypedWord(step: GapQuizStep.Question, field: TextFieldState, actions: GapQuizActions, modifier: Modifier) {
    val id = step.question.id
    val view = remember { BringIntoViewRequester() }
    val message = when (step.problem) {
        null -> null
        GapProblem.BLANK -> stringResource(R.string.gap_quiz_blank)
        GapProblem.TOO_LONG -> stringResource(R.string.practice_too_long, MAX_ANSWER_LENGTH)
        GapProblem.ACCENT_MISSING -> stringResource(R.string.gap_quiz_accent_missing_retry)
        GapProblem.ACCENT_MISPLACED -> stringResource(R.string.gap_quiz_accent_misplaced_retry)
    }
    // Nearly right is not an error, and the field must not be announced as one.
    val isError = step.problem == GapProblem.BLANK || step.problem == GapProblem.TOO_LONG
    val limit = remember(actions) { InputTransformation { if (!keepWithinLimit()) actions.refuseTooLong() } }
    val check = { actions.check(id, field.text.toString()) }
    LaunchedEffect(field, actions) { snapshotFlow { field.text.toString() }.drop(1).collect { actions.edited() } }

    Column(Modifier.bringIntoViewRequester(view), Arrangement.spacedBy(8.dp)) {
        WithoutSuggestions {
            OutlinedTextField(
                state = field,
                modifier = modifier.fillMaxWidth().semantics { if (message != null && isError) error(message) },
                textStyle = MaterialTheme.typography.titleLarge.copy(localeList = SpanishLocale),
                labelPosition = TextFieldLabelPosition.Above(),
                label = { Text(stringResource(R.string.gap_quiz_field)) },
                isError = isError,
                inputTransformation = limit,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                    hintLocales = SpanishLocale,
                ),
                onKeyboardAction = { check() },
                lineLimits = TextFieldLineLimits.SingleLine,
                shape = MaterialTheme.shapes.small,
            )
        }
        if (message != null) {
            Text(
                text = message,
                color = if (isError) MaterialTheme.colorScheme.error else LocalPalette.current.help,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
    AccentBar(
        text = field.text.toString(),
        onToggleAccent = { if (!field.toggleAccent(it)) actions.refuseTooLong() },
        onInsert = { if (!field.insert(it)) actions.refuseTooLong() },
    )
    AboveKeyboard(step.problemCount, view) { TypingButtons(onDontKnow = { actions.dontKnow(id) }, onCheck = check) }
}

@Composable
private fun Summary(result: GapQuizStep.Finished, tracked: Set<String>?, actions: GapQuizActions, onFinish: () -> Unit) {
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
    if (result.guideId != null && tracked != null) TrackOffer(result.guideId, result.guideId in tracked, actions)
    SideButton(stringResource(R.string.summary_new_round), actions::newRound)
    SideButton(stringResource(R.string.summary_finish), onFinish)

    LaunchedEffect(Unit) { focus.requestFocus() }
}

/** Offered only to somebody whose guide was not chosen when the summary opened. */
@Composable
private fun TrackOffer(guideId: String, isTracked: Boolean, actions: GapQuizActions) {
    val wasTracked = rememberSaveable { isTracked }
    if (wasTracked) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(if (isTracked) R.string.gap_quiz_tracked else R.string.gap_quiz_track_question),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (!isTracked) SideButton(stringResource(R.string.gap_quiz_track), { actions.setTracked(guideId, true) })
    }
}

private object NoActions : GapQuizActions {
    override fun choose(questionId: String, option: String) = Unit
    override fun setMethod(questionId: String, method: GapMethod) = Unit
    override fun check(questionId: String, typed: String) = Unit
    override fun dontKnow(questionId: String) = Unit
    override fun refuseTooLong() = Unit
    override fun edited() = Unit
    override fun extraRound() = Unit
    override fun useAllTopics() = Unit
    override fun setTracked(guideId: String, isTracked: Boolean) = Unit
    override fun next(questionId: String) = Unit
    override fun listen(text: String) = Unit
    override fun repeatWrong() = Unit
    override fun newRound() = Unit
    override fun openCheatSheet(questionId: String) = Unit
    override fun closeCheatSheet() = Unit
    override fun retry() = Unit
}

private val PreviewQuestion = GapQuestion(
    id = "a", guideId = "zaimki-lo-la-le", es = "El libro es buenísimo, ___ leí en dos días.", answer = "lo",
    distractors = listOf("la", "le", "se"), pl = "Książka jest świetna, przeczytałem ją w dwa dni.",
    whyPl = listOf(TextSpan("El libro", isSpanish = true, isBold = true), TextSpan(" jest męski.")),
)

private fun previewStep(method: GapMethod, answer: GapAnswer?) = GapQuizStep.Question(
    PreviewQuestion, listOf("la", "lo", "se", "le"), 3, 10, method, problem = null, problemCount = 0, answer, slip = null, guideId = null,
)

@Preview(locale = "pl", heightDp = 800)
@Composable
private fun GapQuizPreview() {
    val step = previewStep(GapMethod.CHOICE, GapAnswer("la", GapMethod.CHOICE, isRight = false))
    SpanigationTheme(darkTheme = false) { GapQuizScreen(GapQuizState(step, isDraft = true, canListen = true), NoActions, onBack = {}) }
}

@Preview(locale = "pl", widthDp = 320, heightDp = 1200, fontScale = 2f)
@Composable
private fun GapQuizLargeTextPreview() {
    val step = previewStep(GapMethod.TYPED, answer = null)
    SpanigationTheme(darkTheme = true) { GapQuizScreen(GapQuizState(step), NoActions, onBack = {}) }
}
