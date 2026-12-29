package io.github.maershal.spanigation.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.ui.LocalEffects
import io.github.maershal.spanigation.ui.drawTenseMarks
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.progress.DailyGoal
import io.github.maershal.spanigation.ui.setFourPointStar
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.Palette
import kotlin.math.roundToInt

private const val COLUMNS = 5
private val TILE = 40.dp

/** A low wall, which leaves room for enlarged text. */
private const val LOW_COLUMNS = 10
private val LOW_TILE = 24.dp

/** The least room for the numbers beside the wall: the longest of their words. The tiles get smaller to leave it. */
private val NUMBERS = 104.dp
private val GAP = 18.dp

/** Radius of the circles between tiles, as a part of the tile. Signs of tenses need a little more room than the star. */
private const val CIRCLE = 0.375f
private const val CIRCLE_WITH_SIGNS = 0.345f
private const val SIGN = 0.8f

private const val MILLIS_FOR_TILE = 110

/**
 * Goal of the day on the hero of "Dzisiaj" and of a finished round: the answers lay a wall of tiles. [tileTenses] are
 * the tenses that the tiles show; one without a tense has the plain star. One sentence for a screen reader.
 * Tiles above [laidBefore] arrive one after another, once.
 */
@Composable
internal fun GoalMosaic(
    goal: DailyGoal,
    streak: Int?,
    tileTenses: List<VerbCategory?> = emptyList(),
    laidBefore: Int = goal.tiles,
) {
    val laid = laidTiles(laidBefore, goal.tiles)
    val label = stringResource(if (goal.isReached) R.string.goal_strip_reached else R.string.goal_strip, goal.answers, goal.goal)
    val streakLabel = streak?.takeIf { it > 0 }?.let {
        stringResource(R.string.today_streak, stringResource(polishPlural(it, R.string.days_one, R.string.days_many, R.string.days_many), it))
    }
    val description = listOfNotNull(label, streakLabel).joinToString(". ")
    val sentence = Modifier.clearAndSetSemantics { contentDescription = description }
    if (LocalDensity.current.fontScale > STACKING_SCALE) {
        Column(sentence, Arrangement.spacedBy(12.dp)) {
            Tiles(laid, tileTenses, LOW_COLUMNS, LOW_TILE)
            Numbers(goal, streakLabel)
        }
    } else {
        BoxWithConstraints(sentence) {
            val tile = ((maxWidth - GAP - NUMBERS) / COLUMNS).coerceIn(LOW_TILE, TILE)
            Row(horizontalArrangement = Arrangement.spacedBy(GAP), verticalAlignment = Alignment.CenterVertically) {
                Tiles(laid, tileTenses, COLUMNS, tile)
                Numbers(goal, streakLabel)
            }
        }
    }
}

