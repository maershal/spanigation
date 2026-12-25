package io.github.maershal.spanigation.ui.tenses

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.CategoryGroup
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.VerbCategory.*
import io.github.maershal.spanigation.ui.TenseTile
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.setFourPointStar
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.SpanigationTheme

/**
 * A tense on the map: the form of *hablar* that stands for it, and a name short enough for half of the screen.
 */
internal data class MapPlace(val tense: VerbCategory, val example: String, @param:StringRes val shortName: Int)

/** The places of the map, each part from top to bottom. */
internal object TenseMapPlaces {
    val pastStated = listOf(
        MapPlace(PLUPERFECT, "había hablado", R.string.map_pluperfect),
        MapPlace(IMPERFECT, "hablaba", R.string.map_imperfect),
        MapPlace(PRETERITE, "hablé", R.string.map_preterite),
        MapPlace(PERFECT, "he hablado", R.string.map_perfect),
        MapPlace(JUST_DONE, "acabo de hablar", R.string.map_just_done),
    )
    val pastWished = listOf(
        MapPlace(SUBJUNCTIVE_PLUPERFECT, "hubiera hablado", R.string.map_pluperfect),
        MapPlace(SUBJUNCTIVE_IMPERFECT, "hablara", R.string.map_imperfect),
        MapPlace(SUBJUNCTIVE_PERFECT, "haya hablado", R.string.map_perfect),
    )
    val nowStated = listOf(
        MapPlace(PRESENT, "hablo", R.string.map_present),
        MapPlace(PROGRESSIVE, "estoy hablando", R.string.map_progressive),
        MapPlace(GOING_TO, "voy a hablar", R.string.map_going_to),
        MapPlace(FUTURE, "hablaré", R.string.map_future),
        MapPlace(FUTURE_PERFECT, "habré hablado", R.string.map_future_perfect),
    )
    val nowWished = listOf(
        MapPlace(SUBJUNCTIVE_PRESENT, "hable", R.string.map_present),
        MapPlace(COMMAND, "habla", R.string.map_command),
        MapPlace(PROHIBITION, "no hables", R.string.map_prohibition),
    )
    val conditional = listOf(
        MapPlace(CONDITIONAL, "hablaría", R.string.map_conditional),
        MapPlace(CONDITIONAL_PERFECT, "habría hablado", R.string.map_conditional_perfect),
    )
    val nonFinite = listOf(
        MapPlace(GERUND, "hablando", R.string.map_gerund),
        MapPlace(PARTICIPLE, "hablado", R.string.map_participle),
    )
    val all = pastStated + pastWished + nowStated + nowWished + conditional + nonFinite
}

private val TILE = 44.dp
private val GAP = 8.dp

/** Every tense around the line of the present. With [active] tenses the map marks those of the chosen set. */
@Composable
internal fun TenseMap(active: Set<VerbCategory>, onOpen: (VerbCategory) -> Unit) {
    BoxWithConstraints {
        val fits = maxWidth >= 360.dp && LocalDensity.current.fontScale <= STACKING_SCALE &&
            longestWord() <= maxWidth / 2 - TILE - GAP * 2
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Legend(showsActive = active.isNotEmpty())
            if (fits) TwoSides(active, onOpen) else OneColumn(active, onOpen)
        }
    }
}

/** No word of the map may break in the middle. */
@Composable
private fun longestWord(): Dp {
    val measurer = rememberTextMeasurer()
    val examples = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
    val names = MaterialTheme.typography.bodyMedium
    val density = LocalDensity.current
    val shortNames = TenseMapPlaces.all.map { stringResource(it.shortName) }
    return remember(measurer, examples, names, density, shortNames) {
        val widest = TenseMapPlaces.all.zip(shortNames).maxOf { (place, shortName) ->
            maxOf(
                place.example.split(' ').maxOf { measurer.measure(it, examples).size.width },
                shortName.split(' ').maxOf { measurer.measure(it, names).size.width },
            )
        }
        with(density) { widest.toDp() }
    }
}

