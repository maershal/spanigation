package io.github.maershal.spanigation.ui.course

import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.course.CourseMode
import io.github.maershal.spanigation.domain.course.CourseScore
import io.github.maershal.spanigation.domain.course.CourseStep
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.badgeLabel
import io.github.maershal.spanigation.ui.cheatsheet.CheatSheet
import io.github.maershal.spanigation.ui.cheatsheet.CheatSheetButton
import io.github.maershal.spanigation.ui.cheatsheet.CheatTopic
import io.github.maershal.spanigation.ui.practice.AboveKeyboard
import io.github.maershal.spanigation.ui.practice.AccentBar
import io.github.maershal.spanigation.ui.practice.AnswerField
import io.github.maershal.spanigation.ui.practice.CardPanel
import io.github.maershal.spanigation.ui.practice.CardWithBadge
import io.github.maershal.spanigation.ui.practice.FailureNotice
import io.github.maershal.spanigation.ui.practice.FeedbackText
import io.github.maershal.spanigation.ui.practice.OtherVariants
import io.github.maershal.spanigation.ui.practice.ProgressBar
import io.github.maershal.spanigation.ui.practice.Solution
import io.github.maershal.spanigation.ui.practice.TypingButtons
import io.github.maershal.spanigation.ui.practice.VerbHeading
import io.github.maershal.spanigation.ui.practice.spanishInPolish
import io.github.maershal.spanigation.ui.pronounsLabel
import io.github.maershal.spanigation.ui.quiz.Hint
import io.github.maershal.spanigation.ui.quiz.SentenceWithGap
import io.github.maershal.spanigation.ui.quiz.WholeSentence
import io.github.maershal.spanigation.ui.slotLabel
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.LocalPalette

class CourseRoundNavigation(
    /** Goes back to the step below. An unfinished round waits there. */
    val onBack: () -> Unit = {},
    val onPath: () -> Unit = {},
    val onOpenStep: (CourseStep) -> Unit = {},
)

/** A short round of one step: only typing. Without any hints when its result may pass the step. */
@Composable
fun CourseRoundScreen(
    state: CourseRoundState,
    actions: CourseRoundActions,
    navigation: CourseRoundNavigation,
    modifier: Modifier = Modifier,
) {
    val step = state.step
    val question = step as? RoundStep.Question
    // A new question and the results start at the top of the page.
    key(question?.key, step is RoundStep.Finished) {
        // Tight, so that "Sprawdź" stays above the keyboard on an ordinary phone.
        ScreenColumn(modifier, spacing = 8.dp) {
            val shown = question?.step ?: (step as? RoundStep.Finished)?.result?.step
            ScreenHeader(if (shown == null) stringResource(R.string.course_title) else shortTitleOf(shown), R.string.course_back_to_step, navigation.onBack) {
                if (question?.hasCheatSheet == true) CheatSheetButton { actions.openCheatSheet(question.key) }
            }
            when (step) {
                RoundStep.Loading, RoundStep.Closed -> Unit
                RoundStep.Empty -> {
                    Text(stringResource(R.string.course_all_switched_off))
                    SideButton(stringResource(R.string.course_to_path), navigation.onPath)
                }
                is RoundStep.Conflict -> Conflict(step, actions, navigation.onBack)
                is RoundStep.Question -> Question(step, state, actions)
                is RoundStep.Finished -> Results(step.result, actions, navigation)
            }
            if (state.failed) FailureNotice(actions::retry)
        }
    }
    if (question?.hasCheatSheet == true && state.cheatSheet == question.key) {
        val topic = (question.tense as? Hint.Shown)?.let { CheatTopic.Tense(it.value) } ?: CheatTopic.Tenses
        CheatSheet(topic, countsAsHelp = question.helped, onClose = actions::closeCheatSheet)
    }
}

