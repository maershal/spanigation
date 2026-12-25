package io.github.maershal.spanigation.ui.practiceset

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.INFINITIVE_ENDINGS
import io.github.maershal.spanigation.domain.library.MissingChoice
import io.github.maershal.spanigation.domain.library.PoolSize
import io.github.maershal.spanigation.domain.library.PracticeChoices
import io.github.maershal.spanigation.domain.library.PracticeSetDraft
import io.github.maershal.spanigation.domain.library.SavedSet
import io.github.maershal.spanigation.domain.library.VerbList
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.speech.SpeechSupport
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.library.FocusStart
import io.github.maershal.spanigation.ui.polishDay
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.practice.label
import io.github.maershal.spanigation.ui.textWidth
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.SpanigationTheme

/**
 * Chooses what to practise and how, in two steps. Nothing changes before "Ćwicz", or before "Zastosuj" when the screen was
 * opened from the quizzes: these ask with sentences, so the second step means nothing to them.
 */
@Composable
fun PracticeSetScreen(
    state: PracticeSetState,
    actions: PracticeSetActions,
    onBack: () -> Unit,
    @StringRes backLabel: Int = R.string.practice_back,
    isFromQuizzes: Boolean = false,
    canListen: Boolean = false,
    speechSupport: SpeechSupport = SpeechSupport.UNAVAILABLE,
    onOpenPractice: () -> Unit = {},
) {
    LaunchedEffect(state.isApplied) { if (state.isApplied) onBack() }
    LaunchedEffect(state.start) {
        if (state.start == FocusStart.Opened) {
            actions.settle()
            onOpenPractice()
        }
    }
    val draft = state.draft
    var sheet by rememberSaveable { mutableStateOf<SetSheet?>(null) }
    var isSaving by rememberSaveable { mutableStateOf(false) }
    Column {
        // The bar below already keeps clear of the bottom edge.
        ScreenColumn(
            Modifier.weight(1f).then(
                if (draft == null) Modifier
                else Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
            ),
        ) {
            ScreenHeader(stringResource(R.string.set_change), backLabel, onBack)
            if (state.readFailed) {
                Text(stringResource(R.string.set_read_failed), color = MaterialTheme.colorScheme.error)
            } else if (draft != null) {
                Secondary(stringResource(R.string.set_next_round))
                StepTitle(R.string.set_step_what)
                WhatToPractise(state, draft, isFromQuizzes) { sheet = it }
                if (!draft.isUnrestricted) {
                    SideButton(stringResource(R.string.set_clear), onClick = { actions.change { it.cleared() } })
                }
                if (!isFromQuizzes) {
                    StepTitle(R.string.set_step_how)
                    Methods(state.method ?: state.settings.answerMethod, methods(canListen, speechSupport), actions::chooseMethod)
                }
            }
        }
        if (draft != null && !state.readFailed) {
            ApplyBar(
                state, draft, isFromQuizzes,
                onSaved = { sheet = SetSheet.SAVED },
                onSave = { isSaving = true },
                onGo = { if (isFromQuizzes) actions.apply() else actions.start() },
            )
        }
    }
    if (draft == null || state.readFailed) return
    sheet?.let { OpenSheet(it, state, draft, actions, isFromQuizzes, onClose = { sheet = null }) }
    if (isSaving) SaveDialog(state.loadedSet, actions::save, onClose = { isSaving = false })
    if (state.start == FocusStart.AsksToReplace) ReplaceQuestion({ actions.start(replaceOpen = true) }, actions::settle)
}

/** As in a round, a method is offered only when this phone can do it. */
private fun methods(canListen: Boolean, speechSupport: SpeechSupport) = AnswerMethod.entries.filter {
    when (it) {
        AnswerMethod.AUDIO_ONLY -> canListen
        AnswerMethod.SPOKEN -> speechSupport == SpeechSupport.READY
        else -> true
    }
}

@Composable
private fun StepTitle(@StringRes title: Int) =
    Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)