@Composable
private fun Legend(showsActive: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Secondary(AnnotatedString(stringResource(R.string.map_legend)))
            if (showsActive) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    ActiveMark()
                    Secondary(AnnotatedString(stringResource(R.string.map_active)))
                }
            }
        }
        Secondary(AnnotatedString(stringResource(R.string.map_past_above)))
    }
}

@Composable
private fun TwoSides(active: Set<VerbCategory>, onOpen: (VerbCategory) -> Unit) {
    Column {
        Row(Modifier.padding(bottom = 8.dp), Arrangement.spacedBy(GAP * 2)) {
            val half = Modifier.weight(1f)
            PartTitle(R.string.map_stated, R.string.map_stated_moods, half, TextAlign.Center)
            PartTitle(R.string.map_wished, R.string.map_wished_moods, half, TextAlign.Center)
        }
        Sides(
            left = { Places(TenseMapPlaces.pastStated, active, onOpen, isMirrored = true) },
            right = { PastWished(active, onOpen) },
        )
        NowLine()
        Sides(
            left = { Places(TenseMapPlaces.nowStated, active, onOpen, isMirrored = true) },
            right = { NowWished(active, onOpen) },
        )
        for ((title, places) in SMALL_PARTS) {
            SmallTitle(title, Modifier.padding(top = 20.dp, bottom = 4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(GAP * 2)) {
                for (place in places) Place(place, place.tense in active, onOpen, Modifier.weight(1f))
            }
        }
    }
}

private val SMALL_PARTS = listOf(
    R.string.map_if to TenseMapPlaces.conditional,
    R.string.map_non_finite to TenseMapPlaces.nonFinite,
)

/** Two halves of the same width with the axis between them. Each is read to its end before the other. */
@Composable
private fun Sides(left: @Composable ColumnScope.() -> Unit, right: @Composable ColumnScope.() -> Unit) {
    val axis = MaterialTheme.colorScheme.outline
    Row(
        modifier = Modifier.drawBehind {
            val middle = size.width / 2
            drawLine(axis, Offset(middle, 0f), Offset(middle, size.height), 1.5.dp.toPx())
        },
        horizontalArrangement = Arrangement.spacedBy(GAP * 2),
    ) {
        Column(Modifier.weight(1f).semantics { isTraversalGroup = true }, content = left)
        Column(Modifier.weight(1f).semantics { isTraversalGroup = true }, content = right)
    }
}

/** The star stands exactly on the axis, whatever the length of the word. */
@Composable
private fun NowLine() {
    val color = LocalPalette.current.accent
    val star = remember { Path() }
    val line = Modifier.nowLine(color)
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), Arrangement.spacedBy(GAP), Alignment.CenterVertically) {
        Box(Modifier.weight(1f).then(line))
        Box(
            Modifier.size(28.dp).drawBehind {
                star.setFourPointStar(center, size.minDimension / 2)
                drawPath(star, color)
            },
        )
        Row(Modifier.weight(1f), Arrangement.spacedBy(GAP), Alignment.CenterVertically) {
            Box(Modifier.weight(1f).then(line))
            Text(stringResource(R.string.map_now), style = MaterialTheme.typography.labelLarge)
        }
    }
}

private fun Modifier.nowLine(color: Color) = height(2.dp).background(color)

@Composable
private fun OneColumn(active: Set<VerbCategory>, onOpen: (VerbCategory) -> Unit) {
    Column {
        val title = Modifier.padding(top = 16.dp, bottom = 4.dp)
        PartTitle(R.string.map_past, R.string.map_stated_moods, title)
        Places(TenseMapPlaces.pastStated, active, onOpen)
        PartTitle(R.string.map_past, R.string.map_past_wished_moods, title)
        PastWished(active, onOpen)
        NowLine()
        PartTitle(R.string.map_from_now, R.string.map_stated_moods, title)
        Places(TenseMapPlaces.nowStated, active, onOpen)
        PartTitle(R.string.map_from_now, R.string.map_wished_moods, title)
        NowWished(active, onOpen)
        for ((name, places) in SMALL_PARTS) {
            SmallTitle(name, title)
            Places(places, active, onOpen)
        }
    }
}

