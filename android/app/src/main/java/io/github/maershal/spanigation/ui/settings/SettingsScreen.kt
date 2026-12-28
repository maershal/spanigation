package io.github.maershal.spanigation.ui.settings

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
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.AppInfo
import io.github.maershal.spanigation.domain.library.LibrarySummary
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.reminder.Reminder
import io.github.maershal.spanigation.domain.settings.ThemeChoice
import io.github.maershal.spanigation.ui.FoldedCard
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.practice.SwitchRow
import io.github.maershal.spanigation.ui.theme.SpanigationTheme

class SettingsActions(
    val onThemeChange: (ThemeChoice) -> Unit = {},
    val onEffectsChange: (Boolean) -> Unit = {},
    val onReminderChange: (Reminder) -> Unit = {},
    val onNotificationSettings: () -> Unit = {},
    val onImport: () -> Unit = {},
    val onUndo: () -> Unit = {},
)

/**
 * What is not needed every day: the theme, the reminder, the content of the library, the backup and the version.
 * Opened from "Dzisiaj". [backup] is the [BackupCard], which has a state of its own.
 */
@Composable
fun SettingsScreen(
    state: SettingsState,
    actions: SettingsActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backup: @Composable () -> Unit = {},
) {
    ScreenColumn(modifier) {
        ScreenHeader(stringResource(R.string.settings_title), R.string.practice_back, onBack)
        ThemeCard(state.theme, state.unsavedTheme, actions.onThemeChange)
        EffectsCard(state.effects, state.effectsFailed, actions.onEffectsChange)
        ReminderCard(state.reminder, actions.onReminderChange, actions.onNotificationSettings)
        LibraryCard(state.deck, state.areUpdatesOffered, state.summary, actions)
        backup()
        BuildStatusCard(state.appInfo)
    }
}

@Composable
private fun ThemeCard(selected: ThemeChoice, unsaved: ThemeChoice?, onThemeChange: (ThemeChoice) -> Unit) {
    InfoCard(title = stringResource(R.string.theme_title)) {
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
        if (unsaved != null) {
            Text(
                text = stringResource(R.string.theme_save_failed),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            SideButton(stringResource(R.string.theme_retry), onClick = { onThemeChange(unsaved) })
        }
    }
}

@Composable
private fun EffectsCard(isOn: Boolean, failed: Boolean, onChange: (Boolean) -> Unit) {
    InfoCard(title = stringResource(R.string.effects_title)) {
        SwitchRow(R.string.effects_label, isOn, onChange)
        SecondaryText(stringResource(R.string.effects_about))
        if (failed) {
            Text(
                text = stringResource(R.string.today_save_failed),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

private val ThemeChoice.label: Int
    get() = when (this) {
        ThemeChoice.SYSTEM -> R.string.theme_system
        ThemeChoice.LIGHT -> R.string.theme_light
        ThemeChoice.DARK -> R.string.theme_dark
    }

@Composable
private fun LibraryCard(
    deck: StarterDeckState,
    areUpdatesOffered: Boolean,
    summary: LibrarySummary?,
    actions: SettingsActions,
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
private fun SecondaryText(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Preview(locale = "pl")
@Composable
private fun SettingsScreenPreview() {
    SpanigationTheme(darkTheme = true) {
        SettingsScreen(
            SettingsState(
                AppInfo(versionName = "0.1.0", isTrialBuild = true),
                StarterDeckState.Ready(loadedNow = true),
                summary = LibrarySummary(verbs = 12, forms = 72, builds = 72, notes = 1, exercises = 0, hasExamples = true),
            ),
            SettingsActions(),
            onBack = {},
        )
    }
}
