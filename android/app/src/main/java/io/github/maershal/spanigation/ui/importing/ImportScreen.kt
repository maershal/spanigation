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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.Role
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
import io.github.maershal.spanigation.domain.library.ConflictId
import io.github.maershal.spanigation.domain.library.Decision
import io.github.maershal.spanigation.domain.library.ImportDraft
import io.github.maershal.spanigation.domain.library.PackComparison
import io.github.maershal.spanigation.domain.library.RecordStatus
import io.github.maershal.spanigation.domain.library.RecordType
import io.github.maershal.spanigation.domain.library.Resolution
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
        is ImportStep.Approved -> StepList(R.string.import_approved_title, goBack, modifier) {
            item { ApprovedCard(step, actions) }
        }
    }
}

/** Like ScreenColumn, but lazy: a large pack has thousands of records. */
@Composable
private fun StepList(
    @StringRes title: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    val name = stringResource(title)
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 560.dp).fillMaxSize().semantics { paneTitle = name },
                state = listState,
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
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // The user has just tapped at the very end, while the reason and the new differences are at the start.
    LaunchedEffect(step.pack) { if (step.isInterrupted) listState.scrollToItem(0) }
    StepList(R.string.import_preview, onBack, modifier, listState) {
        item {
            PackCard(step, actions) {
                scope.launch { listState.scrollToItem(listState.layoutInfo.totalItemsCount - 1) }
            }
        }
        for ((status, records) in sections) {
            item(key = status) { SectionTitle("${stringResource(status.section)} · ${records.size}") }
            items(records, key = { "${it.type} ${it.record.key}" }, contentType = { it.type }) {
                DifferenceCard(it, step, actions)
            }
        }
        if (step.draft != null) item(key = "approval") { ApprovalCard(step, step.draft, actions) }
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
private fun PackCard(step: ImportStep.Preview, actions: ImportActions, onGoToApproval: () -> Unit) {
    val comparison = step.pack.comparison
    InfoCard(comparison.titlePl) {
        Text(stringResource(R.string.import_source, comparison.source))
        Secondary(comparison.packId)
        if (step.isInterrupted) {
            Notice(stringResource(R.string.import_interrupted), isError = true)
        } else if (step.isLibraryChanged) {
            Notice(stringResource(R.string.import_library_changed))
        }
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
            SideButton(stringResource(R.string.import_go_to_approval), onGoToApproval)
            RejectButton(step.draft, actions)
        }
        if (step.failed) Notice(stringResource(R.string.import_store_failed), isError = true)
    }
}

/** The last thing in the preview: the button that changes the library exists only when everything is settled. */
@Composable
private fun ApprovalCard(step: ImportStep.Preview, draft: ImportDraft, actions: ImportActions) {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    InfoCard(stringResource(R.string.approval_title)) {
        when (val resolution = step.resolution) {
            null -> Text(stringResource(R.string.approval_checking))
            is Resolution.Undecided -> Notice(stringResource(R.string.approval_undecided, resolution.conflicts))
            is Resolution.Inconsistent -> {
                Notice(stringResource(R.string.approval_inconsistent, resolution.totalIssues), isError = true)
                for (issue in resolution.issues.take(SHOWN_ISSUES)) {
                    val short = issue.shortened()
                    Text(listOfNotNull(short.recordId, short.messagePl).joinToString(": "))
                }
            }
            is Resolution.Ready -> {
                val plan = resolution.plan
                val changes = changesText(plan.added, plan.changed)
                Text(changes)
                if (plan.withdrawn > 0) Text(stringResource(R.string.approval_withdrawn, plan.withdrawn))
                Text(stringResource(R.string.approval_responsibility))
                MainButton(stringResource(R.string.approval_approve), onClick = { isAsking = true })
                if (isAsking) {
                    AlertDialog(
                        onDismissRequest = { isAsking = false },
                        title = { Text(stringResource(R.string.approval_question)) },
                        text = { Text("${draft.titlePl}\n$changes\n${stringResource(R.string.approval_history)}") },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    isAsking = false
                                    actions.approve()
                                },
                            ) { Text(stringResource(R.string.approval_confirm)) }
                        },
                        dismissButton = {
                            TextButton(onClick = { isAsking = false }) { Text(stringResource(R.string.approval_dismiss)) }
                        },
                    )
                }
            }
        }
        if (step.failed) Notice(stringResource(R.string.import_store_failed), isError = true)
    }
}

private const val SHOWN_ISSUES = 20

@Composable
private fun changesText(added: Int, changed: Int): String =
    if (added + changed == 0) {
        stringResource(R.string.approval_no_changes)
    } else {
        stringResource(R.string.approval_changes, added, changed)
    }

@Composable
private fun ApprovedCard(step: ImportStep.Approved, actions: ImportActions) {
    InfoCard(step.titlePl) {
        Notice(changesText(step.result.added, step.result.changed))
        Text(stringResource(R.string.approval_history))
        MainButton(stringResource(R.string.import_approved_done), actions::back)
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
private fun DifferenceCard(difference: Difference, step: ImportStep.Preview, actions: ImportActions) {
    val record = difference.record
    RecordCard {
        Secondary(stringResource(difference.type.singular))
        Text(record.key, fontWeight = FontWeight.Bold)
        for (conflict in record.conflicts) {
            Text(conflictText(conflict), color = MaterialTheme.colorScheme.error)
            if (step.draft == null) continue
            val id = ConflictId(difference.type, record.key, conflict)
            Decisions(id, isNew = record.before == null, step.decisions[id]) { actions.decide(id, it) }
        }
        if (record.restores) Text(stringResource(R.string.import_restores))
        record.beforeSource?.let { source ->
            Secondary(
                if (source.isManual) {
                    stringResource(R.string.import_before_manual)
                } else {
                    stringResource(R.string.import_before_source, source.titlePl, source.source)
                },
            )
        }
        Fields(record)
        AffectedRecords(record.affected)
    }
}

/** None is chosen at first, so that every conflict gets a decision and not a default. */
@Composable
private fun Decisions(id: ConflictId, isNew: Boolean, chosen: Decision?, onChoose: (Decision) -> Unit) {
    Column(Modifier.selectableGroup()) {
        for (decision in Decision.entries.filter { it in id.conflict.decisions }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .selectable(decision == chosen, role = Role.RadioButton) { onChoose(decision) },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = decision == chosen, onClick = null)
                Text(stringResource(decisionLabel(id.conflict, decision, isNew)))
            }
        }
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
