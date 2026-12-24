package io.github.maershal.spanigation.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.LetterStart
import io.github.maershal.spanigation.domain.library.MatchedForm
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.library.SwitchedOff
import io.github.maershal.spanigation.domain.library.VerbFilter
import io.github.maershal.spanigation.domain.library.VerbMatch
import io.github.maershal.spanigation.domain.library.VerbOrder
import io.github.maershal.spanigation.domain.library.VerbPractice
import io.github.maershal.spanigation.domain.settings.VerbLayout
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.fitInOneRow
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.practice.VerbBadges
import io.github.maershal.spanigation.ui.slotLabel
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

private const val MAX_QUERY_LENGTH = 120

/** The next page is asked for this many rows before the end of the loaded ones. */
private const val ROWS_AHEAD = 15

/** The place of the search field or the tabs in a list, below the title. */
private const val CONTROLS_INDEX = 1

/** Columns are at least this wide, except on a phone too narrow for two of them. */
private val COLUMN_WIDTH = 180.dp
private val LIST_WIDTH = 560.dp
private val GRID_WIDTH = 840.dp

/**
 * "Biblioteka": all verbs, from A to Z or by frequency, in a list or in columns. After a return from a verb the focus is
 * on it again. [onTenseGuides] opens the pages about the tenses themselves, [onGrammar] the guides to other topics. [onOpenVerb] also gets the tense and the form that were found, when there is no doubt which ones.
 */
@Composable
fun LibraryScreen(
    state: LibraryState,
    actions: LibraryActions,
    onImport: () -> Unit,
    onTenseGuides: () -> Unit,
    onGrammar: () -> Unit,
    onOpenVerb: (verbId: String, tense: VerbCategory?, formId: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val results = state.results
    val field = rememberTextFieldState(state.query)
    LaunchedEffect(field, actions) { snapshotFlow { field.text.toString() }.collect(actions::search) }

    // A restored position would be lost in a list that has no rows yet, so it is taken up only with the results.
    val gridState = if (results == VerbResults.Loading) remember { LazyGridState() } else rememberLazyGridState()
    val isEnlarged = LocalDensity.current.fontScale > STACKING_SCALE
    // Large controls and a keyboard would leave no room for what has been found.
    val isCompact = isEnlarged && results is VerbResults.Ready && results.query.isNotBlank()
    if (results is VerbResults.Ready) {
        ReturnToTopOnChange(
            choice = "${results.order}:${results.filter}:${results.query}",
            firstVisible = { if (isCompact) CONTROLS_INDEX else gridState.firstVisibleItemIndex },
            scrollTo = { gridState.scrollToItem(it) },
        )
        if (isCompact) KeepTitleAwayWhenShrinking(gridState)
        LaunchedEffect(gridState, results.query, results.order, results.filter, results.matches.size, results.total) {
            snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
                .first { it >= results.matches.size - ROWS_AHEAD }
            actions.loadMore()
        }
    }

    var openedVerb by rememberSaveable { mutableStateOf<String?>(null) }
    // Taken from the saved state only when the screen appears, so a tap does not move the focus before leaving.
    var returningFrom by remember { mutableStateOf(openedVerb) }
    // The index of the verb to jump to, until it has been loaded.
    var jumpTarget by rememberSaveable { mutableStateOf<Int?>(null) }

    val isGrid = state.layout == VerbLayout.GRID && !isEnlarged
    val headers = if (results is VerbResults.Ready) {
        headers(state, results, actions, showsLayout = !isEnlarged, isCompact) { index ->
            jumpTarget = index
            actions.loadUpTo(index)
        }
    } else {
        emptyList()
    }
    val target = jumpTarget
    if (target != null && results is VerbResults.Ready) {
        LaunchedEffect(target, results) {
            val verb = results.matches.getOrNull(target)
            if (verb != null) {
                // The search field covers the top of the list.
                val covered = gridState.layoutInfo.visibleItemsInfo.find { it.index == CONTROLS_INDEX }?.size?.height ?: 0
                gridState.scrollToItem(CONTROLS_INDEX + 1 + headers.size + target, -covered)
                returningFrom = verb.verb.id
            }
            // Without its letters the list is not the one that was jumped in.
            if (verb != null || results.letters.isEmpty() || target >= results.total) jumpTarget = null
        }
    }

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            val width = minOf(maxWidth, if (isGrid) GRID_WIDTH else LIST_WIDTH)
            LazyVerticalGrid(
                // Adaptive cells would leave one column where rounding to pixels takes a hair off the second.
                columns = GridCells.Fixed(if (isGrid) maxOf(2, (width / COLUMN_WIDTH).toInt()) else 1),
                modifier = Modifier.width(width).fillMaxHeight(),
                state = gridState,
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                wide { TitleRow(onImport, onTenseGuides, onGrammar) }
                stickyHeader { SearchField(field) }
                when (results) {
                    VerbResults.Loading -> wide { LoadingRow() }
                    VerbResults.Failed -> wide { FailedRow(actions::retry) }
                    is VerbResults.Ready -> {
                        for (header in headers) wide(header.key) { header.content() }
                        val byFrequency = results.hasRanks && results.order == VerbOrder.FREQUENCY
                        fun verbs(matches: List<VerbMatch>) = items(matches, key = { it.verb.id }) { match ->
                            val open = { tense: VerbCategory?, formId: String? ->
                                openedVerb = match.verb.id
                                onOpenVerb(match.verb.id, tense, formId)
                            }
                            VerbItem(
                                match = match,
                                isInGrid = isGrid,
                                showsRank = byFrequency,
                                query = results.query,
                                takesFocus = match.verb.id == returningFrom,
                                onFocused = {
                                    returningFrom = null
                                    openedVerb = null
                                },
                                onOpen = open,
                            )
                        }
                        if (byFrequency && results.query.isBlank()) {
                            for ((part, matches) in results.matches.groupBy { rankPart(it.verb.rank) }) {
                                wide(":part $part") { RankHeading(part) }
                                verbs(matches)
                            }
                        } else {
                            verbs(results.matches)
                        }
                        if (results.matches.size < results.total) {
                            wide { Message(stringResource(R.string.verbs_loading_more)) }
                        }
                    }
                }
            }
        }
    }
}

