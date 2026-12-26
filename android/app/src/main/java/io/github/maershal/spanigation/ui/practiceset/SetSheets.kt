package io.github.maershal.spanigation.ui.practiceset

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.meaningKey
import io.github.maershal.spanigation.domain.content.searchKey
import io.github.maershal.spanigation.domain.library.MAX_SAVED_NAME
import io.github.maershal.spanigation.domain.library.PracticeSetDraft
import io.github.maershal.spanigation.domain.library.SavedSet
import io.github.maershal.spanigation.domain.library.VerbList
import io.github.maershal.spanigation.domain.library.VerbName
import io.github.maershal.spanigation.domain.library.savedName
import io.github.maershal.spanigation.domain.settings.Settings
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.library.VerbSearchField
import io.github.maershal.spanigation.ui.polishDay
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.practice.Choices
import io.github.maershal.spanigation.ui.practice.Section
import io.github.maershal.spanigation.ui.practice.label
import io.github.maershal.spanigation.ui.spanish
import java.time.ZoneId

/** What a sheet over "Zmień zestaw" is about. */
internal enum class SetSheet { TENSES, PERSONS, VERBS, CHANGES, COUNT, SAVED }

@Composable
internal fun OpenSheet(
    sheet: SetSheet,
    state: PracticeSetState,
    draft: PracticeSetDraft,
    actions: PracticeSetActions,
    isFromQuizzes: Boolean,
    onClose: () -> Unit,
) {
    when (sheet) {
        SetSheet.TENSES -> ChoiceSheet(R.string.set_tenses, state, draft, onClose) { Tenses(draft, actions::change) }
        SetSheet.PERSONS -> ChoiceSheet(R.string.set_row_persons, state, draft, onClose) { Persons(draft, actions::change) }
        SetSheet.CHANGES -> ChoiceSheet(R.string.set_row_changes, state, draft, onClose) {
            Regularities(draft, actions::change)
            ChangeKinds(draft, actions::change)
            Pronominal(draft, actions::change)
            Endings(draft, actions::change)
        }
        SetSheet.COUNT -> ChoiceSheet(R.string.set_row_count, state, draft, onClose) {
            Choices(listOf(null) + Settings.ROUND_SIZES, state.questionCount, actions::chooseCount) { count ->
                if (count == null) stringResource(R.string.set_count_default, state.settings.roundSize) else count.toString()
            }
            Secondary(stringResource(R.string.set_count_hint))
        }
        SetSheet.VERBS -> VerbsSheet(state, draft, actions, onClose)
        SetSheet.SAVED -> SavedSheet(state, actions, isFromQuizzes, onClose)
    }
}

private val SheetPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceSheet(
    @StringRes title: Int,
    state: PracticeSetState,
    draft: PracticeSetDraft,
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).fillMaxWidth().padding(SheetPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SheetTitle(title) { SizeText(state, draft) }
            content()
        }
    }
}

/** For a sheet that may hold hundreds of rows. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ListSheet(onClose: () -> Unit, list: LazyListState = rememberLazyListState(), content: LazyListScope.() -> Unit) {
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LazyColumn(Modifier.fillMaxWidth().imePadding(), list, contentPadding = SheetPadding, content = content)
    }
}

@Composable
internal fun SheetTitle(@StringRes title: Int, below: @Composable () -> Unit = {}) {
    Column {
        Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        below()
    }
}

@Composable
internal fun StoringFailed() = Text(
    text = stringResource(R.string.today_save_failed),
    color = MaterialTheme.colorScheme.error,
    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
)

/** [action] on one of many things alike: a screen reader hears which. */
@Composable
private fun NamedAction(@StringRes action: Int, name: String, onClick: () -> Unit) {
    val spoken = stringResource(R.string.set_action_named, stringResource(action), name)
    TextButton(onClick, Modifier.heightIn(min = 48.dp)) {
        Text(stringResource(action), Modifier.clearAndSetSemantics { text = AnnotatedString(spoken) })
    }
}

// Verbs

