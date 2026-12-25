package io.github.maershal.spanigation.ui.grammar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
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
import io.github.maershal.spanigation.domain.grammar.CalloutKind
import io.github.maershal.spanigation.domain.grammar.GrammarBlock
import io.github.maershal.spanigation.domain.grammar.GrammarExample
import io.github.maershal.spanigation.domain.grammar.GrammarGuideRef
import io.github.maershal.spanigation.domain.grammar.GrammarLinks
import io.github.maershal.spanigation.domain.grammar.TextSpan
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.SpanishLocale
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.LocalPalette

private val COLUMN_GAP = 12.dp

/** Links from other screens to the guides. The default knows no guide, so nothing is shown. */
class GuideLinks(val links: GrammarLinks = GrammarLinks(emptyList()), val onOpen: (guideId: String) -> Unit = {})

/** Buttons that open [guides], with a heading. Nothing at all without any guide. */
@Composable
internal fun RelatedGuides(guides: List<GrammarGuideRef>, onOpen: (guideId: String) -> Unit) {
    if (guides.isEmpty()) return
    Text(
        text = stringResource(R.string.grammar_related),
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
    )
    for (guide in guides) {
        val name = AnnotatedString(stringResource(R.string.grammar_open, guide.titlePl))
        SideButton(guide.titlePl, { onOpen(guide.id) }, name = name, icon = R.drawable.ic_book)
    }
}

/** The guides with these [ids], in this order. Those that are not in the app are left out. */
internal fun List<GrammarGuideRef>.withIds(ids: List<String>): List<GrammarGuideRef> = ids.mapNotNull { id -> find { it.id == id } }

/** Says that nobody has approved the text yet. */
@Composable
internal fun DraftLabel() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val color = LocalPalette.current.help
        Icon(painterResource(R.drawable.ic_change), contentDescription = null, Modifier.padding(end = 4.dp).size(16.dp), tint = color)
        Text(stringResource(R.string.grammar_draft), color = color, style = MaterialTheme.typography.labelLarge)
    }
}

internal fun List<TextSpan>.annotated(): AnnotatedString = buildAnnotatedString {
    for (span in this@annotated) {
        val style = SpanStyle(
            fontWeight = if (span.isBold) FontWeight.Bold else null,
            localeList = if (span.isSpanish) SpanishLocale else null,
        )
        withStyle(style) { append(span.text) }
    }
}

/** The colour is never alone: the icon and the word above the title say the same. */
@Composable
internal fun CalloutBox(callout: GrammarBlock.Callout) {
    val palette = LocalPalette.current
    val (label, icon, color) = when (callout.kind) {
        CalloutKind.TRAP -> Triple(R.string.grammar_trap, R.drawable.ic_irregular, palette.error)
        CalloutKind.TIP -> Triple(R.string.grammar_tip, R.drawable.ic_check, palette.success)
        CalloutKind.CONTRAST -> Triple(R.string.grammar_contrast, R.drawable.ic_change, palette.help)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background, MaterialTheme.shapes.small)
            .border(1.dp, color, MaterialTheme.shapes.small)
            .semantics(mergeDescendants = true) {}
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), contentDescription = null, Modifier.padding(end = 6.dp).size(18.dp), tint = color)
            Text(stringResource(label), color = color, style = MaterialTheme.typography.labelLarge)
        }
        Text(callout.titlePl, fontWeight = FontWeight.Bold)
        Text(callout.body.annotated())
    }
}

/** The sentence with its phrase marked by weight, colour and background. */
@Composable
internal fun highlighted(example: GrammarExample): AnnotatedString {
    val style = SpanStyle(
        color = MaterialTheme.colorScheme.primary,
        background = MaterialTheme.colorScheme.primaryContainer,
        fontWeight = FontWeight.Bold,
    )
    return buildAnnotatedString {
        append(spanish(example.es))
        addStyle(style, example.highlightStart, example.highlightEnd)
    }
}

/**
 * Columns next to each other, or every row as a list of named cells when the text is enlarged or some word would not fit
 * in its column. A screen reader stops once at every row and hears which column each cell belongs to.
 */
@Composable
internal fun TableBlock(table: GrammarBlock.ComparisonTable) {
    val headers = table.headers.map { it.annotated() }
    val style = MaterialTheme.typography.bodyMedium
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val column = (maxWidth - COLUMN_GAP * (headers.size - 1)) / headers.size
        val isStacked = LocalDensity.current.fontScale > STACKING_SCALE || !wordsFit(table, style, column)
        Column {
            if (!isStacked) {
                TableRow(headers, style.copy(fontWeight = FontWeight.Bold), Modifier.clearAndSetSemantics {})
            }
            for (row in table.rows) {
                val cells = row.map { it.annotated() }
                val spoken = buildAnnotatedString {
                    headers.zip(cells).forEachIndexed { index, (header, cell) ->
                        if (index > 0) append(". ")
                        append(header)
                        append(": ")
                        append(cell)
                    }
                }
                val semantics = Modifier.clearAndSetSemantics { text = spoken }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                if (isStacked) StackedRow(headers, cells, semantics) else TableRow(cells, style, semantics)
            }
        }
    }
}

@Composable
private fun TableRow(cells: List<AnnotatedString>, style: TextStyle, modifier: Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(COLUMN_GAP)) {
        for (cell in cells) Text(cell, Modifier.weight(1f), style = style)
    }
}

@Composable
private fun StackedRow(headers: List<AnnotatedString>, cells: List<AnnotatedString>, modifier: Modifier) {
    Column(modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        headers.zip(cells) { header, cell ->
            Text(header, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(cell, Modifier.padding(bottom = 4.dp))
        }
    }
}

/** Measured in bold, the widest a word can be. */
@Composable
private fun wordsFit(table: GrammarBlock.ComparisonTable, style: TextStyle, column: Dp): Boolean {
    val measurer = rememberTextMeasurer()
    val bold = style.copy(fontWeight = FontWeight.Bold)
    val words = (table.rows.flatten() + table.headers).flatMap { cell -> cell.joinToString("") { it.text }.split(' ') }.distinct()
    val widest = words.maxOf { measurer.measure(it, bold, softWrap = false).size.width }
    return with(LocalDensity.current) { widest <= (column - 1.dp).toPx() }
}
