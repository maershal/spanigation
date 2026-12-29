package io.github.maershal.spanigation.ui.practice

import android.content.Intent
import android.net.Uri
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import android.text.InputType
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.BuildBlock
import io.github.maershal.spanigation.domain.content.MAX_ANSWER_LENGTH
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.AnswerDiagnosis
import io.github.maershal.spanigation.domain.learning.AnswerDifference
import io.github.maershal.spanigation.domain.learning.DiffSpan
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.VerticalDiff
import io.github.maershal.spanigation.domain.library.ExplainedAnswer
import io.github.maershal.spanigation.domain.library.FormChange
import io.github.maershal.spanigation.domain.library.FormHint
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.domain.speech.SpeechInput
import io.github.maershal.spanigation.domain.speech.SpeechSupport
import io.github.maershal.spanigation.ui.FoldArrow
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.PersonGrid
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.SignalRightAnswer
import io.github.maershal.spanigation.ui.SpanishLocale
import io.github.maershal.spanigation.ui.TenseTile
import io.github.maershal.spanigation.ui.badgeLabel
import io.github.maershal.spanigation.ui.cheatsheet.CheatSheet
import io.github.maershal.spanigation.ui.cheatsheet.CheatSheetButton
import io.github.maershal.spanigation.ui.cheatsheet.CheatTopic
import io.github.maershal.spanigation.ui.fitInOneRow
import io.github.maershal.spanigation.ui.grammar.GuideLinks
import io.github.maershal.spanigation.ui.pronounsLabel
import io.github.maershal.spanigation.ui.rememberRightSignal
import io.github.maershal.spanigation.ui.slotLabel
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.textHeight
import io.github.maershal.spanigation.ui.theme.LocalPalette
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

private const val NO_SUGGESTIONS = InputType.TYPE_CLASS_TEXT or
    InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or
    InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS

/** Above this text scale, pairs of buttons are stacked instead of squeezed. */
internal const val STACKING_SCALE = 1.3f

/** The height between the system bars that a card in mind needs besides the place for what stands below the solution. */
private val CARD_WITHOUT_DETAILS = 608.dp

/** A rule of three lines, or an example with the build of the form above it. */
private val EXPLANATION_HEIGHT = 128.dp
private val EXAMPLE_HEIGHT = 164.dp

/** How much more the options with "Dalej" take than the rating buttons, and every further row of options. */
private val CHOICE_EXTRA = 88.dp
private val OPTION_ROW = 60.dp

/** How much less "Dalej" alone takes than the rating buttons. */
private val NEXT_SAVING = 32.dp

/** "Krok po kroku" with the space above it. */
private val STEPS_HEIGHT = 52.dp

/** Kept for the result of a choice: at least a verdict with one other form, at most what still looks like one card. */
private val MIN_RESULT = 100.dp
private val MAX_RESULT = 320.dp

/** How much of the screen of a choice is lines of text, which grow with the text size set on the phone. */
private val TEXT_LINES = 270.dp

/** The button with a hidden meaning is so much taller than the meaning. */
private val HIDDEN_MEANING_EXTRA = 24.dp

/** The menu of methods in a row of its own, with its gap. */
private val MENU_ROW = 56.dp

private val KEYBOARD_SETTLED = 100.milliseconds

private val OPTION_GAP = 8.dp
private val OPTION_PADDING = 8.dp
private val OPTION_ICON = 24.dp

/** [onAllTenses] opens the table of all tenses of a verb at the given one. The book stays open below it. */
@Composable
fun PracticeScreen(
    state: PracticeState,
    actions: PracticeActions,
    onBack: () -> Unit,
    onAllTenses: (verbId: String, tense: VerbCategory) -> Unit,
    modifier: Modifier = Modifier,
    guides: GuideLinks = GuideLinks(),
    /** Opens a verb at a form from the summary, which stays below it. */
    onOpenForm: (FormSlot) -> Unit = {},
    @StringRes backLabel: Int = R.string.practice_back,
    /** Runs its argument once the user has allowed the microphone, or else reports the refusal. */
    withMicrophone: (onRefused: () -> Unit, onAllowed: () -> Unit) -> Unit = { _, onAllowed -> onAllowed() },
) {
    val step = state.step
    // Consumed by the card that appears once the book is closed.
    val returning = remember { mutableStateOf(false) }
    var showsOptions by rememberSaveable { mutableStateOf(false) }
    val shortcuts = remember { Shortcuts() }
    if (step is PracticeStep.Book) {
        BackHandler { actions.closeBook(step.key) }
        LaunchedEffect(step.key) { returning.value = true }
    }
    // A new question and the book start at the top of the page.
    key((step as? PracticeStep.Card)?.key, (step as? PracticeStep.Book)?.key) {
        val card = step as? PracticeStep.Card
        BoxWithConstraints(modifier) {
            val hasMethodInHeader = hasMethodInHeader(maxWidth)
            val room = roomForDetails(maxHeight, hasMethodInHeader)
            val detailsHeight = detailsHeight(room)
            val result = card?.let { resultPlace(it, state, room, width = minOf(maxWidth, 560.dp) - 32.dp) }
            val hasCorners = hasRoomForCorners(maxWidth)
            // Tight, so that "Sprawdź" stays above the keyboard on an ordinary phone.
            ScreenColumn(
                modifier = Modifier.shortcuts(shortcuts, state, actions),
                spacing = 8.dp,
                fillsHeight = card?.stage?.isRoomy == true,
                below = card?.let { detailsBelow(it, state.canListen, detailsHeight, result, actions) },
            ) {
                if (step !is PracticeStep.Book) {
                    ScreenHeader(stringResource(R.string.practice_title), backLabel, onBack) {
                        if (card != null && hasMethodInHeader) MethodMenu(card, state, isInHeader = true, actions::setMethod)
                        if (card != null) CheatSheetButton { actions.openCheatSheet(card.key) }
                        IconButton({ showsOptions = true }, Modifier.size(48.dp)) {
                            Icon(painterResource(R.drawable.ic_tune), stringResource(R.string.options_open))
                        }
                    }
                }
                when (step) {
                    PracticeStep.Loading, PracticeStep.Closed -> if (state.failed) FailureNotice(actions::retry)
                    is PracticeStep.Card -> Question(
                        step, state, actions, returning, shortcuts, detailsHeight, result, !hasMethodInHeader, hasCorners,
                        withMicrophone, onOptions = { showsOptions = true },
                    )
                    is PracticeStep.Book -> BookContent(step, state.marks, state.canListen, state.failed, actions, onAllTenses, guides)
                    is PracticeStep.Finished -> {
                        SummaryCard(step, actions, onOpenForm)
                        if (state.failed) FailureNotice(actions::retry)
                    }
                }
            }
        }
    }
    val card = step as? PracticeStep.Card
    if (card != null && state.cheatSheet == card.key) {
        CheatSheet(CheatTopic.Tense(card.title.slot.category), countsAsHelp = card.helped, onClose = actions::closeCheatSheet)
    }
    if (showsOptions) OptionsSheet(state, actions, onClose = { showsOptions = false })
}

/** Whether the name of the method fits next to the title without breaking it. Both grow with the text. */
@Composable
private fun hasMethodInHeader(width: Dp): Boolean {
    val fontScale = LocalDensity.current.fontScale
    return fontScale <= STACKING_SCALE && width >= 188.dp + 200.dp * fontScale.coerceAtLeast(1f)
}

