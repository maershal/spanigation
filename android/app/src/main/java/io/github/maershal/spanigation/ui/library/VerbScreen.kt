package io.github.maershal.spanigation.ui.library

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.CategoryNote
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.VerbPractice
import io.github.maershal.spanigation.ui.BackButton
import io.github.maershal.spanigation.ui.FoldArrow
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.categoryLabel
import io.github.maershal.spanigation.ui.fitInOneRow
import io.github.maershal.spanigation.ui.grammar.GuideLinks
import io.github.maershal.spanigation.ui.grammar.RelatedGuides
import io.github.maershal.spanigation.ui.practice.BookRows
import io.github.maershal.spanigation.ui.practice.ChoiceButton
import io.github.maershal.spanigation.ui.practice.ExampleSentence
import io.github.maershal.spanigation.ui.practice.Note
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.practice.SwitchRow
import io.github.maershal.spanigation.ui.practice.VerbHeader
import io.github.maershal.spanigation.ui.practice.spanishInPolish
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.tenses.Formation

private val FIXED_TOP_HEIGHT = 560.dp
private val MAX_WIDTH = 560.dp

private val TAB_GAP = 8.dp
private val TAB_PADDING = 4.dp

/** One verb in all its tenses, or the page about one of them. Both backs lead from the note to the same table. */
@Composable
fun VerbScreen(
    state: VerbState,
    actions: VerbActions,
    @StringRes backLabel: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    guides: GuideLinks = GuideLinks(),
    focus: VerbFocus = VerbFocus(),
    lists: VerbLists = VerbLists(),
) {
    val listState = rememberLazyListState()
    var isStarted by rememberSaveable { mutableStateOf(false) }
    // The tense whose note has just been read; the focus then goes back to its button.
    var cameFrom by rememberSaveable { mutableStateOf<VerbCategory?>(null) }
    val listen: ((String) -> Unit)? = if (state.canListen) actions::listen else null
    val content = state.content
    val noteTense = state.openNote
    if (noteTense != null && content is VerbContent.Ready) {
        BackHandler(onBack = actions::closeNote)
        LaunchedEffect(noteTense) { cameFrom = noteTense }
        key(noteTense) { NotePage(noteTense, content.notes[noteTense], listen, actions::closeNote, guides, modifier) }
        return
    }
    if (content !is VerbContent.Ready) {
        Unavailable(content, backLabel, onBack, actions::retry, modifier)
        return
    }

    val coverage = content.entry.coverage(state.place.tab)
    val missing = state.place.tab.tenses - coverage.map { it.tense }.toSet()
    ReturnToTopOnChange(state.place.tab.name, { listState.firstVisibleItemIndex }, { listState.scrollToItem(it) })
    val isEnlarged = LocalDensity.current.fontScale > STACKING_SCALE
    val top = @Composable {
        Top(content, listen, actions::setFavorite, backLabel, onBack, takesFocus = !isStarted, onFocused = { isStarted = true })
    }
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            val areTabsStacked = !tabsFitInRow(minOf(maxWidth, MAX_WIDTH) - 32.dp)
            val tabs = @Composable { Tabs(state.place.tab, areTabsStacked, actions::select) }
            // The verb and the tabs stay above the list, unless they would take too much of the screen.
            val isTopFixed = !areTabsStacked && maxHeight >= FIXED_TOP_HEIGHT
            Column(Modifier.widthIn(max = MAX_WIDTH).fillMaxSize()) {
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
                    // About the star or any switch, so it stands above all of them.
                    item(key = "failure") { if (state.saveFailed) SaveFailure() }
                    items(state.listed(coverage), key = { it.tense.code }) { tense ->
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
                    item(key = "advanced") {
                        if (coverage.any { it.tense.isAdvanced }) {
                            SwitchRow(R.string.tenses_show_advanced, state.place.showsAdvanced, actions::setAdvancedShown)
                        }
                    }
                    // Below the tenses, so that a whole one with a person unfolded still fits on an ordinary screen.
                    item(key = "focus") {
                        if (content.practice.forms > 0) FocusStartRow(content.entry.verb.lemma, focus)
                    }
                    item(key = "mastery") {
                        val mastery = focus.state.mastery
                        val tenses = state.listed(coverage).map { it.tense }
                        if (mastery != null && content.entry.forms.any { it.slot.category in tenses }) {
                            Column(Modifier.padding(bottom = 8.dp)) { MasteryCard(content.entry, tenses, mastery) }
                        }
                    }
                    item(key = "examples") {
                        val tenses = content.exampleTenses
                        if (tenses.isNotEmpty()) ExamplesCard(state, tenses, actions, listen)
                    }
                    item(key = "grammar") {
                        val related = guides.links.of(content.entry.verb.id)
                        if (related.isNotEmpty()) {
                            Column(Modifier.padding(bottom = 8.dp)) { InfoCard { RelatedGuides(related, guides.onOpen) } }
                        }
                    }
                    item(key = "missing") {
                        when {
                            coverage.isEmpty() -> Text(stringResource(R.string.tenses_none), Modifier.padding(vertical = 16.dp))
                            missing.isNotEmpty() -> MissingTenses(missing)
                        }
                    }
                    item(key = "practice") {
                        PracticeSwitch(content.practice, actions::setVerbInPractice, actions::switchEverythingOn)
                    }
                    item(key = "lists") { VerbListsButton(content.entry.verb.id, lists) }
                }
            }
        }
    }
}

