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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.AppInfo
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.PracticeOverview
import io.github.maershal.spanigation.domain.learning.SessionPlanner
import io.github.maershal.spanigation.domain.library.FormFilter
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
        SecondaryText(personsOf(practice.set.persons, tenses))
        practice.set.maxRank?.let { rank ->
            val label = if (practice.set.includeUnranked) R.string.set_rank_and_unranked else R.string.set_rank
            SecondaryText(AnnotatedString(stringResource(label, rank)))
        }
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
            NewRound(overview, isRestricted = practice.set != FormFilter(), actions.onStart)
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
private fun NewRound(overview: PracticeOverview, isRestricted: Boolean, onStart: (Boolean) -> Unit) {
    val size = overview.nextRoundSize
    val nextDueDay = overview.nextDueDay
    when {
        size > 0 -> {
            val cards = polishPlural(size, R.string.cards_one, R.string.cards_few, R.string.cards_many)
            val count = stringResource(cards, size)
            SecondaryText(
                if (overview.nextRoundIsMixed) "$count · ${stringResource(R.string.today_mixed)}" else count,
            )
            MainButton(
                text = if (size == SessionPlanner.MAX_QUESTIONS) {
                    stringResource(R.string.today_start)
                } else {
                    stringResource(R.string.today_start_short, size)
                },
                onClick = { onStart(false) },
            )
        }
        nextDueDay != null -> Text(stringResource(R.string.today_all_done, polishDay(nextDueDay)))
        else -> Text(stringResource(if (isRestricted) R.string.set_empty else R.string.today_nothing))
    }
    when {
        overview.toFix > 0 -> SideButton(
            text = repeatMistakesText(overview.toFix),
            onClick = { onStart(true) },
        )
        size > 0 || nextDueDay != null -> SecondaryText(stringResource(R.string.no_mistakes))
    }
}

@Composable
private fun personsOf(persons: Set<Person>, tenses: List<VerbCategory>): AnnotatedString {
    if (persons.isEmpty()) return AnnotatedString(stringResource(R.string.set_all_persons))
    return spanish(persons.sorted().joinToString(", ") { pronounsLabel(pronounsIn(tenses, it)) })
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
            open = null, toFix = 3, available = 72, nextDueDay = null, categories = listOf(VerbCategory.PRETERITE),
            nextRoundIsMixed = true,
        ),
    ),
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
