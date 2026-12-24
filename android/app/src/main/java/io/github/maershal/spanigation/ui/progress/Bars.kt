package io.github.maershal.spanigation.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.ui.theme.LocalPalette

private val BarShape = RoundedCornerShape(4.dp)

/** Only for the eye: the text next to it has to say the same. Anything above zero stays visible. */
@Composable
internal fun ShareBar(part: Int, whole: Int, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    Box(modifier.fillMaxWidth().height(8.dp).clip(BarShape).background(palette.selection)) {
        if (part > 0 && whole > 0) {
            val share = (part.toFloat() / whole).coerceAtMost(1f)
            Box(Modifier.fillMaxWidth(share).widthIn(min = 4.dp).fillMaxHeight().clip(BarShape).background(palette.primary))
        }
    }
}

/** A label, its value and a bar below them, read as one element. */
@Composable
internal fun BarRow(label: AnnotatedString, value: String, part: Int, whole: Int) {
    Column(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontWeight = FontWeight.Bold)
        }
        ShareBar(part, whole)
    }
}

/** The goal in one line for the screen "Dzisiaj". */
@Composable
fun GoalStrip(goal: DailyGoal) {
    Column(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val label = if (goal.isReached) R.string.goal_strip_reached else R.string.goal_strip
        Text(
            text = stringResource(label, goal.answers, goal.goal),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ShareBar(goal.answers, goal.goal)
    }
}
