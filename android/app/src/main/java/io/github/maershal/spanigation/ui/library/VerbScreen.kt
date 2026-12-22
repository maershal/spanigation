package io.github.maershal.spanigation.ui.library

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.CategoryNote
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.categoryLabel
import io.github.maershal.spanigation.ui.practice.BookRows
import io.github.maershal.spanigation.ui.practice.ListenButton
import io.github.maershal.spanigation.ui.practice.Note
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.practice.VerbHeading
import io.github.maershal.spanigation.ui.practice.spanishInPolish
import io.github.maershal.spanigation.ui.spanish

private val FIXED_TOP_HEIGHT = 560.dp

/** One verb in all its tenses, or the note about one of them. Both backs lead from the note to the same table. */
@Composable
fun VerbScreen(
    state: VerbState,
    actions: VerbActions,
    @StringRes backLabel: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    var isStarted by rememberSaveable { mutableStateOf(false) }
    // The tense whose note has just been read; the focus then goes back to its button.
    var cameFrom by rememberSaveable { mutableStateOf<VerbCategory?>(null) }
    val listen: ((String) -> Unit)? = if (state.canListen) actions::listen else null
    val note = state.openNote
    if (note != null) {
        BackHandler(onBack = actions::closeNote)
        LaunchedEffect(note.category) { cameFrom = note.category }
        key(note.category) { NotePage(note, listen, actions::closeNote, modifier) }
        return
    }
    val content = state.content
    if (content !is VerbContent.Ready) {
        Unavailable(content, backLabel, onBack, actions::retry, modifier)
        return
    }

    val coverage = content.entry.coverage(state.place.tab)
    val missing = state.place.tab.tenses - coverage.map { it.tense }.toSet()
    ReturnToTopOnChange(state.place.tab.name, listState)
    val isEnlarged = LocalDensity.current.fontScale > STACKING_SCALE
    val top = @Composable {
        Top(content, listen, backLabel, onBack, takesFocus = !isStarted, onFocused = { isStarted = true })
    }
    val tabs = @Composable { Tabs(state.place.tab, isEnlarged, actions::select) }
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            // The verb and the tabs stay above the list, unless they would take too much of the screen.
            val isTopFixed = !isEnlarged && maxHeight >= FIXED_TOP_HEIGHT
            Column(Modifier.widthIn(max = 560.dp).fillMaxSize()) {
                if (isTopFixed) {
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        top()
                        tabs()
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                ) {
                    // Empty rather than absent, so that a saved position means the same after a rotation.
                    item(key = "verb") { if (!isTopFixed) top() }
                    item(key = "tabs") { if (!isTopFixed) tabs() }
                    items(coverage, key = { it.tense.code }) { tense ->
                        TenseCard(
                            coverage = tense,
                            content = content,
                            place = state.place,
                            actions = actions,
                            listen = listen,
                            isEnlarged = isEnlarged,
                            takesFocus = tense.tense == cameFrom,
                            onFocused = { cameFrom = null },
                        )
                    }
                    item(key = "missing") {
                        when {
                            coverage.isEmpty() -> Text(stringResource(R.string.tenses_none), Modifier.padding(vertical = 16.dp))
                            missing.isNotEmpty() -> MissingTenses(missing)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Top(
    content: VerbContent.Ready,
    listen: ((String) -> Unit)?,
    @StringRes backLabel: Int,
    onBack: () -> Unit,
    takesFocus: Boolean,
    onFocused: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    val verb = content.entry.verb
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            BackButton(backLabel, onBack)
            ListenButton(verb.lemma, verb.lemma, listen)
        }
        VerbHeading(verb, Modifier.focusRequester(focus).focusable())
    }
    if (takesFocus) {
        LaunchedEffect(Unit) {
            focus.requestFocus()
            onFocused()
        }
    }
}

@Composable
private fun BackButton(@StringRes label: Int, onClick: () -> Unit) {
    TextButton(onClick, Modifier.heightIn(min = 48.dp)) { Text(stringResource(label)) }
}

/** A line below the selected tab marks it besides the colours. Enlarged names would break inside a word next to each other. */
@Composable
private fun Tabs(selected: TenseTab, isStacked: Boolean, onSelect: (TenseTab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (tab in TenseTab.entries) {
            val isSelected = tab == selected
            Column(
                modifier = Modifier
                    .then(if (isStacked) Modifier.fillMaxWidth() else Modifier.weight(1f))
                    .clip(MaterialTheme.shapes.small)
                    .background(if (isSelected) colors.primaryContainer else colors.surface)
                    .selectable(isSelected, role = Role.Tab) { onSelect(tab) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.heightIn(min = 45.dp).padding(horizontal = 4.dp, vertical = 8.dp), Alignment.Center) {
                    Text(
                        text = stringResource(tab.label),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    )
                }
                Box(Modifier.fillMaxWidth().height(3.dp).background(if (isSelected) colors.primary else Color.Transparent))
            }
        }
    }
}

@Composable
private fun TenseCard(
    coverage: TenseCoverage,
    content: VerbContent.Ready,
    place: VerbPlace,
    actions: VerbActions,
    listen: ((String) -> Unit)?,
    isEnlarged: Boolean,
    takesFocus: Boolean,
    onFocused: () -> Unit,
) {
    val tense = coverage.tense
    val isOpen = tense in place.openTenses
    val noteButton = @Composable {
        if (tense in content.notes) NoteButton(tense, { actions.openNote(tense) }, takesFocus, onFocused)
    }
    Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isEnlarged) {
                TenseHeader(coverage, isOpen, Modifier.fillMaxWidth()) { actions.setUnfolded(tense, !isOpen) }
                noteButton()
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TenseHeader(coverage, isOpen, Modifier.weight(1f)) { actions.setUnfolded(tense, !isOpen) }
                    noteButton()
                }
            }
            if (isOpen) {
                val page = content.pages[tense]
                if (page == null) {
                    Text(stringResource(R.string.tenses_loading))
                } else {
                    BookRows(page, place.openForms, actions::setUnfolded, listen, namesTense = true)
                }
            }
        }
    }
}

