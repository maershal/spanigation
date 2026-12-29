package io.github.maershal.spanigation.ui.quiz

import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.FilledSentence
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.HintPermission
import io.github.maershal.spanigation.ui.FoldedCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.badgeLabel
import io.github.maershal.spanigation.ui.cheatsheet.CheatSheet
import io.github.maershal.spanigation.ui.cheatsheet.CheatSheetButton
import io.github.maershal.spanigation.ui.cheatsheet.CheatTopic
import io.github.maershal.spanigation.ui.grammar.GuideLinks
import io.github.maershal.spanigation.ui.practice.AboveKeyboard
import io.github.maershal.spanigation.ui.practice.AccentBar
import io.github.maershal.spanigation.ui.practice.AnswerField
import io.github.maershal.spanigation.ui.practice.BookContent
import io.github.maershal.spanigation.ui.practice.CORNER_TILE
import io.github.maershal.spanigation.ui.SignalRightAnswer
import io.github.maershal.spanigation.ui.practice.CardPanel
import io.github.maershal.spanigation.ui.practice.CardWithBadge
import io.github.maershal.spanigation.ui.practice.FailureNotice
import io.github.maershal.spanigation.ui.practice.Feedback
import io.github.maershal.spanigation.ui.practice.FeedbackText
import io.github.maershal.spanigation.ui.practice.OtherVariants
import io.github.maershal.spanigation.ui.practice.ProgressBar
import io.github.maershal.spanigation.ui.practice.RevealPrompt
import io.github.maershal.spanigation.ui.practice.SelfAssessment
import io.github.maershal.spanigation.ui.practice.SideBySide
import io.github.maershal.spanigation.ui.practice.SummaryCard
import io.github.maershal.spanigation.ui.practice.SwitchRow
import io.github.maershal.spanigation.ui.practice.TypingButtons
import io.github.maershal.spanigation.ui.practice.UndoButton
import io.github.maershal.spanigation.ui.practice.hasRoomForCorners
import io.github.maershal.spanigation.ui.practice.reserved
import io.github.maershal.spanigation.ui.practice.spanishInPolish
import io.github.maershal.spanigation.ui.practice.tenseCorner
import io.github.maershal.spanigation.ui.pronounsLabel
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.LocalPalette

/** Always of the same width, so it says nothing about the solution. These spaces never break into two lines. */
private val GAP = "\u00A0".repeat(12)

/** [onAllTenses] opens the table of all tenses of a verb at the given one. The book stays open below it. */
@Composable
fun QuizPlayScreen(
    state: QuizPlayState,
    actions: QuizPlayActions,
    onBack: () -> Unit,
    onAllTenses: (verbId: String, tense: VerbCategory) -> Unit,
    modifier: Modifier = Modifier,
    @StringRes backLabel: Int = R.string.quiz_back,
    guides: GuideLinks = GuideLinks(),
    /** Opens a verb at a form from the summary, which stays below it. */
    onOpenForm: (FormSlot) -> Unit = {},
) {
    val step = state.step
    // Consumed by the question that appears once the book is closed.
    val returning = remember { mutableStateOf(false) }
    val book = (step as? QuizStep.Book)?.book
    if (book != null) {
        BackHandler { actions.closeBook(book.key) }
        LaunchedEffect(book.key) { returning.value = true }
    }
    // A new question and the book start at the top of the page.
    val question = step as? QuizStep.Question
    key(question?.key, book?.key) {
        BoxWithConstraints(modifier) {
            val hasCorners = hasRoomForCorners(maxWidth)
            // Tight, so that "Sprawdź" stays above the keyboard on an ordinary phone.
            ScreenColumn(spacing = 8.dp, fillsHeight = question?.stage?.isRoomy == true) {
                if (step !is QuizStep.Book) {
                    ScreenHeader(stringResource(R.string.quiz_title), backLabel, onBack) {
                        if (question != null) CheatSheetButton { actions.openCheatSheet(question.key) }
                    }
                }
                when (step) {
                    QuizStep.Loading, QuizStep.Closed -> if (state.failed) FailureNotice(actions::retry)
                    is QuizStep.Question -> Question(step, state, actions, returning, hasCorners)
                    is QuizStep.Book -> BookContent(step.book, state.marks, state.canListen, state.failed, actions, onAllTenses, guides)
                    is QuizStep.Finished -> {
                        val overview = step.result.overview
                        SummaryCard(step.result, actions, onOpenForm, repeatSentencesText(overview.toFix, overview.roundSize))
                        if (state.failed) FailureNotice(actions::retry)
                    }
                }
            }
        }
    }
    if (question != null && state.cheatSheet == question.key) {
        CheatSheet(question.cheatTopic, countsAsHelp = question.helped, onClose = actions::closeCheatSheet)
    }
}

/** A hidden tense must not be given away, and one of several to choose from belongs to a guide. */
private val QuizStep.Question.cheatTopic: CheatTopic
    get() = guideId?.let(CheatTopic::Guide) ?: (tense as? Hint.Shown)?.let { CheatTopic.Tense(it.value) } ?: CheatTopic.Tenses