/** The height left on the screen for what stands below the solution of a card in mind. Negative on a small screen. */
@Composable
private fun roomForDetails(height: Dp, hasMethodInHeader: Boolean): Dp {
    val bars = WindowInsets.systemBars.asPaddingValues()
    val free = height - bars.calculateTopPadding() - bars.calculateBottomPadding()
    return free - CARD_WITHOUT_DETAILS - if (hasMethodInHeader) 0.dp else MENU_ROW
}

/** What the card really keeps of that [room], or nothing on a screen too small for it. */
@Composable
private fun detailsHeight(room: Dp): Dp = when {
    LocalDensity.current.fontScale > STACKING_SCALE -> 0.dp
    room >= EXAMPLE_HEIGHT -> EXAMPLE_HEIGHT
    room >= EXPLANATION_HEIGHT -> EXPLANATION_HEIGHT
    else -> 0.dp
}

/**
 * The [height] kept on the card for the result, and what of it fits there. The rest stands at the end of the screen.
 * [columns] are those of the options, if there are any.
 */
private data class ResultPlace(
    val height: Dp,
    val columns: Int,
    val hasDiagnosis: Boolean = false,
    val hasSteps: Boolean = false,
    val hasExplanation: Boolean = false,
    val hasExample: Boolean = false,
)

/**
 * For a card that keeps its buttons in place when the result appears; null for any other. The options stand below the
 * card, so nothing taller than the kept place may appear on it. [width] is that of the card.
 */
@Composable
private fun resultPlace(card: PracticeStep.Card, state: PracticeState, room: Dp, width: Dp): ResultPlace? {
    val stage = card.stage
    val checked = stage as? CardStage.Checked
    val options = (stage as? CardStage.Choosing)?.options ?: checked?.choice?.options
    if (options == null && checked?.method != AnswerMethod.SPOKEN) return null
    val columns = options?.let { optionColumns(it, width) } ?: 1
    val fontScale = LocalDensity.current.fontScale
    if (fontScale > STACKING_SCALE) return ResultPlace(0.dp, columns)
    val extra = if (options == null) {
        -NEXT_SAVING
    } else {
        val rows = options.chunked(columns).size
        CHOICE_EXTRA + OPTION_ROW * (rows - 2)
    }
    val hiddenMeaning = if (state.options.hideTranslation) HIDDEN_MEANING_EXTRA else 0.dp
    val left = room - extra - hiddenMeaning - TEXT_LINES * (fontScale - 1f).coerceAtLeast(0f)
    val least = MIN_RESULT * fontScale.coerceAtLeast(1f)
    // An open hint or a notice takes the place of everything but the verdict.
    val hasNotice = card.hint != null || card.fallback != null || card.helped
    val height = if (hasNotice) least else left.coerceIn(least, MAX_RESULT)
    if (checked == null) return ResultPlace(height, columns)

    val panelWidth = width - 56.dp
    val gap = 8.dp
    var used = feedbackHeight(checked.feedback) * fontScale
    if (checked.answers.size > 1) used += 24.dp * fontScale + gap
    val diagnosis = checked.feedback.diagnosis?.let { textHeight(diagnosisText(it).text, LocalTextStyle.current, panelWidth) + 4.dp } ?: 0.dp
    val hasDiagnosis = used + diagnosis <= height
    if (hasDiagnosis) used += diagnosis
    val steps = if (checked.hasSteps) STEPS_HEIGHT else 0.dp
    val hasSteps = hasDiagnosis && used + steps <= height
    if (hasSteps) used += steps
    val explanation = checked.explanation?.let { explanationHeight(it, panelWidth) + gap } ?: 0.dp
    val hasExplanation = used + explanation <= height
    if (hasExplanation) used += explanation
    val hasExample = hasExplanation && used + exampleHeight(card, state.canListen, panelWidth) + gap <= height
    return ResultPlace(height, columns, hasDiagnosis, hasSteps, hasExplanation, hasExample)
}

/** An estimate from above, with the padding of the panel. The name of another form usually takes two lines. */
private fun feedbackHeight(feedback: Feedback): Dp = 44.dp + when (feedback) {
    is Feedback.Right -> 52.dp * listOfNotNull(feedback.typedVariant, feedback.spelling).size + if (feedback.helped) 28.dp else 0.dp
    is Feedback.OtherForm -> 52.dp * feedback.matches.size
    is Feedback.Accent, is Feedback.Wrong -> 28.dp
    Feedback.DontKnow -> 0.dp
}

/** The way from the infinitive to the form, for a mistake in a form that somebody has explained. */
private val CardStage.Checked.hasSteps get() = explanation?.build != null && feedback !is Feedback.Right

@Composable
private fun explanationHeight(explanation: ExplainedAnswer, width: Dp): Dp {
    val change = if (explanation.change == null) 0.dp else 44.dp * LocalDensity.current.fontScale
    return 16.dp + change + (explanation.build?.let { textHeight(it.rulePl, MaterialTheme.typography.bodyMedium, width) } ?: 0.dp)
}

/** Enough for the longest of the examples, so that asking for another one moves nothing. */
@Composable
private fun exampleHeight(card: PracticeStep.Card, canListen: Boolean, width: Dp): Dp {
    val textWidth = if (canListen) width - 48.dp else width
    val sentence = card.examples.maxOfOrNull {
        textHeight(it.es, LocalTextStyle.current, textWidth) + 4.dp + textHeight(it.pl, MaterialTheme.typography.bodyMedium, textWidth)
    } ?: return 0.dp
    return 16.dp + maxOf(sentence, 48.dp) + if (card.examples.size > 1) 56.dp else 0.dp
}

/** What did not fit on the card, for the end of the screen, or null. */
private fun detailsBelow(
    card: PracticeStep.Card,
    canListen: Boolean,
    detailsHeight: Dp,
    result: ResultPlace?,
    actions: PracticeActions,
): (@Composable () -> Unit)? {
    val stage = card.stage
    val explanation = when {
        stage is CardStage.Revealed && detailsHeight == 0.dp -> stage.explanation
        stage is CardStage.Checked && result?.hasExplanation == false -> stage.explanation
        else -> null
    }
    val hasExample = stage is CardStage.Checked && result?.hasExample == false && card.example != null
    val diagnosis = (stage as? CardStage.Checked)?.feedback?.diagnosis?.takeIf { result?.hasDiagnosis == false }
    val onOpenSteps = (stage as? CardStage.Checked)?.takeIf { result?.hasSteps == false }?.let { openSteps(card, it, actions) }
    if (explanation == null && !hasExample && diagnosis == null && onOpenSteps == null) return null
    return {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (diagnosis != null || onOpenSteps != null) CardPanel { FeedbackCause(diagnosis, onOpenSteps) }
            explanation?.let { AnswerExplanation(it) }
            if (hasExample) ExampleBlock(card, canListen, actions)
        }
    }
}

private fun openSteps(card: PracticeStep.Card, stage: CardStage.Checked, actions: PracticeActions): (() -> Unit)? =
    { actions.openBook(card.key) }.takeIf { stage.hasSteps }

