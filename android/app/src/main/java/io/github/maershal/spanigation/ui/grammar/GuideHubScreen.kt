package io.github.maershal.spanigation.ui.grammar

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.gapquiz.canBeMastered
import io.github.maershal.spanigation.domain.grammar.GrammarBlock
import io.github.maershal.spanigation.domain.grammar.GrammarGuide
import io.github.maershal.spanigation.domain.grammar.GrammarSection
import io.github.maershal.spanigation.domain.grammar.GuideCatalog
import io.github.maershal.spanigation.domain.grammar.GuideGrouping
import io.github.maershal.spanigation.domain.grammar.GuideLevelBand
import io.github.maershal.spanigation.domain.grammar.GuideSearch
import io.github.maershal.spanigation.domain.grammar.GuideSnippet
import io.github.maershal.spanigation.domain.grammar.GuideTopic
import io.github.maershal.spanigation.domain.grammar.TextSpan
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.SpanishLocale
import io.github.maershal.spanigation.ui.TenseTile
import io.github.maershal.spanigation.ui.fitInOneRow
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.practice.Choices
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.practice.spanishInPolish
import io.github.maershal.spanigation.ui.progress.ShareBar
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.tenses.TenseRow
import io.github.maershal.spanigation.ui.textWidth
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.SpanigationTheme

private const val MAX_QUERY_LENGTH = 120
private val TILE_GAP = 12.dp
private val SHORTCUT_GAP = 6.dp
private val SHORTCUT_PADDING = 2.dp
private val HERO_BUTTON_GAP = 8.dp
private val HERO_BUTTON_PADDING = 10.dp
private val HERO_ICON = 20.dp
private val HERO_ICON_GAP = 6.dp

/** The sign, the paddings and the check mark, all that stands next to "Przeczytane" at the top of a tile. */
private val AROUND_READ_MARK = 92.dp

/** A match further than this from the start of its text would be cut off at the end of a narrow line. */
private const val LETTERS_BEFORE_MATCH = 10
private const val LETTERS_BEFORE_MATCH_IN_SECTION = 3

/** Where "Poradnik" leads. */
class GuideHubNavigation(
    val onOpenGuide: (guideId: String) -> Unit = {},
    val onOpenMap: () -> Unit = {},
    val onOpenTenses: () -> Unit = {},
    val onOpenTense: (VerbCategory) -> Unit = {},
    val onOpenLibrary: () -> Unit = {},
    /** The round about all guides chosen for repetitions. */
    val onRepeatGrammar: () -> Unit = {},
    /** From the search, straight to the section that was found, if there is one. */
    val onOpenGuideSection: (guideId: String, sectionId: String?) -> Unit = { id, _ -> onOpenGuide(id) },
)

/**
 * "Poradnik": all guides to grammar and to the tenses, with one search for both. [guides] are null while they are being
 * read, and [failed] says they cannot be; the tenses work then too. Until one or the other is known nothing is shown, for
 * a moment: a page without its tiles is too short, so the place it was scrolled to would be lost with each new activity.
 */
@Composable
fun GuideHubScreen(
    state: GuideHubState,
    actions: GuideHubActions,
    guides: List<GrammarGuide>?,
    failed: Boolean,
    navigation: GuideHubNavigation,
) {
    if (guides == null && !failed) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {}
        return
    }
    val field = rememberTextFieldState(state.query)
    LaunchedEffect(field, actions) { snapshotFlow { field.text.toString() }.collect(actions::search) }
    ScreenColumn {
        Text(
            text = stringResource(R.string.guide_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.semantics { heading() },
        )
        SearchField(field)
        if (failed) Text(stringResource(R.string.grammar_failed), color = MaterialTheme.colorScheme.error)
        if (state.query.isBlank()) {
            TensesCard(navigation)
            if (!guides.isNullOrEmpty()) Shelf(guides, state, actions, navigation)
        } else {
            Results(guides.orEmpty(), state, field, navigation)
        }
    }
}

@Composable
private fun SearchField(field: TextFieldState) {
    val keyboard = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        state = field,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.guide_hub_search)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon = if (field.text.isEmpty()) {
            null
        } else {
            {
                IconButton(onClick = { field.clearText() }, modifier = Modifier.size(48.dp)) {
                    Icon(painterResource(R.drawable.ic_clear), stringResource(R.string.verbs_clear))
                }
            }
        },
        inputTransformation = InputTransformation.maxLength(MAX_QUERY_LENGTH),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Search,
        ),
        onKeyboardAction = { keyboard?.hide() },
        lineLimits = TextFieldLineLimits.SingleLine,
        shape = MaterialTheme.shapes.small,
    )
}

