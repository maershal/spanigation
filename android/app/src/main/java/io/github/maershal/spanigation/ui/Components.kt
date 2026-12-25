package io.github.maershal.spanigation.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.CategoryGroup
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.ui.theme.LocalPalette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.withTimeoutOrNull

val SpanishLocale = LocaleList("es-ES")

/** A span rather than a text style, because only spans tell TalkBack to change the language. */
fun spanish(text: String) = AnnotatedString(text, SpanStyle(localeList = SpanishLocale))

private const val KEEPS_PLACE_FOR_MS = 2_000L

/**
 * A new activity learns only after its first frames how much room the system bars and the sections take. Until then the
 * page can be scrolled less far, which would cut a saved place near its end. So for a moment it goes back there as soon as
 * it can, unless it has been scrolled in the meantime. A jump to the very end cannot be told from a page that has become too
 * short, so a screen that jumps says so with [canRestore], which is asked again after every move.
 */
@Composable
internal fun rememberKeptScrollState(canRestore: () -> Boolean = { true }): ScrollState {
    val scroll = rememberScrollState()
    val kept = remember(scroll) { scroll.value }
    LaunchedEffect(scroll) {
        if (kept == 0) return@LaunchedEffect
        withTimeoutOrNull(KEEPS_PLACE_FOR_MS) {
            var place = scroll.value
            snapshotFlow { scroll.value to scroll.maxValue }
                // Only a page that has become too short moves by itself, and then to its end.
                .takeWhile { (value, end) -> canRestore() && (value == place || value == end) }
                .collect { (_, end) ->
                    place = minOf(kept, end)
                    if (scroll.value != place) scroll.scrollTo(place)
                }
        }
    }
    return scroll
}

/**
 * One scrolling column, centred on wide screens and kept clear of system bars and the keyboard.
 * [spacing] separates the elements and the content from the top and bottom edges.
 * With [fillsHeight] an element with a weight takes the height left on the screen, but never less than it needs.
 * [below] follows without taking any of that height. A screen that moves the page itself passes its own [scroll].
 */
@Composable
fun ScreenColumn(
    modifier: Modifier = Modifier,
    spacing: Dp = 16.dp,
    fillsHeight: Boolean = false,
    below: (@Composable () -> Unit)? = null,
    scroll: ScrollState = rememberKeptScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(scroll),
            // Passes on the height of the screen as the least height of the column.
            propagateMinConstraints = true,
        ) {
            val width = Modifier.wrapContentWidth().widthIn(max = 560.dp).fillMaxWidth()
            val main = @Composable {
                Column(
                    modifier = width
                        .then(if (fillsHeight) Modifier.height(IntrinsicSize.Min) else Modifier)
                        .padding(horizontal = 16.dp, vertical = spacing),
                    verticalArrangement = Arrangement.spacedBy(spacing),
                    content = content,
                )
            }
            Layout(
                content = {
                    main()
                    if (below != null) Box(width.padding(start = 16.dp, end = 16.dp, bottom = spacing)) { below() }
                },
            ) { parts, constraints ->
                val placed = parts.mapIndexed { i, part -> part.measure(if (i == 0) constraints else constraints.copy(minHeight = 0)) }
                layout(placed.maxOf { it.width }, placed.sumOf { it.height }) {
                    var y = 0
                    for (part in placed) {
                        part.place(0, y)
                        y += part.height
                    }
                }
            }
        }
    }
}

/** The arrow alone, for a screen without a title of its own. A screen reader hears [label]. */
@Composable
fun BackButton(@StringRes label: Int, onClick: () -> Unit) {
    IconButton(onClick, Modifier.size(48.dp)) {
        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(label))
    }
}

/** [action] stands at the right edge. */
@Composable
fun ScreenHeader(title: String, @StringRes backLabel: Int, onBack: () -> Unit, action: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BackButton(backLabel, onBack)
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        action()
    }
}

/**
 * Says whether something is unfolded, for the eye only: the row itself has to give its state to a screen reader.
 * At the right edge ([atEnd]) it points down or up, because an arrow to the right means another screen there.
 */
@Composable
fun FoldArrow(isOpen: Boolean, atEnd: Boolean = false) {
    val angle = when {
        atEnd && isOpen -> -90f
        atEnd || isOpen -> 90f
        else -> 0f
    }
    Icon(
        painter = painterResource(R.drawable.ic_chevron_right),
        contentDescription = null,
        modifier = Modifier.rotate(angle),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Whether [labels] stand next to each other in equal parts of [width], each in one line, with [padding] at both sides
 * of a label. Fewer [columns] than labels mean that the rest goes to further rows. Two spare dp cover the rounding of every padding to whole pixels: one pixel short would break a word.
 */
@Composable
fun fitInOneRow(labels: List<String>, style: TextStyle, width: Dp, gap: Dp, padding: Dp, columns: Int = labels.size): Boolean {
    val measurer = rememberTextMeasurer(cacheSize = labels.size)
    val widest = labels.maxOf { measurer.measure(it, style, softWrap = false).size.width }
    return with(LocalDensity.current) {
        widest <= ((width - gap * (columns - 1)) / columns - padding * 2 - 2.dp).toPx()
    }
}

/** The width of [text] in one line. */
@Composable
fun textWidth(text: String, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    return with(LocalDensity.current) { measurer.measure(text, style, softWrap = false).size.width.toDp() }
}

/** The height of [text] broken into lines of [width]. */
@Composable
fun textHeight(text: String, style: TextStyle, width: Dp): Dp {
    val measurer = rememberTextMeasurer()
    return with(LocalDensity.current) {
        measurer.measure(text, style, constraints = Constraints(maxWidth = width.roundToPx())).size.height.toDp()
    }
}

@Composable
fun InfoCard(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
            }
            content()
        }
    }
}

