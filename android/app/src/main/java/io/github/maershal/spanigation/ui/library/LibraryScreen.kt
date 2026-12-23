package io.github.maershal.spanigation.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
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
import io.github.maershal.spanigation.domain.library.MatchedForm
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.library.SwitchedOff
import io.github.maershal.spanigation.domain.library.VerbFilter
import io.github.maershal.spanigation.domain.library.VerbMatch
import io.github.maershal.spanigation.domain.library.VerbOrder
import io.github.maershal.spanigation.domain.library.VerbPractice
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.fitInOneRow
import io.github.maershal.spanigation.ui.polishPlural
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

/** "Biblioteka": all verbs, from A to Z or by frequency. After a return from a verb the focus is on its row again. */
@Composable
fun LibraryScreen(
    state: LibraryState,
    actions: LibraryActions,
    onImport: () -> Unit,
    onOpenVerb: (verbId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val results = state.results
    val field = rememberTextFieldState(state.query)
    LaunchedEffect(field, actions) { snapshotFlow { field.text.toString() }.collect(actions::search) }

    // A restored position would be lost in a list that has no rows yet, so it is taken up only with the results.
    val listState = if (results == VerbResults.Loading) remember { LazyListState() } else rememberLazyListState()
    if (results is VerbResults.Ready) {
        ReturnToTopOnChange("${results.order}:${results.filter}:${results.query}", listState)
        LaunchedEffect(listState, results.query, results.order, results.filter, results.matches.size, results.total) {
            snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
                .first { it >= results.matches.size - ROWS_AHEAD }
            actions.loadMore()
        }
    }

    var openedVerb by rememberSaveable { mutableStateOf<String?>(null) }
    // Taken from the saved state only when the screen appears, so a tap does not move the focus before leaving.
    var returningFrom by remember { mutableStateOf(openedVerb) }

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 560.dp).fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                item { TitleRow(onImport) }
                stickyHeader { SearchField(field) }
                when (results) {
                    VerbResults.Loading -> item { LoadingRow() }
                    VerbResults.Failed -> item { FailedRow(actions::retry) }
                    is VerbResults.Ready -> {
                        item { CountRow(results.total, state.isSearching, showsOrder = !results.hasRanks) }
                        if (results.hasRanks) item { OrderChoice(state.order, actions::sortBy) }
                        // An empty library has nothing to divide.
                        if (results.total > 0 || results.query.isNotBlank() || results.filter != VerbFilter.ALL) {
                            item { FilterChoice(state.filter, actions::filterBy) }
                        }
                        if (results.filter == VerbFilter.SWITCHED_OFF && !results.switchedOff.isNothing) {
                            item { SwitchedOffRow(results.switchedOff, state.saveFailed, actions::switchEverythingOn) }
                        }
                        if (results.total == 0) item { EmptyRow(results, state.deck) }
                        val byFrequency = results.hasRanks && results.order == VerbOrder.FREQUENCY
                        itemsIndexed(results.matches, key = { _, match -> match.verb.id }) { index, match ->
                            if (byFrequency && results.query.isBlank()) {
                                val previous = results.matches.getOrNull(index - 1)
                                val part = rankPart(match.verb.rank)
                                if (previous == null || rankPart(previous.verb.rank) != part) RankHeading(part)
                            }
                            VerbRow(
                                match = match,
                                showsRank = byFrequency,
                                query = results.query,
                                takesFocus = match.verb.id == returningFrom,
                                onFocused = {
                                    returningFrom = null
                                    openedVerb = null
                                },
                                onOpen = {
                                    openedVerb = match.verb.id
                                    onOpenVerb(match.verb.id)
                                },
                            )
                        }
                        if (results.matches.size < results.total) {
                            item { Message(stringResource(R.string.verbs_loading_more)) }
                        }
                    }
                }
            }
        }
    }
}