@Composable
private fun Numbers(goal: DailyGoal, streak: String?) {
    val palette = LocalPalette.current
    Column {
        Text(goal.answers.toString(), style = MaterialTheme.typography.displayLarge, maxLines = 1, softWrap = false)
        Text(
            text = if (goal.isReached) stringResource(R.string.today_goal_reached) else stringResource(R.string.today_goal_of, goal.goal),
            style = MaterialTheme.typography.titleMedium,
        )
        if (streak != null) {
            Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_flame), contentDescription = null, Modifier.size(20.dp), tint = palette.accent)
                Text(streak, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** How many tiles are on the wall now. The part after the point is the one on its way. */
@Composable
private fun laidTiles(before: Int, now: Int): () -> Float {
    var hasArrived by rememberSaveable { mutableStateOf(false) }
    val laid = remember { Animatable(before.toFloat()) }
    if (hasArrived || before >= now || !LocalEffects.current) return { now.toFloat() }
    LaunchedEffect(now) {
        laid.animateTo(now.toFloat(), tween(((now - laid.value) * MILLIS_FOR_TILE).roundToInt(), delayMillis = 250, easing = LinearEasing))
        hasArrived = true
    }
    return { laid.value.coerceAtMost(now.toFloat()) }
}

/** [laid] is read only while drawing, so that a moving tile does not compose the screen again. */
@Composable
private fun Tiles(laid: () -> Float, tenses: List<VerbCategory?>, columns: Int, tile: Dp) {
    val palette = LocalPalette.current
    val path = remember { Path() }
    val rows = DailyGoal.TILES / columns
    Canvas(Modifier.size(tile * columns, tile * rows).clip(RoundedCornerShape(14.dp))) {
        val side = size.width / columns
        val done = laid().toInt()
        fun DrawScope.eachTile(indices: IntRange, draw: DrawScope.(index: Int) -> Unit) {
            for (index in indices) translate(side * (index % columns), side * (index / columns)) { draw(index) }
        }
        val radius = side * if (tenses.any { it != null }) CIRCLE_WITH_SIGNS else CIRCLE
        // As one surface, because edges of neighbours between two pixels would leave hair lines.
        val wholeRows = side * (done / columns)
        path.rewind()
        path.moveTo(0f, 0f)
        path.lineTo(size.width, 0f)
        path.lineTo(size.width, wholeRows)
        path.lineTo(side * (done % columns), wholeRows)
        path.lineTo(side * (done % columns), wholeRows + side)
        path.lineTo(0f, wholeRows + side)
        path.close()
        clipPath(path) {
            drawRect(Color.White)
            for (row in 0..rows) for (column in 0..columns) drawCircle(palette.hero, radius, Offset(side * column, side * row))
        }
        eachTile(0 until done) { index ->
            val tense = tenses.getOrNull(index)
            if (tense == null) star(side, palette, path) else sign(tense, side, radius, palette, path)
        }
        eachTile(done until DailyGoal.TILES) { emptyTile(side, palette) }
        val arrived = laid() - done
        if (arrived > 0f) {
            eachTile(done..done) { index ->
                scale(0.3f + 0.7f * FastOutSlowInEasing.transform(arrived), Offset(side / 2, side / 2)) {
                    clipRect(0f, 0f, side, side) {
                        drawRect(Color.White, size = Size(side, side))
                        for (x in listOf(0f, side)) for (y in listOf(0f, side)) drawCircle(palette.hero, radius, Offset(x, y))
                    }
                    val tense = tenses.getOrNull(index)
                    if (tense == null) star(side, palette, path) else sign(tense, side, radius, palette, path)
                }
            }
        }
    }
}

private fun DrawScope.emptyTile(side: Float, palette: Palette) {
    val inset = 1.dp.toPx()
    drawRoundRect(
        color = palette.heroLine.copy(alpha = 0.7f),
        topLeft = Offset(inset, inset),
        size = Size(side - inset * 2, side - inset * 2),
        cornerRadius = CornerRadius(3.dp.toPx()),
        style = Stroke(1.dp.toPx()),
    )
}

private fun DrawScope.star(side: Float, palette: Palette, path: Path) {
    val middle = Offset(side / 2, side / 2)
    path.setFourPointStar(middle, far = side * 0.325f)
    drawPath(path, palette.accent)
    drawCircle(palette.hero, side * 0.075f, middle)
}

/** A thin gap keeps the sign, which has the colour of the circles in the corners, from growing into them. */
private fun DrawScope.sign(tense: VerbCategory, side: Float, radius: Float, palette: Palette, corners: Path) {
    corners.rewind()
    for (x in listOf(0f, side)) for (y in listOf(0f, side)) corners.addOval(Rect(Offset(x, y), radius + side * 0.03f))
    val inset = side * (1 - SIGN) / 2
    clipPath(corners, ClipOp.Difference) {
        translate(inset, inset) { drawTenseMarks(tense, side * SIGN, palette.hero, palette.accent, Color.White) }
    }
}
