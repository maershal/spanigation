package io.github.maershal.spanigation.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.ui.theme.LocalPalette

/** Sections of the bar in display order. Add one only once its screen really works. */
enum class Section(val route: String, @param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    TODAY("home", R.string.home_title, R.drawable.ic_today),
    QUIZZES("quizzes", R.string.quiz_title, R.drawable.ic_quiz),
    GUIDE("guide", R.string.guide_title, R.drawable.ic_book),
    LIBRARY("library", R.string.library_title, R.drawable.ic_library),
    PROGRESS("progress", R.string.progress_title, R.drawable.ic_progress),
}

private val MAX_BAR_WIDTH = 560.dp
private val COLUMN_WIDTH = 88.dp
private val ITEM_PADDING = 4.dp
private val ITEM_SIDE = 2.dp
private val COMPACT_PADDING = 2.dp

/**
 * The sections below the [screen], or on a phone held sideways to the left of it, where a bar would take too much of
 * the height. A screen outside of the sections has nothing [selected] and all the room for itself.
 */
@Composable
fun WithSections(selected: Section?, onSelect: (Section) -> Unit, screen: @Composable (Modifier) -> Unit) {
    val window = LocalWindowInfo.current.containerDpSize
    val isSideways = window.width > window.height && window.height < 480.dp
    Scaffold(
        bottomBar = { if (selected != null && !isSideways) SectionBar(selected, Section.entries, onSelect) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
    ) { bar ->
        // Screens keep clear of system bars and the keyboard themselves, but the sections already cover a part of both.
        Row(Modifier.padding(bar).consumeWindowInsets(bar)) {
            var covered = WindowInsets(0)
            if (selected != null && isSideways) {
                SectionColumn(selected, Section.entries, onSelect)
                covered = sectionInsets(WindowInsetsSides.Left)
            }
            // The same place in both layouts, so that turning the phone keeps the state of the screen.
            screen(Modifier.weight(1f).consumeWindowInsets(covered))
        }
    }
}

@Composable
private fun sectionInsets(sides: WindowInsetsSides) = WindowInsets.systemBars.union(WindowInsets.displayCutout).only(sides)

/**
 * Unlike the bar of Material it grows with the text: into more rows once a label would not fit in one line. Three rows
 * would take a third of a small screen, so they are lower and without icons.
 */
@Composable
fun SectionBar(selected: Section, sections: List<Section>, onSelect: (Section) -> Unit) {
    Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        BoxWithConstraints(
            modifier = Modifier
                .windowInsetsPadding(sectionInsets(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(8.dp)
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.surface)
                .padding(2.dp),
            contentAlignment = Alignment.Center,
        ) {
            val labels = sections.map { stringResource(it.label) }
            val width = minOf(maxWidth, MAX_BAR_WIDTH)
            val style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
            val perRow = when {
                fitInOneRow(labels, style, width, gap = 0.dp, padding = ITEM_SIDE * 2) -> sections.size
                // Four sections look better in two equal rows.
                sections.size > 4 && fitInOneRow(labels, style, width, gap = 0.dp, padding = ITEM_SIDE * 2, columns = 3) -> 3
                else -> 2
            }
            Column(Modifier.widthIn(max = MAX_BAR_WIDTH).selectableGroup()) {
                val rows = sections.chunked(perRow)
                val isCompact = rows.size >= 3
                for (row in rows) {
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        for (section in row) {
                            SectionItem(section, section == selected, Modifier.weight(1f).fillMaxHeight(), isCompact) { onSelect(section) }
                        }
                    }
                }
            }
        }
    }
}

/** The same sections at the left edge. Wider than usual only when enlarged labels need it. */
@Composable
fun SectionColumn(selected: Section, sections: List<Section>, onSelect: (Section) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier
                .fillMaxHeight()
                .windowInsetsPadding(sectionInsets(WindowInsetsSides.Left + WindowInsetsSides.Vertical))
                .widthIn(min = COLUMN_WIDTH)
                .width(IntrinsicSize.Max)
                .verticalScroll(rememberScrollState())
                .selectableGroup(),
        ) {
            for (section in sections) {
                SectionItem(section, section == selected, Modifier.fillMaxWidth()) { onSelect(section) }
            }
        }
    }
}

/** The selected section is a filled shape with a bold label, so it stands out without its colour too. */
@Composable
private fun SectionItem(section: Section, isSelected: Boolean, modifier: Modifier, isCompact: Boolean = false, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val color = if (isSelected) palette.onHero else palette.secondaryText
    val verticalPadding = if (isCompact) COMPACT_PADDING else ITEM_PADDING
    Column(
        modifier = modifier
            .padding(horizontal = ITEM_SIDE, vertical = verticalPadding)
            // After the padding around it, so that all of this height can be tapped.
            .heightIn(min = if (isCompact) 48.dp else 56.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(if (isSelected) palette.hero else palette.card)
            .selectable(isSelected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = ITEM_SIDE, vertical = verticalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (!isCompact) Icon(painterResource(section.icon), contentDescription = null, tint = color)
        Text(
            text = stringResource(section.label),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isSelected) FontWeight.Bold else null,
            color = color,
            textAlign = TextAlign.Center,
        )
    }
}