/** An item as wide as the whole list. */
private fun LazyGridScope.wide(key: String? = null, content: @Composable () -> Unit) =
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }

/** The [key] holds a colon, so that it is never the ID of a verb. */
private class Header(val key: String, val content: @Composable () -> Unit)

/** What stands between the search field and the first verb. Listed apart from the list, because jumping has to count them. */
private fun headers(
    state: LibraryState,
    results: VerbResults.Ready,
    actions: LibraryActions,
    showsLayout: Boolean,
    isCompact: Boolean,
    onJump: (index: Int) -> Unit,
): List<Header> = buildList {
    add(
        Header(":count") {
            CountRow(
                results.total, state.isSearching,
                showsOrder = !results.hasRanks,
                layout = state.layout.takeIf { showsLayout && results.total > 0 },
                onArrange = actions::arrange,
            )
        },
    )
    if (isCompact) {
        add(Header(":choices") { ChoicesInALine(state, results.hasRanks, actions) })
    } else if (results.hasRanks) {
        add(Header(":order") { OrderChoice(state.order, actions::sortBy) })
    }
    if (state.choiceFailed) add(Header(":failed") { SaveFailed(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) })
    // An empty library has nothing to divide.
    if (!isCompact && (results.total > 0 || results.query.isNotBlank() || results.filter != VerbFilter.ALL)) {
        add(Header(":filter") { FilterChoice(state.filter, actions::filterBy) })
    }
    if (results.filter == VerbFilter.SWITCHED_OFF && !results.switchedOff.isNothing) {
        add(Header(":off") { SwitchedOffRow(results.switchedOff, state.saveFailed, actions::switchEverythingOn) })
    }
    if (results.letters.isNotEmpty()) add(Header(":letters") { JumpRow(results.letters, onJump) })
    if (results.total == 0) add(Header(":empty") { EmptyRow(results, state.deck) })
}

/** Only another [choice], e.g. a query or a tab, moves the list. Returning to the screen or new content does not. */
@Composable
internal fun ReturnToTopOnChange(choice: String, firstVisible: () -> Int, scrollTo: suspend (index: Int) -> Unit) {
    var shownChoice by rememberSaveable { mutableStateOf(choice) }
    LaunchedEffect(choice) {
        if (choice != shownChoice) {
            shownChoice = choice
            // The controls stay where they are, also when the title has been scrolled away.
            if (firstVisible() >= CONTROLS_INDEX) scrollTo(CONTROLS_INDEX)
        }
    }
}