/** The keyboard is closed, so the card takes all the height left and the buttons below it have one place. */
private val QuizStage.isRoomy get() = this !is QuizStage.Typing

/** [returning] says that the book has just been closed; the focus then goes back to its button. */
@Composable
private fun ColumnScope.Question(
    question: QuizStep.Question,
    state: QuizPlayState,
    actions: QuizPlayActions,
    returning: MutableState<Boolean>,
    hasCorners: Boolean,
) {
    val stage = question.stage
    // Only a tense that the badge names as well. A hidden one must not be given away by its sign.
    val shownTense = (question.tense as? Hint.Shown)?.value
    val questionFocus = remember { FocusRequester() }
    val answerFocus = remember { FocusRequester() }
    val fieldView = remember { BringIntoViewRequester() }
    val bookFocus = remember { FocusRequester() }

    SignalRightAnswer(question.key, (stage as? QuizStage.Answered)?.feedback?.let { it is Feedback.Right })
    Progress(question)
    CardWithBadge(
        badge = when (val tense = question.tense) {
            Hint.Hidden -> AnnotatedString(stringResource(R.string.quiz_tense_hidden))
            is Hint.Choice -> spanish(tense.label)
            is Hint.Shown -> spanish(badgeLabel(tense.value))
        },
        onClick = { actions.reveal(question.key) }.takeIf { stage == QuizStage.InMind },
        modifier = if (stage.isRoomy) Modifier.weight(1f) else Modifier,
        arrangement = if (stage.isRoomy) Arrangement.SpaceEvenly else Arrangement.spacedBy(8.dp),
        leading = tenseCorner(shownTense.takeIf { hasCorners }),
    ) {
        Text(
            text = question.pl,
            textAlign = TextAlign.Center,
            // The place of the sign is kept also when the tense is hidden, so the text does not move once it appears.
            modifier = Modifier
                .then(if (hasCorners) Modifier.padding(horizontal = CORNER_TILE + 8.dp).heightIn(min = CORNER_TILE) else Modifier)
                .wrapContentHeight()
                .focusRequester(questionFocus)
                .focusable(),
        )
        if (stage is QuizStage.Answered) {
            WholeSentence(stage.sentence, Modifier.focusRequester(answerFocus).focusable())
        } else {
            SentenceWithGap(question.before, question.after)
        }
        Text(verbAndPerson(question), textAlign = TextAlign.Center)
        when (stage) {
            QuizStage.InMind -> RevealPrompt()
            is QuizStage.Typing -> CardPanel {
                AnswerField(
                    question = question.key,
                    field = stage.field,
                    problem = state.problem,
                    problemCount = state.problemCount,
                    pronoun = null,
                    isPronominal = question.isPronominal,
                    actions = actions,
                    view = fieldView,
                    modifier = Modifier.focusRequester(answerFocus),
                    // Never the hidden tense, nor the two to choose from.
                    tenseLabel = shownTense?.let(::badgeLabel),
                )
            }
            is QuizStage.Answered -> {
                OtherVariants(stage.answers)
                CardPanel {
                    stage.feedback?.let {
                        FeedbackText(it, isTyped = true, onOpenSteps = { actions.openBook(question.key) }.takeIf { stage.hasBuild })
                    }
                    Text(stringResource(R.string.note_why, stage.whyPl), Modifier.fillMaxWidth())
                }
            }
        }
    }
    Commands(question, stage, state.problemCount, fieldView, actions)
    val undoable = question.undoable
    if (undoable != null) {
        UndoButton({ actions.undo(undoable) }, Modifier.fillMaxWidth())
    } else if (stage.isRoomy) {
        // The first question has nothing to take back, but its buttons stand where those of the others do.
        UndoButton({}, Modifier.focusProperties { canFocus = false }.reserved())
    }
    if (state.failed) {
        FailureNotice(actions::retry)
    } else if (state.unsavedDraft == question.key) {
        FailureNotice({ actions.retryDraft(question.key) }, R.string.practice_draft_failed)
    }
    if (question.helped) {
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
            onClick = { actions.openBook(question.key) },
            // Buttons normally take no focus on a touch screen.
            modifier = itemModifier.focusRequester(bookFocus).focusProperties { canFocus = true },
            icon = R.drawable.ic_book,
        )
        // Before answering there is nothing to hear: the sentence would give the solution away.
        if (state.canListen && stage is QuizStage.Answered) {
            SideButton(
                text = stringResource(R.string.listen),
                onClick = { actions.listen(stage.sentence.text) },
                modifier = itemModifier,
                name = spanishInPolish(R.string.listen_to, stage.sentence.text),
                icon = R.drawable.ic_volume,
            )
        }
    }
    if (question.correctionsOnly) {
        Text(
            text = stringResource(R.string.quiz_corrections),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    // Only after grading: another set of accepted answers would make an ungraded question out of date.
    if (stage is QuizStage.Answered && stage.feedback != null) Permission(question, actions)

    val accessibility = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    LaunchedEffect(question.key, stage::class) {
        if (returning.value) {
            returning.value = false
            bookFocus.requestFocus()
            return@LaunchedEffect
        }
        // A screen reader has to read the new question first. Everyone else can start typing at once.
        val readQuestion = stage == QuizStage.InMind ||
            stage is QuizStage.Typing && accessibility?.isTouchExplorationEnabled == true
        (if (readQuestion) questionFocus else answerFocus).requestFocus()
    }
}

@Composable
private fun Progress(question: QuizStep.Question) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = stringResource(R.string.quiz_position, question.key.position + 1, question.marks.size),
                style = MaterialTheme.typography.labelMedium,
            )
            Text(
                text = stringResource(R.string.practice_graded, question.graded),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ProgressBar(question.marks, question.key.position)
    }
}