@Composable
private fun TenseHeader(coverage: TenseCoverage, isOpen: Boolean, modifier: Modifier, onToggle: () -> Unit) {
    val openState = stringResource(if (isOpen) R.string.unfolded else R.string.folded)
    Row(
        modifier = modifier
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics {
                heading()
                stateDescription = openState
            }
            .heightIn(min = 56.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (isOpen) "▾ " else "▸ ", Modifier.clearAndSetSemantics {})
        Column(Modifier.padding(end = 8.dp)) {
            Text(spanish(coverage.tense.nameEs), fontWeight = FontWeight.Bold)
            if (coverage.forms < coverage.possible) {
                Text(
                    text = stringResource(R.string.tenses_coverage, coverage.forms, coverage.possible),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** A screen reader hears the name of the tense as well, because several tenses may have this button. */
@Composable
private fun NoteButton(tense: VerbCategory, onClick: () -> Unit, takesFocus: Boolean, onFocused: () -> Unit) {
    val focus = remember { FocusRequester() }
    val name = spanishInPolish(R.string.tenses_note_named, tense.nameEs)
    OutlinedButton(
        onClick = onClick,
        // Buttons normally take no focus on a touch screen.
        modifier = Modifier.heightIn(min = 48.dp).focusRequester(focus).focusProperties { canFocus = true },
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(stringResource(R.string.tenses_note), Modifier.clearAndSetSemantics { text = name })
    }
    if (takesFocus) {
        LaunchedEffect(Unit) {
            focus.requestFocus()
            onFocused()
        }
    }
}

/** Names instead of empty tables. */
@Composable
private fun MissingTenses(tenses: List<VerbCategory>) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(stringResource(R.string.tenses_missing), fontWeight = FontWeight.Bold)
        Text(
            text = spanish(tenses.joinToString(" · ") { it.nameEs }),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NotePage(note: CategoryNote, listen: ((String) -> Unit)?, onBack: () -> Unit, modifier: Modifier) {
    val focus = remember { FocusRequester() }
    ScreenColumn(modifier, spacing = 8.dp) {
        BackButton(R.string.tenses_note_back_top, onBack)
        InfoCard(stringResource(R.string.book_note_title)) {
            Text(
                text = spanish(categoryLabel(note.category)),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.focusRequester(focus).focusable(),
            )
            Note(note, listen)
        }
        MainButton(stringResource(R.string.tenses_note_back), onBack)
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
private fun Unavailable(
    content: VerbContent,
    @StringRes backLabel: Int,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier,
) {
    ScreenColumn(modifier, spacing = 8.dp) {
        BackButton(backLabel, onBack)
        val message = when (content) {
            VerbContent.Failed -> R.string.tenses_failed
            VerbContent.Gone -> R.string.tenses_gone
            else -> R.string.tenses_loading
        }
        Text(stringResource(message), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (content == VerbContent.Failed) SideButton(stringResource(R.string.practice_retry), onRetry)
    }
}
