package io.github.maershal.spanigation.ui.sudoku

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.badgeLabel
import io.github.maershal.spanigation.ui.pronounsLabel
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.tenses.fitWords
import io.github.maershal.spanigation.ui.theme.LocalPalette

/** The least side of a cell and of a header, which are also targets for a finger. */
private val TARGET = 48.dp
private val GAP = 3.dp
private val CELL_PADDING = 6.dp
private val ICON = 16.dp
private val ICON_GAP = 4.dp
private val RADIUS = 12.dp
private val CellShape = RoundedCornerShape(RADIUS)
private val HIDDEN_PERSON = 56.dp

/** The most that the persons may take, so that there is always room for the forms. */
private const val PERSONS_PART = 0.4f
private const val HEADER = -1

/**
 * Persons stand at the left edge and the forms beside them, scrolled sideways when they do not fit. Widths follow only what
 * can already be seen, so they say nothing about the hidden words.
 */
@Composable
internal fun VerbSudokuGrid(board: SudokuContent.Board, actions: VerbSudokuActions, modifier: Modifier = Modifier) {
    val formStyle = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
    val tenseStyle = MaterialTheme.typography.labelSmall
    Box(modifier) {
        InfoCard {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val available = maxWidth
                val measure = wordMeasurer()
                val persons = board.rows.map { person -> person?.let { breakable(pronounsLabel(it.pronouns)) } }
                val known = persons.filterNotNull()
                val personsWidth = if (known.isEmpty()) {
                    HIDDEN_PERSON
                } else {
                    (known.maxOf { measure(it, formStyle) } + CELL_PADDING * 2 + GAP * 2).coerceIn(HIDDEN_PERSON, available * PERSONS_PART)
                }
                val personStyle = if (known.isEmpty()) formStyle else fitWords(known, formStyle, personsWidth - CELL_PADDING * 2 - GAP * 2)
                val widest = maxOf(
                    board.cells.flatten().maxOf { cell ->
                        if (cell.text.isEmpty()) 0.dp else measure(cell.text, formStyle) + if (cell.status.icon == null) 0.dp else ICON + ICON_GAP
                    },
                    board.columns.maxOf { name ->
                        if (name == null) 0.dp else maxOf(measure(name.lemma, formStyle), measure(shortName(name.tense), tenseStyle))
                    },
                )
                val least = maxOf(TARGET + GAP * 2, widest + CELL_PADDING * 2 + GAP * 2)
                val columnWidth = maxOf((available - personsWidth) / board.columns.size, least)
                val isWider = least * board.columns.size > available - personsWidth
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isWider) {
                        Text(
                            text = stringResource(R.string.guide_table_wider),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.clearAndSetSemantics {},
                        )
                    }
                    Table(board, actions, persons, personsWidth, columnWidth, isWider, personStyle, formStyle, tenseStyle)
                    Legend()
                }
            }
        }
    }
}