@Composable
private fun Conflict(step: RoundStep.Conflict, actions: CourseRoundActions, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.course_other_open)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(fullTitleOf(step.open), fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.course_other_open_about))
            }
        },
        confirmButton = { TextButton(actions::resumeOpen) { Text(stringResource(R.string.course_resume_other)) } },
        dismissButton = { TextButton(actions::startWanted) { Text(stringResource(R.string.course_start_this)) } },
    )
}

@Composable
private fun Question(question: RoundStep.Question, state: CourseRoundState, actions: CourseRoundActions) {
    val stage = question.stage
    val questionFocus = remember { FocusRequester() }
    val answerFocus = remember { FocusRequester() }
    val fieldView = remember { BringIntoViewRequester() }
    val cue = question.cue

    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = stringResource(R.string.course_position, question.key.position + 1, question.marks.size),
            style = MaterialTheme.typography.labelMedium,
        )
        Text(
            text = stringResource(R.string.practice_graded, question.graded),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    ProgressBar(question.marks, question.key.position)
    if (cue is Cue.Form) VerbHeading(cue.verb, Modifier.focusRequester(questionFocus).focusable())
    CardWithBadge(
        badge = when (val tense = question.tense) {
            is Hint.Choice -> spanish(tense.label)
            is Hint.Shown -> spanish(badgeLabel(tense.value))
            // The path never hides the tense.
            Hint.Hidden -> spanish("")
        },
        onClick = null,
        modifier = Modifier,
        arrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (cue) {
            is Cue.Form -> {
                if (cue.pronoun != null) {
                    Text(spanish(cue.pronoun), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                }
                if (stage is RoundStage.Checked) Solution(stage.answers, Modifier.focusRequester(answerFocus))
            }
            is Cue.Sentence -> {
                val whole = ((stage as? RoundStage.Checked)?.solution as? RightAnswer.Sentence)?.sentence
                if (whole == null) {
                    SentenceWithGap(cue.before, cue.after, Modifier.focusRequester(questionFocus).focusable())
                } else {
                    WholeSentence(whole, Modifier.focusRequester(answerFocus).focusable())
                }
                val hints = listOf(cue.lemma, pronounsLabel(cue.pronouns)).filter { it.isNotEmpty() }
                Text(spanish(hints.joinToString(" · ")), textAlign = TextAlign.Center)
            }
        }
        CardPanel {
            when (stage) {
                is RoundStage.Typing -> AnswerField(
                    question = question.key,
                    field = stage.field,
                    problem = state.problem,
                    problemCount = state.problemCount,
                    pronoun = (cue as? Cue.Form)?.pronoun,
                    tenseLabel = (question.tense as? Hint.Shown)?.let { badgeLabel(it.value) },
                    isPronominal = question.isPronominal,
                    actions = actions,
                    view = fieldView,
                    modifier = Modifier.focusRequester(answerFocus),
                )
                is RoundStage.Checked -> {
                    OtherVariants(stage.answers)
                    FeedbackText(stage.feedback, isTyped = true)
                    Reasons(stage.solution)
                }
            }
        }
    }
    when (stage) {
        is RoundStage.Typing -> {
            AccentBar(stage.field.text.toString(), actions::toggleAccent, actions::insert)
            AboveKeyboard(state.problemCount, fieldView) {
                TypingButtons(onDontKnow = { actions.dontKnow(question.key) }, onCheck = { actions.check(question.key) })
            }
        }
        is RoundStage.Checked -> {
            MainButton(
                text = stringResource(if (question.isLast) R.string.practice_to_summary else R.string.practice_next),
                onClick = { actions.next(question.key) },
            )
            if (state.canListen) {
                SideButton(
                    text = stringResource(R.string.listen),
                    onClick = { actions.listen(stage.solution.spoken) },
                    name = spanishInPolish(R.string.listen_to, stage.solution.spoken),
                    icon = R.drawable.ic_volume,
                )
            }
        }
    }
    if (!state.failed && state.unsavedDraft == question.key) {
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
    // After the last answer the summary shows the same, and counts the round as well.
    if (stage is RoundStage.Typing || !question.isLast) SideButton(stringResource(R.string.course_finish_early), actions::finishEarly)

    val accessibility = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    LaunchedEffect(question.key, stage::class) {
        // A screen reader has to read the new question first. Everyone else can start typing at once.
        val readsQuestion = stage is RoundStage.Typing && accessibility?.isTouchExplorationEnabled == true
        (if (readsQuestion) questionFocus else answerFocus).requestFocus()
    }
}

/** Never the meaning of a single form: only sentences are translated. */
@Composable
private fun Reasons(solution: RightAnswer) {
    when (solution) {
        is RightAnswer.Form -> solution.rulePl?.let { Text(it, Modifier.fillMaxWidth()) }
        is RightAnswer.Sentence -> {
            Text(solution.pl, Modifier.fillMaxWidth())
            Text(stringResource(R.string.note_why, solution.whyPl), Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Results(result: CourseResult, actions: CourseRoundActions, navigation: CourseRoundNavigation) {
    val focus = remember { FocusRequester() }
    val score = result.score
    InfoCard(
        title = stringResource(
            when {
                result.isEarly -> R.string.course_ended_early
                result.mode == CourseMode.QUIZ -> R.string.course_quiz_done
                result.hasPassed && result.step is CourseStep.Milestone -> R.string.course_milestone_passed
                result.hasPassed -> R.string.course_level_passed
                else -> R.string.course_not_passed
            },
        ),
    ) {
        Text(
            text = if (score.total == 0) {
                stringResource(R.string.summary_no_answers)
            } else {
                stringResource(R.string.summary_score, score.correct, score.total)
            },
            fontWeight = FontWeight.Bold,
            modifier = Modifier.focusRequester(focus).focusable(),
        )
        when {
            result.isEarly -> Text(stringResource(R.string.course_early_about))
            result.mode.canPass && !result.hasPassed ->
                Text(stringResource(R.string.course_needed, neededFor(score.total), score.total))
        }
    }
    if (result.mistakes.isNotEmpty()) Mistakes(result.mistakes)
    val next = result.next
    val again = stringResource(R.string.practice_retry)
    val hasPassed = result.hasPassed
    if (next != null && hasPassed) {
        MainButton(stringResource(R.string.course_next_step), { navigation.onOpenStep(next) })
    } else {
        MainButton(again, actions::startAgain)
    }
    // A quiz passes nothing, but nothing is locked either.
    if (next != null && !hasPassed) SideButton(stringResource(R.string.course_next_step), { navigation.onOpenStep(next) })
    if (next != null && hasPassed) SideButton(again, actions::startAgain)
    SideButton(stringResource(R.string.course_to_path), navigation.onPath)
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/** The fewest right answers that pass. */
private fun neededFor(total: Int): Int = (0..total).first { CourseScore(it, total).passes }

@Composable
private fun Mistakes(mistakes: List<CourseMistake>) {
    InfoCard(title = stringResource(R.string.course_mistakes)) {
        mistakes.forEachIndexed { index, mistake ->
            if (index > 0) HorizontalDivider()
            val solution = mistake.solution
            Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(4.dp)) {
                Text(
                    text = spanish("${mistake.title.verb.lemma} · ${slotLabel(mistake.title.slot, mistake.pronoun)}"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                when (solution) {
                    is RightAnswer.Form -> Text(spanish(solution.answer), style = MaterialTheme.typography.titleMedium)
                    is RightAnswer.Sentence -> {
                        val sentence = solution.sentence
                        Text(
                            text = buildAnnotatedString {
                                append(spanish(sentence.text))
                                addStyle(
                                    SpanStyle(fontWeight = FontWeight.Bold),
                                    sentence.before.length, sentence.before.length + sentence.answer.length,
                                )
                            },
                        )
                        Text(solution.pl, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                val rule = when (solution) {
                    is RightAnswer.Form -> solution.rulePl
                    is RightAnswer.Sentence -> solution.rulePl
                }
                if (rule != null) Text(rule, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
