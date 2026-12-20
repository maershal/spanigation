package io.github.maershal.spanigation.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.AppInfo
import io.github.maershal.spanigation.ui.theme.SpanigationTheme

private val MaxContentWidth = 560.dp
private val SpanishLocale = LocaleList("es-ES")

@Composable
fun HomeScreen(appInfo: AppInfo, modifier: Modifier = Modifier) {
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
                BuildStatusCard(appInfo)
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

@Preview(locale = "pl")
@Composable
private fun HomeScreenPreview() {
    SpanigationTheme(darkTheme = false) {
        HomeScreen(AppInfo(versionName = "0.1.0", isTrialBuild = true))
    }
}

@Preview(locale = "pl", widthDp = 320, fontScale = 2f)
@Composable
private fun HomeScreenDarkLargeTextPreview() {
    SpanigationTheme(darkTheme = true) {
        HomeScreen(AppInfo(versionName = "0.1.0", isTrialBuild = true))
    }
}
