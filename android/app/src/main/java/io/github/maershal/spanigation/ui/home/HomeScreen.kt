package io.github.maershal.spanigation.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.AppInfo
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.PracticeOverview
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.INFINITIVE_ENDINGS
import io.github.maershal.spanigation.domain.library.LibrarySummary
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.library.pronounsIn
import io.github.maershal.spanigation.domain.settings.ThemeChoice
import io.github.maershal.spanigation.ui.FoldedCard
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.polishDay
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.progress.DailyGoal
import io.github.maershal.spanigation.ui.progress.GoalStrip
import io.github.maershal.spanigation.ui.pronounsLabel
import io.github.maershal.spanigation.ui.repeatMistakesText
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.SpanigationTheme

class HomeActions(
    val onStart: (correctionsOnly: Boolean) -> Unit = {},
    val onResume: () -> Unit = {},
    val onEndRound: (sessionId: String) -> Unit = {},
    val onThemeChange: (ThemeChoice) -> Unit = {},
    val onImport: () -> Unit = {},
    val onUndo: () -> Unit = {},
    val onChangeSet: () -> Unit = {},
    /** Opens the library at what is switched off in practice. */
    val onShowSwitchedOff: () -> Unit = {},
)

/** "Dzisiaj". Links to other sections are added together with those sections. */
@Composable
fun HomeScreen(state: HomeState, actions: HomeActions, modifier: Modifier = Modifier) {
    ScreenColumn(modifier) {
        Text(
            text = stringResource(R.string.home_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        state.goal?.let { GoalStrip(it) }
        when (val practice = state.practice) {
            PracticeInfo.Loading -> Unit
            PracticeInfo.Failed -> Text(
                text = stringResource(R.string.today_read_failed),
                color = MaterialTheme.colorScheme.error,
            )
            // While the deck is being prepared, the library card below says so.
            is PracticeInfo.Ready -> if (state.deck != StarterDeckState.Preparing) {
                PracticeCard(practice, state.command.failed, actions)
            }
            PracticeInfo.Switching -> InfoCard(title = stringResource(R.string.today_set_title)) {
                Text(stringResource(R.string.today_switching))
            }
        }
        LibraryCard(state.deck, state.areUpdatesOffered, state.summary, actions)
        ThemeCard(state.theme, state.unsavedTheme, actions.onThemeChange)
        BuildStatusCard(state.appInfo)
    }
}

@Composable
private fun PracticeCard(practice: PracticeInfo.Ready, failed: Boolean, actions: HomeActions) {
    InfoCard(title = stringResource(R.string.today_set_title)) {
        val overview = practice.overview
        // A set may hold nothing at all, and then its own tenses still have to be named.
        val tenses = practice.set.categories.sorted().ifEmpty { overview.categories }
        if (tenses.isNotEmpty()) Text(spanish(tenses.joinToString(", ") { it.nameEs }))
        SecondaryText(personsOf(practice.set, tenses))
        practice.set.maxRank?.let { rank ->
            val label = if (practice.set.includeUnranked) R.string.set_rank_and_unranked else R.string.set_rank
            SecondaryText(AnnotatedString(stringResource(label, rank)))
        }
        kindsOf(practice.set)?.let { SecondaryText(it) }
        val open = overview.open
        if (open != null) {
            MainButton(
                text = stringResource(R.string.today_resume, open.position + 1, open.questions.size),
                onClick = actions.onResume,
            )
            SideButton(stringResource(R.string.today_end_round), onClick = { actions.onEndRound(open.id) })
            SecondaryText(stringResource(R.string.today_end_round_hint))
            if (open.filter.forms != practice.set) SecondaryText(stringResource(R.string.today_set_later))
        } else {
            NewRound(practice, actions)
        }
        SideButton(stringResource(R.string.set_change), actions.onChangeSet)
        if (failed) {
            Text(
                text = stringResource(R.string.today_save_failed),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun NewRound(practice: PracticeInfo.Ready, actions: HomeActions) {
    val overview = practice.overview
    val size = overview.nextRoundSize
    val nextDueDay = overview.nextDueDay
    when {
        size > 0 -> {
            val cards = polishPlural(size, R.string.cards_one, R.string.cards_few, R.string.cards_many)
            val count = stringResource(cards, size)
            SecondaryText(
                if (overview.nextRoundIsMixed) "$count · ${stringResource(R.string.today_mixed)}" else count,
            )
            SecondaryText(stringResource(R.string.today_breakdown, overview.toFix, overview.due, overview.newCount))
            MainButton(
                text = if (size == overview.roundSize) {
                    stringResource(R.string.today_start)
                } else {
                    stringResource(R.string.today_start_short, size)
                },
                onClick = { actions.onStart(false) },
            )
        }
        nextDueDay != null -> Text(stringResource(R.string.today_all_done, polishDay(nextDueDay)))
        practice.isAllSwitchedOff -> {
            Text(stringResource(R.string.today_all_switched_off))
            SideButton(stringResource(R.string.today_show_switched_off), actions.onShowSwitchedOff)
        }
        else -> Text(stringResource(if (practice.set != FormFilter()) R.string.set_empty else R.string.today_nothing))
    }
    when {
        overview.toFix > 0 -> SideButton(
            text = repeatMistakesText(overview.toFix, overview.roundSize),
            onClick = { actions.onStart(true) },
        )
        size > 0 || nextDueDay != null -> SecondaryText(stringResource(R.string.no_mistakes))
    }
}

@Composable
private fun personsOf(set: FormFilter, tenses: List<VerbCategory>): AnnotatedString {
    if (set.persons.isEmpty() && set.pronouns.isEmpty()) return AnnotatedString(stringResource(R.string.set_all_persons))
    val asked = set.persons.ifEmpty { Person.entries.toSet() }.sorted()
        .map { person -> pronounsIn(tenses, person).filter { set.pronouns.isEmpty() || it in set.pronouns } }
    return spanish(asked.filter { it.isNotEmpty() }.joinToString(", ") { pronounsLabel(it) })
}

/** What else narrows the verbs, or null when nothing does. */
@Composable
private fun kindsOf(set: FormFilter): AnnotatedString? {
    val regularity = when (set.regularities) {
        emptySet<Regularity?>() -> null
        setOf(Regularity.REGULAR) -> R.string.today_only_regular
        setOf(Regularity.IRREGULAR) -> R.string.today_only_irregular
        setOf(null) -> R.string.today_only_unknown
        setOf(Regularity.REGULAR, null) -> R.string.today_no_irregular
        setOf(Regularity.IRREGULAR, null) -> R.string.today_no_regular
        else -> R.string.today_no_unknown
    }
    val pronominal = when (set.pronominal) {
        setOf(true) -> R.string.today_only_pronominal
        FormFilter.NON_PRONOMINAL_OR_UNKNOWN -> R.string.set_pronominal_none
        // The app stores no other choice.
        else -> null
    }
    val endings = INFINITIVE_ENDINGS.filter { it in set.endings }.joinToString("/") { "-$it" }
    val kinds = listOfNotNull(
        regularity?.let { AnnotatedString(stringResource(it)) },
        pronominal?.let { AnnotatedString(stringResource(it)) },
        spanish(endings).takeIf { endings.isNotEmpty() },
        AnnotatedString(stringResource(R.string.favorites)).takeIf { set.favoritesOnly },
    )
    if (kinds.isEmpty()) return null
    return buildAnnotatedString {
        kinds.forEachIndexed { index, kind ->
            if (index > 0) append(" · ")
            append(kind)
        }
    }
}

@Composable
private fun SecondaryText(text: String) = SecondaryText(AnnotatedString(text))

@Composable
private fun SecondaryText(text: AnnotatedString) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun BuildStatusCard(appInfo: AppInfo) {
    FoldedCard(
        title = stringResource(
            if (appInfo.isTrialBuild) R.string.home_trial_title else R.string.home_build_title,
        ),
    ) {
        Text(stringResource(R.string.home_status_body))
        SecondaryText(stringResource(R.string.home_version, appInfo.versionName))
    }
}

@Composable
private fun LibraryCard(
    deck: StarterDeckState,
    areUpdatesOffered: Boolean,
    summary: LibrarySummary?,
    actions: HomeActions,
) {
    InfoCard(title = stringResource(R.string.library_title)) {
        when (deck) {
            StarterDeckState.Preparing -> Text(stringResource(R.string.library_preparing))
            StarterDeckState.AwaitingApproval -> Text(stringResource(R.string.library_awaiting_approval))
            is StarterDeckState.Failed -> Text(
                text = stringResource(R.string.library_failed),
                color = MaterialTheme.colorScheme.error,
            )
            is StarterDeckState.Ready -> Unit
        }
        if (summary != null && summary.verbs > 0) {
            if (summary.hasExamples) Text(stringResource(R.string.library_example_notice))
            Text(
                stringResource(
                    R.string.library_counts,
                    summary.verbs,
                    summary.forms,
                    summary.builds,
                    summary.notes,
                    summary.exercises,
                ),
            )
            if (summary.examples > 0) Text(stringResource(R.string.library_examples, summary.examples))
        }
        if (areUpdatesOffered) Text(stringResource(R.string.library_updates_offered))
        SideButton(stringResource(R.string.library_import), actions.onImport)
        if (summary?.canUndo == true) SideButton(stringResource(R.string.library_undo), actions.onUndo)
    }
}

@Composable
private fun ThemeCard(selected: ThemeChoice, unsaved: ThemeChoice?, onThemeChange: (ThemeChoice) -> Unit) {
    FoldedCard(
        title = stringResource(R.string.theme_title),
        // Stays visible when the card is folded again before the write has failed.
        notice = unsaved?.let { choice ->
            {
                Text(
                    text = stringResource(R.string.theme_save_failed),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                SideButton(stringResource(R.string.theme_retry), onClick = { onThemeChange(choice) })
            }
        },
    ) {
        Column(Modifier.selectableGroup()) {
            for (choice in ThemeChoice.entries) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .selectable(
                            selected = choice == selected,
                            role = Role.RadioButton,
                            onClick = { onThemeChange(choice) },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RadioButton(selected = choice == selected, onClick = null)
                    Text(stringResource(choice.label))
                }
            }
        }
    }
}

private val ThemeChoice.label: Int
    get() = when (this) {
        ThemeChoice.SYSTEM -> R.string.theme_system
        ThemeChoice.LIGHT -> R.string.theme_light
        ThemeChoice.DARK -> R.string.theme_dark
    }

private val PreviewState = HomeState(
    appInfo = AppInfo(versionName = "0.1.0", isTrialBuild = true),
    deck = StarterDeckState.Ready(loadedNow = true),
    summary = LibrarySummary(verbs = 12, forms = 72, builds = 72, notes = 1, exercises = 0, hasExamples = true),
    practice = PracticeInfo.Ready(
        PracticeOverview(
            open = null, toFix = 3, due = 5, newCount = 64, nextDueDay = null, categories = listOf(VerbCategory.PRETERITE),
            nextRoundIsMixed = true,
        ),
    ),
    goal = DailyGoal(answers = 12, goal = 20),
)

@Preview(locale = "pl")
@Composable
private fun HomeScreenPreview() {
    SpanigationTheme(darkTheme = false) {
        HomeScreen(PreviewState, HomeActions())
    }
}

@Preview(locale = "pl", widthDp = 320, fontScale = 2f)
@Composable
private fun HomeScreenDarkLargeTextPreview() {
    SpanigationTheme(darkTheme = true) {
        HomeScreen(PreviewState, HomeActions())
    }
}