@Composable
private fun Top(
    content: VerbContent.Ready,
    listen: ((String) -> Unit)?,
    onFavorite: (Boolean) -> Unit,
    @StringRes backLabel: Int,
    onBack: () -> Unit,
    takesFocus: Boolean,
    onFocused: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    Box(Modifier.padding(top = 4.dp)) {
        VerbHeader(
            content.entry.verb, backLabel, onBack, listen, content.isFavorite, onFavorite,
            Modifier.focusRequester(focus).focusable(),
        )
    }
    if (takesFocus) {
        LaunchedEffect(Unit) {
            focus.requestFocus()
            onFocused()
        }
    }
}

/** A verb without forms has nothing to practise, so nothing to switch either. */
@Composable
private fun PracticeSwitch(practice: VerbPractice, onChange: (Boolean) -> Unit, onSwitchOn: () -> Unit) {
    val view = remember { BringIntoViewRequester() }
    Column(Modifier.bringIntoViewRequester(view).padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (practice.forms > 0) {
            SwitchRow(
                label = AnnotatedString(stringResource(R.string.switch_count, practice.practised, practice.forms)),
                isOn = practice.isOn,
                onChange = onChange,
            )
            if (!practice.isOn) Quiet(stringResource(R.string.switch_verb_off))
            if (!practice.isWhole) {
                Quiet(stringResource(R.string.switch_next_round))
                SideButton(stringResource(R.string.switch_on_forms), onSwitchOn)
            }
        }
    }
    // Switched off at the edge of the screen, the explanation would appear below it.
    var wasOn by remember { mutableStateOf(practice.isOn) }
    LaunchedEffect(practice.isOn) {
        val isJustSwitchedOff = wasOn && !practice.isOn
        wasOn = practice.isOn
        if (isJustSwitchedOff) {
            withFrameNanos {}
            view.bringIntoView()
        }
    }
}

@Composable
private fun SaveFailure() = Text(
    text = stringResource(R.string.today_save_failed),
    color = MaterialTheme.colorScheme.error,
    modifier = Modifier.padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
)

