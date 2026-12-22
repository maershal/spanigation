package io.github.maershal.spanigation.ui.importing

import android.content.ActivityNotFoundException
import android.content.ClipData
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.PackIssue
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.content.namePl
import io.github.maershal.spanigation.domain.content.reportPl
import io.github.maershal.spanigation.domain.content.shortened
import io.github.maershal.spanigation.domain.library.Affected
import io.github.maershal.spanigation.domain.library.ComparedRecord
import io.github.maershal.spanigation.domain.library.ImportDraft
import io.github.maershal.spanigation.domain.library.PackComparison
import io.github.maershal.spanigation.domain.library.RecordStatus
import io.github.maershal.spanigation.domain.library.RecordType
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.polishTime
import kotlinx.coroutines.launch

@Composable
fun ImportScreen(state: ImportState, actions: ImportActions, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val step = state.step
    BackHandler(enabled = step !is ImportStep.Start, onBack = actions::back)
    val goBack = if (step is ImportStep.Start) onBack else actions::back
    // Every step starts at the top and is announced by its title. Saving keeps the place in the preview.
    // No key() by class: its hash differs in every process, and a file picked after a restart would be lost.
    when (step) {
        is ImportStep.Start -> StepList(R.string.import_title, goBack, modifier) {
            item { StartCard(step.notice, actions) }
            drafts(state.drafts, actions)
        }
        ImportStep.Checking -> StepList(R.string.import_checking, goBack, modifier) {
            item {
                CircularProgressIndicator(Modifier.clearAndSetSemantics {})
            }
            item { SideButton(stringResource(R.string.import_cancel), actions::back) }
        }
        is ImportStep.Refused -> StepList(
            if (step.draft == null) R.string.import_nothing_saved else R.string.import_draft_refused, goBack, modifier,
        ) {
            item { RefusalCard(step, actions) }
            items(step.reason.issues) { IssueCard(it.shortened()) }
        }
        is ImportStep.Preview -> Preview(step, actions, goBack, modifier)
    }
}

/** Like ScreenColumn, but lazy: a large pack has thousands of records. */
@Composable
private fun StepList(
    @StringRes title: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    val name = stringResource(title)
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 560.dp).fillMaxSize().semantics { paneTitle = name },
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) {
                            Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.import_back))
                        }
                        Text(
                            text = name,
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                }
                content()
            }
        }
    }
}

@Composable
private fun StartCard(notice: StartNotice?, actions: ImportActions) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) actions.openFile(uri.toString())
    }
    InfoCard(stringResource(R.string.import_new_title)) {
        Text(stringResource(R.string.import_new_body))
        MainButton(
            text = stringResource(R.string.import_paste),
            onClick = {
                scope.launch {
                    val clip = clipboard.getClipEntry()?.clipData
                    // Only text that is already there. A copied address is never opened.
                    actions.paste((0 until (clip?.itemCount ?: 0)).firstNotNullOfOrNull { clip?.getItemAt(it)?.text }?.toString())
                }
            },
        )
        SideButton(
            text = stringResource(R.string.import_pick),
            onClick = {
                try {
                    // Apps describe JSON files in many ways, so none is hidden. The content decides.
                    picker.launch(arrayOf("*/*"))
                } catch (_: ActivityNotFoundException) {
                    actions.pickerMissing()
                }
            },
        )
        if (notice != null) Notice(stringResource(notice.text), isError = notice != StartNotice.DRAFT_REJECTED)
    }
}

private val StartNotice.text: Int
    get() = when (this) {
        StartNotice.NO_TEXT -> R.string.import_no_text
        StartNotice.NO_PICKER -> R.string.import_no_picker
        StartNotice.FAILED -> R.string.import_failed
        StartNotice.DRAFT_GONE -> R.string.import_draft_gone
        StartNotice.DRAFT_REJECTED -> R.string.import_draft_rejected
    }

private fun LazyListScope.drafts(drafts: List<ImportDraft>?, actions: ImportActions) {
    if (drafts == null) {
        item { Notice(stringResource(R.string.import_drafts_failed), isError = true) }
        return
    }
    if (drafts.isEmpty()) return
    item { SectionTitle(stringResource(R.string.import_drafts)) }
    items(drafts, key = { it.id }) { draft ->
        InfoCard(draft.titlePl) {
            Secondary(stringResource(R.string.import_draft_saved, polishTime(draft.savedAt)))
            SideButton(
                text = stringResource(R.string.import_open_draft),
                onClick = { actions.openDraft(draft.id) },
                name = AnnotatedString(stringResource(R.string.import_open_draft_named, draft.titlePl)),
            )
        }
    }
}

@Composable
private fun RefusalCard(step: ImportStep.Refused, actions: ImportActions) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var isCopied by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(R.string.import_report)
    InfoCard(stringResource(R.string.import_refused_title)) {
        step.draft?.let { Text(it.titlePl, fontWeight = FontWeight.Bold) }
        Text(stringResource(if (step.draft == null) R.string.import_refused_body else R.string.import_draft_refused_body))
        Text(stringResource(R.string.import_issues, step.reason.stage.namePl, step.reason.totalIssues))
        if (step.reason.totalIssues > step.reason.issues.size) {
            Secondary(stringResource(R.string.import_issues_shown, step.reason.issues.size))
        }
        SideButton(
            text = stringResource(R.string.import_copy_report),
            onClick = {
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, step.reason.reportPl())))
                    isCopied = true
                }
            },
        )
        if (isCopied) Notice(stringResource(R.string.import_report_copied))
        if (step.draft != null) RejectButton(step.draft, actions)
        if (step.failed) Notice(stringResource(R.string.import_store_failed), isError = true)
    }
}

