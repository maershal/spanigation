package io.github.maershal.spanigation.ui.grammar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.grammar.GrammarBlock
import io.github.maershal.spanigation.domain.grammar.GrammarExample
import io.github.maershal.spanigation.domain.grammar.TimePosition
import io.github.maershal.spanigation.domain.grammar.TimeSliderOutcome
import io.github.maershal.spanigation.domain.grammar.TimeSliderPractice
import io.github.maershal.spanigation.domain.grammar.TimelineScene
import io.github.maershal.spanigation.domain.grammar.TimelineVariant
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.TenseTile
import io.github.maershal.spanigation.ui.WithTenseTile
import io.github.maershal.spanigation.ui.fitInOneRow
import io.github.maershal.spanigation.ui.practice.ChoiceButton
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.practice.spanishInPolish
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.util.Random

private val FIELD_GAP = 8.dp
private val FIELD_HEIGHT = 56.dp
private val BUTTON_GAP = 8.dp
private val BUTTON_PADDING = 6.dp
private val MODE_PADDING = 8.dp

/** The space between the fields and the axis below or the badge above. */
private val AXIS_GAP = 8.dp

/** Between the outermost labels and the ends of the axis. */
private val LABELS_SIDE = 4.dp

/** The part of the axis taken by the field at either side. */
private const val SIDE_PART = 0.27f

private val PracticeSaver = listSaver<TimeSliderPractice?, Any?>(
    save = { practice ->
        practice?.run { listOf(scenes, seed, step, selected?.name, outcome.name, hasMissed, score) }.orEmpty()
    },
    restore = { saved ->
        TimeSliderPractice(
            scenes = saved[0] as Int,
            seed = saved[1] as Long,
            step = saved[2] as Int,
            selected = (saved[3] as String?)?.let(TimePosition::valueOf),
            outcome = TimeSliderOutcome.valueOf(saved[4] as String),
            hasMissed = saved[5] as Boolean,
            score = saved[6] as Int,
        )
    },
)

/**
 * An event moved along a time axis, with the sentence that fits its position. Exploring shows everything at once, while
 * practice gives the sentence and asks for the position. [onStopListening] is called whenever the sentence is replaced.
 */
@Composable
internal fun TimeSliderBlock(slider: GrammarBlock.TimeSlider, listen: ((String) -> Unit)?, onStopListening: () -> Unit) {
    // There is a practice only while its mode is chosen, so nothing from exploring can reach it.
    var practice by rememberSaveable(stateSaver = PracticeSaver) { mutableStateOf(null) }
    var sceneIndex by rememberSaveable { mutableIntStateOf(0) }
    var position by rememberSaveable { mutableStateOf(TimePosition.DURING) }
    val startPractice = { practice = TimeSliderPractice(slider.scenes.size, seed = Random().nextLong()) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val modes = listOf(stringResource(R.string.timeline_explore), stringResource(R.string.timeline_practice))
        // The tick of the chosen one takes 20 dp.
        InOneRowIfTheyFit(modes, MODE_PADDING + 10.dp, Modifier.selectableGroup()) { itemModifier ->
            modes.forEachIndexed { index, label ->
                val isPractice = index == 1
                val switchMode = {
                    onStopListening()
                    position = TimePosition.DURING
                    if (isPractice) startPractice() else practice = null
                }
                ChoiceButton(AnnotatedString(label), isPractice == (practice != null), switchMode, itemModifier, padding = MODE_PADDING)
            }
        }
        val current = practice
        if (current == null) {
            Explore(
                scenes = slider.scenes,
                index = sceneIndex,
                position = position,
                onMove = {
                    if (it != position) onStopListening()
                    position = it
                },
                onOpen = {
                    onStopListening()
                    sceneIndex = it
                    position = TimePosition.DURING
                },
                listen = listen,
            )
        } else {
            Practice(
                scenes = slider.scenes,
                practice = current,
                onChange = {
                    if (it.step != current.step) onStopListening()
                    practice = it
                },
                onRestart = startPractice,
                listen = listen,
            )
        }
    }
}