/** A screen reader hears a word in place of the gap, because it passes over spaces in silence. */
@Composable
internal fun SentenceWithGap(before: String, after: String, modifier: Modifier = Modifier) {
    val gapName = stringResource(R.string.quiz_gap)
    val spoken = buildAnnotatedString {
        append(spanish(before))
        append(gapName)
        append(spanish(after))
    }
    val gap = SpanStyle(
        background = LocalPalette.current.heroDeep,
        color = LocalPalette.current.accent,
        textDecoration = TextDecoration.Underline,
    )
    Text(
        text = buildAnnotatedString {
            append(spanish(before))
            withStyle(gap) { append(GAP) }
            append(spanish(after))
        },
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
        modifier = modifier.clearAndSetSemantics { text = spoken },
    )
}

@Composable
internal fun WholeSentence(sentence: FilledSentence, modifier: Modifier = Modifier) {
    val answer = SpanStyle(
        color = LocalPalette.current.accent,
        fontWeight = FontWeight.Bold,
        textDecoration = TextDecoration.Underline,
    )
    Text(
        text = buildAnnotatedString {
            append(spanish(sentence.before))
            withStyle(answer) { append(spanish(sentence.answer)) }
            append(spanish(sentence.after))
        },
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

/** E.g. *ir · él / ella / usted*. A form without a person, such as a gerund, leaves the infinitive alone. */
@Composable
private fun verbAndPerson(question: QuizStep.Question): AnnotatedString {
    val person = when (val person = question.person) {
        Hint.Hidden -> AnnotatedString(stringResource(R.string.quiz_person_hidden))
        is Hint.Choice -> spanish(person.label)
        is Hint.Shown -> person.value.takeIf { it.isNotEmpty() }?.let { spanish(pronounsLabel(it)) }
    }
    return buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(spanish(question.lemma)) }
        if (person != null) {
            append(" · ")
            append(person)
        }
    }
}

@Composable
private fun Commands(
    question: QuizStep.Question,
    stage: QuizStage,
    problemCount: Int,
    fieldView: BringIntoViewRequester,
    actions: QuizPlayActions,
) {
    when (stage) {
        // The rating buttons will need this place, so nothing moves when they appear.
        QuizStage.InMind -> Box {
            SelfAssessment(Modifier.reserved(), enabled = false, onRate = {})
            Text(
                text = stringResource(R.string.practice_reveal_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        is QuizStage.Typing -> {
            AccentBar(stage.field.text.toString(), actions::toggleAccent, actions::insert)
            AboveKeyboard(problemCount, fieldView) {
                TypingButtons(onDontKnow = { actions.dontKnow(question.key) }, onCheck = { actions.check(question.key) })
            }
        }
        is QuizStage.Answered -> if (stage.feedback == null) {
            SelfAssessment(onRate = { actions.rate(question.key, it) })
        } else {
            val isLast = question.key.position == question.marks.lastIndex
            MainButton(
                text = stringResource(if (isLast) R.string.practice_to_summary else R.string.practice_next),
                onClick = { actions.next(question.key) },
            )
        }
    }
}

/** What later quizzes may hide in this sentence. Nobody but the user can say whether its words are enough of a cue. */
@Composable
private fun Permission(question: QuizStep.Question, actions: QuizPlayActions) {
    val person = question.person
    val hasPerson = person is Hint.Shown && person.value.isNotEmpty()
    // A switch of the tense would change nothing where it is hidden anyway.
    if (question.asksForTense && !hasPerson) return
    val permission = question.permission
    val set = { changed: HintPermission -> actions.setPermission(question.key, changed) }
    FoldedCard(title = stringResource(R.string.quiz_permission_title)) {
        Text(stringResource(R.string.quiz_permission_about))
        if (!question.asksForTense) {
            SwitchRow(R.string.quiz_permission_tense, permission.canHideCategory) { set(permission.copy(canHideCategory = it)) }
        }
        if (hasPerson) {
            SwitchRow(R.string.quiz_permission_person, permission.canHidePerson) { set(permission.copy(canHidePerson = it)) }
        }
    }
}
