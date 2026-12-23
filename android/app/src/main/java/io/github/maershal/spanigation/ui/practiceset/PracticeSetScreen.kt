package io.github.maershal.spanigation.ui.practiceset

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.CategoryGroup
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.PoolSize
import io.github.maershal.spanigation.domain.library.PracticeChoices
import io.github.maershal.spanigation.domain.library.PracticeSetDraft
import io.github.maershal.spanigation.domain.library.pronounsIn
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.pronounsLabel
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.SpanigationTheme

/** Chooses tenses, persons and how common the verbs are. Nothing changes before "Zastosuj". */
@Composable
fun PracticeSetScreen(
    state: PracticeSetState,
    actions: PracticeSetActions,
    onBack: () -> Unit,
    @StringRes backLabel: Int = R.string.practice_back,
) {
    LaunchedEffect(state.isApplied) { if (state.isApplied) onBack() }
    val draft = state.draft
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
                Tenses(draft, actions::change)
                Persons(draft, actions::change)
                if (draft.offeredRanks.size > 1) Ranks(draft, actions::change)
                if (!draft.isUnrestricted) {
                    SideButton(stringResource(R.string.set_clear), onClick = { actions.change { it.cleared() } })
                }
            }
        }
        if (draft != null && !state.readFailed) ApplyBar(state, draft, actions::apply)
    }
}