@Composable
private fun Explore(
    scenes: List<TimelineScene>,
    index: Int,
    position: TimePosition,
    onMove: (TimePosition) -> Unit,
    onOpen: (index: Int) -> Unit,
    listen: ((String) -> Unit)?,
) {
    val scene = scenes[index]
    val example = scene.variant(position).example
    val sentenceView = remember { BringIntoViewRequester() }
    // Another scene starts from its own position, which nobody has moved yet.
    var lastPosition by remember(index) { mutableStateOf(position) }
    LaunchedEffect(position) {
        if (position != lastPosition) {
            lastPosition = position
            withFrameNanos {}
            sentenceView.bringIntoView()
        }
    }
    SceneTitle(scene, index, scenes.size, R.string.timeline_explore_hint)
    TimeAxis(scene, position, onMove)
    PositionButtons(scene, position, onMove)
    SentenceCard(
        example = example,
        isTranslated = true,
        modifier = Modifier.bringIntoViewRequester(sentenceView).semantics { liveRegion = LiveRegionMode.Polite },
    )
    Panel { Reason(position, example) }
    ListenButton(example, listen)
    if (scenes.size > 1) {
        // The scenes go round, so both buttons always lead somewhere.
        val labels = listOf(stringResource(R.string.timeline_previous), stringResource(R.string.timeline_next))
        InOneRowIfTheyFit(labels, padding = 24.dp) { itemModifier ->
            SideButton(labels.first(), { onOpen((index + scenes.size - 1) % scenes.size) }, itemModifier)
            SideButton(labels.last(), { onOpen((index + 1) % scenes.size) }, itemModifier)
        }
    }
}

@Composable
private fun Practice(
    scenes: List<TimelineScene>,
    practice: TimeSliderPractice,
    onChange: (TimeSliderPractice) -> Unit,
    onRestart: () -> Unit,
    listen: ((String) -> Unit)?,
) {
    val task = practice.task
    if (task == null) {
        Panel(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            Text(
                text = stringResource(R.string.timeline_summary),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.timeline_score, practice.score, scenes.size), fontWeight = FontWeight.Bold)
        }
        MainButton(stringResource(R.string.timeline_again), onRestart)
        return
    }
    val scene = scenes[task.sceneIndex]
    val target = scene.variant(task.target)
    val onMove: ((TimePosition) -> Unit)? = if (practice.isSolved) null else { it -> onChange(practice.select(it)) }

    SceneTitle(scene, practice.step, scenes.size, R.string.timeline_practice_hint)
    // The translation would give the position away.
    SentenceCard(target.example, isTranslated = false)
    ListenButton(target.example, listen)
    TimeAxis(scene, practice.selected, onMove)
    PositionButtons(scene, practice.selected, onMove)
    PracticeResult(practice, scene, target)
    if (practice.isSolved) {
        val isLast = practice.step == scenes.lastIndex
        val label = if (isLast) R.string.timeline_summary else R.string.timeline_next_scene
        MainButton(stringResource(label), { onChange(practice.next()) })
    } else {
        if (practice.outcome != TimeSliderOutcome.WRONG) MainButton(stringResource(R.string.practice_check), { onChange(practice.check()) })
        if (practice.hasMissed) SideButton(stringResource(R.string.timeline_answer), { onChange(practice.reveal()) })
    }
}

/** After a mistake it tells only what the chosen position would mean, not where the right one is. */
@Composable
private fun PracticeResult(practice: TimeSliderPractice, scene: TimelineScene, target: TimelineVariant) {
    val palette = LocalPalette.current
    val live = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    when (practice.outcome) {
        TimeSliderOutcome.OPEN -> Unit
        TimeSliderOutcome.NOTHING_CHOSEN -> Text(stringResource(R.string.timeline_choose), live, color = palette.help)
        TimeSliderOutcome.WRONG -> practice.selected?.let { selected ->
            val picked = scene.variant(selected).example
            Panel(live, palette.help) {
                Row {
                    Icon(painterResource(R.drawable.ic_change), contentDescription = null, Modifier.padding(end = 6.dp).size(24.dp), tint = palette.help)
                    Text(spanishInPolish(R.string.timeline_wrong, picked.highlight))
                }
                Text(picked.pl)
            }
        }
        TimeSliderOutcome.RIGHT, TimeSliderOutcome.REVEALED -> {
            val isRight = practice.outcome == TimeSliderOutcome.RIGHT
            val color = if (isRight) palette.success else palette.help
            Panel(live, color) {
                Row {
                    val icon = if (isRight) R.drawable.ic_check else R.drawable.ic_change
                    Icon(painterResource(icon), contentDescription = null, Modifier.padding(end = 6.dp).size(24.dp), tint = color)
                    Text(
                        text = if (isRight) stringResource(R.string.result_right) else stringResource(R.string.timeline_answer_is, target.labelPl),
                        color = color,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(target.example.pl)
                practice.task?.let { Reason(it.target, target.example) }
            }
        }
    }
}

@Composable
private fun SceneTitle(scene: TimelineScene, index: Int, count: Int, hint: Int) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.timeline_scene, index + 1, count), style = MaterialTheme.typography.labelMedium, color = quiet)
        Text(scene.titlePl, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        Text(stringResource(hint), style = MaterialTheme.typography.bodyMedium, color = quiet)
    }
}

