package io.github.maershal.spanigation.ui.settings

import android.content.ActivityNotFoundException
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.SideButton

/**
 * Makes the private copy. The system picker opens by itself once the copy is ready. [restore] is the [RestorePart]
 * below; while [isRestoring] it takes over the button that makes a copy.
 */
@Composable
internal fun BackupCard(
    state: BackupState,
    actions: BackupActions,
    isRestoring: Boolean = false,
    restore: @Composable () -> Unit = {},
) {
    val step = state.step
    // The type of a file that nothing is known about. With any other one, some apps add an ending to the name.
    val contract = remember { ActivityResultContracts.CreateDocument("application/octet-stream") }
    val picker = rememberLauncherForActivityResult(contract) { actions.picked(it?.toString()) }
    LaunchedEffect(step) {
        if (step is BackupStep.Choosing && !step.isPickerOpen) {
            actions.pickerOpened()
            try {
                picker.launch(step.fileName)
            } catch (_: ActivityNotFoundException) {
                actions.pickerMissing()
            }
        }
    }
    InfoCard(title = stringResource(R.string.backup_title)) {
        Text(stringResource(R.string.backup_body))
        Text(
            text = stringResource(R.string.backup_private),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (step != BackupStep.Ready || state.mayHaveLeftPartialFile) Status(step, state.mayHaveLeftPartialFile)
        if (step.isWorking) {
            SideButton(stringResource(R.string.import_cancel), actions::cancel)
        } else if (!isRestoring) {
            SideButton(stringResource(R.string.backup_save), actions::prepare)
        }
        restore()
    }
}

@Composable
private fun Status(step: BackupStep, mayHaveLeftPartialFile: Boolean) {
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (step) {
            BackupStep.Ready -> Unit
            BackupStep.Preparing, is BackupStep.Choosing -> Text(stringResource(R.string.backup_preparing))
            BackupStep.Copying -> Text(stringResource(R.string.backup_copying))
            is BackupStep.Done -> {
                Text(stringResource(R.string.backup_done, Formatter.formatShortFileSize(LocalContext.current, step.bytes)))
                val counts = step.counts
                Text(
                    stringResource(
                        R.string.backup_counts, counts.verbs, counts.forms, counts.exercises, counts.attempts, counts.drafts,
                    ),
                )
            }
            is BackupStep.Failed -> Problem(step.reason.text)
        }
        if (mayHaveLeftPartialFile) Problem(R.string.backup_partial)
    }
}

@Composable
private fun Problem(text: Int) = Text(stringResource(text), color = MaterialTheme.colorScheme.error)

private val BackupFailure.text: Int
    get() = when (this) {
        BackupFailure.NOT_MADE -> R.string.backup_failed
        BackupFailure.NOT_CHECKED -> R.string.backup_unchecked
        BackupFailure.DRAFT_NOT_SAVED -> R.string.backup_draft_failed
    }
