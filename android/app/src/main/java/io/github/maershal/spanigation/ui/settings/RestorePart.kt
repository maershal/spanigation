package io.github.maershal.spanigation.ui.settings

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.backup.RestoreCounts
import io.github.maershal.spanigation.domain.backup.RestorePreview
import io.github.maershal.spanigation.domain.backup.RestoreProblem
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.polishTime

/**
 * The lower part of the [BackupCard]. While [isSaving] a copy of the present data, the preview only waits. [onReplace]
 * comes just before the replacement.
 */
@Composable
internal fun RestorePart(
    step: RestoreStep,
    actions: RestoreActions,
    isSaving: Boolean,
    onSaveFirst: () -> Unit,
    onReplace: () -> Unit,
    onCloseApp: () -> Unit,
) {
    // Leaving now would hide how it ended. It takes seconds and cannot be stopped anyway.
    BackHandler(enabled = step == RestoreStep.Replacing) {}
    // Registered at every step, so an answer reaches also a new process. Many apps do not know the type of these files.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { actions.picked(it?.toString()) }
    when (step) {
        RestoreStep.Ready -> Unit
        RestoreStep.Checking -> Announcement(R.string.restore_checking)
        is RestoreStep.Preview -> Preview(step.preview, actions, isSaving, onSaveFirst, onReplace)
        RestoreStep.Replacing -> Announcement(R.string.restore_replacing)
        RestoreStep.Done -> Announcement(R.string.restore_done)
        is RestoreStep.Refused -> Announcement(step.problem.text, isProblem = true)
        is RestoreStep.RestartNeeded -> {
            Announcement(if (step.isRestored) R.string.restore_restart else R.string.restore_failed, isProblem = !step.isRestored)
            MainButton(stringResource(R.string.restore_close), onCloseApp)
        }
    }
    when {
        step == RestoreStep.Checking -> SideButton(stringResource(R.string.import_cancel), actions::cancel)
        !step.isBusy && !isSaving -> SideButton(
            text = stringResource(R.string.restore_open),
            onClick = {
                try {
                    picker.launch(arrayOf("*/*"))
                } catch (_: ActivityNotFoundException) {
                    actions.pickerMissing()
                }
            },
        )
    }
}

@Composable
private fun Preview(
    preview: RestorePreview,
    actions: RestoreActions,
    isSaving: Boolean,
    onSaveFirst: () -> Unit,
    onReplace: () -> Unit,
) {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.broughtIntoViewOnce(), Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.restore_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
        )
        Text(stringResource(R.string.restore_made, polishTime(preview.createdAt), preview.appVersion))
        if (preview.isTrial) Text(stringResource(R.string.restore_trial))
        val now = preview.now
        if (now == null) Text(stringResource(R.string.restore_unreadable), color = MaterialTheme.colorScheme.error)
        for ((label, value) in ROWS) {
            val name = stringResource(label)
            val after = value(preview.after).shown()
            Text(
                if (now == null) stringResource(R.string.restore_row_after, name, after)
                else stringResource(R.string.restore_row, name, value(now).shown(), after),
            )
        }
        Text(stringResource(R.string.restore_warning))
        if (!isSaving) {
            if (now != null) SideButton(stringResource(R.string.restore_save_first), onSaveFirst)
            SideButton(stringResource(R.string.restore_replace), onClick = { isAsking = true })
            SideButton(stringResource(R.string.restore_dismiss), actions::cancel)
        }
    }
    if (isAsking && !isSaving) {
        AlertDialog(
            onDismissRequest = { isAsking = false },
            title = { Text(stringResource(R.string.restore_question)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        isAsking = false
                        onReplace()
                        actions.replace()
                    },
                ) { Text(stringResource(R.string.restore_confirm)) }
            },
            dismissButton = { TextButton({ isAsking = false }) { Text(stringResource(R.string.restore_dismiss)) } },
        )
    }
}

private val ROWS: List<Pair<Int, (RestoreCounts) -> Any>> = listOf(
    R.string.records_verbs to { it.verbs },
    R.string.records_forms to { it.forms },
    R.string.records_exercises to { it.exercises },
    R.string.records_examples to { it.examples },
    R.string.restore_grades to { it.grades },
    R.string.restore_schedules to { it.schedules },
    R.string.restore_guides to { it.guides },
    R.string.import_drafts to { it.drafts },
    R.string.restore_open_round to { it.hasOpenRound },
)

@Composable
private fun Any.shown(): String =
    if (this is Boolean) stringResource(if (this) R.string.restore_yes else R.string.restore_no) else toString()

@Composable
private fun Announcement(text: Int, isProblem: Boolean = false) = Text(
    text = stringResource(text),
    color = if (isProblem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
    modifier = Modifier.broughtIntoViewOnce().semantics { liveRegion = LiveRegionMode.Polite },
)

/** What a tap brings may appear below the lower edge of the screen. A turned phone must not scroll there again. */
@Composable
private fun Modifier.broughtIntoViewOnce(): Modifier {
    val view = remember { BringIntoViewRequester() }
    var isShown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!isShown) view.bringIntoView()
        isShown = true
    }
    return bringIntoViewRequester(view)
}

private val RestoreProblem.text: Int
    get() = when (this) {
        RestoreProblem.DAMAGED -> R.string.restore_damaged
        RestoreProblem.NEWER -> R.string.restore_newer
        RestoreProblem.EXAMPLE -> R.string.restore_example
        RestoreProblem.FAILED -> R.string.restore_failed
    }
