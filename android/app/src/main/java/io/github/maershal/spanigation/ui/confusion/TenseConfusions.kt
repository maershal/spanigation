package io.github.maershal.spanigation.ui.confusion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.Confusion
import io.github.maershal.spanigation.domain.learning.FormConfusion
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.TenseTile
import io.github.maershal.spanigation.ui.grammar.GuideLinks
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.practice.spanishInPolish
import io.github.maershal.spanigation.ui.progress.BarRow
import io.github.maershal.spanigation.ui.progress.Secondary
import io.github.maershal.spanigation.ui.pronounsLabel
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.Palette

private typealias TensePair = Confusion<VerbCategory>

/** The least side of a cell, which is also a target for a finger. */
private val CELL = 48.dp
private val WIDEST_CELL = 60.dp
private val HEADER = 44.dp
private val HEADER_TILE = 36.dp
private val CellShape = RoundedCornerShape(12.dp)

/** The most forms named for one pair of tenses. */
private const val SHOWN_FORMS = 5

/** Which tenses are typed instead of others, as a grid or a list, with details of the chosen pair. */
@Composable
internal fun TenseConfusions(
    content: ConfusionContent.Ready,
    hasGrid: Boolean,
    onPractise: (List<String>) -> Unit,
    guides: GuideLinks,
) {
    val pairs = if (hasGrid) content.matrix.tenses else content.matrix.tenses.take(SHOWN)
    // The expected tense and the typed one. Null until the user chooses, which means the most frequent pair.
    var chosen by rememberSaveable { mutableStateOf<Pair<VerbCategory, VerbCategory>?>(null) }
    val found = pairs.find { it.expected to it.typed == chosen }
    LaunchedEffect(found == null) { if (found == null) chosen = null }
    val selected = found ?: pairs.first()
    val onSelect = { pair: TensePair -> chosen = pair.expected to pair.typed }
    val details = @Composable { Details(selected, content, onPractise, guides) }
    InfoCard(title = stringResource(R.string.set_tenses)) {
        if (hasGrid) {
            Secondary(stringResource(R.string.confusion_axes))
            Grid(pairs, selected, onSelect)
        } else {
            Secondary(stringResource(R.string.confusion_tap))
            PairList(pairs, selected, onSelect, details)
        }
        SharedNotice(pairs)
    }
    if (hasGrid) {
        InfoCard {
            Heading(selected)
            details()
        }
    }
}