/** Recognition of speech is checked on every return, and the microphone never stays on in the background. */
@Composable
fun SpeakingWhileResumed(speech: SpeechInput, onPause: () -> Unit) {
    LifecycleResumeEffect(speech) {
        speech.prepare()
        onPauseOrDispose {
            onPause()
            speech.release()
        }
    }
}

/** Looks for the voice on every return, because it can be installed or removed at any time. Silent in the background. */
@Composable
fun ListeningWhileResumed(speaker: Speaker) {
    LifecycleResumeEffect(speaker) {
        speaker.prepare()
        onPauseOrDispose { speaker.stop() }
    }
}

/** The whole card is a button that shows the solution. */
private val CardStage.isCovered
    get() = this == CardStage.InMind || this == CardStage.AudioOnly || this == CardStage.Speaking

/** The keyboard is closed, so the card may take all the height left. Typing and its result need a compact one. */
private val CardStage.isRoomy
    get() = isCovered || this is CardStage.Revealed || this is CardStage.Choosing ||
        this is CardStage.Checked && method != AnswerMethod.TYPED

/** [returning] says that the book has just been closed; the focus then goes back to its button. */
@Composable
private fun ColumnScope.Question(
    card: PracticeStep.Card,
    state: PracticeState,
    actions: PracticeActions,
    returning: MutableState<Boolean>,
    shortcuts: Shortcuts,
    detailsHeight: Dp,
    result: ResultPlace?,
    hasMethodMenu: Boolean,
    hasCorners: Boolean,
    withMicrophone: (onRefused: () -> Unit, onAllowed: () -> Unit) -> Unit,
    onOptions: () -> Unit,
) {
    val stage = card.stage
    SignalRightAnswer(card.key, (stage as? CardStage.Checked)?.let { it.feedback is Feedback.Right })
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = stringResource(R.string.practice_position, card.key.position + 1, card.marks.size),
                style = MaterialTheme.typography.labelMedium,
            )
            Text(
                text = stringResource(R.string.practice_graded, card.graded),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ProgressBar(card.marks, card.key.position)
        if (hasMethodMenu) MethodMenu(card, state, isInHeader = false, actions::setMethod)
        card.fallback?.let { FallbackNotice(it, onOptions) }
    }

    val questionFocus = remember { FocusRequester() }
    val answerFocus = remember { FocusRequester() }
    val bookFocus = remember { FocusRequester() }
    val fieldView = remember { BringIntoViewRequester() }
    val hidesMeaning = state.options.hideTranslation
    val showMeaning = { actions.showMeaning(card.key) }
    if (stage == CardStage.AudioOnly) {
        AudioHeading(card, state, actions, questionFocus)
    } else {
        VerbHeading(
            verb = card.title.verb,
            keepsPlaceOfButton = hidesMeaning,
            onShowMeaning = showMeaning.takeIf { hidesMeaning && !stage.isAnswered && state.meaningShown != card.key },
            modifier = Modifier
                .focusRequester(questionFocus)
                .focusable()
                .padding(vertical = if (stage.isRoomy) 8.dp else 0.dp),
        )
    }
    val reveal = { actions.reveal(card.key) }
    val (_, tense, person) = card.title.slot
    CardWithBadge(
        badge = spanish(badgeLabel(tense)),
        onClick = reveal.takeIf { stage.isCovered },
        modifier = if (stage.isRoomy) Modifier.weight(1f) else Modifier,
        arrangement = if (stage.isRoomy) Arrangement.SpaceEvenly else Arrangement.spacedBy(8.dp),
        leading = tenseCorner(tense.takeIf { hasCorners }),
        trailing = if (hasCorners && person != Person.NONE) { { PersonGrid(person, tense) } } else null,
    ) {
        if (card.pronoun != null) {
            Text(spanish(card.pronoun), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        }
        when (stage) {
            CardStage.InMind, CardStage.AudioOnly, CardStage.Speaking -> {
                AnswerLine { Gap() }
                AnswerDetails(detailsHeight) { RevealPrompt() }
            }
            is CardStage.Choosing -> {
                AnswerLine { Gap() }
                AnswerDetails(result?.height ?: 0.dp) {}
            }
            is CardStage.Typing -> CardPanel {
                val field = Modifier.focusRequester(answerFocus).onFocusChanged { shortcuts.isFieldFocused = it.isFocused }
                AnswerField(
                    question = card.key,
                    field = stage.field,
                    problem = state.problem,
                    problemCount = state.problemCount,
                    pronoun = card.pronoun,
                    isPronominal = card.title.verb.pronominal == true,
                    actions = actions,
                    view = fieldView,
                    modifier = field,
                    tenseLabel = badgeLabel(tense),
                )
            }
            is CardStage.Revealed -> {
                AnswerLine { Solution(stage.answers, Modifier.focusRequester(answerFocus)) }
                AnswerDetails(detailsHeight) {
                    if (detailsHeight > 0.dp || card.example != null) {
                        OtherVariants(stage.answers)
                    } else {
                        // Keeps the place of the prompt, so that the card does not change its height.
                        Box(contentAlignment = Alignment.Center) {
                            RevealPrompt(Modifier.alpha(0f).clearAndSetSemantics {})
                            OtherVariants(stage.answers)
                        }
                    }
                    val explanation = stage.explanation.takeIf { detailsHeight > 0.dp }
                    if (card.example != null) {
                        // The rule itself is then left to the book.
                        ExampleBlock(card, state.canListen, actions, explanation?.change.takeIf { detailsHeight >= EXAMPLE_HEIGHT })
                    } else if (explanation != null) {
                        AnswerExplanation(explanation)
                    }
                }
            }
            is CardStage.Checked -> if (result == null) {
                Solution(stage.answers, Modifier.focusRequester(answerFocus))
                OtherVariants(stage.answers)
                CardPanel { FeedbackText(stage.feedback, isTyped = true, onOpenSteps = openSteps(card, stage, actions)) }
                stage.explanation?.let { AnswerExplanation(it) }
                ExampleBlock(card, state.canListen, actions)
            } else {
                AnswerLine { Solution(stage.answers, Modifier.focusRequester(answerFocus)) }
                AnswerDetails(result.height) {
                    OtherVariants(stage.answers)
                    CardPanel {
                        FeedbackText(
                            feedback = stage.feedback,
                            isTyped = false,
                            onOpenSteps = openSteps(card, stage, actions).takeIf { result.hasSteps },
                            hasDiagnosis = result.hasDiagnosis,
                        )
                    }
                    if (result.hasExplanation) stage.explanation?.let { AnswerExplanation(it) }
                    if (result.hasExample) ExampleBlock(card, state.canListen, actions)
                }
            }
        }
    }
    when (stage) {
        // The rating buttons will need this place, so nothing moves when they appear.
        CardStage.InMind, CardStage.AudioOnly -> Box {
            SelfAssessment(Modifier.reserved(), enabled = false, onRate = {})
            Hint(stringResource(R.string.practice_reveal_hint), Modifier.fillMaxWidth())
        }
        CardStage.Speaking -> Box {
            SelfAssessment(Modifier.reserved(), enabled = false, onRate = {})
            Microphone(state.speech, onConfirmSpoken = { actions.confirmSpoken(card.key) }, onSpeak = {
                // Only turning it on needs the permission.
                if (state.speech.isListening) {
                    actions.speak(card.key)
                } else {
                    withMicrophone({ actions.refuseMicrophone(card.key) }, { actions.speak(card.key) })
                }
            })
        }
        is CardStage.Choosing -> {
            Options(stage.options, result?.columns ?: 1, onChoose = { actions.choose(card.key, it) })
            // Keeps the place of "Dalej".
            MainButton("", onClick = {}, Modifier.focusProperties { canFocus = false }.reserved())
        }
        is CardStage.Typing -> {
            AccentBar(stage.field.text.toString(), actions::toggleAccent, actions::insert)
            AboveKeyboard(state.problemCount, fieldView) {
                TypingButtons(onDontKnow = { actions.dontKnow(card.key) }, onCheck = { actions.check(card.key) })
            }
        }
        is CardStage.Revealed -> SelfAssessment(onRate = { actions.rate(card.key, it) })
        is CardStage.Checked -> {
            stage.choice?.let { Options(it.options, result?.columns ?: 1, OptionsResult(right = stage.answers.first(), picked = it.picked)) }
            val isLast = card.key.position == card.marks.lastIndex
            MainButton(
                text = stringResource(if (isLast) R.string.practice_to_summary else R.string.practice_next),
                onClick = { actions.next(card.key) },
            )
        }
    }
    card.hint?.let { HintPanel(it, isAnswered = stage.isAnswered) }
    HintAndUndo(card, actions)
    if (state.failed) {
        FailureNotice(actions::retry)
    } else if (state.unsavedDraft == card.key) {
        FailureNotice({ actions.retryDraft(card.key) }, R.string.practice_draft_failed)
    }
    if (card.helped) {
        Text(
            text = stringResource(R.string.practice_helped),
            color = LocalPalette.current.help,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    SideBySide { itemModifier ->
        SideButton(
            text = stringResource(R.string.practice_book),
            onClick = { actions.openBook(card.key) },
            // Buttons normally take no focus on a touch screen.
            modifier = itemModifier.focusRequester(bookFocus).focusProperties { canFocus = true },
            icon = R.drawable.ic_book,
        )
        // An audio card has a button of its own, which does not name the word.
        if (state.canListen && stage != CardStage.AudioOnly) {
            SideButton(
                text = stringResource(R.string.listen),
                onClick = { actions.listen(card.spoken) },
                modifier = itemModifier,
                name = spanishInPolish(R.string.listen_to, card.spoken),
                icon = R.drawable.ic_volume,
            )
        }
    }
    val variety = card.variety
    val caption = when {
        card.correctionsOnly -> AnnotatedString(stringResource(R.string.practice_corrections))
        card.isSniper -> AnnotatedString(stringResource(R.string.practice_sniper))
        variety is Variety.OnePerson -> spanishInPolish(R.string.practice_one_person, pronounsLabel(variety.pronouns))
        variety == Variety.Mixed -> AnnotatedString(stringResource(R.string.practice_mixed))
        else -> null
    }
    if (caption != null) Hint(text = caption, modifier = Modifier.fillMaxWidth())

    val accessibility = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    LaunchedEffect(card.key, stage::class) {
        if (returning.value) {
            returning.value = false
            if (!shortcuts.hasClosedBook) {
                bookFocus.requestFocus()
                return@LaunchedEffect
            }
            shortcuts.hasClosedBook = false
        }
        // A screen reader has to read the new question first. Everyone else can start typing at once.
        val readQuestion = stage.isCovered || stage is CardStage.Choosing ||
            stage is CardStage.Typing && accessibility?.isTouchExplorationEnabled == true
        (if (readQuestion) questionFocus else answerFocus).requestFocus()
    }
}

/** Decorative: the same facts are given as text above it. Never shows which answers were right. */
@Composable
internal fun ProgressBar(marks: List<Mark>, position: Int) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(4.dp)
    Row(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
        // The segments of a long round would otherwise be narrower than the gaps.
        horizontalArrangement = Arrangement.spacedBy(if (marks.size > 15) 2.dp else 4.dp),
    ) {
        marks.forEachIndexed { index, mark ->
            val fill = when {
                mark == Mark.GRADED -> colors.primary
                index == position -> Color.Transparent
                else -> colors.outline.copy(alpha = if (mark == Mark.SKIPPED) 0.1f else 0.3f)
            }
            Box(
                Modifier
                    .weight(1f)
                    .height(10.dp)
                    .background(fill, shape)
                    .then(if (index == position) Modifier.border(2.dp, colors.primary, shape) else Modifier),
            )
        }
    }
}

internal val AnswerMethod.label: Int
    get() = when (this) {
        AnswerMethod.IN_MIND -> R.string.practice_in_mind
        AnswerMethod.TYPED -> R.string.practice_typed
        AnswerMethod.MULTIPLE_CHOICE -> R.string.practice_choose
        AnswerMethod.AUDIO_ONLY -> R.string.practice_audio
        AnswerMethod.SPOKEN -> R.string.practice_spoken
    }

/**
 * The way of answering, as one button with a list of all that work on this phone. In the header it is only as wide as
 * its name. After answering it is switched off, because the grade already belongs to one of them.
 */
@Composable
private fun MethodMenu(card: PracticeStep.Card, state: PracticeState, isInHeader: Boolean, onSelect: (AnswerMethod) -> Unit) {
    val stage = card.stage
    val selected = card.method
    val enabled = !stage.isAnswered
    val methods = AnswerMethod.entries.filter {
        when (it) {
            AnswerMethod.AUDIO_ONLY -> state.canListen || stage == CardStage.AudioOnly
            AnswerMethod.SPOKEN -> state.speech.support == SpeechSupport.READY || stage == CardStage.Speaking
            else -> true
        }
    }
    var isOpen by remember { mutableStateOf(false) }
    LaunchedEffect(enabled) { if (!enabled) isOpen = false }
    val shape = MaterialTheme.shapes.small
    val look = if (isInHeader) {
        Modifier.clip(shape).background(MaterialTheme.colorScheme.surface)
    } else {
        Modifier.fillMaxWidth().clip(shape).border(1.dp, MaterialTheme.colorScheme.outline, shape)
    }
    Box(Modifier.alpha(if (enabled) 1f else 0.5f)) {
        Row(
            modifier = look
                .heightIn(min = 48.dp)
                .clickable(enabled, stringResource(R.string.practice_change_method), Role.DropdownList) { isOpen = true }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // A chosen method that is not offered now is replaced by a card asked in mind.
            val shown = if (selected in methods) selected else AnswerMethod.IN_MIND
            Text(
                text = stringResource(shown.label),
                modifier = if (isInHeader) Modifier else Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
            )
            FoldArrow(isOpen, atEnd = true)
        }
        DropdownMenu(isOpen, onDismissRequest = { isOpen = false }) {
            for (method in methods) {
                val isSelected = method == selected
                DropdownMenuItem(
                    text = { Text(stringResource(method.label)) },
                    onClick = {
                        isOpen = false
                        if (!isSelected) onSelect(method)
                    },
                    modifier = Modifier.semantics { this.selected = isSelected },
                    // The empty place keeps all names in one line.
                    leadingIcon = {
                        if (isSelected) {
                            Icon(painterResource(R.drawable.ic_check), contentDescription = null)
                        } else {
                            Spacer(Modifier.size(24.dp))
                        }
                    },
                )
            }
        }
    }
}

/** Says why the card is asked in another way than the user has chosen. */
@Composable
private fun FallbackNotice(fallback: Fallback, onOptions: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val text = when (fallback) {
            Fallback.NO_VOICE -> R.string.fallback_no_voice
            Fallback.NO_SPEECH -> R.string.fallback_no_speech
            Fallback.NO_OPTIONS -> R.string.fallback_no_options
        }
        Hint(stringResource(text), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        // The options hold the whole instruction, which is too long to be read with every card.
        if (fallback == Fallback.NO_VOICE) QuietButton(R.string.fallback_install_voice, onOptions)
        if (fallback == Fallback.NO_SPEECH) QuietButton(R.string.fallback_check_speech, onOptions)
    }
}

/** One of several choices next to each other. The group around it needs [selectableGroup]. */
@Composable
internal fun ChoiceButton(
    label: AnnotatedString,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    padding: Dp = 12.dp,
) {
    val shape = MaterialTheme.shapes.small
    val background = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .selectable(isSelected, enabled, Role.RadioButton) { if (!isSelected) onSelect() }
            .padding(horizontal = padding, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isSelected) {
            Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.padding(end = 4.dp).size(16.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** Two equal elements in a row, or one under another when the text is enlarged. */
@Composable
internal fun SideBySide(content: @Composable (itemModifier: Modifier) -> Unit) {
    if (LocalDensity.current.fontScale > STACKING_SCALE) {
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { content(Modifier.fillMaxWidth()) }
    } else {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { content(Modifier.weight(1f)) }
    }
}

/**
 * With [onShowMeaning] a button stands in place of the meaning. [keepsPlaceOfButton] gives both the same height, so that
 * the card below does not move when one replaces the other.
 */
@Composable
internal fun VerbHeading(
    verb: Verb,
    modifier: Modifier = Modifier,
    keepsPlaceOfButton: Boolean = false,
    onShowMeaning: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(if (keepsPlaceOfButton) Modifier.heightIn(min = 48.dp) else Modifier, contentAlignment = Alignment.Center) {
            if (onShowMeaning == null) {
                Text(verb.pl, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            } else {
                QuietButton(R.string.practice_show_meaning, onShowMeaning)
            }
        }
        Lemma(verb.lemma)
    }
}

/** Always one line: a long infinitive gets smaller, because a broken one would be hard to read. */
@Composable
private fun Lemma(lemma: String) {
    val style = MaterialTheme.typography.headlineLarge
    Text(
        text = spanish(lemma),
        autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = style.fontSize, stepSize = 1.sp),
        style = style,
        textAlign = TextAlign.Center,
        maxLines = 1,
    )
}

/** The question of an audio card. Neither the infinitive nor its meaning is on the screen until asked for. */
@Composable
private fun AudioHeading(
    card: PracticeStep.Card,
    state: PracticeState,
    actions: PracticeActions,
    focus: FocusRequester,
) {
    val verb = card.title.verb
    val showsInfinitive = state.infinitiveShown == card.key
    val showsMeaning = state.meaningShown == card.key
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = stringResource(if (state.canListen) R.string.practice_audio_prompt else R.string.practice_audio_searching),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.focusRequester(focus).focusable(),
        )
        if (state.canListen) {
            SideButton(
                text = stringResource(R.string.listen_again),
                onClick = { actions.listen(card.spoken) },
                modifier = Modifier.padding(vertical = 8.dp),
                icon = R.drawable.ic_volume,
            )
        }
        if (showsMeaning) Text(verb.pl, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (showsInfinitive) {
            Lemma(verb.lemma)
        }
        FlowRow(horizontalArrangement = Arrangement.Center) {
            if (!showsInfinitive) QuietButton(R.string.practice_show_infinitive, { actions.showInfinitive(card.key) })
            if (!showsMeaning) QuietButton(R.string.practice_show_meaning, { actions.showMeaning(card.key) })
        }
    }
}

internal data class OptionsResult(val right: String, val picked: String)

/**
 * With a [result] the options stay in their places and only show which was right and which was picked.
 */
@Composable
internal fun Options(options: List<String>, columns: Int, result: OptionsResult? = null, onChoose: (String) -> Unit = {}) {
    val style = MaterialTheme.typography.titleMedium
    Column(verticalArrangement = Arrangement.spacedBy(OPTION_GAP)) {
        for (row in options.chunked(columns)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(OPTION_GAP)) {
                for (option in row) Option(option, style, result, { onChoose(option) }, Modifier.weight(1f))
                // Three options leave one place empty.
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Two when every option fits in one line there. */
@Composable
internal fun optionColumns(options: List<String>, width: Dp): Int {
    val style = MaterialTheme.typography.titleMedium
    val half = (width - OPTION_GAP) / 2
    val fitsInHalf = options.all { fitInOneRow(listOf(it), style, half, gap = 0.dp, padding = OPTION_PADDING + OPTION_ICON) }
    return if (fitsInHalf) 2 else 1
}

/** The result is told by an icon and by words for a screen reader, not only by a colour. */
@Composable
private fun Option(text: String, style: TextStyle, result: OptionsResult?, onChoose: () -> Unit, modifier: Modifier) {
    val palette = LocalPalette.current
    val shape = MaterialTheme.shapes.small
    val isRight = text == result?.right
    val isPicked = text == result?.picked
    val color = when {
        isRight -> palette.success
        isPicked -> palette.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    val state = when {
        isRight && isPicked -> stringResource(R.string.option_picked_right)
        isRight -> stringResource(R.string.option_right)
        isPicked -> stringResource(R.string.option_picked_wrong)
        else -> null
    }
    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(shape)
            .border(if (state == null) 1.dp else 2.dp, if (state == null) MaterialTheme.colorScheme.outline else color, shape)
            .then(
                if (result == null) {
                    Modifier.clickable(role = Role.Button, onClick = onChoose)
                } else {
                    Modifier.semantics(mergeDescendants = true) { if (state != null) stateDescription = state }
                },
            )
            .padding(horizontal = OPTION_PADDING, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (state != null) {
            Icon(
                painter = painterResource(if (isRight) R.drawable.ic_check else R.drawable.ic_clear),
                contentDescription = null,
                modifier = Modifier.align(Alignment.CenterStart).size(20.dp),
                tint = color,
            )
        }
        // The place of the icon is kept on both sides, so that the text does not move.
        Text(spanish(text), Modifier.padding(horizontal = OPTION_ICON), color, style = style, textAlign = TextAlign.Center)
    }
}

/**
 * A card with a [badge], usually the name of the tense, lying across its top edge, however many lines the name takes.
 * With [onClick] the whole card, badge included, is one button. [arrangement] shares out the height it is given.
 * [leading] and [trailing] lie in the upper corners and take no height, so the first line of [content] has to leave them
 * room, see [hasRoomForCorners].
 */
@Composable
internal fun CardWithBadge(
    badge: AnnotatedString,
    onClick: (() -> Unit)?,
    modifier: Modifier,
    arrangement: Arrangement.Vertical,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalPalette.current
    val touches = remember { MutableInteractionSource() }
    Layout(
        // The reaction to a touch is drawn by the background, which has the shape of the card.
        modifier = if (onClick == null) {
            modifier
        } else {
            modifier.clickable(touches, indication = null, role = Role.Button, onClick = onClick)
        },
        content = {
            Box(
                Modifier
                    .clip(MaterialTheme.shapes.large)
                    .background(palette.hero)
                    .indication(touches, LocalIndication.current),
            )
            Text(
                text = badge,
                style = MaterialTheme.typography.labelLarge,
                color = palette.hero,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .border(2.dp, palette.hero, MaterialTheme.shapes.small)
                    .background(palette.onHero, MaterialTheme.shapes.small)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
            CompositionLocalProvider(LocalContentColor provides palette.onHero) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = arrangement,
                    content = content,
                )
            }
            if (leading != null || trailing != null) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(), Arrangement.SpaceBetween) {
                    Box { leading?.invoke() }
                    Box { trailing?.invoke() }
                }
            }
        },
    ) { parts, constraints ->
        val (background, label, body) = parts
        val width = constraints.maxWidth
        val badgePart = label.measure(Constraints(maxWidth = width))
        val bodyHeight = (constraints.minHeight - badgePart.height).coerceAtLeast(0)
        val bodyPart = body.measure(Constraints(minWidth = width, maxWidth = width, minHeight = bodyHeight))
        val cornersPart = parts.getOrNull(3)?.measure(Constraints.fixedWidth(width))
        val top = badgePart.height / 2
        val height = badgePart.height + bodyPart.height
        val backgroundPart = background.measure(Constraints.fixed(width, height - top))
        layout(width, height) {
            backgroundPart.place(0, top)
            badgePart.place((width - badgePart.width) / 2, 0)
            bodyPart.place(0, badgePart.height)
            cornersPart?.place(0, badgePart.height)
        }
    }
}

/** The sign of the tense in the corner of a card. */
internal val CORNER_TILE = 40.dp

/** On a narrow screen [width] or with enlarged text, a sign in the corner would cover the first line of the card. */
@Composable
internal fun hasRoomForCorners(width: Dp): Boolean = width >= 360.dp && LocalDensity.current.fontScale <= STACKING_SCALE

/** The sign of [tense] for the corner of a card, or nothing without it. */
internal fun tenseCorner(tense: VerbCategory?): (@Composable () -> Unit)? =
    if (tense == null) null else { { TenseTile(tense, CORNER_TILE, LocalPalette.current.heroDeep) } }

/** A part of the card with ordinary colours, for fields and for results that need colours of their own. */
@Composable
internal fun CardPanel(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.small, MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

/**
 * What stands below the solution. It takes at least [height], already under the question, so that neither the question
 * nor the rating buttons move when the solution appears.
 */
@Composable
private fun AnswerDetails(height: Dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().heightIn(min = height),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        content = content,
    )
}

/** How the solution is built, so that the book is needed only for more than that. */
@Composable
private fun AnswerExplanation(answer: ExplainedAnswer) = CardPanel {
    answer.change?.let { Equation(it) }
    answer.build?.let { Text(it.rulePl, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium) }
}

/** The gap and the solution take the same height, unless the solution needs more than one line. */
@Composable
private fun AnswerLine(content: @Composable () -> Unit) {
    val line = with(LocalDensity.current) { MaterialTheme.typography.headlineMedium.lineHeight.toDp() }
    Box(Modifier.padding(vertical = 8.dp).heightIn(min = maxOf(48.dp, line)), contentAlignment = Alignment.Center) { content() }
}

@Composable
internal fun RevealPrompt(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.practice_reveal),
        modifier = modifier,
        style = MaterialTheme.typography.labelLarge,
        textAlign = TextAlign.Center,
    )
}

/** Always of the same width, so it says nothing about the solution. */
@Composable
private fun Gap() {
    Box(Modifier.height(48.dp).width(160.dp), contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.padding(bottom = 8.dp).fillMaxWidth().height(2.dp).background(LocalContentColor.current))
    }
}