/** A card showing only its [title], and a [notice] if there is one, until it is tapped. */
@Composable
fun FoldedCard(
    title: String,
    notice: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val openState = stringResource(if (isOpen) R.string.unfolded else R.string.folded)
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { isOpen = !isOpen }
                .semantics {
                    heading()
                    stateDescription = openState
                }
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            FoldArrow(isOpen, atEnd = true)
        }
        if (isOpen) {
            Column(
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        }
        if (notice != null) {
            Column(
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = notice,
            )
        }
    }
}

/** A button beside the title of a section. */
@Composable
fun CardIconButton(@DrawableRes icon: Int, label: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    FilledIconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp),
        shape = MaterialTheme.shapes.small,
        colors = IconButtonDefaults.filledIconButtonColors(colors.surface, colors.onSurface),
    ) { Icon(painterResource(icon), label) }
}

@Composable
fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) = MainButton(AnnotatedString(text), onClick, modifier)

@Composable
fun MainButton(text: AnnotatedString, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(LocalPalette.current.accent, LocalPalette.current.onAccent),
    ) { Text(text, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center) }
}

/** A screen reader hears [name] instead of [text] if there is one. An [icon] only decorates the text. */
@Composable
fun SideButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    name: AnnotatedString? = null,
    @DrawableRes icon: Int? = null,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        // Two buttons with icons side by side would otherwise break their texts inside a word.
        contentPadding = if (icon == null) ButtonDefaults.ContentPadding else PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        if (icon != null) Icon(painterResource(icon), contentDescription = null, Modifier.padding(end = 8.dp).size(20.dp))
        val semantics = if (name == null) Modifier else Modifier.clearAndSetSemantics { this.text = name }
        Text(text, semantics, textAlign = TextAlign.Center)
    }
}

/**
 * Picks the Polish plural of a counted noun. Android plurals would follow the language of the phone,
 * while this interface is always Polish.
 */
@StringRes
fun polishPlural(count: Int, @StringRes one: Int, @StringRes few: Int, @StringRes many: Int): Int = when {
    count == 1 -> one
    count % 10 in 2..4 && count % 100 !in 12..14 -> few
    else -> many
}

/** One round takes at most [roundSize] mistakes, so a longer queue is named as such. */
@Composable
fun repeatMistakesText(toFix: Int, roundSize: Int): String {
    if (toFix > roundSize) {
        return stringResource(R.string.repeat_mistakes_part, roundSize, toFix)
    }
    val label = polishPlural(
        toFix, R.string.repeat_mistakes_one, R.string.repeat_mistakes_few, R.string.repeat_mistakes_many,
    )
    return stringResource(label, toFix)
}

private val dayAndMonth = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("pl-PL"))

/** E.g. *21 grudnia*. */
fun polishDay(day: LocalDate): String = dayAndMonth.format(day)

private val weekday = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("pl-PL"))

/** E.g. *czwartek, 24 grudnia*. */
fun polishWeekday(day: LocalDate): String = weekday.format(day)

private val dayAndTime = DateTimeFormatter.ofPattern("d MMMM, HH:mm", Locale.forLanguageTag("pl-PL"))

/** E.g. *21 grudnia, 18:05*, in the time zone of the phone. */
fun polishTime(time: Instant): String = dayAndTime.format(time.atZone(ZoneId.systemDefault()))

/** The Polish name of a group of tenses. */
@get:StringRes
val CategoryGroup.moodLabel: Int
    get() = when (this) {
        CategoryGroup.INDICATIVO_START, CategoryGroup.INDICATIVO_FURTHER -> R.string.tenses_indicative
        CategoryGroup.SUBJUNTIVO -> R.string.tenses_subjunctive
        CategoryGroup.IMPERATIVO -> R.string.set_commands
        CategoryGroup.NON_FINITE -> R.string.set_non_finite
        CategoryGroup.PERIPHRASIS -> R.string.set_periphrasis
    }

/** E.g. *Indicativo · Presente*. Other groups name the mood in the category itself, or have none. */
fun categoryLabel(category: VerbCategory): String = when (category.group) {
    CategoryGroup.INDICATIVO_START, CategoryGroup.INDICATIVO_FURTHER -> "Indicativo · ${category.nameEs}"
    else -> category.nameEs
}

/** As [categoryLabel], but the badge of a card uses the shorter of the two names of the preterite. */
fun badgeLabel(category: VerbCategory): String =
    if (category == VerbCategory.PRETERITE) "Indicativo · Pretérito indefinido" else categoryLabel(category)

/** E.g. *él / ella / usted*, and *nosotros/as* for the two genders of one pronoun, but *él / ella*. */
fun pronounsLabel(pronouns: List<String>): String = pronounsLabel(pronouns, " / ")

private fun pronounsLabel(pronouns: List<String>, separator: String): String =
    // Short for nosotros, nosotras and for vosotros, vosotras.
    if (pronouns.size == 2 && pronouns.last().endsWith("otras")) "${pronouns.first()}/as" else pronouns.joinToString(separator)

/** E.g. *tú · Presente* or *nosotros/as · Presente*. A [pronoun] narrows the person down to the cue that was really shown. */
fun slotLabel(slot: FormSlot, pronoun: String? = null): String {
    val person = pronoun ?: pronounsLabel(slot.category.pronouns(slot.person), "/")
    return listOf(person, slot.category.nameEs).filter { it.isNotEmpty() }.joinToString(" · ")
}