@Composable
private fun IssueCard(issue: PackIssue) {
    RecordCard {
        Text(issue.messagePl, fontWeight = FontWeight.Bold)
        issue.recordId?.let { Text(stringResource(R.string.import_issue_record, it)) }
        if (issue.path.isNotEmpty()) Text(stringResource(R.string.import_issue_path, issue.path))
    }
}

@Composable
private fun Preview(step: ImportStep.Preview, actions: ImportActions, onBack: () -> Unit, modifier: Modifier) {
    val comparison = step.pack.comparison
    val sections = remember(comparison) { differences(comparison) }
    StepList(R.string.import_preview, onBack, modifier) {
        item { PackCard(step, actions) }
        for ((status, records) in sections) {
            item(key = status) { SectionTitle("${stringResource(status.section)} · ${records.size}") }
            items(records, key = { "${it.type} ${it.record.key}" }, contentType = { it.type }) { DifferenceCard(it) }
        }
    }
}

private class Difference(val type: RecordType, val record: ComparedRecord<*>)

/** Conflicts first, because they need the most attention. Identical records are only counted. */
private fun differences(comparison: PackComparison): List<Pair<RecordStatus, List<Difference>>> {
    val all = RecordType.entries.flatMap { type -> comparison.records(type).map { Difference(type, it) } }
        .groupBy { it.record.status }
    return listOf(RecordStatus.CONFLICT, RecordStatus.CHANGED, RecordStatus.NEW)
        .mapNotNull { status -> all[status]?.let { status to it } }
}

@Composable
private fun PackCard(step: ImportStep.Preview, actions: ImportActions) {
    val comparison = step.pack.comparison
    InfoCard(comparison.titlePl) {
        Text(stringResource(R.string.import_source, comparison.source))
        Secondary(comparison.packId)
        if (step.isLibraryChanged) Notice(stringResource(R.string.import_library_changed))
        for (type in RecordType.entries) {
            if (comparison.records(type).isEmpty()) continue
            val counts = comparison.counts(type)
            Text(
                stringResource(
                    R.string.import_counts,
                    stringResource(type.plural), counts.added, counts.changed, counts.identical, counts.conflicting,
                ),
            )
        }
        Secondary(stringResource(R.string.import_only_preview))
        if (step.draft == null) {
            MainButton(stringResource(R.string.import_save), actions::save)
        } else {
            Notice(stringResource(R.string.import_saved, polishTime(step.draft.savedAt)))
            RejectButton(step.draft, actions)
        }
        if (step.failed) Notice(stringResource(R.string.import_store_failed), isError = true)
    }
}

@Composable
private fun RejectButton(draft: ImportDraft, actions: ImportActions) {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    SideButton(stringResource(R.string.import_reject), onClick = { isAsking = true })
    if (!isAsking) return
    AlertDialog(
        onDismissRequest = { isAsking = false },
        title = { Text(stringResource(R.string.import_reject_question)) },
        text = { Text(stringResource(R.string.import_reject_body, draft.titlePl)) },
        confirmButton = {
            TextButton(
                onClick = {
                    isAsking = false
                    actions.reject()
                },
            ) { Text(stringResource(R.string.import_reject_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = { isAsking = false }) { Text(stringResource(R.string.import_reject_dismiss)) }
        },
    )
}

@Composable
private fun DifferenceCard(difference: Difference) {
    val record = difference.record
    RecordCard {
        Secondary(stringResource(difference.type.singular))
        Text(record.key, fontWeight = FontWeight.Bold)
        for (conflict in record.conflicts) Text(conflictText(conflict), color = MaterialTheme.colorScheme.error)
        if (record.restores) Text(stringResource(R.string.import_restores))
        Fields(record)
        AffectedRecords(record.affected)
    }
}

@Composable
private fun Fields(record: ComparedRecord<*>) {
    val after = fieldsOf(checkNotNull(record.after))
    val before = record.before?.let { fieldsOf(it) }
    after.forEachIndexed { index, field ->
        val old = before?.get(index)?.value
        if (old == null || old == field.value) {
            Labelled(stringResource(field.label), field.value)
        } else {
            BeforeAndAfter(stringResource(field.label), old, field.value)
        }
    }
}

@Composable
private fun AffectedRecords(affected: Affected) {
    if (affected.exercises.isNotEmpty()) {
        Text(stringResource(R.string.import_affected_exercises), fontWeight = FontWeight.Bold)
    }
    for (exercise in affected.exercises) {
        val none = AnnotatedString(stringResource(R.string.import_no_sentence))
        BeforeAndAfter(
            label = exercise.id,
            before = if (exercise.before.isEmpty()) none else spanishLines(exercise.before),
            after = if (exercise.after.isEmpty()) none else spanishLines(exercise.after),
        )
    }
    if (affected.builds.isNotEmpty()) {
        Text(stringResource(R.string.import_affected_builds), fontWeight = FontWeight.Bold)
        for (build in affected.builds) Labelled(build.formId, spanishLines(listOf(build.answer)))
    }
}

@Composable
private fun BeforeAndAfter(label: String, before: AnnotatedString, after: AnnotatedString) {
    Labelled(stringResource(R.string.import_before, label), before)
    Labelled(stringResource(R.string.import_after, label), after)
}

/** The label and the value are one stop for a screen reader. */
@Composable
private fun Labelled(label: String, value: AnnotatedString) {
    Text(
        buildAnnotatedString {
            append("$label: ")
            if ('\n' in value.text) append("\n")
            append(value)
        },
    )
}

@Composable
private fun RecordCard(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun Secondary(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Notice(text: String, isError: Boolean = false) {
    Text(
        text = text,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}
