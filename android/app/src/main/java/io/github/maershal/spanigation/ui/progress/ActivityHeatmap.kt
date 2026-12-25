package io.github.maershal.spanigation.ui.progress

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.learning.ActivityMap
import io.github.maershal.spanigation.ui.polishDay
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.practice.QuietButton
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.Palette
import java.time.LocalDate

private val GAP = 3.dp
private val MAX_CELL = 24.dp
private val CORNER = 4.dp

/** Room for the outline of the chosen day, also at the edge: 1 dp of space and a line of 2 dp. */
private val RING_INSET = 3.dp

/** One hue, from the colour of an empty day to the strongest one. */
private fun Palette.shade(level: Int): Color = lerp(selection, primary, level / ActivityMap.LEVELS.toFloat())

/** The sides of a day of the grid and of the space around it, in pixels. */
private data class GridSizes(val cell: Float, val gap: Float, val inset: Float) {
    fun start(index: Int): Float = inset + index * (cell + gap)
}

private fun Density.gridSizes(height: Float): GridSizes {
    val gap = GAP.toPx()
    val inset = RING_INSET.toPx()
    return GridSizes((height - inset * 2 - gap * 6) / 7, gap, inset)
}

/** The day under a finger at ([x], [y]), or null between the days, outside of the grid and where a week has no day. */
internal fun dayAt(weeks: List<List<LocalDate?>>, x: Float, y: Float, cellPx: Float, gapPx: Float, insetPx: Float = 0f): LocalDate? {
    fun index(place: Float): Int? {
        val inside = place - insetPx
        if (inside < 0f) return null
        val index = (inside / (cellPx + gapPx)).toInt()
        return index.takeIf { inside - it * (cellPx + gapPx) < cellPx }
    }
    val column = index(x) ?: return null
    val row = index(y) ?: return null
    return weeks.getOrNull(column)?.getOrNull(row)
}

/**
 * Weeks stand side by side, Monday at the top. The days are too small to be the only way to their numbers, so the grid is
 * silent and a tap on it is just a shortcut: the sentence above and the buttons of [DayDetails] do the same for everyone.
 */
@Composable
internal fun ActivityHeatmap(activity: ActivityMap, goal: Int) {
    var selectedEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }
    // After midnight the chosen day may no longer be on the map.
    val selected = selectedEpochDay?.let(LocalDate::ofEpochDay)?.takeIf { it in activity.firstDay..activity.today }
    val onSelect = { day: LocalDate? -> selectedEpochDay = day?.toEpochDay() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.activity_summary, activity.activeDays, ActivityMap.DAYS, activity.answers))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val weeks = activity.weeks
            val cell = minOf((maxWidth - RING_INSET * 2 - GAP * (weeks.size - 1)) / weeks.size, MAX_CELL)
            val size = Modifier.size((cell + GAP) * weeks.size - GAP + RING_INSET * 2, (cell + GAP) * 7 - GAP + RING_INSET * 2)
            Grid(activity, goal, selected, onSelect, size)
        }
        if (selected == null) {
            QuietButton(R.string.activity_day_inspect, { onSelect(activity.today) })
        } else {
            DayDetails(activity, selected, onSelect)
        }
        Secondary(stringResource(R.string.activity_range, polishDay(activity.firstDay), polishDay(activity.today)))
        Legend()
    }
}

@Composable
private fun Grid(activity: ActivityMap, goal: Int, selected: LocalDate?, onSelect: (LocalDate?) -> Unit, modifier: Modifier) {
    val palette = LocalPalette.current
    val weeks = activity.weeks
    val chosen by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    val taps = Modifier.pointerInput(weeks) {
        detectTapGestures { place ->
            val sizes = gridSizes(size.height.toFloat())
            val day = dayAt(weeks, place.x, place.y, sizes.cell, sizes.gap, sizes.inset)
            if (day != null) select(day.takeIf { it != chosen })
        }
    }
    Canvas(modifier.then(taps)) {
        val sizes = gridSizes(size.height)
        val cell = sizes.cell
        val corner = CORNER.toPx()
        val line = 2.dp.toPx()

        /** An outline whose middle runs [distance] outside of the day, or inside if it is negative. */
        fun outline(color: Color, place: Offset, distance: Float, width: Float) = drawRoundRect(
            color = color,
            topLeft = place - Offset(distance, distance),
            size = Size(cell + distance * 2, cell + distance * 2),
            cornerRadius = CornerRadius(corner + distance),
            style = Stroke(width),
        )

        var ring: Offset? = null
        weeks.forEachIndexed { column, week ->
            week.forEachIndexed { row, day ->
                if (day != null) {
                    val place = Offset(sizes.start(column), sizes.start(row))
                    drawRoundRect(palette.shade(activity.level(day, goal)), place, Size(cell, cell), CornerRadius(corner))
                    if (day == activity.today) outline(palette.text, place, -line / 2, line)
                    if (day == selected) ring = place
                }
            }
        }
        // Last, because it takes all the space up to the days around it.
        ring?.let { place ->
            val space = 1.dp.toPx()
            outline(palette.card, place, space / 2, space)
            outline(palette.help, place, space + line / 2, line)
        }
    }
}

/** The number of answers of one day and the way to the days beside it. */
@Composable
private fun DayDetails(activity: ActivityMap, day: LocalDate, onSelect: (LocalDate) -> Unit) {
    val count = (activity.answersByDay[day] ?: 0).coerceAtLeast(0)
    val answers = polishPlural(count, R.string.activity_answers_one, R.string.activity_answers_few, R.string.activity_answers_many)
    val text = @Composable { modifier: Modifier ->
        Text(
            text = stringResource(R.string.activity_day_count, polishDay(day), stringResource(answers, count)),
            modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
    val previous = @Composable { DayButton(R.string.activity_day_prev, 180f, day.minusDays(1).takeIf { it >= activity.firstDay }, onSelect) }
    val next = @Composable { DayButton(R.string.activity_day_next, 0f, day.plusDays(1).takeIf { it <= activity.today }, onSelect) }
    if (LocalDensity.current.fontScale > STACKING_SCALE) {
        // Between the buttons a long word would break.
        Column(Modifier.fillMaxWidth()) {
            text(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                previous()
                next()
            }
        }
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            previous()
            text(Modifier.weight(1f))
            next()
        }
    }
}

/** At the end of the map there is no [day] to go to, and only the place of the button stays. */
@Composable
private fun DayButton(@StringRes label: Int, angle: Float, day: LocalDate?, onSelect: (LocalDate) -> Unit) {
    if (day == null) {
        Spacer(Modifier.size(48.dp))
    } else {
        IconButton({ onSelect(day) }, Modifier.size(48.dp)) {
            Icon(painterResource(R.drawable.ic_chevron_right), stringResource(label), Modifier.rotate(angle))
        }
    }
}

@Composable
private fun Legend() {
    val palette = LocalPalette.current
    val labels = listOf(
        R.string.activity_none, R.string.activity_little, R.string.activity_half, R.string.activity_goal, R.string.activity_double,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { level, label ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(14.dp).background(palette.shade(level), RoundedCornerShape(CORNER)))
                Secondary(stringResource(label))
            }
        }
    }
}

@Composable
internal fun Secondary(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