@Composable
private fun Quiet(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** Names next to each other would break inside a word when the widest one, in bold, is wider than its tab. */
@Composable
private fun tabsFitInRow(width: Dp): Boolean {
    val style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
    return fitInOneRow(TenseTab.entries.map { stringResource(it.label) }, style, width, TAB_GAP, TAB_PADDING)
}

/** A line below the selected tab marks it besides the colours. */
@Composable
private fun Tabs(selected: TenseTab, isStacked: Boolean, onSelect: (TenseTab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(TAB_GAP),
        verticalArrangement = Arrangement.spacedBy(TAB_GAP),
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
                Box(Modifier.heightIn(min = 45.dp).padding(horizontal = TAB_PADDING, vertical = 8.dp), Alignment.Center) {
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
    val title = spanish(tense.nameEs)
    val detail = when {
        coverage.possible == 0 -> stringResource(R.string.tenses_not_applicable)
        coverage.forms < coverage.possible -> stringResource(R.string.tenses_coverage, coverage.forms, coverage.possible)
        else -> null
    }
    val noteButton = @Composable { NoteButton(tense, { actions.openNote(tense) }, takesFocus, onFocused) }
    Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (isEnlarged) {
                FoldHeader(title, detail, isOpen, Modifier.fillMaxWidth()) { actions.setUnfolded(tense, !isOpen) }
                noteButton()
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FoldHeader(title, detail, isOpen, Modifier.weight(1f)) { actions.setUnfolded(tense, !isOpen) }
                    noteButton()
                }
            }
            if (isOpen) {
                val page = content.pages[tense]
                if (page == null) {
                    Text(stringResource(R.string.tenses_loading))
                } else {
                    BookRows(
                        page, place.openForms, actions::setUnfolded, listen,
                        namesTense = true, exclusions = content.marks.exclusions, onPractice = actions::setFormInPractice,
                    )
                }
            }
        }
    }
}

/** Sentences of every tense, whichever tab is open. The filter is there only if it has something to choose from. */
@Composable
private fun ExamplesCard(state: VerbState, tenses: List<VerbCategory>, actions: VerbActions, listen: ((String) -> Unit)?) {
    val isOpen = state.place.areExamplesOpen
    val chosen = state.chosenExamples
    Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Column(Modifier.padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = if (isOpen) 16.dp else 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FoldHeader(
                title = AnnotatedString(stringResource(R.string.examples_title, chosen.size)),
                detail = null,
                isOpen = isOpen,
                modifier = Modifier.fillMaxWidth(),
            ) { actions.setExamplesUnfolded(!isOpen) }
            if (!isOpen) return@Column
            if (tenses.size > 1) {
                // One row that scrolls: the names of tenses are too long to stand side by side.
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (tense in listOf(null) + tenses) {
                        ChoiceButton(
                            label = tense?.let { spanish(it.nameEs) } ?: AnnotatedString(stringResource(R.string.examples_all_tenses)),
                            isSelected = tense == state.exampleTense,
                            onSelect = { actions.chooseExamples(tense) },
                        )
                    }
                }
            }
            for (example in chosen.take(state.place.exampleLimit)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                ExampleSentence(example, listen, isBrief = false)
            }
            val hidden = chosen.size - state.place.exampleLimit
            if (hidden > 0) SideButton(stringResource(R.string.examples_more, hidden), actions::showMoreExamples)
        }
    }
}

/** The line that unfolds a card, with an optional [detail] below its [title]. */
@Composable
private fun FoldHeader(
    title: AnnotatedString,
    detail: String?,
    isOpen: Boolean,
    modifier: Modifier,
    onToggle: () -> Unit,
) {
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
        FoldArrow(isOpen)
        Column(Modifier.padding(end = 8.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            if (detail != null) {
                Text(
                    text = detail,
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
private fun NotePage(
    tense: VerbCategory,
    note: CategoryNote?,
    listen: ((String) -> Unit)?,
    onBack: () -> Unit,
    guides: GuideLinks,
    modifier: Modifier,
) {
    val focus = remember { FocusRequester() }
    ScreenColumn(modifier, spacing = 8.dp) {
        ScreenHeader(stringResource(R.string.book_note_title), R.string.tenses_note_back, onBack)
        InfoCard {
            Text(
                text = spanish(categoryLabel(tense)),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.focusRequester(focus).focusable(),
            )
            Formation(tense, listen)
            if (note == null) Text(stringResource(R.string.book_no_note)) else Note(note, listen)
            RelatedGuides(guides.links.of(tense), guides.onOpen)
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
