package io.github.maershal.spanigation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.theme.LocalPalette

/** The signs are laid out on a square of this side and scaled to the tile. */
private const val GRID = 32f
private const val LINE = 2.4f

/** The sign of a tense. Only a decoration next to its name, so a screen reader passes over it. */
@Composable
fun TenseTile(
    category: VerbCategory,
    size: Dp = 40.dp,
    background: Color = LocalPalette.current.hero,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPalette.current
    Box(
        modifier
            .clearAndSetSemantics {}
            .size(size)
            .clip(RoundedCornerShape(size * 0.25f))
            .background(background)
            .drawBehind { drawTenseMarks(category, this.size.minDimension, palette.onHero, palette.accent, background) },
    )
}

/** A [TenseTile] in front of [content], or above it when enlarged text needs the whole width. */
@Composable
internal fun WithTenseTile(category: VerbCategory, size: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (LocalDensity.current.fontScale > STACKING_SCALE) {
        Column(modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
            TenseTile(category, size)
            content()
        }
    } else {
        Row(modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            TenseTile(category, size)
            Box(Modifier.weight(1f)) { content() }
        }
    }
}

/** The star of the tiles in the goal of the day. [far] is the length of its arms. */
internal fun Path.setFourPointStar(center: Offset, far: Float) {
    val near = far * 0.27f
    val (x, y) = center
    rewind()
    moveTo(x, y - far)
    quadraticTo(x + near, y - near, x + far, y)
    quadraticTo(x + near, y + near, x, y + far)
    quadraticTo(x - near, y + near, x - far, y)
    quadraticTo(x - near, y - near, x, y - far)
    close()
}

/**
 * Draws the sign of [category] on a square of [side], without the square itself.
 * A star in the colour [now] is the present moment, a dot an event, a wave something that lasted, and an outline
 * something wished or doubted. Whatever lies under an outline is covered with [background].
 */
internal fun DrawScope.drawTenseMarks(category: VerbCategory, side: Float, ink: Color, now: Color, background: Color) {
    clipRect(right = side, bottom = side) {
        TensePen(this, side / GRID, ink, now, background).draw(category)
    }
}