/** Only another [choice], e.g. a query or a tab, moves the list. Returning to the screen or new content does not. */
@Composable
internal fun ReturnToTopOnChange(choice: String, listState: LazyListState) {
    var shownChoice by rememberSaveable { mutableStateOf(choice) }
    LaunchedEffect(choice) {
        if (choice != shownChoice) {
            shownChoice = choice
            // The controls stay where they are, also when the title has been scrolled away.
            if (listState.firstVisibleItemIndex >= CONTROLS_INDEX) listState.scrollToItem(CONTROLS_INDEX)
        }
    }
}

@Composable
private fun TitleRow(onImport: () -> Unit) {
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
private fun CountRow(total: Int, isSearching: Boolean, showsOrder: Boolean) {
    // Most searches end before anyone could read this, so only a slow one is mentioned.
    var isSlow by remember { mutableStateOf(false) }
    LaunchedEffect(isSearching) {
        if (isSearching) delay(300)
        isSlow = isSearching
    }
    val count = stringResource(
        polishPlural(total, R.string.verbs_count_one, R.string.verbs_count_few, R.string.verbs_count_many), total,
    )
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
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
}

/** Two halves of a row, or one below the other when enlarged text would break a word. */
@Composable
private fun OrderChoice(selected: VerbOrder, onSelect: (VerbOrder) -> Unit) {
    val name = stringResource(R.string.verbs_order_name)
    val labels = VerbOrder.entries.associateWith {
        stringResource(if (it == VerbOrder.ALPHABET) R.string.verbs_order_alphabet else R.string.verbs_order_frequency)
    }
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
        if (saveFailed) {
            Text(
                text = stringResource(R.string.today_save_failed),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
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

/** One stop for a screen reader. The meaning stands on the right, or below the verb when both do not fit in a line. */
@Composable
private fun VerbRow(
    match: VerbMatch,
    showsRank: Boolean,
    query: String,
    takesFocus: Boolean,
    onFocused: () -> Unit,
    onOpen: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    if (takesFocus) {
        LaunchedEffect(Unit) {
            focus.requestFocus()
            onFocused()
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .focusRequester(focus)
            // Rows normally take no focus on a touch screen.
            .focusProperties { canFocus = true }
            .clickable(onClickLabel = stringResource(R.string.verbs_open), role = Role.Button, onClick = onOpen),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val rank = match.verb.rank
            if (showsRank && rank != null) {
                val place = stringResource(R.string.verbs_rank, rank)
                Text(
                    text = rank.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 12.dp).widthIn(min = 28.dp).semantics { contentDescription = place },
                )
            }
            Column(Modifier.weight(1f)) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(spanish(match.verb.lemma), Modifier.padding(end = 16.dp), fontWeight = FontWeight.Bold)
                    Text(match.verb.pl, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (match.forms.isNotEmpty()) FoundFormLines(foundForms(match, query))
                PracticeLine(match.practice)
            }
            if (match.isFavorite) {
                Icon(
                    painter = painterResource(R.drawable.ic_star_filled),
                    contentDescription = stringResource(R.string.favorite_mark),
                    modifier = Modifier.padding(start = 12.dp).size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.padding(start = 12.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
        )
    }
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

@Composable
private fun FoundFormLines(found: FoundForms) {
    val label = stringResource(R.string.verbs_found_form)
    for (form in found.shown) {
        Text(
            text = buildAnnotatedString {
                append("$label ")
                append(spanish("${form.answers.joinToString(", ")} · ${slotLabel(form.slot)}"))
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
    override fun loadMore() = Unit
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
    SpanigationTheme(darkTheme = false) { LibraryScreen(PreviewState, NoActions, onImport = {}, onOpenVerb = {}) }
}

@Preview(locale = "pl", widthDp = 320, fontScale = 2f)
@Composable
private fun LibraryScreenDarkLargeTextPreview() {
    SpanigationTheme(darkTheme = true) { LibraryScreen(PreviewState, NoActions, onImport = {}, onOpenVerb = {}) }
}