/** One row for every kind of choice, with what is chosen now. */
@Composable
private fun WhatToPractise(state: PracticeSetState, draft: PracticeSetDraft, isFromQuizzes: Boolean, onOpen: (SetSheet) -> Unit) {
    val nothing = AnnotatedString(stringResource(R.string.set_none))
    // A row with nothing chosen must not keep the others from saying what they hold.
    val set = draft.completed().toFilter() ?: FormFilter()
    Card(Modifier.fillMaxWidth()) {
        SummaryRow(R.string.set_tenses, if (draft.categories.isEmpty()) nothing else namesOf(draft.categories.sorted())) {
            onOpen(SetSheet.TENSES)
        }
        HorizontalDivider()
        val lacksPersons = draft.persons.isEmpty() && !draft.includeNoPerson
        SummaryRow(R.string.set_row_persons, if (lacksPersons) nothing else personsOf(set, draft.categories.sorted())) {
            onOpen(SetSheet.PERSONS)
        }
        HorizontalDivider()
        SummaryRow(
            R.string.set_row_verbs, verbsOf(set, state.verbLists) ?: AnnotatedString(stringResource(R.string.set_all_verbs)),
        ) { onOpen(SetSheet.VERBS) }
        HorizontalDivider()
        val lacksKinds = draft.regularities.isEmpty() || draft.endings.isEmpty()
        val changes = joined(changesOf(set)) ?: AnnotatedString(stringResource(R.string.set_any_change))
        SummaryRow(R.string.set_row_changes, if (lacksKinds) nothing else changes) { onOpen(SetSheet.CHANGES) }
        if (!isFromQuizzes) {
            HorizontalDivider()
            SummaryRow(R.string.set_row_count, AnnotatedString(countText(state))) { onOpen(SetSheet.COUNT) }
        }
    }
}

private fun PracticeSetDraft.completed() = copy(
    categories = categories.ifEmpty { choices.categories.toSet() },
    persons = if (persons.isEmpty() && !includeNoPerson) PracticeSetDraft.ALL_PERSONS.toSet() else persons,
    regularities = regularities.ifEmpty { offeredRegularities.toSet() },
    endings = endings.ifEmpty { INFINITIVE_ENDINGS.toSet() },
)

@Composable
private fun countText(state: PracticeSetState): String = when (val count = state.questionCount) {
    null -> stringResource(R.string.set_count_default, state.settings.roundSize)
    else -> stringResource(R.string.set_count_once, count)
}

