package io.github.maershal.spanigation.ui.home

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
import androidx.compose.runtime.remember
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
import io.github.maershal.spanigation.ui.drawTenseMarks
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.progress.DailyGoal
import io.github.maershal.spanigation.ui.setFourPointStar
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.Palette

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

/**
 * Goal of the day on the hero of "Dzisiaj" and of a finished round: the answers lay a wall of tiles. [tileTenses] are
 * the tenses that the tiles show; one without a tense has the plain star. One sentence for a screen reader.
 */
@Composable
internal fun GoalMosaic(goal: DailyGoal, streak: Int?, tileTenses: List<VerbCategory?> = emptyList()) {
    val label = stringResource(if (goal.isReached) R.string.goal_strip_reached else R.string.goal_strip, goal.answers, goal.goal)
    val streakLabel = streak?.takeIf { it > 0 }?.let {
        stringResource(R.string.today_streak, stringResource(polishPlural(it, R.string.days_one, R.string.days_many, R.string.days_many), it))
    }
    val description = listOfNotNull(label, streakLabel).joinToString(". ")
    val sentence = Modifier.clearAndSetSemantics { contentDescription = description }
    if (LocalDensity.current.fontScale > STACKING_SCALE) {
        Column(sentence, Arrangement.spacedBy(12.dp)) {
            Tiles(goal.tiles, tileTenses, LOW_COLUMNS, LOW_TILE)
            Numbers(goal, streakLabel)
        }
    } else {
        BoxWithConstraints(sentence) {
            val tile = ((maxWidth - GAP - NUMBERS) / COLUMNS).coerceIn(LOW_TILE, TILE)
            Row(horizontalArrangement = Arrangement.spacedBy(GAP), verticalAlignment = Alignment.CenterVertically) {
                Tiles(goal.tiles, tileTenses, COLUMNS, tile)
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

@Composable
private fun Tiles(done: Int, tenses: List<VerbCategory?>, columns: Int, tile: Dp) {
    val palette = LocalPalette.current
    val path = remember { Path() }
    val rows = DailyGoal.TILES / columns
    Canvas(Modifier.size(tile * columns, tile * rows).clip(RoundedCornerShape(14.dp))) {
        val side = size.width / columns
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
