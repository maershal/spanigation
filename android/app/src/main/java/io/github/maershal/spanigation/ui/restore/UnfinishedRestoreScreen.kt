package io.github.maershal.spanigation.ui.restore

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn

/** Stands in for the whole app while restored tables wait for their preferences or repetitions for their new days. */
@Composable
fun UnfinishedRestoreScreen(onRetry: () -> Unit) {
    ScreenColumn {
        InfoCard(title = stringResource(R.string.restore_unfinished_title)) {
            Text(
                text = stringResource(R.string.restore_unfinished),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        MainButton(stringResource(R.string.practice_retry), onRetry)
    }
}
