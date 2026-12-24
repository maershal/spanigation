package io.github.maershal.spanigation.ui.tenses

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.AnchorSentence
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.TenseFormation
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.formation
import io.github.maershal.spanigation.domain.content.mixedParts
import io.github.maershal.spanigation.ui.SpanishLocale
import io.github.maershal.spanigation.ui.practice.ListenButton
import io.github.maershal.spanigation.ui.pronounsLabel
import io.github.maershal.spanigation.ui.spanish

private val CELL_GAP = 12.dp

/** How the tense is formed: the rule, the table and one sentence. The app knows all of it without any pack. */
@Composable
internal fun Formation(tense: VerbCategory, listen: ((String) -> Unit)?) {
    val formation = tense.formation
    Text(mixed(formation.rulePl))
    FormationTable(formation)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text(anchorText(formation.anchor))
            Text(formation.anchor.pl, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ListenButton(formation.anchor.es, formation.anchor.es, listen)
    }
}

/**
 * Endings, or forms of the auxiliary, for every person. It scrolls sideways only when the longest words would not fit
 * next to each other. A screen reader stops once at every row and hears which column each cell belongs to.
 */
@Composable
private fun FormationTable(formation: TenseFormation) {
    val style = MaterialTheme.typography.bodyLarge
    val hasPersons = formation.rows.any { it.person != Person.NONE }
    val persons = formation.rows.map { pronounsLabel(formation.category.pronouns(it.person)) }
    val header = listOf("").takeIf { hasPersons }.orEmpty() + formation.columns
    val rows = formation.rows.mapIndexed { index, row -> listOf(persons[index]).takeIf { hasPersons }.orEmpty() + row.cells }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val (widths, isWhole) = columnWidths(listOf(header) + rows, style, maxWidth)
        val isWider = widths.sum() > maxWidth
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isWider) {
                Text(
                    text = stringResource(R.string.guide_table_wider),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    // Above the table, which can be higher than the screen. A screen reader hears every row whole.
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
            Column(if (isWider) Modifier.horizontalScroll(rememberScrollState()) else Modifier) {
                TableRow(header, widths, style, isHeader = true, hasPersons, Modifier.clearAndSetSemantics {})
                rows.forEachIndexed { index, cells ->
                    HorizontalDivider(Modifier.width(widths.sum()), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    val spoken = formation.columns.zip(formation.rows[index].cells) { column, cell -> "$column: $cell" }
                    val name = spanish((listOf(persons[index]).filter { it.isNotEmpty() } + spoken).joinToString())
                    // A slash that ends a line, or stands alone in one, only disturbs.
                    val shown = if (isWhole) cells else cells.mapIndexed { i, cell -> if (hasPersons && i == 0) cell else cell.replace(" / ", "\n") }
                    TableRow(shown, widths, style, isHeader = false, hasPersons, Modifier.clearAndSetSemantics { text = name })
                }
            }
        }
    }
}

@Composable
private fun TableRow(
    cells: List<String>,
    widths: List<Dp>,
    style: TextStyle,
    isHeader: Boolean,
    hasPersons: Boolean,
    modifier: Modifier,
) {
    Row(modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        cells.forEachIndexed { index, cell ->
            val isAnswer = !isHeader && !(hasPersons && index == 0)
            Text(
                text = spanish(cell),
                modifier = Modifier.width(widths[index]).padding(end = CELL_GAP),
                style = style,
                color = if (isAnswer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (isHeader || isAnswer) FontWeight.Bold else FontWeight.Normal,
            )
        }
    }
}

/** Whole texts in one line if there is room for them, which the second value tells, then at least whole words. */
@Composable
private fun columnWidths(rows: List<List<String>>, style: TextStyle, available: Dp): Pair<List<Dp>, Boolean> {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val bold = style.copy(fontWeight = FontWeight.Bold)

    // A spare dp keeps rounding to whole pixels from breaking a word.
    fun width(text: String) = with(density) { measurer.measure(text, bold, softWrap = false).size.width.toDp() } + CELL_GAP + 1.dp

    fun widest(split: (String) -> List<String>) = rows.first().indices.map { column -> rows.maxOf { row -> split(row[column]).maxOf(::width) } }

    val whole = widest { listOf(it) }
    return fitColumns(whole, least = widest { it.split(' ') }, available) to (whole.sum() <= available)
}

/** Columns share what is left of [available] in proportion to what they lack. Too narrow a place gives [least]. */
internal fun fitColumns(whole: List<Dp>, least: List<Dp>, available: Dp): List<Dp> {
    val spare = available - whole.sum()
    if (spare >= 0.dp) return whole.map { it + spare / whole.size }
    val left = available - least.sum()
    if (left < 0.dp) return least
    val lacking = (whole.sum() - least.sum()).value
    return whole.zip(least) { wanted, minimum -> minimum + left * ((wanted - minimum).value / lacking) }
}

private fun List<Dp>.sum(): Dp = fold(0.dp) { sum, width -> sum + width }

/** The sentence in Spanish with its form in bold. */
internal fun anchorText(anchor: AnchorSentence): AnnotatedString = buildAnnotatedString {
    append(spanish(anchor.es))
    addStyle(SpanStyle(fontWeight = FontWeight.Bold), anchor.start, anchor.end)
}

/** Polish text with its Spanish words in bold and marked as Spanish. */
internal fun mixed(text: String): AnnotatedString = buildAnnotatedString {
    for (part in mixedParts(text)) {
        if (part.isSpanish) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, localeList = SpanishLocale)) { append(part.text) }
        } else {
            append(part.text)
        }
    }
}

/** Labels, not buttons. The sentence below says that none of them decides about the tense. */
@Composable
internal fun Cues(cues: List<String>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (cue in cues) {
            Text(
                text = spanish(cue),
                modifier = Modifier
                    .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
    Text(
        text = stringResource(R.string.guide_cues_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