/** A row for every expected tense and a column for every typed one. The names are in the description of each cell. */
@Composable
private fun Grid(pairs: List<TensePair>, selected: TensePair, onSelect: (TensePair) -> Unit) {
    val tenses = remember(pairs) { VerbCategory.entries.filter { tense -> pairs.any { it.expected == tense || it.typed == tense } } }
    val byTenses = remember(pairs) { pairs.associateBy { it.expected to it.typed } }
    val most = pairs.first().count
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Whole pixels, because rounding every cell up could make the last one too narrow.
        val share = with(LocalDensity.current) { ((maxWidth - HEADER) / tenses.size).toPx().toInt().toDp() }
        val cell = share.coerceIn(CELL, WIDEST_CELL)
        val isWider = share < CELL
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isWider) Box(Modifier.clearAndSetSemantics {}) { Secondary(stringResource(R.string.guide_table_wider)) }
            Row {
                // Stays in place while the cells scroll.
                Column {
                    Spacer(Modifier.size(HEADER))
                    for (tense in tenses) HeaderTile(tense, HEADER, cell)
                }
                Column(if (isWider) Modifier.horizontalScroll(rememberScrollState()) else Modifier) {
                    Row { for (tense in tenses) HeaderTile(tense, cell, HEADER) }
                    for (expected in tenses) {
                        Row {
                            for (typed in tenses) {
                                val pair = byTenses[expected to typed]
                                when {
                                    pair != null -> Cell(pair, most, cell, isSelected = pair == selected) { onSelect(pair) }
                                    expected == typed -> RightCell(cell)
                                    else -> Spacer(Modifier.size(cell))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderTile(tense: VerbCategory, width: Dp, height: Dp) =
    Box(Modifier.size(width, height), Alignment.Center) { TenseTile(tense, HEADER_TILE) }

/** The right tense is no confusion, so there is nothing to count or to open. */
@Composable
private fun RightCell(side: Dp) = Box(Modifier.size(side), Alignment.Center) {
    Icon(
        painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(16.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Cell(pair: TensePair, most: Double, side: Dp, isSelected: Boolean, onSelect: () -> Unit) {
    val palette = LocalPalette.current
    val colors = cellColors(pair.count, most, palette)
    val count = countText(pair.count)
    val description = spanishInPolish(R.string.confusion_cell, pair.expected.nameEs, pair.typed.nameEs, count)
    Box(
        modifier = Modifier
            .size(side)
            .clip(CellShape)
            .selectable(isSelected, role = Role.Button, onClick = onSelect)
            .semantics { text = description }
            .padding(2.dp)
            .fillMaxSize()
            .clip(CellShape)
            .background(colors.fill)
            .then(if (isSelected) Modifier.border(3.dp, palette.accent, CellShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(count, Modifier.clearAndSetSemantics {}, colors.digit, style = MaterialTheme.typography.titleMedium, maxLines = 1)
    }
}

internal data class CellColors(val fill: Color, val digit: Color)

/** Three steps by the share of the [most] frequent pair. Each is opaque, so its contrast does not depend on what is below. */
internal fun cellColors(count: Double, most: Double, palette: Palette): CellColors {
    val part = hundredths(count)
    val whole = hundredths(most)
    return when {
        part * 3 >= whole * 2 -> CellColors(palette.hero, palette.onHero)
        part * 3 > whole -> CellColors(lerp(palette.selection, palette.hero, 0.35f), palette.text)
        else -> CellColors(palette.selection, palette.text)
    }
}

/** [details] open under the chosen pair, because at the end of a long list nobody would notice them change. */
@Composable
private fun PairList(
    pairs: List<TensePair>,
    selected: TensePair,
    onSelect: (TensePair) -> Unit,
    details: @Composable () -> Unit,
) {
    val most = pairs.first().count
    pairs.forEachIndexed { index, pair ->
        if (index > 0) HorizontalDivider(Modifier.padding(vertical = 4.dp))
        val count = countText(pair.count)
        val description = spanishInPolish(R.string.confusion_cell, pair.expected.nameEs, pair.typed.nameEs, count)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = CELL)
                .selectable(pair == selected, role = Role.Button) { onSelect(pair) }
                .semantics { text = description }
                .padding(vertical = 4.dp),
        ) {
            Column(Modifier.clearAndSetSemantics {}, Arrangement.spacedBy(8.dp)) {
                Signs(pair)
                BarRow(insteadText(pair), stringResource(R.string.confusion_count, count), hundredths(pair.count), hundredths(most))
            }
        }
        if (pair == selected) details()
    }
}

/** From the mistake to the right tense, as in the forms below it. */
@Composable
private fun Signs(pair: TensePair) = Row(verticalAlignment = Alignment.CenterVertically) {
    TenseTile(pair.typed)
    Icon(
        painterResource(R.drawable.ic_chevron_right), contentDescription = null, Modifier.padding(horizontal = 4.dp).size(20.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    TenseTile(pair.expected)
}

@Composable
private fun insteadText(pair: TensePair) = spanishInPolish(R.string.confusion_instead, pair.typed.nameEs, pair.expected.nameEs)

@Composable
private fun Heading(pair: TensePair) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Signs(pair)
        // Read out after a tap on a cell above.
        Text(
            text = insteadText(pair),
            modifier = Modifier.weight(1f).semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
        )
    }
}

@Composable
private fun Details(pair: TensePair, content: ConfusionContent.Ready, onPractise: (List<String>) -> Unit, guides: GuideLinks) {
    val forms = content.matrix.formsOf(pair.expected, pair.typed).take(SHOWN_FORMS)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Secondary(stringResource(R.string.confusion_most_often, countText(pair.count)))
        for (form in forms) FormRow(form, content)
        val round = content.roundOf(pair.expected, pair.typed)
        if (round.isNotEmpty()) {
            val cards = stringResource(polishPlural(round.size, R.string.cards_one, R.string.cards_few, R.string.cards_many), round.size)
            MainButton(stringResource(R.string.confusion_practise_tenses, cards), onClick = { onPractise(round) })
        }
        guides.links.ofTensePair(pair.expected, pair.typed)?.let { guide ->
            TextButton(
                { guides.onOpen(guide.id) }, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.small,
            ) {
                Text(stringResource(R.string.confusion_guide))
            }
        }
    }
}

/** E.g. *hacer · yo* and *hacía → hice*. */
@Composable
private fun FormRow(form: FormConfusion, content: ConfusionContent.Ready) {
    val palette = LocalPalette.current
    val slot = form.expected
    val expected = content.forms[slot.formId]
    val name = listOf(expected?.lemma ?: slot.verbId, pronounsLabel(slot.category.pronouns(slot.person)))
        .filter { it.isNotEmpty() }.joinToString(" · ")
    val typed = content.forms.commonText(form.typed)
    val description = spanishInPolish(R.string.confusion_form_row, name, typed, expected.text())
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clearAndSetSemantics { text = description },
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(spanish(name), Modifier.padding(end = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = palette.error)) { append(typed) }
                append(" → ")
                withStyle(SpanStyle(color = palette.success, fontWeight = FontWeight.Bold)) { append(expected.text()) }
            },
        )
    }
}
