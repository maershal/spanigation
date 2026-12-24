package io.github.maershal.spanigation.ui.practiceset

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.formation
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.INFINITIVE_ENDINGS
import io.github.maershal.spanigation.domain.library.MissingChoice
import io.github.maershal.spanigation.domain.library.PoolSize
import io.github.maershal.spanigation.domain.library.PracticeChoices
import io.github.maershal.spanigation.domain.library.PracticeSetDraft
import io.github.maershal.spanigation.domain.library.pronounsIn
import io.github.maershal.spanigation.ui.FoldArrow
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.moodLabel
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.practice.SwitchRow
import io.github.maershal.spanigation.ui.practice.spanishInPolish
import io.github.maershal.spanigation.ui.pronounsLabel
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.tenses.anchorText
import io.github.maershal.spanigation.ui.theme.SpanigationTheme

/** Chooses tenses, persons and kinds of verbs. Nothing changes before "Zastosuj". */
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
                Regularities(draft, actions::change)
                Pronominal(draft, actions::change)
                Endings(draft, actions::change)
                if (draft.offeredRanks.size > 1) Ranks(draft, actions::change)
                Favorites(draft, actions::change)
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
    val (advanced, basic) = draft.offeredCategories.partition { it.isAdvanced }
    InfoCard(stringResource(R.string.set_tenses)) {
        for ((mood, tenses) in basic.groupBy { it.group.moodLabel }) TenseGroup(mood, tenses, draft, change)
        if (advanced.isNotEmpty()) {
            // A stored choice must not stay out of sight.
            var showsAdvanced by rememberSaveable { mutableStateOf(advanced.any { it in draft.categories }) }
            SwitchRow(R.string.tenses_show_advanced, showsAdvanced) { isShown ->
                showsAdvanced = isShown
                if (!isShown) change { it.withCategories(advanced, isSelected = false) }
            }
            if (showsAdvanced) TenseGroup(R.string.tenses_advanced, advanced, draft, change)
        }
    }
}

/** Every tense with a sentence that reminds what it is for. */
@Composable
private fun TenseGroup(
    @StringRes title: Int,
    tenses: List<VerbCategory>,
    draft: PracticeSetDraft,
    change: ((PracticeSetDraft) -> PracticeSetDraft) -> Unit,
) {
    Column {
        if (tenses.size > 1) {
            AllRow(stringResource(title), groupState(tenses.count { it in draft.categories }, tenses.size)) { isOn ->
                change { it.withCategories(tenses, isOn) }
            }
        }
        for (tense in tenses) {
            CheckRow(
                label = spanish(tense.nameEs),
                isOn = tense in draft.categories,
                isNested = tenses.size > 1,
                detail = anchorText(tense.formation.anchor),
            ) { isOn -> change { it.withCategories(listOf(tense), isOn) } }
        }
    }
}

@Composable
private fun Persons(draft: PracticeSetDraft, change: ((PracticeSetDraft) -> PracticeSetDraft) -> Unit) {
    val all = PracticeSetDraft.ALL_PERSONS
    InfoCard(stringResource(R.string.set_persons)) {
        Column {
            val states = all.map { personState(draft, it) }
            AllRow(
                stringResource(R.string.set_all_persons),
                states.distinct().singleOrNull() ?: ToggleableState.Indeterminate,
            ) { isOn -> change { it.withPersons(all, isOn) } }
            for ((person, state) in all.zip(states)) {
                val label = spanish(pronounsLabel(pronounsIn(draft.categories, person)))
                GroupRow(label, state, isNested = true) { isOn -> change { it.withPersons(listOf(person), isOn) } }
            }
        }
        val plural = Person.SECOND_PLURAL
        SwitchRow(
            label = spanishInPolish(R.string.set_skip, pronounsLabel(plural.pronouns)),
            isOn = plural !in draft.persons,
        ) { isSkipped -> change { it.withPersons(listOf(plural), !isSkipped) } }
        Pronouns(draft, change)
        if (draft.isWithoutFirstPerson) Secondary(spanishInPolish(R.string.set_no_first_person, "yo"))
        if (draft.canIncludeNoPerson) {
            CheckRow(AnnotatedString(stringResource(R.string.set_include_no_person)), draft.includeNoPerson) { isOn ->
                change { it.copy(includeNoPerson = isOn) }
            }
            Secondary(spanishInPolish(R.string.set_no_person_hint, "gerundio", "participio"))
        }
    }
}

