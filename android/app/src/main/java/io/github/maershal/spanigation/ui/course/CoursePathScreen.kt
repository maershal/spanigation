package io.github.maershal.spanigation.ui.course

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.course.CourseCatalog
import io.github.maershal.spanigation.domain.course.CourseMode
import io.github.maershal.spanigation.domain.course.CourseScore
import io.github.maershal.spanigation.domain.course.CourseStep
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.progress.ShareBar
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.SpanigationTheme

private val NODE = 32.dp

/** Every step of the path. Each of them can be opened, whatever has been passed before. */
@Composable
fun CoursePathScreen(
    state: CoursePathState,
    onOpen: (CourseStep) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** Numbers of milestones that have a story. */
    storyMilestones: Set<Int> = emptySet(),
) {
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding().wrapContentWidth().widthIn(max = 560.dp).fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
                ScreenHeader(stringResource(R.string.course_title), R.string.practice_back, onBack)
                if (state.failed) {
                    Text(stringResource(R.string.today_read_failed), color = MaterialTheme.colorScheme.error)
                } else if (state.steps != null) {
                    Text(
                        text = stringResource(R.string.course_passed_levels, state.passedLevels, CourseCatalog.levels.size),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    ShareBar(state.passedLevels, CourseCatalog.levels.size)
                }
            }
            if (state.steps != null) Steps(state.steps, state.currentIndex, storyMilestones, onOpen)
        }
    }
}

@Composable
private fun Steps(steps: List<PathStep>, currentIndex: Int, storyMilestones: Set<Int>, onOpen: (CourseStep) -> Unit) {
    val list = rememberLazyListState()
    // Only when the path is opened. On the way back from a step the list stays where it was left.
    var hasScrolled by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!hasScrolled && currentIndex > 0) list.scrollToItem(currentIndex - 1)
        hasScrolled = true
    }
    LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        itemsIndexed(steps, key = { _, item -> item.step.id }) { index, item ->
            val hasStory = item.step is CourseStep.Milestone && item.step.number in storyMilestones
            StepRow(item, hasStory, isFirst = index == 0, isLast = index == steps.lastIndex) { onOpen(item.step) }
        }
    }
}

@Composable
private fun StepRow(item: PathStep, hasStory: Boolean, isFirst: Boolean, isLast: Boolean, onClick: () -> Unit) {
    val line = LocalPalette.current.primary.copy(alpha = 0.25f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val x = NODE.toPx() / 2
                val start = if (isFirst) size.height / 2 else 0f
                val end = if (isLast) size.height / 2 else size.height
                drawLine(line, Offset(x, start), Offset(x, end), 2.dp.toPx())
            }
            // Inside the row, so that the line has no breaks.
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Node(item)
        StepCard(item, hasStory, Modifier.weight(1f), onClick)
    }
}

/** Decorative: the card next to it says the same in words. */
@Composable
private fun Node(item: PathStep) {
    val palette = LocalPalette.current
    val isMilestone = item.step is CourseStep.Milestone
    val (fill, border) = when {
        item.status == StepStatus.PASSED && !isMilestone -> palette.success to palette.success
        item.status == StepStatus.PASSED -> palette.background to palette.success
        item.status == StepStatus.CURRENT -> palette.background to palette.primary
        else -> palette.background to MaterialTheme.colorScheme.outline
    }
    val width = if (item.status == StepStatus.CURRENT) 4.dp else 2.dp
    Box(Modifier.size(NODE).background(fill, CircleShape).border(width, border, CircleShape), Alignment.Center) {
        when {
            isMilestone -> Icon(
                painter = painterResource(R.drawable.ic_star_filled),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = if (item.status == StepStatus.PASSED) palette.success else palette.primary,
            )
            item.status == StepStatus.PASSED -> Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                // White on the light theme and dark on the other one, where the green is light.
                tint = palette.onPrimary,
            )
        }
    }
}

@Composable
private fun StepCard(item: PathStep, hasStory: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val step = item.step
    val isCurrent = item.status == StepStatus.CURRENT
    val status = stringResource(
        when (item.status) {
            StepStatus.PASSED -> R.string.course_state_passed
            StepStatus.CURRENT -> R.string.course_state_current
            StepStatus.OPEN -> R.string.course_state_open
        },
    )
    Surface(
        onClick = onClick,
        modifier = modifier.semantics {
            role = Role.Button
            stateDescription = status
        },
        shape = MaterialTheme.shapes.medium,
        color = if (step is CourseStep.Milestone) palette.selection else palette.card,
        border = if (isCurrent) BorderStroke(2.dp, palette.primary) else null,
    ) {
        Row(
            modifier = Modifier.heightIn(min = 64.dp).padding(start = 16.dp, top = 10.dp, end = 8.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(fullTitleOf(step), style = MaterialTheme.typography.titleMedium)
                    if (isCurrent) NowPill()
                }
                Text(detailsOf(item, hasStory), style = MaterialTheme.typography.bodyMedium, color = palette.secondaryText)
                if (isCurrent && step is CourseStep.Level && !item.lacksPack) {
                    Text(
                        text = stringResource(R.string.course_lesson_and_quizzes, questionsText(CourseMode.QUIZ.questions)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondaryText,
                    )
                }
            }
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = palette.secondaryText)
        }
    }
}

@Composable
private fun NowPill() {
    val palette = LocalPalette.current
    Text(
        text = stringResource(R.string.course_now),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = palette.onAccent,
        modifier = Modifier.background(palette.accent, CircleShape).padding(horizontal = 10.dp, vertical = 2.dp),
    )
}

/** Examples of forms or the kind of a milestone, then the best result. */
@Composable
private fun detailsOf(item: PathStep, hasStory: Boolean) = buildAnnotatedString {
    if (item.lacksPack) {
        append(stringResource(R.string.course_lacks_pack))
        return@buildAnnotatedString
    }
    when (val step = item.step) {
        is CourseStep.Level -> append(spanish(step.examplesEs))
        is CourseStep.Milestone -> append(stringResource(R.string.course_in_sentences))
    }
    if (hasStory) {
        append(" · ")
        append(stringResource(R.string.course_with_story))
    }
    item.best?.let { best ->
        append(" · ")
        withStyle(SpanStyle(LocalPalette.current.success, fontWeight = FontWeight.Bold)) {
            append(stringResource(R.string.course_score, best.correct, best.total))
        }
    }
}

@Preview(locale = "pl", heightDp = 900)
@Composable
private fun CoursePathPreview() {
    val steps = CourseCatalog.steps.mapIndexed { index, step ->
        PathStep(
            step = step,
            status = if (index < 10) StepStatus.PASSED else if (index == 10) StepStatus.CURRENT else StepStatus.OPEN,
            best = CourseScore(9, 10).takeIf { index < 10 },
            lacksPack = index > 27,
        )
    }
    SpanigationTheme(darkTheme = false) { CoursePathScreen(CoursePathState(steps, 9), {}, {}) }
}