/**
 * As long as everything fits, a list cannot scroll its title away. When the keyboard then takes its part of the screen,
 * the title would stay and push the results under it.
 */
@Composable
private fun KeepTitleAwayWhenShrinking(gridState: LazyGridState) {
    LaunchedEffect(gridState) {
        var height = 0
        snapshotFlow { gridState.layoutInfo.viewportSize.height }.collect {
            if (it < height && gridState.firstVisibleItemIndex < CONTROLS_INDEX) gridState.scrollToItem(CONTROLS_INDEX)
            height = it
        }
    }
}

/** Asks for a letter in a window of its own, so that nothing covers the list. */
@Composable
private fun JumpRow(letters: List<LetterStart>, onJump: (index: Int) -> Unit) {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        SideButton(stringResource(R.string.verbs_jump), onClick = { isAsking = true })
    }
    if (!isAsking) return
    AlertDialog(
        onDismissRequest = { isAsking = false },
        title = { Text(stringResource(R.string.verbs_jump_title)) },
        text = {
            FlowRow(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(ORDER_GAP),
            ) {
                for (letter in letters) {
                    TextButton(
                        onClick = {
                            isAsking = false
                            onJump(letter.index)
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(stringResource(R.string.verbs_letter, letter.letter, letter.count)) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { isAsking = false }) { Text(stringResource(R.string.import_cancel)) }
        },
    )
}

@Composable
private fun TitleRow(onImport: () -> Unit, onTenseGuides: () -> Unit, onGrammar: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.library_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(end = 16.dp).semantics { heading() },
        )
        TextButton(onClick = onTenseGuides, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.guides_title))
        }
        TextButton(onClick = onGrammar, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.grammar_title))
        }
        TextButton(onClick = onImport, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.library_import))
        }
    }
}