/** The whole row is the button, so that a screen reader says what "Zmień" is about. */
@Composable
private fun SummaryRow(@StringRes title: Int, summary: AnnotatedString, onEdit: () -> Unit) {
    val isEnlarged = LocalDensity.current.fontScale > STACKING_SCALE
    val row = Modifier
        .fillMaxWidth()
        .clickable(role = Role.Button, onClick = onEdit)
        .heightIn(min = 56.dp)
        .padding(horizontal = 16.dp, vertical = 10.dp)
    val about = @Composable { modifier: Modifier ->
        Column(modifier) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // Enlarged, one line would hold hardly a word.
                maxLines = if (isEnlarged) 3 else 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    val edit = @Composable {
        Text(
            text = stringResource(R.string.set_edit),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    if (isEnlarged) {
        Column(row, Arrangement.spacedBy(4.dp)) {
            about(Modifier)
            edit()
        }
    } else {
        Row(row, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            about(Modifier.weight(1f))
            edit()
        }
    }
}

/** [chosen] may not work on this phone. The round then asks in mind, so that is what is marked here. */
@Composable
private fun Methods(chosen: AnswerMethod, offered: List<AnswerMethod>, onChoose: (AnswerMethod) -> Unit) {
    val selected = if (chosen in offered) chosen else AnswerMethod.IN_MIND
    val columns = if (LocalDensity.current.fontScale > STACKING_SCALE) 1 else 2
    Column(Modifier.fillMaxWidth().selectableGroup(), Arrangement.spacedBy(8.dp)) {
        for (line in offered.chunked(columns)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                for (method in line) MethodTile(method, method == selected, Modifier.weight(1f)) { onChoose(method) }
                repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun MethodTile(method: AnswerMethod, isSelected: Boolean, modifier: Modifier, onChoose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.small
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (isSelected) colors.primaryContainer else colors.surface)
            .border(if (isSelected) 2.dp else 1.dp, if (isSelected) colors.primary else colors.outline, shape)
            .selectable(isSelected, role = Role.RadioButton, onClick = onChoose)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(isSelected, onClick = null)
        Text(stringResource(method.label), style = MaterialTheme.typography.labelLarge)
    }
}

/** Always visible, so that the effect of every choice can be seen at once, and low, so that the choices can be too. */
@Composable
private fun ApplyBar(
    state: PracticeSetState,
    draft: PracticeSetDraft,
    isFromQuizzes: Boolean,
    onSaved: () -> Unit,
    onSave: () -> Unit,
    onGo: () -> Unit,
) {
    val isEnlarged = LocalDensity.current.fontScale > STACKING_SCALE
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .wrapContentWidth()
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (isEnlarged) 4.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SizeText(state, draft, isShort = isEnlarged)
            startNotice(state.start)?.let { Announcement(it, MaterialTheme.colorScheme.onSurfaceVariant) }
            val failure = when {
                state.saveFailed -> R.string.set_save_failed
                state.listsFailed || state.start == FocusStart.Failed -> R.string.today_save_failed
                else -> null
            }
            if (failure != null) Announcement(stringResource(failure), MaterialTheme.colorScheme.error)
            val size = state.size
            BarButtons(
                saved = stringResource(R.string.set_saved_button, state.savedSets.size),
                save = stringResource(R.string.set_save_button).takeIf { draft.missing == null },
                go = stringResource(if (isFromQuizzes) R.string.set_apply else R.string.today_start)
                    .takeIf { draft.missing == null && size != null && size.cards > 0 },
                onSaved, onSave, onGo,
            )
        }
    }
}

@Composable
private fun startNotice(start: FocusStart): String? = when (start) {
    is FocusStart.NothingToAsk ->
        if (start.nextDueDay == null) stringResource(R.string.set_nothing_due)
        else stringResource(R.string.focus_all_done, polishDay(start.nextDueDay))
    else -> null
}

@Composable
private fun Announcement(text: String, color: Color) = Text(
    text = text,
    style = MaterialTheme.typography.bodyMedium,
    color = color,
    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
)

/** How much the set holds, or what is still missing in it. With [isShort] only the cards, to keep to one line. */
@Composable
internal fun SizeText(state: PracticeSetState, draft: PracticeSetDraft, isShort: Boolean = false) {
    val size = state.size
    val missing = draft.missing
    Text(
        text = when {
            missing != null -> stringResource(missing.message)
            size == null -> stringResource(R.string.set_counting)
            size.cards == 0 -> stringResource(R.string.set_empty)
            else -> sizeText(size, isShort)
        },
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

private val BAR_GAP = 8.dp
private val BAR_PADDING = 12.dp

/** All in one row when their names fit, otherwise the main one below the other two. Null stands for one that would not work. */
@Composable
private fun BarButtons(saved: String, save: String?, go: String?, onSaved: () -> Unit, onSave: () -> Unit, onGo: () -> Unit) {
    // Enlarged, the smaller letters keep both side buttons in one row even on a narrow screen.
    val isEnlarged = LocalDensity.current.fontScale > STACKING_SCALE
    val style = if (isEnlarged) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val names = listOfNotNull(saved, save, go)
        // Two spare dp for each name cover rounding to whole pixels.
        val needed = names.map { textWidth(it, style) + BAR_PADDING * 2 + 2.dp }
        val fits = needed.reduce { sum, width -> sum + width } + BAR_GAP * (names.size - 1) <= maxWidth
        val sides = @Composable { first: Modifier ->
            BarButton(saved, style, first, onSaved)
            if (save != null) BarButton(save, style, Modifier, onSave)
        }
        val main = @Composable { modifier: Modifier ->
            if (go != null) {
                Button(
                    onClick = onGo,
                    modifier = modifier.heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(LocalPalette.current.accent, LocalPalette.current.onAccent),
                    contentPadding = PaddingValues(horizontal = BAR_PADDING, vertical = 8.dp),
                ) { Text(go, style = style, textAlign = TextAlign.Center) }
            }
        }
        if (fits) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(BAR_GAP)) {
                sides(if (go == null) Modifier.weight(1f) else Modifier)
                main(Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(BAR_GAP)) { sides(Modifier.weight(1f)) }
                main(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun BarButton(text: String, style: TextStyle, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        contentPadding = PaddingValues(horizontal = BAR_PADDING, vertical = 8.dp),
    ) { Text(text, style = style, textAlign = TextAlign.Center) }
}

@Composable
private fun sizeText(size: PoolSize, isShort: Boolean): String {
    val cards = polishPlural(size.cards, R.string.cards_one, R.string.cards_few, R.string.cards_many)
    if (isShort) return stringResource(R.string.set_size_cards, stringResource(cards, size.cards))
    val verbs = polishPlural(size.verbs, R.string.verbs_one, R.string.verbs_few, R.string.verbs_many)
    return stringResource(R.string.set_size, stringResource(cards, size.cards), stringResource(verbs, size.verbs))
}

/** The same question as before a round with one verb. */
@Composable
private fun ReplaceQuestion(onReplace: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.focus_replace_question)) },
        text = { Text(stringResource(R.string.focus_replace_about)) },
        confirmButton = { TextButton(onReplace) { Text(stringResource(R.string.focus_replace_confirm)) } },
        dismissButton = { TextButton(onCancel) { Text(stringResource(R.string.import_cancel)) } },
    )
}

private val MissingChoice.message: Int
    get() = when (this) {
        MissingChoice.TENSE_OR_PERSON -> R.string.set_nothing_selected
        MissingChoice.REGULARITY -> R.string.set_no_regularity
        MissingChoice.ENDING -> R.string.set_no_ending
    }

private object NoActions : PracticeSetActions {
    override fun change(change: (PracticeSetDraft) -> PracticeSetDraft) = Unit
    override fun apply() = Unit
    override fun chooseMethod(method: AnswerMethod) = Unit
    override fun chooseCount(count: Int?) = Unit
    override fun start(replaceOpen: Boolean) = Unit
    override fun settle() = Unit
    override fun load(set: SavedSet, starts: Boolean) = Unit
    override fun save(name: String, overwrites: Boolean) = Unit
    override fun rename(setId: String, name: String) = Unit
    override fun deleteSet(setId: String) = Unit
    override fun editList(list: VerbList?) = Unit
    override fun changeEditor(change: (ListEditor) -> ListEditor) = Unit
    override fun saveEditor() = Unit
    override fun closeEditor() = Unit
    override fun deleteList(listId: String) = Unit
}

private val PreviewState = PracticeSetState(
    draft = PracticeSetDraft.of(
        FormFilter(categories = setOf(VerbCategory.PRESENT), maxRank = 100),
        PracticeChoices(
            listOf(VerbCategory.PRESENT, VerbCategory.PRETERITE, VerbCategory.FUTURE, VerbCategory.FUTURE_PERFECT, VerbCategory.COMMAND),
            lastRank = 400,
            unrankedVerbs = 15,
            favorites = 3,
        ),
    ),
    size = PoolSize(cards = 642, verbs = 108),
)

@Preview(locale = "pl")
@Composable
private fun PracticeSetPreview() {
    SpanigationTheme(darkTheme = true) { PracticeSetScreen(PreviewState, NoActions, onBack = {}, canListen = true) }
}

@Preview(locale = "pl", widthDp = 320, fontScale = 2f)
@Composable
private fun PracticeSetLargeTextPreview() {
    SpanigationTheme(darkTheme = false) { PracticeSetScreen(PreviewState, NoActions, onBack = {}) }
}
