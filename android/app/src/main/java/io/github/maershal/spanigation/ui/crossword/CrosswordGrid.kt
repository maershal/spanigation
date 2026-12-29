package io.github.maershal.spanigation.ui.crossword

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.exercises.CROSSWORD_SIZE
import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.LocalPalette

/** The most that a side of a cell takes on a wide screen. */
private val LARGEST = 52.dp
private val GAP = 1.5.dp

/**
 * On a narrow screen a cell is only about 32 dp wide, so the grid is a shortcut and the list of words is the way that always
 * works. A screen reader gets that list instead of the cells. Letters grow with the cells, not with the text of the phone,
 * because a larger one would not fit; the panel and the list repeat all that is here in the size that the player has chosen.
 */
@Composable
internal fun CrosswordGrid(board: CrosswordContent.Board, onTap: (CellPos) -> Unit, modifier: Modifier = Modifier) {
    val name = stringResource(R.string.crossword_grid)
    BoxWithConstraints(Modifier.fillMaxWidth(), Alignment.TopCenter) {
        val side = minOf(maxWidth / CROSSWORD_SIZE, LARGEST)
        Box(modifier.size(side * CROSSWORD_SIZE).clearAndSetSemantics { contentDescription = name }) {
            for ((position, cell) in board.cells) {
                Cell(cell, side, Modifier.offset(side * position.column, side * position.row)) { onTap(position) }
            }
        }
    }
}

/** One word of the grid in a row, also one that runs down. A screen reader has its letters in the clue. */
@Composable
internal fun WordCells(cells: List<CellState>) {
    BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
        val side = minOf(maxWidth / CROSSWORD_SIZE, LARGEST)
        Row { for (cell in cells) Cell(cell, side) }
    }
}

@Composable
private fun Cell(cell: CellState, side: Dp, modifier: Modifier = Modifier, onTap: (() -> Unit)? = null) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(side * 0.2f)
    val frame = when {
        cell.isConflict -> Modifier.border(2.dp, palette.error, shape)
        cell.isNext -> Modifier.border(2.dp, palette.primary, shape)
        cell.isActive -> Modifier.border(1.dp, palette.primary, shape)
        else -> Modifier.border(1.dp, palette.secondaryText.copy(alpha = 0.6f), shape)
    }
    Box(
        modifier
            .size(side)
            .then(if (onTap != null) Modifier.clickable(onClick = onTap) else Modifier)
            .padding(GAP)
            .clip(shape)
            .background(if (cell.isActive) palette.selection else palette.card)
            .then(frame),
    ) {
        cell.number?.let {
            Text("$it", Modifier.align(Alignment.TopStart).padding(start = side * 0.12f, top = side * 0.05f), palette.secondaryText, style = fitted(side * 0.25f))
        }
        cell.letter?.let {
            Text(
                text = spanish("$it"),
                modifier = Modifier.align(Alignment.Center),
                color = if (cell.isConflict) palette.error else palette.text,
                style = fitted(side * 0.5f).copy(fontWeight = FontWeight.Bold),
            )
        }
        if (cell.isConflict) {
            Icon(
                painter = painterResource(R.drawable.ic_conflict),
                contentDescription = null,
                modifier = Modifier.align(Alignment.TopEnd).padding(side * 0.06f).size(side * 0.3f),
                tint = palette.error,
            )
        }
    }
}

/** A text of this [height] whatever the size of text in the phone. */
@Composable
private fun fitted(height: Dp): TextStyle = with(LocalDensity.current) {
    MaterialTheme.typography.titleMedium.copy(
        fontSize = height.toSp(),
        lineHeight = (height * 1.15f).toSp(),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
}