@Composable
private fun SearchField(field: TextFieldState) {
    val keyboard = LocalSoftwareKeyboardController.current
    Surface(color = MaterialTheme.colorScheme.background) {
        OutlinedTextField(
            state = field,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            label = { Text(stringResource(R.string.verbs_search)) },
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
}

@Composable
private fun CountRow(
    total: Int,
    isSearching: Boolean,
    showsOrder: Boolean,
    layout: VerbLayout?,
    onArrange: (VerbLayout) -> Unit,
) {
    // Most searches end before anyone could read this, so only a slow one is mentioned.
    var isSlow by remember { mutableStateOf(false) }
    LaunchedEffect(isSearching) {
        if (isSearching) delay(300)
        isSlow = isSearching
    }
    val count = stringResource(
        polishPlural(total, R.string.verbs_count_one, R.string.verbs_count_few, R.string.verbs_count_many), total,
    )
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        FlowRow(
            modifier = Modifier.weight(1f).padding(end = 8.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (isSlow) stringResource(R.string.verbs_searching) else count,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(end = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (showsOrder) {
                Text(
                    text = stringResource(R.string.verbs_order),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (layout != null) {
            val isList = layout == VerbLayout.LIST
            IconButton(
                onClick = { onArrange(if (isList) VerbLayout.GRID else VerbLayout.LIST) },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    painter = painterResource(if (isList) R.drawable.ic_grid else R.drawable.ic_list),
                    contentDescription = stringResource(if (isList) R.string.verbs_show_grid else R.string.verbs_show_list),
                )
            }
        }
    }
}

/** Two halves of a row, or one below the other when enlarged text would break a word. */
@Composable
private fun OrderChoice(selected: VerbOrder, onSelect: (VerbOrder) -> Unit) {
    val name = stringResource(R.string.verbs_order_name)
    val labels = VerbOrder.entries.associateWith { orderLabel(it) }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        val style = MaterialTheme.typography.labelLarge
        val isInOneRow = fitInOneRow(labels.values.toList(), style, maxWidth, ORDER_GAP, ORDER_PADDING)
        FlowRow(
            modifier = Modifier.fillMaxWidth().selectableGroup().semantics { contentDescription = name },
            horizontalArrangement = Arrangement.spacedBy(ORDER_GAP),
            verticalArrangement = Arrangement.spacedBy(ORDER_GAP),
        ) {
            for ((order, label) in labels) {
                Choice(
                    label = label,
                    isSelected = order == selected,
                    onSelect = { onSelect(order) },
                    modifier = if (isInOneRow) Modifier.weight(1f) else Modifier.fillMaxWidth(),
                    padding = ORDER_PADDING,
                )
            }
        }
    }
}

@Composable
private fun orderLabel(order: VerbOrder) =
    stringResource(if (order == VerbOrder.ALPHABET) R.string.verbs_order_alphabet else R.string.verbs_order_frequency)

/** One of a few choices of which exactly one holds. */
@Composable
private fun Choice(label: String, isSelected: Boolean, onSelect: () -> Unit, modifier: Modifier, padding: Dp) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(if (isSelected) colors.primaryContainer else colors.surface)
            .selectable(isSelected, role = Role.RadioButton) { if (!isSelected) onSelect() }
            .heightIn(min = 48.dp)
            .padding(horizontal = padding, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) colors.primary else colors.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

/** Which verbs the list shows. All four stand in one line on an ordinary phone. */
@Composable
private fun FilterChoice(selected: VerbFilter, onSelect: (VerbFilter) -> Unit) {
    val name = stringResource(R.string.verbs_filter_name)
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .selectableGroup()
            .semantics { contentDescription = name },
        horizontalArrangement = Arrangement.spacedBy(ORDER_GAP),
        verticalArrangement = Arrangement.spacedBy(ORDER_GAP),
    ) {
        FilterChoices(selected, onSelect)
    }
}

@Composable
private fun FilterChoices(selected: VerbFilter, onSelect: (VerbFilter) -> Unit) {
    for (filter in VerbFilter.entries) {
        val label = when (filter) {
            VerbFilter.ALL -> R.string.verbs_filter_all
            VerbFilter.IN_PRACTICE -> R.string.verbs_filter_on
            VerbFilter.SWITCHED_OFF -> R.string.verbs_filter_off
            VerbFilter.FAVORITES -> R.string.favorites
        }
        Choice(stringResource(label), filter == selected, onSelect = { onSelect(filter) }, Modifier, FILTER_PADDING)
    }
}

/** The filters and the order in one low line that scrolls sideways. */
@Composable
private fun ChoicesInALine(state: LibraryState, showsOrder: Boolean, actions: LibraryActions) {
    val filters = stringResource(R.string.verbs_filter_name)
    val orders = stringResource(R.string.verbs_order_name)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.selectableGroup().semantics { contentDescription = filters },
            horizontalArrangement = Arrangement.spacedBy(ORDER_GAP),
        ) { FilterChoices(state.filter, actions::filterBy) }
        if (showsOrder) {
            Row(
                modifier = Modifier.selectableGroup().semantics { contentDescription = orders },
                horizontalArrangement = Arrangement.spacedBy(ORDER_GAP),
            ) {
                for (order in VerbOrder.entries) {
                    Choice(orderLabel(order), order == state.order, { actions.sortBy(order) }, Modifier, FILTER_PADDING)
                }
            }
        }
    }
}

/** Says how much is off, also when only single forms are, and switches all of it on after a question. */
@Composable
private fun SwitchedOffRow(switchedOff: SwitchedOff, saveFailed: Boolean, onSwitchOn: () -> Unit) {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.switched_off_counts, switchedOff.verbs, switchedOff.forms))
        if (switchedOff.forms > 0) {
            Text(
                text = stringResource(R.string.switched_off_forms_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SideButton(stringResource(R.string.switch_on_all), onClick = { isAsking = true })
        if (saveFailed) SaveFailed()
    }
    if (!isAsking) return
    AlertDialog(
        onDismissRequest = { isAsking = false },
        title = { Text(stringResource(R.string.switch_on_all_question)) },
        text = { Text(stringResource(R.string.switch_on_all_about)) },
        confirmButton = {
            TextButton(
                onClick = {
                    isAsking = false
                    onSwitchOn()
                },
            ) { Text(stringResource(R.string.switch_on_all_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = { isAsking = false }) { Text(stringResource(R.string.import_cancel)) }
        },
    )
}

@Composable
private fun SaveFailed(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.today_save_failed),
        color = MaterialTheme.colorScheme.error,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

private val ORDER_GAP = 8.dp
private val ORDER_PADDING = 12.dp
private val FILTER_PADDING = 8.dp

/** Places are shown a hundred at a time. Null for verbs without a place. */
private const val RANKS_IN_PART = 100

private fun rankPart(rank: Int?): Int? = rank?.let { (it - 1) / RANKS_IN_PART }

@Composable
private fun RankHeading(part: Int?) {
    val first = (part ?: 0) * RANKS_IN_PART + 1
    Text(
        text = if (part == null) {
            stringResource(R.string.verbs_without_rank)
        } else {
            stringResource(R.string.verbs_ranks, first, first + RANKS_IN_PART - 1)
        },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
    )
}

/**
 * One stop for a screen reader, unless forms of several tenses were found: then each of them is a button of its own.
 * In a list the meaning stands on the right, or below the verb when both do not fit in a line; in a grid always below.
 */
@Composable
private fun VerbItem(
    match: VerbMatch,
    isInGrid: Boolean,
    showsRank: Boolean,
    query: String,
    takesFocus: Boolean,
    onFocused: () -> Unit,
    onOpen: (tense: VerbCategory?, formId: String?) -> Unit,
) {
    val focus = remember { FocusRequester() }
    if (takesFocus) {
        LaunchedEffect(Unit) {
            focus.requestFocus()
            onFocused()
        }
    }
    val found = if (match.forms.isEmpty()) FoundForms(emptyList(), 0) else foundForms(match, query)
    val colors = MaterialTheme.colorScheme
    val place = if (isInGrid) {
        Modifier.padding(horizontal = 8.dp, vertical = 4.dp).clip(MaterialTheme.shapes.small).background(colors.surface)
    } else {
        Modifier
    }
    Column(
        place
            .fillMaxWidth()
            .focusRequester(focus)
            // Rows normally take no focus on a touch screen.
            .focusProperties { canFocus = true }
            .clickable(onClickLabel = stringResource(R.string.verbs_open), role = Role.Button) {
                onOpen(found.tense, found.form?.slot?.formId)
            },
    ) {
        if (isInGrid) {
            Column(Modifier.fillMaxWidth().heightIn(min = 96.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showsRank) Rank(match.verb.rank)
                    Text(spanish(match.verb.lemma), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    if (match.isFavorite) FavoriteMark()
                }
                Text(match.verb.pl, color = colors.onSurfaceVariant)
                VerbDetails(match, found, onOpen)
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showsRank) Rank(match.verb.rank)
                Column(Modifier.weight(1f)) {
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(spanish(match.verb.lemma), Modifier.padding(end = 16.dp), fontWeight = FontWeight.Bold)
                        Text(match.verb.pl, color = colors.onSurfaceVariant)
                    }
                    VerbDetails(match, found, onOpen)
                }
                if (match.isFavorite) FavoriteMark()
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    modifier = Modifier.padding(start = 12.dp),
                    tint = colors.onSurfaceVariant,
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = colors.outlineVariant.copy(alpha = 0.3f),
            )
        }
    }
}

/** What stands below the verb and its meaning. */
@Composable
private fun VerbDetails(match: VerbMatch, found: FoundForms, onOpen: (tense: VerbCategory?, formId: String?) -> Unit) {
    VerbBadges(match.verb)
    // With one tense the whole item leads there, so the form needs no button of its own.
    FoundFormLines(found, onOpen = if (found.tense == null) { form -> onOpen(form.category, form.formId) } else null)
    PracticeLine(match.practice)
}

/** Nothing for a verb without a place. */
@Composable
private fun Rank(rank: Int?) {
    if (rank == null) return
    val place = stringResource(R.string.verbs_rank, rank)
    Text(
        text = rank.toString(),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(end = 12.dp).widthIn(min = 28.dp).semantics { contentDescription = place },
    )
}

@Composable
private fun FavoriteMark() {
    Icon(
        painter = painterResource(R.drawable.ic_star_filled),
        contentDescription = stringResource(R.string.favorite_mark),
        modifier = Modifier.padding(start = 12.dp).size(18.dp),
        tint = MaterialTheme.colorScheme.primary,
    )
}

/** Only for a verb with something switched off. */
@Composable
private fun PracticeLine(practice: VerbPractice) {
    val text = when {
        practice.isSwitchedOff -> stringResource(R.string.verbs_switched_off)
        practice.forms == 0 || practice.isWhole -> return
        else -> stringResource(R.string.switch_count, practice.practised, practice.forms)
    }
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** With [onOpen] every form is a button that leads to it. */
@Composable
private fun FoundFormLines(found: FoundForms, onOpen: ((FormSlot) -> Unit)?) {
    val label = stringResource(R.string.verbs_found_form)
    for (form in found.shown) {
        Text(
            text = buildAnnotatedString {
                append("$label ")
                append(spanish("${form.answers.joinToString(", ")} · ${slotLabel(form.slot)}"))
            },
            modifier = if (onOpen == null) {
                Modifier
            } else {
                Modifier
                    .clickable(onClickLabel = stringResource(R.string.verbs_open_form), role = Role.Button) { onOpen(form.slot) }
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .wrapContentHeight()
            },
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    if (found.others > 0) {
        val others = polishPlural(
            found.others, R.string.verbs_other_forms_one, R.string.verbs_other_forms_few, R.string.verbs_other_forms_many,
        )
        Text(
            text = stringResource(others, found.others),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EmptyRow(results: VerbResults.Ready, deck: StarterDeckState) {
    val query = results.query.trim()
    Message(
        when {
            query.isNotEmpty() && results.filter != VerbFilter.ALL -> stringResource(R.string.verbs_none_found_in_group, query)
            query.isNotEmpty() -> stringResource(R.string.verbs_none_found, query)
            results.filter == VerbFilter.IN_PRACTICE -> stringResource(R.string.verbs_none_on)
            results.filter == VerbFilter.FAVORITES -> stringResource(R.string.favorites_none)
            results.filter == VerbFilter.SWITCHED_OFF ->
                stringResource(if (results.switchedOff.isNothing) R.string.verbs_none_off else R.string.verbs_none_wholly_off)
            deck == StarterDeckState.Preparing -> stringResource(R.string.library_preparing)
            deck == StarterDeckState.AwaitingApproval -> stringResource(R.string.library_awaiting_approval)
            deck is StarterDeckState.Failed -> stringResource(R.string.library_failed)
            else -> stringResource(R.string.verbs_empty)
        },
    )
}

@Composable
private fun LoadingRow() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(R.string.verbs_loading))
        CircularProgressIndicator(Modifier.clearAndSetSemantics {})
    }
}

@Composable
private fun FailedRow(onRetry: () -> Unit) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = stringResource(R.string.verbs_failed),
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        SideButton(stringResource(R.string.practice_retry), onRetry)
    }
}

@Composable
private fun Message(text: String) {
    Text(text, Modifier.fillMaxWidth().padding(16.dp))
}

private object NoActions : LibraryActions {
    override fun search(query: String) = Unit
    override fun sortBy(order: VerbOrder) = Unit
    override fun filterBy(filter: VerbFilter) = Unit
    override fun switchEverythingOn() = Unit
    override fun arrange(layout: VerbLayout) = Unit
    override fun loadMore() = Unit
    override fun loadUpTo(index: Int) = Unit
    override fun retry() = Unit
}

private val PreviewState = LibraryState(
    query = "fui",
    results = VerbResults.Ready(
        query = "fui",
        total = 2,
        matches = listOf("ir" to "iść, jechać", "ser" to "być").map { (lemma, pl) ->
            VerbMatch(
                Verb(lemma, lemma, pl),
                listOf(MatchedForm(FormSlot(lemma, VerbCategory.PRETERITE, Person.FIRST_SINGULAR), listOf("fui"))),
            )
        },
    ),
)

@Preview(locale = "pl")
@Composable
private fun LibraryScreenPreview() {
    SpanigationTheme(darkTheme = false) { LibraryScreen(PreviewState, NoActions, onImport = {}, onTenseGuides = {}, onGrammar = {}, onOpenVerb = { _, _, _ -> }) }
}

@Preview(locale = "pl", widthDp = 320, fontScale = 2f)
@Composable
private fun LibraryScreenDarkLargeTextPreview() {
    SpanigationTheme(darkTheme = true) { LibraryScreen(PreviewState, NoActions, onImport = {}, onTenseGuides = {}, onGrammar = {}, onOpenVerb = { _, _, _ -> }) }
}