/** The short names of the tenses that are looked up most often. */
private val SHORTCUTS = listOf(
    VerbCategory.PRESENT to R.string.guide_hub_present,
    VerbCategory.PRETERITE to R.string.guide_hub_preterite,
    VerbCategory.IMPERFECT to R.string.guide_hub_imperfect,
    VerbCategory.SUBJUNCTIVE_PRESENT to R.string.guide_hub_subjunctive,
)

@Composable
private fun countOfTenses(count: Int): String = stringResource(
    polishPlural(count, R.string.guide_hub_tenses_one, R.string.guide_hub_tenses_few, R.string.guide_hub_tenses_many), count,
)

/** The way to all tenses. It works without any guide. */
@Composable
private fun TensesCard(navigation: GuideHubNavigation) {
    val palette = LocalPalette.current
    val count = countOfTenses(VerbCategory.entries.size)
    Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.large, palette.hero, palette.onHero) {
        BoxWithConstraints(Modifier.padding(16.dp)) {
            val width = maxWidth
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text(
                        text = stringResource(R.string.guide_hub_tenses_title),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(stringResource(R.string.guide_hub_tenses_summary, count), style = MaterialTheme.typography.bodyMedium)
                }
                Shortcuts(width, navigation.onOpenTense)
                HeroButtons(width, count, navigation)
            }
        }
    }
}

/** Four in a row, or as many as fit without breaking a name inside a word. */
@Composable
private fun Shortcuts(width: Dp, onOpen: (VerbCategory) -> Unit) {
    val style = MaterialTheme.typography.labelMedium
    val names = SHORTCUTS.map { (_, name) -> stringResource(name) }
    val columns = listOf(4, 2).firstOrNull { fitInOneRow(names, style, width, SHORTCUT_GAP, SHORTCUT_PADDING, it) } ?: 1
    Column(verticalArrangement = Arrangement.spacedBy(SHORTCUT_GAP)) {
        for (row in SHORTCUTS.chunked(columns)) {
            Row(horizontalArrangement = Arrangement.spacedBy(SHORTCUT_GAP)) {
                for ((tense, name) in row) {
                    Shortcut(tense, stringResource(name), Modifier.weight(1f)) { onOpen(tense) }
                }
            }
        }
    }
}