@Composable
private fun PastWished(active: Set<VerbCategory>, onOpen: (VerbCategory) -> Unit) {
    for (place in TenseMapPlaces.pastWished) {
        Place(place, place.tense in active, onOpen)
        if (place.tense == SUBJUNCTIVE_IMPERFECT) MapNote(R.string.map_note_hablara)
    }
}

@Composable
private fun NowWished(active: Set<VerbCategory>, onOpen: (VerbCategory) -> Unit) {
    Places(TenseMapPlaces.nowWished, active, onOpen)
    MapNote(R.string.map_note_hable)
}

@Composable
private fun Places(places: List<MapPlace>, active: Set<VerbCategory>, onOpen: (VerbCategory) -> Unit, isMirrored: Boolean = false) {
    for (place in places) Place(place, place.tense in active, onOpen, isMirrored = isMirrored)
}

/** A screen reader hears the full name, because two short ones repeat on both sides of the axis. */
@Composable
private fun Place(
    place: MapPlace,
    isActive: Boolean,
    onOpen: (VerbCategory) -> Unit,
    modifier: Modifier = Modifier,
    isMirrored: Boolean = false,
) {
    val name = spanish("${place.example}, ${place.tense.nameEs}")
    val activeState = stringResource(R.string.map_in_set)
    val tile = @Composable {
        Box {
            TenseTile(place.tense, TILE)
            if (isActive) ActiveMark(Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp))
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { onOpen(place.tense) }
            .semantics { if (isActive) stateDescription = activeState }
            .heightIn(min = 48.dp)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!isMirrored) tile()
        Column(
            modifier = Modifier.weight(1f).clearAndSetSemantics { text = name },
            horizontalAlignment = if (isMirrored) Alignment.End else Alignment.Start,
        ) {
            val align = if (isMirrored) TextAlign.End else TextAlign.Start
            Text(spanish(place.example), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, textAlign = align)
            val shortName = stringResource(place.shortName)
            // The two moods of commands have Polish names here.
            Secondary(if (place.tense.group == CategoryGroup.IMPERATIVO) AnnotatedString(shortName) else spanish(shortName), align)
        }
        if (isMirrored) tile()
    }
}

/** A tick on saffron, so that the colour is not the only sign. */
@Composable
private fun ActiveMark(modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    Icon(
        painter = painterResource(R.drawable.ic_check),
        contentDescription = null,
        modifier = modifier
            .background(MaterialTheme.colorScheme.background, CircleShape)
            .padding(2.dp)
            .background(palette.accent, CircleShape)
            .size(16.dp)
            .padding(2.dp),
        tint = palette.onAccent,
    )
}

@Composable
private fun PartTitle(@StringRes title: Int, @StringRes moods: Int, modifier: Modifier, align: TextAlign = TextAlign.Start) {
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() }) {
        val whole = Modifier.fillMaxWidth()
        Text(stringResource(title), whole, style = MaterialTheme.typography.titleSmall, textAlign = align)
        Text(
            text = mixed(stringResource(moods)),
            modifier = whole,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = align,
        )
    }
}

@Composable
private fun SmallTitle(@StringRes title: Int, modifier: Modifier) =
    Text(stringResource(title), modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)

@Composable
private fun MapNote(@StringRes note: Int) = Text(
    text = mixed(stringResource(note)),
    modifier = Modifier.padding(vertical = 6.dp),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun Secondary(text: AnnotatedString, align: TextAlign = TextAlign.Start) = Text(
    text = text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = align,
)

@Preview(locale = "pl", heightDp = 1300)
@Composable
private fun TenseMapPreview() {
    SpanigationTheme(darkTheme = false) { TenseGuidesScreen({}, {}, setOf(PRESENT, PRETERITE), startsWithMap = true) }
}

@Preview(locale = "pl", widthDp = 320, heightDp = 3600, fontScale = 2f)
@Composable
private fun TenseMapDarkLargeTextPreview() {
    SpanigationTheme(darkTheme = true) { TenseGuidesScreen({}, {}, startsWithMap = true) }
}
