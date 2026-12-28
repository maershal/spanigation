package io.github.maershal.spanigation.ui.course

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.course.CourseMode
import io.github.maershal.spanigation.domain.course.CourseProgress
import io.github.maershal.spanigation.domain.course.CourseStep
import io.github.maershal.spanigation.domain.grammar.GrammarGuideRef
import io.github.maershal.spanigation.domain.story.Story
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.story.PictureSource
import io.github.maershal.spanigation.ui.story.ScenePicture
import io.github.maershal.spanigation.ui.tenses.Formation
import io.github.maershal.spanigation.ui.tenses.mixed

class CourseStepActions(
    val onStart: (CourseMode) -> Unit = {},
    val onImport: () -> Unit = {},
    val onOpenGuide: (guideId: String) -> Unit = {},
    val onListen: (String) -> Unit = {},
    val onBack: () -> Unit = {},
    val onOpenStory: () -> Unit = {},
)

/** The short lesson of a step. The buttons that start a round never leave the bottom of the screen. */
@Composable
fun CourseStepScreen(
    state: CourseStepState,
    /** The guide of the step, or null when the app does not have it. */
    guide: GrammarGuideRef?,
    actions: CourseStepActions,
    modifier: Modifier = Modifier,
    /** The story of a milestone, which nobody has to read before its round. */
    story: Story? = null,
    picture: PictureSource = { _, _ -> ByteArray(0) },
) {
    val step = state.step
    Column(modifier) {
        ScreenColumn(Modifier.weight(1f).consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))) {
            ScreenHeader(shortTitleOf(step), R.string.course_back, actions.onBack)
            InfoCard {
                Text(titleOf(step), style = MaterialTheme.typography.titleLarge)
                Text(mixed(step.lessonPl))
                progressText(step, state.progress)?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            if (story != null) StoryCard(story, picture, actions.onOpenStory)
            if (guide != null) {
                SideButton(stringResource(R.string.course_read_guide, guide.titlePl), { actions.onOpenGuide(guide.id) }, icon = R.drawable.ic_book)
            }
            for (tense in step.categories) Tense(tense, actions.onListen.takeIf { state.canListen })
        }
        StartBar(state, actions)
    }
}

@Composable
private fun StoryCard(story: Story, picture: PictureSource, onOpen: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        ScenePicture(story.id, story.scenes.first().id, picture)
        Column(Modifier.padding(20.dp), Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.story_episode, story.milestone), style = MaterialTheme.typography.labelLarge)
            Text(spanish(story.titleEs), style = MaterialTheme.typography.titleLarge)
            Text(story.titlePl, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SideButton(stringResource(R.string.story_read), onOpen, icon = R.drawable.ic_book)
        }
    }
}

@Composable
private fun Tense(tense: VerbCategory, listen: ((String) -> Unit)?) {
    InfoCard {
        Text(spanish(tense.nameEs), style = MaterialTheme.typography.titleLarge)
        Formation(tense, listen)
    }
}

/** Null before anything has been finished. */
@Composable
private fun progressText(step: CourseStep, progress: CourseProgress?): String? {
    if (progress == null) return null
    val best = progress.best
    return listOfNotNull(
        if (progress.quizzesDone > 0) stringResource(R.string.course_quizzes_done, progress.quizzesDone) else null,
        if (best == null) {
            null
        } else {
            stringResource(
                if (step is CourseStep.Milestone) R.string.course_best_of_milestone else R.string.course_best_of_level,
                stringResource(R.string.course_score, best.correct, best.total),
            )
        },
    ).takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

@Composable
private fun StartBar(state: CourseStepState, actions: CourseStepActions) {
    val isEnlarged = LocalDensity.current.fontScale > STACKING_SCALE
    val step = state.step
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .wrapContentWidth()
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (isEnlarged) 4.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (isEnlarged) 4.dp else 8.dp),
        ) {
            val practice = state.practice
            when {
                state.failed -> Text(stringResource(R.string.today_read_failed), color = MaterialTheme.colorScheme.error)
                practice == StepPractice.Loading -> Text(stringResource(R.string.set_counting))
                practice == StepPractice.LacksPack -> {
                    Text(stringResource(R.string.course_import_first))
                    MainButton(stringResource(R.string.course_import), actions.onImport)
                }
                practice is StepPractice.Ready && practice.available == 0 -> Text(stringResource(R.string.course_all_switched_off))
                practice is StepPractice.Ready -> when (step) {
                    is CourseStep.Level -> {
                        MainButton(
                            text = stringResource(R.string.course_start_quiz, questionsText(minOf(CourseMode.QUIZ.questions, practice.available))),
                            onClick = { actions.onStart(CourseMode.QUIZ) },
                        )
                        SideButton(
                            text = if (state.progress?.isPassed == true) {
                                stringResource(R.string.course_repeat_level)
                            } else {
                                stringResource(R.string.course_start_check, questionsText(minOf(CourseMode.CHECK.questions, practice.available)))
                            },
                            onClick = { actions.onStart(CourseMode.CHECK) },
                        )
                    }
                    is CourseStep.Milestone -> MainButton(
                        text = stringResource(
                            R.string.course_start_milestone,
                            questionsText(minOf(CourseMode.MILESTONE.questions, practice.available)),
                        ),
                        onClick = { actions.onStart(CourseMode.MILESTONE) },
                    )
                }
            }
        }
    }
}