@Composable
private fun Shortcut(tense: VerbCategory, name: String, modifier: Modifier, onOpen: () -> Unit) {
    val palette = LocalPalette.current
    val spoken = spanishInPolish(R.string.grammar_open_tense, tense.nameEs)
    Surface(
        onClick = onOpen,
        modifier = modifier.heightIn(min = 48.dp).semantics { role = Role.Button },
        shape = MaterialTheme.shapes.small,
        color = palette.heroDeep,
        contentColor = palette.onHero,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = SHORTCUT_PADDING, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TenseTile(tense, 32.dp, palette.hero)
            Text(spanish(name), Modifier.clearAndSetSemantics { text = spoken }, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Next to each other only when both texts, with their signs, take one line. */
@Composable
private fun HeroButtons(width: Dp, countOfTenses: String, navigation: GuideHubNavigation) {
    val palette = LocalPalette.current
    val map = stringResource(R.string.map_title)
    val padding = PaddingValues(horizontal = HERO_BUTTON_PADDING, vertical = 8.dp)
    val buttons = @Composable { modifier: Modifier ->
        Button(
            onClick = navigation.onOpenMap,
            modifier = modifier.heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.buttonColors(palette.accent, palette.onAccent),
            contentPadding = padding,
        ) { HeroLabel(R.drawable.ic_grid, map) }
        OutlinedButton(
            onClick = navigation.onOpenTenses,
            modifier = modifier.heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.onHero),
            border = BorderStroke(1.dp, palette.heroLine),
            contentPadding = padding,
        ) { HeroLabel(R.drawable.ic_list, countOfTenses) }
    }
    val besideText = HERO_BUTTON_PADDING + (HERO_ICON + HERO_ICON_GAP) / 2
    if (fitInOneRow(listOf(map, countOfTenses), MaterialTheme.typography.labelLarge, width, HERO_BUTTON_GAP, besideText)) {
        Row(horizontalArrangement = Arrangement.spacedBy(HERO_BUTTON_GAP)) { buttons(Modifier.weight(1f)) }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(HERO_BUTTON_GAP)) { buttons(Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun RowScope.HeroLabel(@DrawableRes icon: Int, text: String) {
    Icon(painterResource(icon), contentDescription = null, Modifier.padding(end = HERO_ICON_GAP).size(HERO_ICON))
    Text(text, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
}

/** All guides in groups. The filters work only while they can be seen. */
@Composable
private fun Shelf(guides: List<GrammarGuide>, state: GuideHubState, actions: GuideHubActions, navigation: GuideHubNavigation) {
    val onOpen = navigation.onOpenGuide
    val marks = marksOf(guides, state)
    val bands = GuideCatalog.availableBands(guides)
    val isByTopic = state.grouping == GuideGrouping.BY_TOPIC
    // The stored set may still name a guide that is gone.
    val read = guides.count { it.id in state.readIds }
    val canFilter = read in 1..<guides.size
    LaunchedEffect(state.onlyUnread, state.hasLoadedReadIds, canFilter) {
        if (state.onlyUnread && state.hasLoadedReadIds && !canFilter) actions.setOnlyUnread(false)
    }
    Totals(read, guides, marks.masteredIds.size)
    val waiting = state.grammar.waiting
    if (waiting > 0) {
        SideButton(stringResource(R.string.guide_hub_repeat_grammar, waiting), navigation.onRepeatGrammar, icon = R.drawable.ic_repeat)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Choices(GuideGrouping.entries, state.grouping, actions::chooseGrouping) {
            stringResource(if (it == GuideGrouping.BY_TOPIC) R.string.guide_hub_by_topic else R.string.guide_hub_by_level)
        }
        // With a single band next to "all" there would be nothing to choose.
        if (isByTopic && bands.size > 2) {
            Choices(bands, state.levelBand.takeIf { it in bands } ?: GuideLevelBand.ALL, actions::chooseLevel) { stringResource(it.label) }
        }
        if (canFilter) OnlyUnreadChip(state.onlyUnread, actions::setOnlyUnread)
    }
    val band = state.levelBand.takeIf { isByTopic && it in bands && bands.size > 2 } ?: GuideLevelBand.ALL
    val isOnlyUnread = state.onlyUnread && canFilter
    val shown = guides.filter { band.matches(it.level) && !(isOnlyUnread && it.id in state.readIds) }
    if (shown.isEmpty()) {
        Text(stringResource(R.string.guide_hub_all_read_filtered))
        SideButton(stringResource(R.string.guide_hub_show_all), {
            actions.setOnlyUnread(false)
            actions.chooseLevel(GuideLevelBand.ALL)
        })
    } else if (isByTopic) {
        for ((topic, group) in GuideCatalog.groupByTopic(shown)) {
            Group(stringResource(topic.label), group, guides.filter { it.topicOnShelf == topic && band.matches(it.level) }, marks, onOpen)
        }
    } else {
        for ((level, group) in GuideCatalog.groupByLevel(shown)) {
            Group(stringResource(R.string.grammar_level, level.name), group, guides.filter { it.level == level }, marks, onOpen)
        }
    }
}

private val GrammarGuide.topicOnShelf: GuideTopic get() = GuideCatalog.metaOf(this).topic

/** What the tiles say about the guides besides their contents. */
private class GuideMarks(val readIds: Set<String>, val masteredIds: Set<String>)

@Composable
private fun marksOf(guides: List<GrammarGuide>, state: GuideHubState): GuideMarks = remember(guides, state.readIds, state.grammar) {
    GuideMarks(state.readIds, guides.filter(state.grammar::isMastered).map { it.id }.toSet())
}

/** How many of all guides have been read, and of those with a quiz mastered, as one text for a screen reader. */
@Composable
private fun Totals(read: Int, guides: List<GrammarGuide>, mastered: Int) {
    val total = guides.size
    val withQuiz = guides.count { it.canBeMastered }
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.guide_hub_total_read, read, total), style = MaterialTheme.typography.bodyMedium)
        ShareBar(read, total)
        if (read == total) {
            Text(
                text = stringResource(R.string.guide_hub_all_read),
                style = MaterialTheme.typography.bodyMedium,
                color = LocalPalette.current.secondaryText,
            )
        }
        if (withQuiz > 0) {
            Text(stringResource(R.string.guide_hub_total_mastered, mastered, withQuiz), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Looks like the choices above it, but can also be switched off. */
@Composable
private fun OnlyUnreadChip(isOn: Boolean, onChange: (Boolean) -> Unit) {
    val shape = MaterialTheme.shapes.small
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (isOn) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .toggleable(isOn, role = Role.Checkbox, onValueChange = onChange)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isOn) Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.padding(end = 4.dp).size(16.dp))
        Text(stringResource(R.string.guide_hub_only_unread), style = MaterialTheme.typography.labelLarge)
    }
}

@get:StringRes
private val GuideLevelBand.label: Int
    get() = when (this) {
        GuideLevelBand.ALL -> R.string.quiz_any
        GuideLevelBand.A1_A2 -> R.string.guide_hub_band_a
        GuideLevelBand.B1 -> R.string.guide_hub_band_b1
        GuideLevelBand.B2 -> R.string.guide_hub_band_b2
    }

/** The [shown] guides of a group. Those hidden because they are read still count in [all]. */
@Composable
private fun Group(
    title: String,
    shown: List<GrammarGuide>,
    all: List<GrammarGuide>,
    marks: GuideMarks,
    onOpen: (guideId: String) -> Unit,
) {
    val read = all.count { it.id in marks.readIds }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GroupTitle(
            title, stringResource(R.string.guide_hub_count, read, all.size),
            spoken = stringResource(R.string.guide_hub_count_spoken, read, all.size),
        )
        Tiles(shown, marks, query = "", onOpen)
    }
}

/** A screen reader hears [spoken] instead of [count]. */
@Composable
private fun GroupTitle(title: String, count: String, spoken: String = count) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        Text(
            text = count,
            style = MaterialTheme.typography.bodyMedium,
            color = LocalPalette.current.secondaryText,
            modifier = Modifier.clearAndSetSemantics { text = AnnotatedString(spoken) },
        )
    }
}

/** Two columns, or one when the screen is narrow or the text enlarged. With a [query] every tile shows where it was found. */
@Composable
private fun Tiles(guides: List<GrammarGuide>, marks: GuideMarks, query: String, onOpen: (guideId: String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val isEnlarged = LocalDensity.current.fontScale > STACKING_SCALE
        val columns = if (maxWidth >= 320.dp && !isEnlarged) 2 else 1
        val tileWidth = (maxWidth - TILE_GAP * (columns - 1)) / columns
        val readMark = textWidth(stringResource(R.string.guide_hub_read), MaterialTheme.typography.labelMedium)
        val hasMarkAtTop = !isEnlarged && readMark + AROUND_READ_MARK <= tileWidth
        Column(verticalArrangement = Arrangement.spacedBy(TILE_GAP)) {
            for (row in guides.chunked(columns)) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(TILE_GAP)) {
                    for (guide in row) {
                        val tile = Modifier.weight(1f).fillMaxHeight()
                        GuideTile(guide, guide.id in marks.readIds, guide.id in marks.masteredIds, hasMarkAtTop, query, tile) {
                            onOpen(guide.id)
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun GuideTile(
    guide: GrammarGuide,
    isRead: Boolean,
    isMastered: Boolean,
    hasMarkAtTop: Boolean,
    query: String,
    modifier: Modifier,
    onOpen: () -> Unit,
) {
    val palette = LocalPalette.current
    val meta = GuideCatalog.metaOf(guide)
    val (field, sign) = topicColors(meta.topic, palette)
    Surface(
        onClick = onOpen,
        modifier = modifier.heightIn(min = 48.dp).semantics(mergeDescendants = true) { role = Role.Button },
        shape = MaterialTheme.shapes.medium,
        color = palette.card,
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().height(60.dp).background(field).padding(start = 16.dp, end = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(meta.icon.drawable), contentDescription = null, Modifier.size(24.dp), tint = sign)
                if (isRead && hasMarkAtTop) {
                    ReadMark(Modifier.background(palette.card, CircleShape).padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
            // Only for the eye: the mark says the same.
            Box(Modifier.fillMaxWidth().height(4.dp).background(if (isRead) palette.success else palette.selection))
            Column(Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 16.dp), Arrangement.spacedBy(4.dp)) {
                Text(guide.titlePl, style = MaterialTheme.typography.titleMedium.copy(lineBreak = LineBreak.Heading))
                if (isRead && !hasMarkAtTop) ReadMark()
                if (isMastered) TileMark(R.drawable.ic_mastered, R.string.guide_hub_mastered)
                Text(summaryOf(guide), style = MaterialTheme.typography.bodyMedium, color = palette.secondaryText)
                if (query.isNotBlank()) Snippet(guide, query)
                if (guide.trust != ContentTrust.APPROVED) DraftLabel()
            }
        }
    }
}

/** E.g. *A2 · 5 sekcji · quiz*. */
@Composable
private fun summaryOf(guide: GrammarGuide): String {
    val count = GuideCatalog.sectionCount(guide)
    val sections = polishPlural(
        count, R.string.guide_hub_sections_one, R.string.guide_hub_sections_few, R.string.guide_hub_sections_many,
    )
    return listOfNotNull(
        guide.level.name, stringResource(sections, count), stringResource(R.string.guide_hub_quiz).takeIf { guide.quiz != null },
    ).joinToString(" · ")
}

@Composable
private fun ReadMark(modifier: Modifier = Modifier) = TileMark(R.drawable.ic_check, R.string.guide_hub_read, modifier)

@Composable
private fun TileMark(@DrawableRes icon: Int, @StringRes label: Int, modifier: Modifier = Modifier) {
    val color = LocalPalette.current.success
    Row(modifier, Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(14.dp), tint = color)
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}

/** One line with the words that were found, unless the title has them. */
@Composable
private fun Snippet(guide: GrammarGuide, query: String) {
    val found = remember(guide, query) { GuideSearch.snippet(guide, query) } ?: return
    val isSection = found.source == GuideSnippet.Source.SECTION
    val start = startBefore(found, if (isSection) LETTERS_BEFORE_MATCH_IN_SECTION else LETTERS_BEFORE_MATCH)
    val mark = SpanStyle(color = LocalPalette.current.vowel, fontWeight = FontWeight.Bold)
    val inSection = stringResource(R.string.guide_hub_in_section)
    val line = buildAnnotatedString {
        if (isSection) append("$inSection ")
        if (start > 0) append("…")
        val language = SpanStyle(localeList = SpanishLocale.takeIf { found.source == GuideSnippet.Source.VERB })
        withStyle(language) {
            append(found.text.substring(start, found.start))
            withStyle(mark) { append(found.text.substring(found.start, found.end)) }
            append(found.text.substring(found.end))
        }
    }
    Text(
        text = line,
        style = MaterialTheme.typography.bodyMedium,
        color = LocalPalette.current.secondaryText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The start of a whole word at most [letters] before the match, or of the word with the match. */
private fun startBefore(found: GuideSnippet, letters: Int): Int {
    if (found.start <= letters) return 0
    val starts = (1..found.start).filter { found.text[it - 1] == ' ' }
    return starts.firstOrNull { it >= found.start - letters } ?: starts.lastOrNull() ?: 0
}

/** Often looked for. Only those that find something now are shown. */
private val HINTS = listOf(
    Hint(R.string.guide_hub_hint_por_para, isSpanish = true),
    Hint(R.string.guide_hub_hint_subjunctive, isSpanish = true),
    Hint(R.string.guide_hub_hint_ser_estar, isSpanish = true),
    Hint(R.string.guide_hub_hint_commands),
    Hint(R.string.guide_hub_hint_articles),
    Hint(R.string.guide_hub_hint_accent),
)

private class Hint(@param:StringRes val text: Int, val isSpanish: Boolean = false)

/** Tenses and guides of every level. */
@Composable
private fun Results(guides: List<GrammarGuide>, state: GuideHubState, field: TextFieldState, navigation: GuideHubNavigation) {
    val found = remember(guides, state.query) { GuideSearch.find(guides, state.query) }
    val tenses = countOfTenses(found.tenses.size)
    val topics = stringResource(
        polishPlural(
            found.guides.size, R.string.guide_hub_guides_one, R.string.guide_hub_guides_few, R.string.guide_hub_guides_many,
        ),
        found.guides.size,
    )
    Text(
        text = when {
            found.isEmpty -> stringResource(R.string.guide_hub_none_found, state.query.trim())
            found.guides.isEmpty() -> stringResource(R.string.guide_hub_found, tenses)
            found.tenses.isEmpty() -> stringResource(R.string.guide_hub_found, topics)
            else -> stringResource(R.string.guide_hub_found_both, tenses, topics)
        },
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
    if (found.isEmpty) SideButton(stringResource(R.string.verbs_clear), { field.clearText() })
    if (found.tenses.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GroupTitle(stringResource(R.string.guide_hub_found_tenses), found.tenses.size.toString())
            InfoCard {
                Column {
                    found.tenses.forEachIndexed { index, tense ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        TenseRow(tense) { navigation.onOpenTense(tense) }
                    }
                }
            }
        }
    }
    if (found.guides.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GroupTitle(stringResource(R.string.guide_hub_found_guides), found.guides.size.toString())
            Tiles(found.guides, marksOf(found.guides, state), state.query) { id ->
                val section = GuideSearch.matchingSectionId(found.guides.first { it.id == id }, state.query)
                navigation.onOpenGuideSection(id, section)
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    Hints(guides, state.query) { field.setTextAndPlaceCursorAtEnd(it) }
    TextButton(navigation.onOpenLibrary, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(stringResource(R.string.guide_hub_to_library), Modifier.weight(1f, fill = false), textAlign = TextAlign.Center)
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun Hints(guides: List<GrammarGuide>, query: String, onChoose: (String) -> Unit) {
    val all = HINTS.map { stringResource(it.text) to it.isSpanish }
    val useful = remember(guides, all) { all.filter { (text, _) -> !GuideSearch.find(guides, text).isEmpty } }
    val others = useful.filter { (text, _) -> !text.equals(query.trim(), ignoreCase = true) }
    if (others.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.guide_hub_hints),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for ((text, isSpanish) in others) {
                OutlinedButton(
                    onClick = { onChoose(text) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) { Text(if (isSpanish) spanish(text) else AnnotatedString(text)) }
            }
        }
    }
}

private object NoHubActions : GuideHubActions {
    override fun search(query: String) = Unit
    override fun chooseGrouping(grouping: GuideGrouping) = Unit
    override fun chooseLevel(band: GuideLevelBand) = Unit
    override fun setOnlyUnread(isOnly: Boolean) = Unit
}

private val PreviewGuides = listOf(
    Triple("ser-vs-estar", "Ser vs estar", Level.A2),
    Triple("indefinido-vs-imperfecto", "Indefinido vs imperfecto", Level.A2),
    Triple("subjuntivo", "Subjuntivo vs indicativo", Level.B1),
    Triple("por-vs-para", "Por vs para", Level.B1),
).map { (id, title, level) ->
    GrammarGuide(
        id = id, titlePl = title, summaryPl = "Dwa czasy przeszłe i ich użycie.", level = level,
        relatedVerbs = emptyList(), relatedCategories = emptyList(), trust = ContentTrust.APPROVED,
        sections = listOf(GrammarSection("wybor", "Od czego zależy wybór", listOf(GrammarBlock.Prose(listOf(TextSpan("Tekst.")))))),
    )
}

@Preview(locale = "pl", widthDp = 411, heightDp = 1400)
@Composable
private fun GuideHubPreview() {
    val state = GuideHubState(readIds = setOf("ser-vs-estar"))
    SpanigationTheme(darkTheme = false) { GuideHubScreen(state, NoHubActions, PreviewGuides, failed = false, GuideHubNavigation()) }
}

@Preview(locale = "pl", widthDp = 411, heightDp = 1400)
@Composable
private fun GuideHubSearchPreview() {
    val state = GuideHubState(query = "przesz", readIds = setOf("ser-vs-estar"))
    SpanigationTheme(darkTheme = true) { GuideHubScreen(state, NoHubActions, PreviewGuides, failed = false, GuideHubNavigation()) }
}

@Preview(locale = "pl", widthDp = 320, heightDp = 3000, fontScale = 2f)
@Composable
private fun GuideHubLargeTextPreview() {
    val state = GuideHubState(readIds = setOf("ser-vs-estar"))
    SpanigationTheme(darkTheme = true) { GuideHubScreen(state, NoHubActions, PreviewGuides, failed = false, GuideHubNavigation()) }
}