/** Pronouns that share their forms, e.g. only *usted*. Folded, because few people need it. */
@Composable
private fun Pronouns(draft: PracticeSetDraft, change: ((PracticeSetDraft) -> PracticeSetDraft) -> Unit) {
    val offered = PracticeSetDraft.ALL_PERSONS.associateWith(draft::offeredPronouns).filterValues { it.isNotEmpty() }
    if (offered.isEmpty()) return
    // A stored choice must not stay out of sight.
    var isOpen by rememberSaveable { mutableStateOf(draft.skippedPronouns.isNotEmpty()) }
    val openState = stringResource(if (isOpen) R.string.unfolded else R.string.folded)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { isOpen = !isOpen }
            .semantics { stateDescription = openState }
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.set_pronouns), Modifier.weight(1f), fontWeight = FontWeight.Bold)
        FoldArrow(isOpen, atEnd = true)
    }
    if (!isOpen) return
    for ((person, pronouns) in offered) {
        Column {
            for (pronoun in pronouns) {
                CheckRow(spanish(pronoun), draft.isSelected(person, pronoun), isNested = true) { isOn ->
                    change { it.withPronoun(person, pronoun, isOn) }
                }
            }
        }
    }
    Secondary(stringResource(R.string.set_pronouns_hint))
}

private fun personState(draft: PracticeSetDraft, person: Person): ToggleableState {
    val pronouns = pronounsIn(draft.categories, person)
    return groupState(pronouns.count { draft.isSelected(person, it) }, pronouns.size)
}

@Composable
private fun Regularities(draft: PracticeSetDraft, change: ((PracticeSetDraft) -> PracticeSetDraft) -> Unit) {
    InfoCard(stringResource(R.string.set_regularity)) {
        Column {
            for (regularity in draft.offeredRegularities) {
                val label = when (regularity) {
                    Regularity.REGULAR -> R.string.set_regular
                    Regularity.IRREGULAR -> R.string.set_irregular
                    null -> R.string.set_regularity_unknown
                }
                CheckRow(AnnotatedString(stringResource(label)), regularity in draft.regularities) { isOn ->
                    change { it.withRegularity(regularity, isOn) }
                }
            }
        }
    }
}

@Composable
private fun Pronominal(draft: PracticeSetDraft, change: ((PracticeSetDraft) -> PracticeSetDraft) -> Unit) {
    InfoCard(stringResource(R.string.set_pronominal)) {
        Column(Modifier.selectableGroup()) {
            for (choice in PracticeSetDraft.PRONOMINAL_CHOICES) {
                val isSelected = choice == draft.pronominal
                val label = when (choice) {
                    emptySet<Boolean?>() -> AnnotatedString(stringResource(R.string.set_pronominal_any))
                    setOf(true) -> spanishInPolish(R.string.set_pronominal_only, "-se")
                    else -> AnnotatedString(stringResource(R.string.set_pronominal_none))
                }
                ChoiceRow(
                    Modifier.selectable(isSelected, role = Role.RadioButton) { change { it.copy(pronominal = choice) } }, label,
                ) { RadioButton(isSelected, onClick = null) }
            }
        }
    }
}

@Composable
private fun Endings(draft: PracticeSetDraft, change: ((PracticeSetDraft) -> PracticeSetDraft) -> Unit) {
    InfoCard(stringResource(R.string.set_endings)) {
        Column {
            for (ending in INFINITIVE_ENDINGS) {
                CheckRow(spanish("-$ending"), ending in draft.endings) { isOn -> change { it.withEnding(ending, isOn) } }
            }
        }
        Secondary(spanishInPolish(R.string.set_endings_hint, "-se", "levantarse", "-ar"))
    }
}