@Composable
internal fun Solution(answers: List<String>, modifier: Modifier = Modifier) {
    Text(
        text = spanish(answers.first()),
        style = MaterialTheme.typography.headlineMedium,
        color = LocalPalette.current.accent,
        textAlign = TextAlign.Center,
        textDecoration = TextDecoration.Underline,
        modifier = modifier.focusable(),
    )
}

@Composable
internal fun OtherVariants(answers: List<String>) {
    if (answers.size > 1) {
        SpanishInPolish(R.string.practice_also_correct, answers.drop(1).joinToString(", "))
    }
}

/** Stands at the end of the card, so that it moves neither the answer nor the verdict. */
@Composable
private fun ExampleBlock(card: PracticeStep.Card, canListen: Boolean, actions: PracticeActions, change: FormChange? = null) {
    val example = card.example ?: return
    CardPanel {
        change?.let { Equation(it) }
        ExampleSentence(example, if (canListen) actions::listen else null, isBrief = true)
        if (card.examples.size > 1) QuietButton(R.string.example_next, { actions.nextExample(card.key) })
    }
}

@Composable
internal fun SelfAssessment(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @StringRes question: Int = R.string.practice_judge,
    onRate: (knewIt: Boolean) -> Unit,
) {
    val palette = LocalPalette.current
    val signal = rememberRightSignal()
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        Text(stringResource(question), Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        SideBySide { itemModifier ->
            RateButton(R.drawable.ic_repeat, stringResource(R.string.practice_again), palette.error, enabled, itemModifier) { onRate(false) }
            RateButton(R.drawable.ic_check, stringResource(R.string.practice_knew), palette.success, enabled, itemModifier) {
                signal()
                onRate(true)
            }
        }
    }
}