/** Both parts tell the heights of their rows, in pixels, and every row takes the greater one, so that they stay level. */
@Composable
private fun Table(
    board: SudokuContent.Board,
    actions: VerbSudokuActions,
    persons: List<String?>,
    personsWidth: Dp,
    columnWidth: Dp,
    isWider: Boolean,
    personStyle: TextStyle,
    formStyle: TextStyle,
    tenseStyle: TextStyle,
) {
    val density = LocalDensity.current
    val heights = remember(personsWidth, columnWidth, density.density, density.fontScale) { mutableStateMapOf<Int, Int>() }
    fun shared(row: Int) = Modifier
        .onSizeChanged { heights[row] = maxOf(heights[row] ?: 0, it.height) }
        .heightIn(min = maxOf(TARGET + GAP * 2, with(density) { (heights[row] ?: 0).toDp() }))

    val line = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    Row(Modifier.fillMaxWidth()) {
        Column(
            Modifier.width(personsWidth).semantics { isTraversalGroup = true }.drawBehind {
                val width = 1.dp.toPx()
                drawLine(line, Offset(size.width - width / 2, 0f), Offset(size.width - width / 2, size.height), width)
            },
        ) {
            Box(shared(HEADER))
            persons.forEachIndexed { row, person ->
                Header(
                    modifier = shared(row).width(personsWidth),
                    name = if (person == null) {
                        AnnotatedString(stringResource(R.string.sudoku_row_hidden, row + 1))
                    } else {
                        AnnotatedString(stringResource(R.string.sudoku_row, row + 1) + ": ") + spanish(pronounsLabel(checkNotNull(board.rows[row]).pronouns))
                    },
                    onShow = { actions.showRow(row) }.takeIf { person == null },
                ) { Text(spanish(checkNotNull(person)), style = personStyle, textAlign = TextAlign.Center) }
            }
        }
        Column(Modifier.weight(1f).then(if (isWider) Modifier.horizontalScroll(rememberScrollState()) else Modifier)) {
            Row(Modifier.semantics { isTraversalGroup = true }) {
                board.columns.forEachIndexed { index, column ->
                    Header(
                        modifier = shared(HEADER).width(columnWidth),
                        name = if (column == null) {
                            AnnotatedString(stringResource(R.string.sudoku_column_hidden, index + 1))
                        } else {
                            AnnotatedString(stringResource(R.string.sudoku_column, index + 1) + ": ") + spanish("${column.lemma}, ${shortName(column.tense)}")
                        },
                        onShow = { actions.showColumn(index) }.takeIf { column == null },
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(spanish(checkNotNull(column).lemma), style = formStyle, textAlign = TextAlign.Center)
                            Text(
                                spanish(shortName(column.tense)), style = tenseStyle, textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            board.cells.forEachIndexed { row, cells ->
                Row(Modifier.semantics { isTraversalGroup = true }) {
                    cells.forEachIndexed { index, cell ->
                        val position = CellPos(row, index)
                        Cell(
                            cell = cell,
                            name = cellName(position, board.rows[row], board.columns[index]),
                            isSelected = position == board.selected,
                            style = formStyle,
                            modifier = shared(row).width(columnWidth),
                            onSelect = { actions.select(position) },
                        )
                    }
                }
            }
        }
    }
}

/** A question mark that can be uncovered with [onShow], or the [content] once it is known. */
@Composable
private fun Header(modifier: Modifier, name: AnnotatedString, onShow: (() -> Unit)?, content: @Composable () -> Unit) {
    val palette = LocalPalette.current
    if (onShow == null) {
        Box(modifier.padding(GAP).clearAndSetSemantics { text = name }.padding(horizontal = CELL_PADDING), Alignment.Center) { content() }
        return
    }
    Box(
        modifier = modifier
            .clickable(role = Role.Button, onClick = onShow)
            .semantics { text = name }
            .padding(GAP)
            .drawBehind {
                val width = 1.dp.toPx()
                drawRoundRect(
                    color = palette.secondaryText,
                    topLeft = Offset(width / 2, width / 2),
                    size = Size(size.width - width, size.height - width),
                    cornerRadius = CornerRadius(RADIUS.toPx()),
                    style = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text("?", Modifier.clearAndSetSemantics {}, palette.secondaryText, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Cell(
    cell: CellState,
    name: AnnotatedString,
    isSelected: Boolean,
    style: TextStyle,
    modifier: Modifier,
    onSelect: () -> Unit,
) {
    val palette = LocalPalette.current
    val color = cell.status.color()
    val background = when (cell.status) {
        CellStatus.CLUE -> palette.selection
        CellStatus.EMPTY, CellStatus.TYPED -> Color.Transparent
        else -> color.copy(alpha = 0.10f)
    }
    val frame = when {
        isSelected -> Modifier.border(2.dp, palette.primary, CellShape)
        cell.canBeTyped && background == Color.Transparent -> Modifier.border(1.dp, palette.secondaryText.copy(alpha = 0.6f), CellShape)
        else -> Modifier
    }
    val status = stringResource(cell.status.description)
    val spoken = if (cell.text.isEmpty()) name else name + AnnotatedString(": ") + spanish(cell.text)
    Box(
        modifier = modifier
            .selectable(isSelected, role = Role.Button, onClick = onSelect)
            .semantics {
                text = spoken
                stateDescription = status
            }
            .padding(GAP)
            .clip(CellShape)
            .background(background)
            .then(frame)
            .padding(CELL_PADDING),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(ICON_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            cell.status.icon?.let { Icon(painterResource(it), contentDescription = null, Modifier.size(ICON), tint = color) }
            Text(spanish(cell.text), color = color, style = style, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Legend() {
    FlowRow(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    ) {
        for ((status, label) in listOf(
            CellStatus.RIGHT to R.string.sudoku_legend_right,
            CellStatus.ACCENT to R.string.sudoku_legend_accent,
            CellStatus.WRONG to R.string.sudoku_legend_wrong,
        )) {
            Row(horizontalArrangement = Arrangement.spacedBy(ICON_GAP), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(checkNotNull(status.icon)), contentDescription = null, Modifier.size(ICON), tint = status.color())
                Text(stringResource(label), color = status.color(), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** The place of a cell, together with what is already known about its row and column. */
@Composable
internal fun cellName(cell: CellPos, person: Person?, column: ColumnName?): AnnotatedString {
    val row = person?.let { spanish(pronounsLabel(it.pronouns)) } ?: AnnotatedString(stringResource(R.string.sudoku_row, cell.row + 1))
    val name = column?.let { spanish("${it.lemma}, ${shortName(it.tense)}") }
        ?: AnnotatedString(stringResource(R.string.sudoku_column_after, cell.column + 1))
    return row + AnnotatedString(" · ") + name
}

/** Without the mood, which every tense of the exercise but one shares. */
internal fun shortName(tense: VerbCategory): String = badgeLabel(tense).substringAfter(" · ")

@get:DrawableRes
private val CellStatus.icon: Int?
    get() = when (this) {
        CellStatus.RIGHT, CellStatus.SHOWN -> R.drawable.ic_check
        CellStatus.ACCENT -> R.drawable.ic_change
        CellStatus.WRONG -> R.drawable.ic_clear
        CellStatus.CLUE, CellStatus.EMPTY, CellStatus.TYPED -> null
    }

@get:StringRes
private val CellStatus.description: Int
    get() = when (this) {
        CellStatus.CLUE -> R.string.sudoku_state_clue
        CellStatus.EMPTY -> R.string.sudoku_state_empty
        CellStatus.TYPED -> R.string.sudoku_state_typed
        CellStatus.RIGHT -> R.string.sudoku_state_right
        CellStatus.SHOWN -> R.string.sudoku_state_shown
        CellStatus.ACCENT -> R.string.sudoku_state_accent
        CellStatus.WRONG -> R.string.sudoku_state_wrong
    }

@Composable
private fun CellStatus.color(): Color {
    val palette = LocalPalette.current
    return when (this) {
        CellStatus.RIGHT, CellStatus.SHOWN -> palette.success
        CellStatus.ACCENT -> palette.help
        CellStatus.WRONG -> palette.error
        CellStatus.CLUE, CellStatus.EMPTY, CellStatus.TYPED -> palette.text
    }
}

/** After its slash *nosotros/as* may go on in the next line, but otherwise no word may break. */
private fun breakable(pronouns: String) = pronouns.replace(Regex("/(?! )"), "/\u200B")

/** The width of the longest word of a text. */
@Composable
private fun wordMeasurer(): (String, TextStyle) -> Dp {
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val density = LocalDensity.current
    return { text, style ->
        // A spare dp keeps rounding to whole pixels from breaking a word.
        with(density) { text.split(' ', '\u200B').maxOf { measurer.measure(it, style, softWrap = false).size.width }.toDp() } + 1.dp
    }
}