private class TensePen(
    private val scope: DrawScope,
    private val unit: Float,
    private val ink: Color,
    private val now: Color,
    private val background: Color,
) {
    private val path = Path()

    fun draw(category: VerbCategory) = when (category) {
        VerbCategory.PRESENT -> star(16f, 16f, 12f)
        VerbCategory.PRETERITE -> {
            dot(7.5f, 16f, 4.5f)
            star(24f, 16f, 6.5f)
        }
        VerbCategory.IMPERFECT -> {
            wave(from = -5f, halves = 4, half = 5f, y = 16f, height = 4f)
            star(24.5f, 16f, 6.5f)
        }
        VerbCategory.PERFECT -> {
            line(8f, 16f, 22f, 16f)
            dot(8f, 16f, 4.5f)
            star(24f, 16f, 6.5f)
        }
        VerbCategory.PLUPERFECT -> {
            dot(6.5f, 16f, 4.5f)
            ring(15.5f, 16f, 2.5f)
            star(25f, 16f, 5.5f)
        }
        VerbCategory.FUTURE -> {
            star(8f, 16f, 6.5f)
            dot(24.5f, 16f, 4.5f)
        }
        VerbCategory.FUTURE_PERFECT -> {
            star(7f, 16f, 5.5f)
            dot(18f, 16f, 4f)
            line(27f, 8.5f, 27f, 23.5f)
        }
        VerbCategory.CONDITIONAL -> {
            curve(9f, 23f, 20f, 21f, 23f, 9f)
            dot(23f, 9f, 4.5f)
            star(9f, 23f, 6.5f)
        }
        VerbCategory.CONDITIONAL_PERFECT -> {
            curve(23f, 23f, 12f, 21f, 9f, 9f)
            dot(9f, 9f, 4.5f)
            star(23f, 23f, 6.5f)
        }
        VerbCategory.SUBJUNCTIVE_PRESENT -> star(16f, 16f, 11.5f, isHollow = true)
        VerbCategory.SUBJUNCTIVE_PERFECT -> {
            line(8f, 16f, 22f, 16f)
            ring(8f, 16f, 4f)
            star(23.5f, 16f, 7f, isHollow = true)
        }
        // No wave: hablara stands for hablaba as well as for hablé.
        VerbCategory.SUBJUNCTIVE_IMPERFECT -> {
            ring(8f, 16f, 4f)
            star(23.5f, 16f, 7f, isHollow = true)
        }
        VerbCategory.SUBJUNCTIVE_PLUPERFECT -> {
            ring(5.5f, 16f, 3.5f)
            ring(13.8f, 16f, 2.2f)
            star(24.7f, 16f, 6f, isHollow = true)
        }
        VerbCategory.COMMAND -> arrowhead(isHollow = false)
        VerbCategory.PROHIBITION -> {
            arrowhead(isHollow = true)
            line(7f, 26f, 25f, 6f, background, LINE * 1.9f)
            line(7f, 26f, 25f, 6f, now)
        }
        VerbCategory.GERUND -> wave(from = -8f, halves = 6, half = 8f, y = 16f, height = 5f)
        VerbCategory.PARTICIPLE -> dot(16f, 16f, 7f)
        VerbCategory.GOING_TO -> {
            star(8f, 16f, 6.5f)
            line(17f, 16f, 27.5f, 16f)
            line(23f, 11.5f, 27.5f, 16f)
            line(23f, 20.5f, 27.5f, 16f)
        }
        VerbCategory.PROGRESSIVE -> {
            wave(from = -8f, halves = 6, half = 8f, y = 24.5f, height = 3f)
            star(16f, 11f, 7.5f)
        }
        VerbCategory.JUST_DONE -> {
            dot(12f, 16f, 4.5f)
            star(24f, 16f, 6.5f)
        }
    }

    private fun at(x: Float, y: Float) = Offset(x * unit, y * unit)

    private fun stroke(width: Float = LINE) = Stroke(width * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)

    private fun star(x: Float, y: Float, far: Float, isHollow: Boolean = false) {
        path.setFourPointStar(at(x, y), far * unit)
        if (isHollow) {
            scope.drawPath(path, background)
            scope.drawPath(path, now, style = stroke(LINE * 0.8f))
        } else {
            scope.drawPath(path, now)
        }
    }

    private fun dot(x: Float, y: Float, radius: Float) = scope.drawCircle(ink, radius * unit, at(x, y))

    private fun ring(x: Float, y: Float, radius: Float) {
        scope.drawCircle(background, radius * unit, at(x, y))
        scope.drawCircle(ink, radius * unit, at(x, y), style = stroke(LINE * 0.8f))
    }

    private fun line(fromX: Float, fromY: Float, toX: Float, toY: Float, color: Color = ink, width: Float = LINE) =
        scope.drawLine(color, at(fromX, fromY), at(toX, toY), width * unit, StrokeCap.Round)

    private fun curve(fromX: Float, fromY: Float, bendX: Float, bendY: Float, toX: Float, toY: Float) {
        path.rewind()
        path.moveTo(fromX * unit, fromY * unit)
        path.quadraticTo(bendX * unit, bendY * unit, toX * unit, toY * unit)
        scope.drawPath(path, ink, style = stroke())
    }

    /** Whole half-waves, starting outside the tile, so that the edge cuts the line and not its round end. */
    private fun wave(from: Float, halves: Int, half: Float, y: Float, height: Float) {
        path.rewind()
        path.moveTo(from * unit, y * unit)
        repeat(halves) { index ->
            val start = from + half * index
            // The curve reaches half way to its control point.
            val bend = if (index % 2 == 0) y - height * 2 else y + height * 2
            path.quadraticTo((start + half / 2) * unit, bend * unit, (start + half) * unit, y * unit)
        }
        scope.drawPath(path, ink, style = stroke())
    }

    private fun arrowhead(isHollow: Boolean) {
        path.rewind()
        path.moveTo(11f * unit, 8f * unit)
        path.lineTo(24f * unit, 16f * unit)
        path.lineTo(11f * unit, 24f * unit)
        path.close()
        if (!isHollow) scope.drawPath(path, ink)
        scope.drawPath(path, ink, style = stroke())
    }
}