/**
 * Stands where the rating buttons will be. [onSpeak] turns the microphone on and ends the answer. [onConfirmSpoken] is
 * offered only after an answer that the phone has not recognised.
 */
@Composable
private fun Microphone(speech: SpeechState, onSpeak: () -> Unit, onConfirmSpoken: (() -> Unit)? = null) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val heard = speech.heard
        val status = when {
            speech.isListening -> AnnotatedString(stringResource(R.string.speech_listening))
            speech.support == SpeechSupport.CHECKING -> AnnotatedString(stringResource(R.string.speech_checking))
            speech.problem == SpeechProblem.NOT_HEARD && heard != null -> spanishInPolish(R.string.speech_not_heard, heard)
            speech.problem == SpeechProblem.SILENCE -> AnnotatedString(stringResource(R.string.speech_silence))
            speech.problem == SpeechProblem.NO_PERMISSION -> AnnotatedString(stringResource(R.string.speech_no_permission))
            speech.problem != null -> AnnotatedString(stringResource(R.string.speech_failed))
            else -> AnnotatedString(stringResource(R.string.speech_hint))
        }
        Hint(status, Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite })
        if (speech.support == SpeechSupport.READY) {
            val label = if (speech.isListening) R.string.speech_stop else R.string.speech_start
            SideButton(stringResource(label), onSpeak, icon = R.drawable.ic_mic)
        }
        if (speech.problem == SpeechProblem.NOT_HEARD && heard != null && !speech.isListening && onConfirmSpoken != null) {
            QuietButton(R.string.speech_said_it_right, onConfirmSpoken)
        }
        if (speech.problem == SpeechProblem.NO_PERMISSION) {
            val context = LocalContext.current
            QuietButton(R.string.speech_open_settings, {
                val details = Intent(ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                context.startActivity(details)
            })
        }
    }
}

