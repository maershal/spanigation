package io.github.maershal.spanigation.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.learning.Availability
import io.github.maershal.spanigation.domain.learning.CefrBandProgress
import io.github.maershal.spanigation.domain.learning.CefrEstimate
import io.github.maershal.spanigation.domain.learning.ProgressPeriod
import io.github.maershal.spanigation.domain.learning.ProgressStats
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.fitInOneRow
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.theme.LocalPalette
import kotlin.math.roundToInt

/** A screen reader hears [spoken] instead of the three texts if there is one. */
private class KeyNumber(val value: String, val label: String, val note: String, val spoken: String? = null)

/** The streak, the share of good answers in [period] and the finished rounds, in as many columns as their words allow. */
@Composable
internal fun KeyNumbers(stats: ProgressStats, period: ProgressPeriod) {
    val percent = stats.results.overall.percent
    val numbers = listOf(
        KeyNumber(
            stats.streak.current.toString(), stringResource(R.string.progress_kpi_streak),
            stringResource(R.string.progress_kpi_best, stats.streak.best),
        ),
        KeyNumber(
            percent?.let { "$it%" } ?: "—", stringResource(R.string.progress_kpi_accuracy), stringResource(period.label),
            spoken = if (percent == null) stringResource(R.string.progress_period_empty) else null,
        ),
        KeyNumber(
            stats.completedRounds.toString(), stringResource(R.string.progress_kpi_rounds),
            stringResource(R.string.progress_kpi_answers, stats.totalAnswers),
            spoken = stringResource(R.string.progress_kpi_rounds_spoken, stats.completedRounds, stats.totalAnswers),
        ),
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val style = MaterialTheme.typography.titleSmall
        // The longest single words, because only between words may a line break.
        val words = numbers.flatMap { "${it.label} ${it.note}".split(' ') }
        val hasRoom = maxWidth >= 320.dp && LocalDensity.current.fontScale <= STACKING_SCALE
        val columns = when {
            hasRoom && fitInOneRow(words, style, maxWidth, GAP, PADDING, columns = 3) -> 3
            fitInOneRow(words, style, maxWidth, GAP, PADDING, columns = 2) -> 2
            else -> 1
        }
        Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
            for (row in numbers.chunked(columns)) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(GAP)) {
                    for (number in row) KeyTile(number, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun KeyTile(number: KeyNumber, modifier: Modifier) {
    Surface(
        modifier = modifier.semantics(mergeDescendants = true) { if (number.spoken != null) contentDescription = number.spoken },
        shape = MaterialTheme.shapes.small,
        color = LocalPalette.current.card,
    ) {
        Column(Modifier.padding(PADDING)) {
            Text(number.value, style = MaterialTheme.typography.headlineSmall)
            Text(number.label, style = MaterialTheme.typography.titleSmall)
            Secondary(number.note)
        }
    }
}

private val GAP = 8.dp
private val PADDING = 12.dp

/** What part of the material of each level is known. Always says that it is no exam and what the app does not have yet. */
@Composable
internal fun CefrCard(estimate: CefrEstimate) {
    InfoCard {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.progress_cefr_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            if (estimate.estimatedLevel != null) {
                Surface(shape = MaterialTheme.shapes.small, color = LocalPalette.current.selection) {
                    Text(
                        text = stringResource(R.string.progress_cefr_estimate, estimate.estimatedLevel.name),
                        color = LocalPalette.current.primary,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }
        }
        CefrBar(estimate.bands)
        Text(stringResource(R.string.progress_cefr_note), style = MaterialTheme.typography.bodyMedium)
        Secondary(stringResource(R.string.progress_cefr_beyond))
    }
}

@Composable
private fun CefrBar(bands: List<CefrBandProgress>) {
    val palette = LocalPalette.current
    val outline = MaterialTheme.colorScheme.outline
    val parts = bands.map { band ->
        val percent = (band.fraction * 100).roundToInt()
        when (band.availability) {
            Availability.FULL -> stringResource(R.string.progress_cefr_band, band.level.name, percent)
            Availability.PARTIAL -> stringResource(R.string.progress_cefr_band_partial, band.level.name, percent)
            Availability.OUTSIDE_BASE -> stringResource(R.string.progress_cefr_band_outside, band.level.name)
        }
    }
    val spoken = stringResource(R.string.progress_cefr_bar_spoken, parts.joinToString(", "))
    Column(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Canvas(Modifier.fillMaxWidth().height(12.dp)) {
            val gap = 2.dp.toPx()
            val width = (size.width - gap * (bands.size - 1)) / bands.size
            bands.forEachIndexed { index, band ->
                val place = Rect(Offset(index * (width + gap), 0f), Size(width, size.height))
                when (band.availability) {
                    Availability.OUTSIDE_BASE -> drawHatched(place, outline)
                    else -> drawShare(place, band.fraction, palette.selection, palette.primary)
                }
                if (band.availability != Availability.FULL) drawFrame(place, outline, band.availability == Availability.PARTIAL)
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(2.dp)) {
            for (band in bands) {
                Text(
                    text = band.level.name,
                    color = palette.secondaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private val CORNER = 4.dp

private fun DrawScope.drawShare(place: Rect, share: Float, empty: Color, full: Color) {
    val corner = CornerRadius(CORNER.toPx())
    drawRoundRect(empty, place.topLeft, place.size, corner)
    if (share <= 0f) return
    val end = place.left + maxOf(place.width * share.coerceAtMost(1f), 4.dp.toPx())
    clipRect(right = end) { drawRoundRect(full, place.topLeft, place.size, corner) }
}

private fun DrawScope.drawHatched(place: Rect, color: Color) {
    val shape = Path().apply { addRoundRect(RoundRect(place, CornerRadius(CORNER.toPx()))) }
    clipPath(shape) {
        var x = place.left - place.height
        while (x < place.right) {
            drawLine(color.copy(alpha = 0.35f), Offset(x, place.bottom), Offset(x + place.height, place.top), 1.dp.toPx())
            x += 5.dp.toPx()
        }
    }
}

private fun DrawScope.drawFrame(place: Rect, color: Color, isDashed: Boolean) {
    val line = 1.dp.toPx()
    val dash = 3.dp.toPx()
    drawRoundRect(
        color = color,
        topLeft = place.topLeft + Offset(line / 2, line / 2),
        size = Size(place.width - line, place.height - line),
        cornerRadius = CornerRadius(CORNER.toPx()),
        style = Stroke(line, pathEffect = if (isDashed) PathEffect.dashPathEffect(floatArrayOf(dash, dash)) else null),
    )
}