@Composable
private fun Favorites(draft: PracticeSetDraft, change: ((PracticeSetDraft) -> PracticeSetDraft) -> Unit) {
    InfoCard(stringResource(R.string.favorites)) {
        val count = draft.choices.favorites
        CheckRow(AnnotatedString(stringResource(R.string.set_favorites_only, count)), draft.favoritesOnly) { isOn ->
            change { it.copy(favoritesOnly = isOn) }
        }
        if (count == 0) Secondary(stringResource(R.string.favorites_none))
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
private fun CheckRow(
    label: AnnotatedString,
    isOn: Boolean,
    isNested: Boolean = false,
    detail: AnnotatedString? = null,
    onChange: (Boolean) -> Unit,
) {
    ChoiceRow(Modifier.toggleable(isOn, role = Role.Checkbox, onValueChange = onChange), label, isNested, detail = detail) {
        Checkbox(isOn, onCheckedChange = null)
    }
}

private fun groupState(selected: Int, total: Int): ToggleableState = when (selected) {
    0 -> ToggleableState.Off
    total -> ToggleableState.On
    else -> ToggleableState.Indeterminate
}

@Composable
private fun AllRow(label: String, state: ToggleableState, onChange: (Boolean) -> Unit) =
    GroupRow(AnnotatedString(label), state, isStrong = true, onChange = onChange)

/** Switches a whole group: off when all of it is on, otherwise on. */
@Composable
private fun GroupRow(
    label: AnnotatedString,
    state: ToggleableState,
    isNested: Boolean = false,
    isStrong: Boolean = false,
    onChange: (Boolean) -> Unit,
) {
    ChoiceRow(
        Modifier.triStateToggleable(state, role = Role.Checkbox) { onChange(state != ToggleableState.On) }, label, isNested, isStrong,
    ) { TriStateCheckbox(state, onClick = null) }
}

@Composable
private fun ChoiceRow(
    modifier: Modifier,
    label: AnnotatedString,
    isNested: Boolean = false,
    isStrong: Boolean = false,
    detail: AnnotatedString? = null,
    control: @Composable () -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = if (isNested) 16.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        control()
        Column {
            // Enlarged, one word can be longer than the line.
            Text(
                text = label,
                fontWeight = if (isStrong) FontWeight.Bold else FontWeight.Normal,
                style = LocalTextStyle.current.copy(hyphens = Hyphens.Auto),
            )
            if (detail != null) Secondary(detail)
        }
    }
}

/** Always visible, so that the effect of every choice can be seen at once. */
@Composable
private fun ApplyBar(state: PracticeSetState, draft: PracticeSetDraft, onApply: () -> Unit) {
    val isEnlarged = LocalDensity.current.fontScale > STACKING_SCALE
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .wrapContentWidth()
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (isEnlarged) 4.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (isEnlarged) 4.dp else 8.dp),
        ) {
            val size = state.size
            val missing = draft.missing
            Text(
                text = when {
                    missing != null -> stringResource(missing.message)
                    size == null -> stringResource(R.string.set_counting)
                    size.cards == 0 -> stringResource(R.string.set_empty)
                    else -> sizeText(size)
                },
                style = if (isEnlarged) MaterialTheme.typography.bodyMedium else LocalTextStyle.current,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (state.saveFailed) {
                Text(
                    text = stringResource(R.string.set_save_failed),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (missing == null && size != null && size.cards > 0) {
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
private fun Secondary(text: String) = Secondary(AnnotatedString(text))

@Composable
private fun Secondary(text: AnnotatedString) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

private val MissingChoice.message: Int
    get() = when (this) {
        MissingChoice.TENSE_OR_PERSON -> R.string.set_nothing_selected
        MissingChoice.REGULARITY -> R.string.set_no_regularity
        MissingChoice.ENDING -> R.string.set_no_ending
    }

private object NoActions : PracticeSetActions {
    override fun change(change: (PracticeSetDraft) -> PracticeSetDraft) = Unit
    override fun apply() = Unit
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

@Preview(locale = "pl", heightDp = 2400)
@Composable
private fun PracticeSetPreview() {
    SpanigationTheme(darkTheme = true) { PracticeSetScreen(PreviewState, NoActions, onBack = {}) }
}

@Preview(locale = "pl", widthDp = 320, fontScale = 2f)
@Composable
private fun PracticeSetLargeTextPreview() {
    SpanigationTheme(darkTheme = false) { PracticeSetScreen(PreviewState, NoActions, onBack = {}) }
}
