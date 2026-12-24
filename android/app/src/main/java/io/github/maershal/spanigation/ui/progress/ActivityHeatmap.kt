package io.github.maershal.spanigation.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.learning.ActivityMap
import io.github.maershal.spanigation.ui.polishDay
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.Palette

private val GAP = 3.dp
private val MAX_CELL = 24.dp
private val CORNER = 4.dp

/** One hue, from the colour of an empty day to the strongest one. */
private fun Palette.shade(level: Int): Color = lerp(selection, primary, level / ActivityMap.LEVELS.toFloat())

/** Weeks stand side by side, Monday at the top. The sentence above says the same to a screen reader, so the grid is silent. */
@Composable
internal fun ActivityHeatmap(activity: ActivityMap, goal: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.activity_summary, activity.activeDays, ActivityMap.DAYS, activity.answers))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val weeks = activity.weeks
            val cell = minOf((maxWidth - GAP * (weeks.size - 1)) / weeks.size, MAX_CELL)
            Grid(activity, goal, Modifier.size((cell + GAP) * weeks.size - GAP, (cell + GAP) * 7 - GAP))
        }
        Secondary(stringResource(R.string.activity_range, polishDay(activity.firstDay), polishDay(activity.today)))
        Legend()
    }
}

@Composable
private fun Grid(activity: ActivityMap, goal: Int, modifier: Modifier) {
    val palette = LocalPalette.current
    Canvas(modifier) {
        val gap = GAP.toPx()
        val cell = (size.height - gap * 6) / 7
        val corner = CornerRadius(CORNER.toPx())
        activity.weeks.forEachIndexed { column, week ->
            week.forEachIndexed { row, day ->
                if (day != null) {
                    val place = Offset(column * (cell + gap), row * (cell + gap))
                    drawRoundRect(palette.shade(activity.level(day, goal)), place, Size(cell, cell), corner)
                    if (day == activity.today) {
                        val line = 2.dp.toPx()
                        drawRoundRect(
                            palette.text, place + Offset(line / 2, line / 2), Size(cell - line, cell - line), corner, Stroke(line),
                        )
                    }
                }
            }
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