/** For things that are at hand but should not draw attention away from the question. */
@Composable
internal fun QuietButton(text: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick, modifier.heightIn(min = 48.dp)) { Text(stringResource(text), textAlign = TextAlign.Center) }
}

@Composable
internal fun UndoButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    QuietButton(R.string.practice_undo, onClick, modifier)

/** The place of the buttons stays empty once the solution is visible, so that nothing around it moves. */
@Composable
private fun HintAndUndo(card: PracticeStep.Card, actions: PracticeActions) {
    val stage = card.stage
    val isTypedResult = stage is CardStage.Checked && stage.method == AnswerMethod.TYPED
    val hasPlaceForHint = !isTypedResult && card.hint?.opening == null
    val undoable = card.undoable
    // The choice can be taken back once it is made, also on the first card.
    val keepsPlaceForUndo = undoable == null && (stage is CardStage.Choosing || stage is CardStage.Checked && !isTypedResult)
    if (!hasPlaceForHint && undoable == null && !keepsPlaceForUndo) return
    SideBySide { itemModifier ->
        if (hasPlaceForHint) {
            val visibility = if (stage.isAnswered) Modifier.focusProperties { canFocus = false }.reserved() else Modifier
            QuietButton(R.string.practice_hint, { actions.hint(card.key) }, itemModifier.then(visibility))
        }
        if (undoable != null) {
            UndoButton({ actions.undo(undoable) }, itemModifier)
        } else if (keepsPlaceForUndo) {
            UndoButton({}, itemModifier.focusProperties { canFocus = false }.reserved())
        }
    }
}