/** Places in the ranking, favourites, own lists and single verbs. All of them narrow the set together. */
@Composable
private fun VerbsSheet(state: PracticeSetState, draft: PracticeSetDraft, actions: PracticeSetActions, onClose: () -> Unit) {
    val field = rememberTextFieldState()
    val editor = state.editor
    val query = field.text.toString()
    val found = remember(state.verbs, query) { state.verbs.matching(query) }
    var deleted by rememberSaveable { mutableStateOf<String?>(null) }
    val list = rememberLazyListState()
    val search = @Composable { place: Int ->
        var isFocused by remember { mutableStateOf(false) }
        // The name of a list needs the keyboard too, and must not be scrolled away.
        if (isFocused) KeepFoundInView(field, list, place, hasPicked = editor == null && draft.verbIds.isNotEmpty())
        VerbSearchField(field, Modifier.padding(vertical = 8.dp).onFocusChanged { isFocused = it.hasFocus })
    }
    // The editor and the choices begin at the top, wherever the other one was scrolled to.
    val isEditing = editor != null
    var wasEditing by rememberSaveable { mutableStateOf(isEditing) }
    LaunchedEffect(isEditing) {
        if (isEditing != wasEditing) list.requestScrollToItem(0)
        wasEditing = isEditing
    }
    ListSheet(onClose, list) {
        if (editor != null) {
            item(key = "editor") { EditorTop(editor, state.listsFailed, actions) }
            item(key = "search") { search(1) }
            verbRows(found, query, editor.verbIds) { id, isOn ->
                actions.changeEditor { it.copy(verbIds = if (isOn) it.verbIds + id else it.verbIds - id) }
            }
            return@ListSheet
        }
        item(key = "top") {
            Column(Modifier.padding(bottom = 16.dp), Arrangement.spacedBy(16.dp)) {
                SheetTitle(R.string.set_row_verbs) { SizeText(state, draft) }
                AnyVerbs(draft, actions)
                if (draft.offeredRanks.size > 1) Ranks(draft, actions::change)
                Lists(state, draft, actions, onDelete = { deleted = it })
            }
        }
        item(key = "picked") { Picked(state, draft, actions) }
        item(key = "search") { search(2) }
        verbRows(found, query, draft.verbIds) { id, isOn -> actions.change { it.withVerbs(listOf(id), isOn) } }
    }
    state.verbLists.find { it.id == deleted }?.let { list ->
        DeleteQuestion(list.name, onDelete = { actions.deleteList(list.id) }, onClose = { deleted = null })
    }
}

/**
 * Scrolls to the search field at [place] whenever its text changes and while the keyboard comes up. Otherwise the field
 * would stand just above the keyboard with everything it finds below the edge. The first picked verb adds lines above the
 * field, which would push it down again.
 */
@Composable
private fun KeepFoundInView(field: TextFieldState, list: LazyListState, place: Int, hasPicked: Boolean) {
    val keyboard by rememberUpdatedState(WindowInsets.ime.getBottom(LocalDensity.current))
    val target by rememberUpdatedState(place)
    val picked by rememberUpdatedState(hasPicked)
    LaunchedEffect(field, list) {
        var before = Triple("", 0, picked)
        snapshotFlow { Triple(field.text.toString(), keyboard, picked) }.collect { now ->
            // Not when the keyboard goes away: by then the user may have scrolled down to the verbs.
            val isPushed = now.third != before.third && list.firstVisibleItemIndex < target
            if (now.first != before.first || now.second > before.second || isPushed) list.requestScrollToItem(target)
            before = now
        }
    }
}

@Composable
private fun AnyVerbs(draft: PracticeSetDraft, actions: PracticeSetActions) {
    Column {
        val isAny = draft.maxRank == null && !draft.favoritesOnly && draft.verbIds.isEmpty()
        ChoiceRow(
            Modifier.selectable(isAny, role = Role.RadioButton) {
                actions.change { it.copy(maxRank = null, favoritesOnly = false, verbIds = emptySet()) }
            },
            AnnotatedString(stringResource(R.string.set_all_verbs)),
        ) { RadioButton(isAny, onClick = null) }
        val favorites = draft.choices.favorites
        CheckRow(AnnotatedString(stringResource(R.string.set_favorites_only, favorites)), draft.favoritesOnly) { isOn ->
            actions.change { it.copy(favoritesOnly = isOn) }
        }
        if (favorites == 0) Secondary(stringResource(R.string.favorites_none))
    }
}

/** A list is ticked when all its verbs are in the set. Several can be, and then the set holds the verbs of them all. */
@Composable
private fun Lists(state: PracticeSetState, draft: PracticeSetDraft, actions: PracticeSetActions, onDelete: (String) -> Unit) {
    val focus = LocalFocusManager.current
    // Otherwise the keyboard would stay for the search field, which is then out of sight.
    val edit = { list: VerbList? ->
        focus.clearFocus()
        actions.editList(list)
    }
    Section(R.string.set_verb_lists_title) {
        if (state.listsFailed) StoringFailed()
        if (state.verbLists.isEmpty()) Secondary(stringResource(R.string.set_verb_lists_empty))
        for (list in state.verbLists) {
            Column {
                val count = AnnotatedString(verbCount(list.verbIds.size))
                if (list.verbIds.isEmpty()) {
                    // Ticking it would change nothing.
                    Text(list.name)
                    Secondary(count)
                } else {
                    CheckRow(AnnotatedString(list.name), draft.verbIds.containsAll(list.verbIds), detail = count) { isOn ->
                        actions.change { it.withVerbs(list.verbIds, isOn) }
                    }
                }
                FlowRow {
                    NamedAction(R.string.set_verb_lists_edit, list.name) { edit(list) }
                    NamedAction(R.string.set_delete_confirm, list.name) { onDelete(list.id) }
                }
            }
        }
        SideButton(stringResource(R.string.set_verb_lists_new), onClick = { edit(null) })
    }
}

