package io.github.maershal.spanigation.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.AppInfo
import io.github.maershal.spanigation.domain.library.LibrarySummary
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.settings.ThemeChoice
import io.github.maershal.spanigation.ui.theme.SpanigationTheme

private val MaxContentWidth = 560.dp
private val SpanishLocale = LocaleList("es-ES")

@Composable
fun HomeScreen(state: HomeState, onThemeChange: (ThemeChoice) -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.home_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() },
                )
                BuildStatusCard(state.appInfo)
                LibraryCard(state.deck, state.summary)
                ThemeCard(state.theme, onThemeChange)
                SpanishCharactersCard()
            }
        }
    }
}

@Composable
private fun BuildStatusCard(appInfo: AppInfo) {
    InfoCard(
        title = stringResource(
            if (appInfo.isTrialBuild) R.string.home_trial_title else R.string.home_build_title,
        ),
    ) {
        Text(stringResource(R.string.home_status_body))
        Text(
            text = stringResource(R.string.home_version, appInfo.versionName),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LibraryCard(deck: StarterDeckState, summary: LibrarySummary?) {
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
    }
}

@Composable
private fun ThemeCard(selected: ThemeChoice, onThemeChange: (ThemeChoice) -> Unit) {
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
    }
}

private val ThemeChoice.label: Int
    get() = when (this) {
        ThemeChoice.SYSTEM -> R.string.theme_system
        ThemeChoice.LIGHT -> R.string.theme_light
        ThemeChoice.DARK -> R.string.theme_dark
    }

@Composable
private fun SpanishCharactersCard() {
    InfoCard(title = stringResource(R.string.home_characters_title)) {
        Text(
            text = stringResource(R.string.home_characters_sample),
            style = MaterialTheme.typography.titleLarge.copy(localeList = SpanishLocale),
        )
    }
}

@Composable
private fun InfoCard(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            content()
        }
    }
}

private val PreviewState = HomeState(
    appInfo = AppInfo(versionName = "0.1.0", isTrialBuild = true),
    deck = StarterDeckState.Ready(loadedNow = true),
    summary = LibrarySummary(verbs = 12, forms = 72, builds = 72, notes = 1, exercises = 0, hasExamples = true),
)

@Preview(locale = "pl")
@Composable
private fun HomeScreenPreview() {
    SpanigationTheme(darkTheme = false) {
        HomeScreen(PreviewState, onThemeChange = {})
    }
}

@Preview(locale = "pl", widthDp = 320, fontScale = 2f)
@Composable
private fun HomeScreenDarkLargeTextPreview() {
    SpanigationTheme(darkTheme = true) {
        HomeScreen(PreviewState, onThemeChange = {})
    }
}