@Composable
private fun HintPanel(hint: FormHint, isAnswered: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val kind = hint.kind
        if (kind == null) Text(stringResource(R.string.hint_no_build), textAlign = TextAlign.Center) else ChangeBadge(kind)
        hint.infinitiveEnding?.let { SpanishInPolish(R.string.hint_group, "-$it") }
        val opening = hint.opening
        if (opening == null) {
            Hint(stringResource(R.string.hint_next_is_help), if (isAnswered) Modifier.reserved() else Modifier)
        } else {
            SpanishInPolish(if (opening.isLastWord) R.string.hint_last_word_starts else R.string.hint_starts, opening.mask)
            opening.way?.let { Equation(it, description = inWords(it)) }
        }
    }
}

/** E.g. *cons, e zmienia się, gu, odpada ir, dochodzi nowa część*. */
@Composable
private fun inWords(way: FormChange): AnnotatedString {
    val parts = way.parts.map { part ->
        when (part) {
            is BuildBlock.Keep -> spanish(part.text)
            is BuildBlock.Remove -> spanishInPolish(R.string.hint_part_removed, part.text)
            is BuildBlock.Add -> AnnotatedString(stringResource(R.string.hint_part_added))
            is BuildBlock.Replace -> spanishInPolish(R.string.hint_part_replaced, part.from)
        }
    }
    return buildAnnotatedString {
        parts.forEachIndexed { index, part ->
            if (index > 0) append(", ")
            append(part)
        }
    }
}

/** Takes the place of the element without drawing it, reacting to touch or telling a screen reader about it. */
internal fun Modifier.reserved() = clearAndSetSemantics {}.layout { measurable, constraints ->
    val size = measurable.measure(constraints)
    layout(size.width, size.height) {}
}

@Composable
private fun RateButton(
    @DrawableRes icon: Int,
    label: String,
    color: Color,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 56.dp),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(2.dp, color),
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.padding(end = 8.dp).size(20.dp), tint = color)
        Text(label, color = color)
    }
}