/** Buttons with [labels] next to each other, or one under another when some word would break. */
@Composable
private fun InOneRowIfTheyFit(
    labels: List<String>,
    padding: Dp,
    modifier: Modifier = Modifier,
    content: @Composable (itemModifier: Modifier) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (fitInOneRow(labels, MaterialTheme.typography.labelLarge, maxWidth, BUTTON_GAP, padding)) {
            Row(horizontalArrangement = Arrangement.spacedBy(BUTTON_GAP)) { content(Modifier.weight(1f)) }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(BUTTON_GAP)) { content(Modifier.fillMaxWidth()) }
        }
    }
}

/** A light frame inside the card of the section, like that of a callout. */
@Composable
private fun Panel(
    modifier: Modifier = Modifier,
    outline: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background, MaterialTheme.shapes.small)
            .border(1.dp, outline, MaterialTheme.shapes.small)
            // On a small screen pluscuamperfecto in enlarged text needs every bit of the width.
            .padding(horizontal = if (LocalDensity.current.fontScale > STACKING_SCALE) 6.dp else 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun Reason(position: TimePosition, example: GrammarExample) = WithTenseTile(position.category, 40.dp) { Text(example.whyPl) }

@Composable
private fun SentenceCard(example: GrammarExample, isTranslated: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val isEnlarged = LocalDensity.current.fontScale > STACKING_SCALE
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.hero, MaterialTheme.shapes.medium)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = buildAnnotatedString {
                append(spanish(example.es))
                val style = SpanStyle(palette.accent, fontWeight = FontWeight.ExtraBold, textDecoration = TextDecoration.Underline)
                addStyle(style, example.highlightStart, example.highlightEnd)
            },
            color = palette.onHero,
            // The larger title would break a long word in the middle.
            style = if (isEnlarged) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        if (isTranslated) Text(example.pl, color = palette.onHero, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ListenButton(example: GrammarExample, listen: ((String) -> Unit)?) {
    if (listen == null) return
    val name = spanishInPolish(R.string.listen_to, example.es)
    SideButton(stringResource(R.string.listen), { listen(example.es) }, name = name, icon = R.drawable.ic_volume)
}

/** Do everything that the axis does, without a gesture. Without [onMove] they only show the answer and are no buttons. */
@Composable
private fun PositionButtons(scene: TimelineScene, position: TimePosition?, onMove: ((TimePosition) -> Unit)?) {
    val style = MaterialTheme.typography.labelLarge
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val longestWords = scene.variants.map { variant -> variant.labelPl.split(' ').maxBy { it.length } }
        val isStacked = LocalDensity.current.fontScale > STACKING_SCALE ||
            !fitInOneRow(longestWords, style, maxWidth, BUTTON_GAP, BUTTON_PADDING)
        if (isStacked) {
            Column(Modifier.selectableGroup(), Arrangement.spacedBy(BUTTON_GAP)) {
                for (option in TimePosition.entries) {
                    Row(
                        modifier = Modifier.fillMaxWidth().positionButton(option, position, onMove).padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TenseTile(option.category, 32.dp)
                        Text(scene.variant(option).labelPl, Modifier.weight(1f), style = style)
                        if (option == position) SelectedTick()
                    }
                }
            }
        } else {
            Row(Modifier.height(IntrinsicSize.Min).selectableGroup(), Arrangement.spacedBy(BUTTON_GAP)) {
                for (option in TimePosition.entries) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .positionButton(option, position, onMove)
                            .padding(horizontal = BUTTON_PADDING, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            TenseTile(option.category, 40.dp)
                            if (option == position) SelectedTick()
                        }
                        Text(scene.variant(option).labelPl, style = style, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedTick() = Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(20.dp))

@Composable
private fun Modifier.positionButton(option: TimePosition, position: TimePosition?, onMove: ((TimePosition) -> Unit)?): Modifier {
    val isSelected = option == position
    val shape = MaterialTheme.shapes.small
    val framed = heightIn(min = 48.dp)
        .clip(shape)
        .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
    return if (onMove == null) {
        framed.semantics(mergeDescendants = true) { selected = isSelected }
    } else {
        framed.border(1.dp, MaterialTheme.colorScheme.outline, shape).selectable(isSelected, role = Role.RadioButton) { onMove(option) }
    }
}

/**
 * The axis with the event on it, which follows a finger and stays at the nearest field. For the eye and the finger only:
 * [PositionButtons] do the same for a screen reader.
 */
@Composable
private fun TimeAxis(scene: TimelineScene, position: TimePosition?, onMove: ((TimePosition) -> Unit)?) {
    val palette = LocalPalette.current
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Panel(Modifier.clearAndSetSemantics {}) {
        Text(
            text = scene.anchorLabelPl,
            color = palette.onAccent,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .background(palette.accent, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
        Column {
            Fields(scene.eventLabelPl, position, onMove)
            HorizontalDivider(Modifier.padding(top = AXIS_GAP), 2.dp, quiet)
            AxisLabels(scene.axisLabels, quiet)
        }
    }
}

@Composable
private fun Fields(event: String, position: TimePosition?, onMove: ((TimePosition) -> Unit)?) {
    val outline = MaterialTheme.colorScheme.outline
    val palette = LocalPalette.current
    BoxWithConstraints(Modifier.padding(top = AXIS_GAP).fillMaxWidth().height(FIELD_HEIGHT)) {
        val fields = AxisFields(maxWidth)
        var finger by remember { mutableFloatStateOf(Float.NaN) }
        val density = LocalDensity.current
        val move by rememberUpdatedState(onMove)
        fun moveTo(x: Float) = move?.invoke(fields.nearest(with(density) { x.toDp() }))

        for (field in TimePosition.entries) {
            if (field == position) continue
            Box(
                Modifier.offset(x = fields.start(field)).width(fields.width(field)).fillMaxHeight().drawBehind {
                    val line = 1.5.dp.toPx()
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
                    val inside = Size(size.width - line, size.height - line)
                    drawRoundRect(outline, Offset(line / 2, line / 2), inside, CornerRadius(16.dp.toPx()), Stroke(line, pathEffect = dash))
                },
            )
        }
        val bar = if (position == null) {
            null
        } else {
            val width = fields.width(position)
            val start = if (finger.isNaN()) {
                fields.start(position)
            } else {
                (with(density) { finger.toDp() } - width / 2).coerceIn(0.dp, maxWidth - width)
            }
            Modifier.offset(x = start).width(width).fillMaxHeight()
        }
        if (bar != null) Box(bar.background(palette.hero, RoundedCornerShape(16.dp)))
        // The moment: from the badge above, across the middle field and the bar on it, to the axis.
        Box(
            Modifier.fillMaxWidth().fillMaxHeight().drawBehind {
                val x = size.width / 2
                val top = -(AXIS_GAP * 2).toPx()
                drawLine(palette.accent, Offset(x, top), Offset(x, size.height + AXIS_GAP.toPx()), 3.dp.toPx())
            },
        )
        if (bar != null) Box(bar, contentAlignment = Alignment.Center) { EventName(event) }
        if (onMove != null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .pointerInput(fields) { detectTapGestures { moveTo(it.x) } }
                    .draggable(
                        state = rememberDraggableState { delta ->
                            finger += delta
                            moveTo(finger)
                        },
                        orientation = Orientation.Horizontal,
                        onDragStarted = {
                            finger = it.x
                            moveTo(it.x)
                        },
                        onDragStopped = { finger = Float.NaN },
                    ),
            )
        }
    }
}

/** Covers the line of the moment behind it, and shrinks rather than breaks. */
@Composable
private fun EventName(event: String) {
    val palette = LocalPalette.current
    BasicText(
        text = event,
        modifier = Modifier.padding(horizontal = 2.dp).background(palette.hero).padding(horizontal = 2.dp),
        style = MaterialTheme.typography.labelLarge.copy(color = palette.onHero),
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = 5.sp, maxFontSize = 16.sp, stepSize = 0.5.sp),
    )
}

/**
 * Under quarters of the axis. Enlarged labels take turns in two rows, because they would run into each other. Then
 * the first and the last one also keep to the edges of their quarters, because in the middle, under their marks, they could
 * reach the frame around the axis.
 */
@Composable
internal fun AxisLabels(labels: List<String>, color: Color) {
    val style = MaterialTheme.typography.labelMedium
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fits = fitInOneRow(labels, style, maxWidth - LABELS_SIDE * 2, 0.dp, 2.dp)
        val rowHeight = with(LocalDensity.current) { style.lineHeight.toDp() }
        Row(Modifier.padding(horizontal = LABELS_SIDE)) {
            labels.forEachIndexed { index, label ->
                val align = when {
                    fits -> Alignment.CenterHorizontally
                    index == 0 -> Alignment.Start
                    index == labels.lastIndex -> Alignment.End
                    else -> Alignment.CenterHorizontally
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(width = 2.dp, height = 8.dp).background(color))
                    Text(
                        text = label,
                        color = color,
                        style = style,
                        softWrap = false,
                        modifier = Modifier
                            .align(align)
                            .padding(top = if (fits || index % 2 == 0) 0.dp else rowHeight)
                            .wrapContentWidth(align = align, unbounded = true),
                    )
                }
            }
        }
    }
}

/** The places of the three fields on an axis of [width]. */
private data class AxisFields(val width: Dp) {
    private val side = width * SIDE_PART
    private val middle = width - (side + FIELD_GAP) * 2

    fun width(field: TimePosition): Dp = if (field == TimePosition.DURING) middle else side

    fun start(field: TimePosition): Dp = when (field) {
        TimePosition.BEFORE -> 0.dp
        TimePosition.DURING -> side + FIELD_GAP
        TimePosition.AFTER -> width - side
    }

    fun nearest(x: Dp): TimePosition = when {
        x < side + FIELD_GAP / 2 -> TimePosition.BEFORE
        x > width - side - FIELD_GAP / 2 -> TimePosition.AFTER
        else -> TimePosition.DURING
    }
}

/** The tense of the sentence at this position. */
private val TimePosition.category: VerbCategory
    get() = when (this) {
        TimePosition.BEFORE -> VerbCategory.PLUPERFECT
        TimePosition.DURING -> VerbCategory.IMPERFECT
        TimePosition.AFTER -> VerbCategory.PRETERITE
    }

private val PreviewScene = TimelineScene(
    id = "cena", titlePl = "Kiedy była kolacja?", anchorLabelPl = "21:30 · przychodzi Ana", eventLabelPl = "kolacja",
    axisLabels = listOf("20:00", "21:00", "22:00", "23:00"),
    before = TimelineVariant(
        "przed Aną",
        GrammarExample("Cuando llegó Ana, ya habíamos cenado.", 21, 36, "Kiedy przyszła Ana, byliśmy już po kolacji.", "Wcześniej."),
    ),
    during = TimelineVariant(
        "w trakcie",
        GrammarExample("Cuando llegó Ana, cenábamos.", 18, 27, "Kiedy przyszła Ana, jedliśmy kolację.", "Tło, więc imperfecto."),
    ),
    after = TimelineVariant(
        "po Anie",
        GrammarExample("Cuando llegó Ana, cenamos.", 18, 25, "Kiedy przyszła Ana, zjedliśmy kolację.", "Później."),
    ),
)

@Preview(locale = "pl", heightDp = 900)
@Composable
private fun TimeSliderPreview() = SpanigationTheme(darkTheme = false) {
    InfoCard("Suwak czasu") { TimeSliderBlock(GrammarBlock.TimeSlider(listOf(PreviewScene)), listen = {}, onStopListening = {}) }
}

@Preview(locale = "pl", widthDp = 320, heightDp = 1600, fontScale = 2f)
@Composable
private fun TimeSliderLargeTextPreview() = SpanigationTheme(darkTheme = true) {
    InfoCard("Suwak czasu") { TimeSliderBlock(GrammarBlock.TimeSlider(listOf(PreviewScene)), listen = {}, onStopListening = {}) }
}