@Composable
internal fun verbCount(count: Int): String =
    stringResource(polishPlural(count, R.string.verbs_one, R.string.verbs_few, R.string.verbs_many), count)

@Composable
private fun Picked(state: PracticeSetState, draft: PracticeSetDraft, actions: PracticeSetActions) {
    Section(R.string.set_pick_verbs) {
        val picked = draft.verbIds
        if (picked.isEmpty()) return@Section
        Text(chosenVerbs(picked.size), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        // Until the verbs are read, every one of them would seem to be missing.
        val absent = if (state.verbs.isEmpty()) 0 else picked.size - state.verbs.count { it.id in picked }
        if (absent > 0) {
            val text = if (absent == 1) R.string.set_absent_verbs_one else R.string.set_absent_verbs_many
            Secondary(stringResource(text, absent))
        }
        SideButton(stringResource(R.string.set_pick_clear), onClick = { actions.change { it.copy(verbIds = emptySet()) } })
    }
}

/** Verbs that begin with [query] come first, then those with it anywhere in the infinitive or in the meaning. */
private fun List<VerbName>.matching(query: String): List<VerbName> {
    val key = searchKey(query)
    if (key.isEmpty()) return this
    val meaning = meaningKey(query)
    return filter { key in it.searchKey || meaning in meaningKey(it.pl) }.sortedBy { !it.searchKey.startsWith(key) }
}

private fun LazyListScope.verbRows(verbs: List<VerbName>, query: String, chosen: Set<String>, onChange: (String, Boolean) -> Unit) {
    if (verbs.isEmpty() && query.isNotBlank()) {
        item(key = "none") { Text(stringResource(R.string.set_pick_not_found, query.trim())) }
    }
    items(verbs, key = { "verb/${it.id}" }) { verb ->
        CheckRow(spanish(verb.lemma), verb.id in chosen, detail = AnnotatedString(verb.pl)) { onChange(verb.id, it) }
    }
}

/** The buttons stand above the verbs, where the keyboard does not cover them. */
@Composable
private fun EditorTop(editor: ListEditor, hasFailed: Boolean, actions: PracticeSetActions) {
    var showsError by rememberSaveable { mutableStateOf(false) }
    // Kept here too, because the state comes back a moment later and the cursor would jump.
    var name by rememberSaveable(editor.id) { mutableStateOf(editor.name) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SheetTitle(if (editor.id == null) R.string.set_verb_lists_new else R.string.set_verb_lists_edit_title)
        if (hasFailed) StoringFailed()
        NameField(R.string.set_verb_lists_name, name, showsError && savedName(name) == null) { text ->
            name = text
            actions.changeEditor { it.copy(name = text) }
        }
        SideButton(stringResource(R.string.set_save_button), onClick = {
            if (savedName(name) == null) showsError = true else actions.saveEditor()
        })
        TextButton(actions::closeEditor, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.import_cancel))
        }
        Text(chosenVerbs(editor.verbIds.size), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

// Saved sets

@Composable
private fun SavedSheet(state: PracticeSetState, actions: PracticeSetActions, isFromQuizzes: Boolean, onClose: () -> Unit) {
    var renamed by rememberSaveable { mutableStateOf<String?>(null) }
    var deleted by rememberSaveable { mutableStateOf<String?>(null) }
    ListSheet(onClose) {
        item(key = "top") {
            Column(Modifier.padding(bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
                SheetTitle(R.string.set_saved_title)
                if (state.listsFailed) StoringFailed()
                if (state.savedSets.isEmpty()) Text(stringResource(R.string.set_saved_empty))
            }
        }
        items(state.savedSets, key = { it.id }) { set ->
            SavedRow(
                set, state.verbLists, isFromQuizzes,
                onLoad = { starts ->
                    actions.load(set, starts)
                    onClose()
                },
                onRename = { renamed = set.id },
                onDelete = { deleted = set.id },
            )
        }
    }
    state.savedSets.find { it.id == renamed }?.let { set ->
        NameDialog(R.string.set_rename, R.string.set_save_name, set.name, onClose = { renamed = null }) {
            NameButton(R.string.set_save_button) { actions.rename(set.id, it) }
        }
    }
    state.savedSets.find { it.id == deleted }?.let { set ->
        DeleteQuestion(set.name, onDelete = { actions.deleteSet(set.id) }, onClose = { deleted = null })
    }
}

/** A tap on the name only puts the set in place of the choices, so that it can still be changed. */
@Composable
private fun SavedRow(
    set: SavedSet,
    lists: List<VerbList>,
    isFromQuizzes: Boolean,
    onLoad: (starts: Boolean) -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val isReadable = set.filter != null
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        HorizontalDivider()
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (isReadable) Modifier.clickable(role = Role.Button) { onLoad(false) } else Modifier)
                .heightIn(min = 48.dp)
                .padding(vertical = 8.dp),
        ) {
            Text(set.name, style = MaterialTheme.typography.titleMedium)
            Secondary(if (isReadable) summaryOf(set, lists) else AnnotatedString(stringResource(R.string.set_saved_unreadable)))
        }
        FlowRow {
            if (isReadable) {
                NamedAction(if (isFromQuizzes) R.string.set_load else R.string.today_start, set.name) { onLoad(!isFromQuizzes) }
            }
            NamedAction(R.string.set_rename, set.name, onRename)
            NamedAction(R.string.set_delete_confirm, set.name, onDelete)
        }
    }
}

