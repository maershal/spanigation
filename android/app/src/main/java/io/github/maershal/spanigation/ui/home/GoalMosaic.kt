package io.github.maershal.spanigation.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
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
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.progress.DailyGoal
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.Palette

private const val COLUMNS = 5
private val TILE = 40.dp

/** A low wall, which leaves room for enlarged text. */
private const val LOW_COLUMNS = 10
private val LOW_TILE = 24.dp

/** Goal of the day on the hero of "Dzisiaj": the answers lay a wall of tiles. One sentence for a screen reader. */
@Composable
internal fun GoalMosaic(goal: DailyGoal, streak: Int?) {
    val label = stringResource(if (goal.isReached) R.string.goal_strip_reached else R.string.goal_strip, goal.answers, goal.goal)
    val streakLabel = streak?.takeIf { it > 0 }?.let {
        stringResource(R.string.today_streak, stringResource(polishPlural(it, R.string.days_one, R.string.days_many, R.string.days_many), it))
    }
    val description = listOfNotNull(label, streakLabel).joinToString(". ")
    val sentence = Modifier.clearAndSetSemantics { contentDescription = description }
    if (LocalDensity.current.fontScale > STACKING_SCALE) {
        Column(sentence, Arrangement.spacedBy(12.dp)) {
            Tiles(goal.tiles, LOW_COLUMNS, LOW_TILE)
            Numbers(goal, streakLabel)
        }
    } else {
        Row(sentence, Arrangement.spacedBy(18.dp), Alignment.CenterVertically) {
            Tiles(goal.tiles, COLUMNS, TILE)
            Numbers(goal, streakLabel)
        }
    }
}

@Composable
private fun Numbers(goal: DailyGoal, streak: String?) {
    val palette = LocalPalette.current
    Column {
        Text(goal.answers.toString(), style = MaterialTheme.typography.displayLarge, maxLines = 1, softWrap = false)
        Text(stringResource(R.string.today_goal_of, goal.goal), style = MaterialTheme.typography.titleMedium)
        if (streak != null) {
            Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_flame), contentDescription = null, Modifier.size(20.dp), tint = palette.accent)
                Text(streak, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun Tiles(done: Int, columns: Int, tile: Dp) {
    val palette = LocalPalette.current
    val star = remember { Path() }
    val rows = DailyGoal.TILES / columns
    Canvas(Modifier.size(tile * columns, tile * rows).clip(RoundedCornerShape(14.dp))) {
        val side = size.width / columns
        for (index in 0 until DailyGoal.TILES) {
            translate(left = side * (index % columns), top = side * (index / columns)) {
                if (index < done) glazedTile(side, palette, star) else emptyTile(side, palette)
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

/** Quarters of a circle in the corners join with those of the neighbours. */
private fun DrawScope.glazedTile(side: Float, palette: Palette, star: Path) {
    clipRect(right = side, bottom = side) {
        drawRect(Color.White, size = Size(side, side))
        for (x in listOf(0f, side)) for (y in listOf(0f, side)) drawCircle(palette.hero, side * 0.375f, Offset(x, y))
        val middle = side / 2
        val far = side * 0.325f
        val near = side * 0.0875f
        star.rewind()
        star.moveTo(middle, middle - far)
        star.quadraticTo(middle + near, middle - near, middle + far, middle)
        star.quadraticTo(middle + near, middle + near, middle, middle + far)
        star.quadraticTo(middle - near, middle + near, middle - far, middle)
        star.quadraticTo(middle - near, middle - near, middle, middle - far)
        star.close()
        drawPath(star, palette.accent)
        drawCircle(palette.hero, side * 0.075f, Offset(middle, middle))
    }
}