@Composable
private fun Tenses(draft: PracticeSetDraft, change: ((PracticeSetDraft) -> PracticeSetDraft) -> Unit) {
    InfoCard(stringResource(R.string.set_tenses)) {
        for ((mood, tenses) in draft.offeredCategories.groupBy { it.group.mood }) {
            Column {
                if (tenses.size > 1) {
                    AllRow(stringResource(mood), tenses.count { it in draft.categories }, tenses.size) { isOn ->
                        change { it.withCategories(tenses, isOn) }
                    }
                }
                for (tense in tenses) {
                    CheckRow(spanish(tense.nameEs), tense in draft.categories, isNested = tenses.size > 1) { isOn ->
                        change { it.withCategories(listOf(tense), isOn) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Persons(draft: PracticeSetDraft, change: ((PracticeSetDraft) -> PracticeSetDraft) -> Unit) {
    val all = PracticeSetDraft.ALL_PERSONS
    InfoCard(stringResource(R.string.set_persons)) {
        Column {
            AllRow(stringResource(R.string.set_all_persons), draft.persons.size, all.size) { isOn ->
                change { it.withPersons(all, isOn) }
            }
            for (person in all) {
                CheckRow(spanish(pronounsLabel(pronounsIn(draft.categories, person))), person in draft.persons, isNested = true) { isOn ->
                    change { it.withPersons(listOf(person), isOn) }
                }
            }
        }
        if (draft.isWithoutFirstPerson) Secondary(stringResource(R.string.set_no_first_person))
    }
}

@Composable
private fun Ranks(draft: PracticeSetDraft, change: ((PracticeSetDraft) -> PracticeSetDraft) -> Unit) {
    InfoCard(stringResource(R.string.set_ranks)) {
        Secondary(stringResource(R.string.set_ranks_hint))
        Column(Modifier.selectableGroup()) {
            for (rank in draft.offeredRanks) {
                val isSelected = rank == draft.maxRank
                ChoiceRow(
                    Modifier.selectable(isSelected, role = Role.RadioButton) { change { it.copy(maxRank = rank) } },
                    label = AnnotatedString(
                        if (rank == null) stringResource(R.string.set_all_verbs) else stringResource(R.string.set_rank, rank),
                    ),
                ) { RadioButton(isSelected, onClick = null) }
            }
        }
        val unranked = draft.choices.unrankedVerbs
        if (draft.maxRank != null && unranked > 0) {
            CheckRow(AnnotatedString(stringResource(R.string.set_unranked, unranked)), draft.includeUnranked) { isOn ->
                change { it.copy(includeUnranked = isOn) }
            }
        }
    }
}

@Composable
private fun CheckRow(label: AnnotatedString, isOn: Boolean, isNested: Boolean = false, onChange: (Boolean) -> Unit) {
    ChoiceRow(Modifier.toggleable(isOn, role = Role.Checkbox, onValueChange = onChange), label, isNested) {
        Checkbox(isOn, onCheckedChange = null)
    }
}

/** Switches a whole group: off when all of it is on, otherwise on. */
@Composable
private fun AllRow(label: String, selected: Int, total: Int, onChange: (Boolean) -> Unit) {
    val group = when (selected) {
        0 -> ToggleableState.Off
        total -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }
    ChoiceRow(
        Modifier.triStateToggleable(group, role = Role.Checkbox) { onChange(group != ToggleableState.On) },
        label = AnnotatedString(label),
        isStrong = true,
    ) { TriStateCheckbox(group, onClick = null) }
}

@Composable
private fun ChoiceRow(
    modifier: Modifier,
    label: AnnotatedString,
    isNested: Boolean = false,
    isStrong: Boolean = false,
    control: @Composable () -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = if (isNested) 16.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        control()
        Text(label, fontWeight = if (isStrong) FontWeight.Bold else FontWeight.Normal)
    }
}

/** Always visible, so that the effect of every choice can be seen at once. */
@Composable
private fun ApplyBar(state: PracticeSetState, draft: PracticeSetDraft, onApply: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .wrapContentWidth()
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val size = state.size
            Text(
                text = when {
                    draft.toFilter() == null -> stringResource(R.string.set_nothing_selected)
                    size == null -> stringResource(R.string.set_counting)
                    size.cards == 0 -> stringResource(R.string.set_empty)
                    else -> sizeText(size)
                },
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (state.saveFailed) {
                Text(
                    text = stringResource(R.string.set_save_failed),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (draft.toFilter() != null && size != null && size.cards > 0) {
                MainButton(stringResource(R.string.set_apply), onApply)
            }
        }
    }
}

@Composable
private fun sizeText(size: PoolSize): String {
    val cards = polishPlural(size.cards, R.string.cards_one, R.string.cards_few, R.string.cards_many)
    val verbs = polishPlural(size.verbs, R.string.verbs_one, R.string.verbs_few, R.string.verbs_many)
    return stringResource(R.string.set_size, stringResource(cards, size.cards), stringResource(verbs, size.verbs))
}

@Composable
private fun Secondary(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

private val CategoryGroup.mood: Int
    get() = when (this) {
        CategoryGroup.INDICATIVO_START, CategoryGroup.INDICATIVO_FURTHER -> R.string.tenses_indicative
        CategoryGroup.SUBJUNTIVO -> R.string.tenses_subjunctive
        CategoryGroup.IMPERATIVO -> R.string.set_commands
        CategoryGroup.NON_FINITE -> R.string.set_non_finite
        CategoryGroup.PERIPHRASIS -> R.string.set_periphrasis
    }

private object NoActions : PracticeSetActions {
    override fun change(change: (PracticeSetDraft) -> PracticeSetDraft) = Unit
    override fun apply() = Unit
}

private val PreviewState = PracticeSetState(
    draft = PracticeSetDraft.of(
        FormFilter(categories = setOf(VerbCategory.PRESENT), maxRank = 100),
        PracticeChoices(
            listOf(VerbCategory.PRESENT, VerbCategory.PRETERITE, VerbCategory.FUTURE, VerbCategory.COMMAND),
            lastRank = 400,
            unrankedVerbs = 15,
        ),
    ),
    size = PoolSize(cards = 642, verbs = 108),
)

@Preview(locale = "pl", heightDp = 1200)
@Composable
private fun PracticeSetPreview() {
    SpanigationTheme(darkTheme = true) { PracticeSetScreen(PreviewState, NoActions, onBack = {}) }
}

@Preview(locale = "pl", widthDp = 320, fontScale = 2f)
@Composable
private fun PracticeSetLargeTextPreview() {
    SpanigationTheme(darkTheme = false) { PracticeSetScreen(PreviewState, NoActions, onBack = {}) }
}
