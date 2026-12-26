package io.github.maershal.spanigation.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.ui.theme.LocalPalette

private val BarShape = RoundedCornerShape(4.dp)

/**
 * Only for the eye: the text next to it has to say the same. Anything above zero stays visible.
 * A line across the bar marks the [target] share. It is taller than the bar, because on the filled part alone it would hardly show.
 */
@Composable
internal fun ShareBar(part: Int, whole: Int, modifier: Modifier = Modifier, target: Float? = null) {
    val palette = LocalPalette.current
    val bar = @Composable { barModifier: Modifier ->
        Box(barModifier.fillMaxWidth().height(8.dp).clip(BarShape).background(palette.selection)) {
            if (part > 0 && whole > 0) {
                val share = (part.toFloat() / whole).coerceAtMost(1f)
                Box(Modifier.fillMaxWidth(share).widthIn(min = 4.dp).fillMaxHeight().clip(BarShape).background(palette.primary))
            }
        }
    }
    if (target == null) {
        bar(modifier)
    } else {
        Box(
            modifier.fillMaxWidth().height(12.dp).drawWithContent {
                drawContent()
                val line = 2.dp.toPx()
                val start = if (layoutDirection == LayoutDirection.Ltr) size.width * target else size.width * (1 - target)
                drawRect(palette.text, Offset(start - line / 2, 0f), Size(line, size.height))
            },
            contentAlignment = Alignment.CenterStart,
        ) { bar(Modifier) }
    }
}

/** A label, its value and a bar below them. They are read as one element, on their own or with the row that [isInRow]. */
@Composable
internal fun BarRow(
    label: AnnotatedString,
    value: String,
    part: Int,
    whole: Int,
    target: Float? = null,
    isInRow: Boolean = false,
) {
    Column(
        modifier = if (isInRow) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, Modifier.padding(end = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontWeight = FontWeight.Bold)
        }
        ShareBar(part, whole, target = target)
    }
}

/**
 * Forms to correct, corrected lately and corrected for good, side by side. The same numbers stand below with the colours,
 * so that no colour is the only difference. At least one of the numbers has to be above zero.
 */
@Composable
internal fun ThreePartBar(toClear: Int, fresh: Int, steady: Int) {
    val palette = LocalPalette.current
    val parts = listOf(
        Triple(toClear, palette.error, stringResource(R.string.smart_part_to_clear, toClear)),
        Triple(fresh, palette.help, stringResource(R.string.smart_part_fresh, fresh)),
        Triple(steady, palette.success, stringResource(R.string.smart_part_steady, steady)),
    )
    val spoken = stringResource(R.string.smart_mistakes_bar_spoken, toClear, fresh, steady)
    val whole = toClear + fresh + steady
    Column(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(8.dp), Arrangement.spacedBy(2.dp)) {
            for ((count, color) in parts) {
                // The smallest part stays visible next to hundreds of forms.
                if (count > 0) Box(Modifier.weight(maxOf(count.toFloat(), whole * 0.02f)).fillMaxHeight().clip(BarShape).background(color))
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for ((_, color, label) in parts) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(14.dp).background(color, BarShape))
                    Secondary(label)
                }
            }
        }
    }
}