@Composable
internal fun AnswerField(
    question: OccurrenceKey,
    field: TextFieldState,
    problem: TypingProblem?,
    problemCount: Int,
    /** Named as the word that does not belong to the answer. */
    pronoun: String?,
    isPronominal: Boolean,
    actions: TypingActions,
    /** Asked by [AboveKeyboard] to show the field together with the notice about it. */
    view: BringIntoViewRequester,
    modifier: Modifier = Modifier,
    /** Repeats the badge of the card, which the keyboard may push off the screen. Null where the tense must not be told. */
    tenseLabel: String? = null,
) {
    val message = when (problem) {
        null -> null
        TypingProblem.BLANK -> stringResource(R.string.practice_blank)
        TypingProblem.TOO_LONG -> stringResource(R.string.practice_too_long, MAX_ANSWER_LENGTH)
        TypingProblem.ACCENT -> stringResource(R.string.practice_accent_retry)
    }
    // Nearly right is not an error, and the field must not be announced as one.
    val isError = message != null && problem != TypingProblem.ACCENT
    // Covers the keyboard and pasting; [AccentBar] follows the same limit in the view model.
    val limit = remember(actions) { InputTransformation { if (!keepWithinLimit()) actions.refuseTooLong() } }
    Column(Modifier.bringIntoViewRequester(view), Arrangement.spacedBy(8.dp)) {
        if (tenseLabel != null) {
            Text(
                text = spanishInPolish(R.string.practice_field_tense, tenseLabel),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        WithoutSuggestions {
            OutlinedTextField(
                state = field,
                modifier = modifier
                    .fillMaxWidth()
                    .semantics { if (message != null && isError) error(message) },
                textStyle = MaterialTheme.typography.titleLarge.copy(localeList = SpanishLocale),
                labelPosition = TextFieldLabelPosition.Above(),
                label = {
                    if (pronoun == null) {
                        Text(stringResource(R.string.practice_field))
                    } else {
                        SpanishInPolish(R.string.practice_field_without, pronoun)
                    }
                },
                isError = isError,
                inputTransformation = limit,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                    hintLocales = SpanishLocale,
                ),
                onKeyboardAction = { actions.check(question) },
                lineLimits = TextFieldLineLimits.SingleLine,
                shape = MaterialTheme.shapes.small,
            )
        }
        if (message != null) {
            val notice = remember { BringIntoViewRequester() }
            val fontScale = LocalDensity.current.fontScale
            Text(
                text = message,
                color = if (isError) MaterialTheme.colorScheme.error else LocalPalette.current.help,
                modifier = Modifier
                    .align(Alignment.Start)
                    .bringIntoViewRequester(notice)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
            // With ordinary text [AboveKeyboard] shows this together with "Sprawdź".
            LaunchedEffect(problemCount) { if (fontScale > STACKING_SCALE) notice.bringIntoView() }
        }
    }
    if (isPronominal) {
        SpanishInPolish(R.string.practice_keep_reflexive, "me, te, se, nos, os")
    }
}

/**
 * Asks the keyboard not to suggest words, because *comí* offered for "comi" gives the accent away.
 * Compose can only turn autocorrection off, and Gboard ignores the plain "no suggestions" flag. It does respect
 * the type meant for a password shown openly, which changes neither the look of the field nor what is stored.
 * Another keyboard may still ignore both.
 */
@Composable
internal fun WithoutSuggestions(content: @Composable () -> Unit) {
    InterceptPlatformTextInput(
        interceptor = { request, next ->
            next.startInputMethod { info ->
                request.createInputConnection(info).also {
                    info.inputType = NO_SUGGESTIONS
                }
            }
        },
        content = content,
    )
}

/**
 * Scrolls [content] into view once the keyboard has opened, because a keyboard without suggestions has a row of
 * digits and is taller. A notice about a problem pushes it down, so every new [problemCount] scrolls again. With enlarged text
 * the screen may be too small for both, and then the [field] matters more, so it has the last word.
 */
@Composable
internal fun AboveKeyboard(problemCount: Int, field: BringIntoViewRequester, content: @Composable () -> Unit) {
    val view = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    val keyboardHeight = WindowInsets.ime.getBottom(density)
    Box(Modifier.bringIntoViewRequester(view)) { content() }
    LaunchedEffect(keyboardHeight, problemCount) {
        if (keyboardHeight > 0) {
            // Every step of the opening animation starts this again, so only the last one gets through.
            delay(KEYBOARD_SETTLED)
            view.bringIntoView()
            if (density.fontScale > STACKING_SCALE) field.bringIntoView()
        }
    }
}

/**
 * What was picked is marked among the options, so only a typed answer is repeated here. [onOpenSteps] leads to the
 * build of the form. Without [hasDiagnosis] the caller shows the cause of the mistake somewhere else.
 */
@Composable
internal fun FeedbackText(
    feedback: Feedback,
    isTyped: Boolean,
    onOpenSteps: (() -> Unit)? = null,
    hasDiagnosis: Boolean = true,
) {
    val palette = LocalPalette.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when (feedback) {
            is Feedback.Right -> {
                if (feedback.helped) {
                    Verdict(R.string.result_helped, palette.help)
                } else {
                    Verdict(R.string.result_right, palette.success)
                }
                feedback.typedVariant?.let { SpanishInPolish(R.string.result_typed, it) }
                feedback.spelling?.let { SpanishInPolish(R.string.result_accent_reminder, it) }
            }
            is Feedback.Accent -> {
                Verdict(R.string.result_accent, palette.error)
                VerticalDiffBlock(feedback.typed, feedback.expected.takeIf { isTyped }) {
                    Text(spanish("${feedback.typed} → ${feedback.expected}"), textAlign = TextAlign.Center)
                }
            }
            is Feedback.OtherForm -> {
                Verdict(R.string.result_other_form, palette.error)
                VerticalDiffBlock(feedback.typed, feedback.expected) {
                    if (isTyped) SpanishInPolish(R.string.result_typed, feedback.typed)
                }
                for (slot in feedback.matches) SpanishInPolish(R.string.result_matched, feedback.typed, slotLabel(slot))
            }
            is Feedback.Wrong -> {
                Verdict(R.string.result_wrong, palette.error)
                VerticalDiffBlock(feedback.typed, feedback.expected) {
                    if (isTyped) SpanishInPolish(R.string.result_typed, feedback.typed)
                }
                if (feedback.diagnosis == null) feedback.difference?.let { DifferenceText(it) }
            }
            Feedback.DontKnow -> Verdict(R.string.result_wrong, palette.error)
        }
        FeedbackCause(feedback.diagnosis.takeIf { hasDiagnosis }, onOpenSteps.takeIf { feedback !is Feedback.Right })
    }
}

/** Why the answer was wrong, and the way to the steps that lead to the right one. */
@Composable
private fun FeedbackCause(diagnosis: AnswerDiagnosis?, onOpenSteps: (() -> Unit)?) {
    diagnosis?.let { Text(diagnosisText(it), textAlign = TextAlign.Center) }
    if (onOpenSteps != null) QuietButton(R.string.result_steps, onOpenSteps)
}

/** The right form above the typed one, letter by letter, or [otherwise] when there are no letters to compare. */
@Composable
private fun VerticalDiffBlock(typed: String, expected: String?, otherwise: @Composable () -> Unit) {
    val diff = remember(typed, expected) { expected?.let { VerticalDiff.between(typed, it) } }
    if (expected == null || diff == null) return otherwise()
    val palette = LocalPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val right = spanishInPolish(R.string.result_expected_form, expected)
        DiffLine(diff.expected, R.drawable.ic_check, palette.success, TextDecoration.Underline, right)
        DiffLine(diff.typed, R.drawable.ic_clear, palette.error, TextDecoration.LineThrough, spanishInPolish(R.string.result_typed, typed))
    }
}

/** A screen reader gets the whole [description] instead of torn letters. */
@Composable
private fun DiffLine(spans: List<DiffSpan>, @DrawableRes icon: Int, color: Color, mark: TextDecoration, description: AnnotatedString) {
    Row(
        modifier = Modifier.clearAndSetSemantics { text = description },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = color)
        Text(
            text = buildAnnotatedString {
                for (span in spans) {
                    val style = if (span.isChanged) {
                        SpanStyle(color, fontWeight = FontWeight.Bold, textDecoration = mark, localeList = SpanishLocale)
                    } else {
                        SpanStyle(localeList = SpanishLocale)
                    }
                    withStyle(style) { append(span.text) }
                }
            },
            style = MaterialTheme.typography.titleMedium,
            color = LocalPalette.current.text,
        )
    }
}

@Composable
private fun DifferenceText(difference: AnswerDifference) {
    val (typed, expected) = difference
    when {
        // A space on its own would be invisible in the sentence.
        typed.isEmpty() && expected.isBlank() -> Text(stringResource(R.string.result_missing_space))
        expected.isEmpty() && typed.isBlank() -> Text(stringResource(R.string.result_extra_space))
        typed.isBlank() -> SpanishInPolish(R.string.result_missing, expected)
        expected.isEmpty() -> SpanishInPolish(R.string.result_extra, typed)
        expected.isBlank() -> SpanishInPolish(R.string.result_space_instead, typed)
        else -> SpanishInPolish(R.string.result_replace, typed, expected)
    }
}

@Composable
private fun Verdict(text: Int, color: Color) {
    Text(stringResource(text), style = MaterialTheme.typography.titleLarge, color = color, textAlign = TextAlign.Center)
}

@Composable
private fun SpanishInPolish(sentence: Int, vararg words: String) =
    Text(spanishInPolish(sentence, *words), textAlign = TextAlign.Center)

/** Puts Spanish words into a Polish sentence and marks them as Spanish. */
@Composable
internal fun spanishInPolish(sentence: Int, vararg words: String): AnnotatedString {
    // Placeholders are first replaced by characters that no text contains, then by the words themselves.
    val template = stringResource(sentence, *Array(words.size) { Char(PLACEHOLDER + it).toString() })
    return buildAnnotatedString {
        for (char in template) {
            val word = words.getOrNull(char.code - PLACEHOLDER)
            if (word == null) {
                append(char)
            } else {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, localeList = SpanishLocale)) { append(word) }
            }
        }
    }
}

/** Start of the Unicode private use area. */
private const val PLACEHOLDER = 0xE000

@Composable
internal fun FailureNotice(onRetry: () -> Unit, message: Int = R.string.practice_failed) {
    Text(
        text = stringResource(message),
        color = MaterialTheme.colorScheme.error,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
    )
    SideButton(stringResource(R.string.practice_retry), onRetry)
}

@Composable
private fun Hint(text: String, modifier: Modifier = Modifier) = Hint(AnnotatedString(text), modifier)

@Composable
private fun Hint(text: AnnotatedString, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}