/** Only what the set really narrows or chooses, then the day of its last change. */
@Composable
private fun summaryOf(set: SavedSet, lists: List<VerbList>): AnnotatedString {
    val filter = set.filter ?: return AnnotatedString("")
    val tenses = filter.categories.sorted()
    return checkNotNull(
        joined(
            listOfNotNull(
                if (tenses.isEmpty()) null else namesOf(tenses),
                if (filter.persons.isEmpty() && filter.pronouns.isEmpty()) null else personsOf(filter, tenses),
                verbsOf(filter, lists) ?: AnnotatedString(stringResource(R.string.set_all_verbs)),
            ) + changesOf(filter) + listOfNotNull(
                set.answerMethod?.let { stringResource(it.label) },
                set.questionCount?.let { "${stringResource(R.string.set_row_count)}: $it" },
                polishDay(set.updatedAt.atZone(ZoneId.systemDefault()).toLocalDate()),
            ).map { AnnotatedString(it) },
        ),
    )
}

@Composable
private fun DeleteQuestion(name: String, onDelete: () -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.set_delete_title, name)) },
        confirmButton = {
            TextButton({
                onDelete()
                onClose()
            }) { Text(stringResource(R.string.set_delete_confirm)) }
        },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.import_cancel)) } },
    )
}

// Names

/** With a set that has been loaded there is a choice between replacing it and keeping both. */
@Composable
internal fun SaveDialog(loaded: SavedSet?, onSave: (name: String, overwrites: Boolean) -> Unit, onClose: () -> Unit) {
    NameDialog(R.string.set_save_title, R.string.set_save_name, loaded?.name.orEmpty(), onClose) {
        if (loaded == null) {
            NameButton(R.string.set_save_button) { onSave(it, false) }
        } else {
            NameButton(stringResource(R.string.set_save_overwrite, loaded.name)) { onSave(it, true) }
            NameButton(R.string.set_save_as_new) { onSave(it, false) }
        }
    }
}

/** Buttons of a [NameDialog]. Each one takes the name and closes the dialog, unless there is no name yet. */
internal class NameScope(private val submit: ((name: String) -> Unit) -> Unit) {
    @Composable
    fun NameButton(@StringRes text: Int, onName: (String) -> Unit) = NameButton(stringResource(text), onName)

    @Composable
    fun NameButton(text: String, onName: (String) -> Unit) = TextButton(onClick = { submit(onName) }) { Text(text) }
}

@Composable
internal fun NameDialog(
    @StringRes title: Int,
    @StringRes label: Int,
    initial: String,
    onClose: () -> Unit,
    buttons: @Composable NameScope.() -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    var showsError by rememberSaveable { mutableStateOf(false) }
    val scope = NameScope { onName ->
        val stored = savedName(name)
        if (stored == null) {
            showsError = true
        } else {
            onName(stored)
            onClose()
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(title)) },
        text = { NameField(label, name, showsError && savedName(name) == null) { name = it } },
        confirmButton = { scope.buttons() },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.import_cancel)) } },
    )
}

@Composable
private fun NameField(@StringRes label: Int, name: String, isMissing: Boolean, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = name,
        onValueChange = { onChange(it.take(MAX_SAVED_NAME)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(label)) },
        supportingText = if (isMissing) {
            { Text(stringResource(R.string.set_no_name), Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
        } else {
            null
        },
        isError = isMissing,
        singleLine = true,
        shape = MaterialTheme.shapes.small,
    )
}
