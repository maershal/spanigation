package io.github.maershal.spanigation.ui.undo

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.library.LibraryChange
import io.github.maershal.spanigation.domain.library.RecordType
import io.github.maershal.spanigation.domain.library.UndoBlocker
import io.github.maershal.spanigation.domain.library.UndoCounts
import io.github.maershal.spanigation.domain.library.UndoEffect
import io.github.maershal.spanigation.domain.library.UndoPreview
import io.github.maershal.spanigation.domain.library.UndoneRecord
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.importing.AffectedRecords
import io.github.maershal.spanigation.ui.importing.Fields
import io.github.maershal.spanigation.ui.importing.Notice
import io.github.maershal.spanigation.ui.importing.RecordCard
import io.github.maershal.spanigation.ui.importing.Secondary
import io.github.maershal.spanigation.ui.importing.SectionTitle
import io.github.maershal.spanigation.ui.importing.StepList
import io.github.maershal.spanigation.ui.importing.plural
import io.github.maershal.spanigation.ui.importing.singular
import io.github.maershal.spanigation.ui.polishTime

@Composable
fun UndoScreen(state: UndoState, actions: UndoActions, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val step = state.step
    BackHandler(enabled = step !is UndoStep.Choice, onBack = actions::back)
    when (step) {
        is UndoStep.Choice -> StepList(R.string.undo_title, onBack, modifier) {
            item { IntroCard(step.notice, state.changes) }
            val changes = (state.changes as? Changes.Ready)?.list.orEmpty()
            items(changes, key = { it.batchId }) { ChangeCard(it, isNewest = it == changes.first(), actions) }
        }
        UndoStep.Checking -> StepList(R.string.undo_checking, actions::back, modifier) {
            item { CircularProgressIndicator(Modifier.clearAndSetSemantics {}) }
            item { SideButton(stringResource(R.string.import_cancel), actions::back) }
        }
        is UndoStep.Preview -> Preview(step, actions, modifier)
        is UndoStep.Done -> StepList(R.string.undo_done, actions::back, modifier) {
            item {
                InfoCard(step.titlePl) {
                    Notice(totalText(step.counts))
                    Text(stringResource(R.string.undo_done_history))
                    MainButton(stringResource(R.string.import_approved_done), actions::back)
                }
            }
        }
    }
}

@Composable
private fun IntroCard(notice: UndoNotice?, changes: Changes) {
    RecordCard {
        Text(stringResource(R.string.undo_intro))
        Text(stringResource(R.string.undo_base))
        when (changes) {
            Changes.Loading -> Unit
            Changes.Failed -> Notice(stringResource(R.string.undo_list_failed), isError = true)
            is Changes.Ready -> if (changes.list.isEmpty()) Notice(stringResource(R.string.undo_nothing))
        }
        when (notice) {
            UndoNotice.FAILED -> Notice(stringResource(R.string.undo_failed), isError = true)
            UndoNotice.GONE -> Notice(stringResource(R.string.undo_gone), isError = true)
            null -> Unit
        }
    }
}

@Composable
private fun ChangeCard(change: LibraryChange, isNewest: Boolean, actions: UndoActions) {
    InfoCard(change.titlePl) {
        Secondary(madeText(change))
        Text(stringResource(if (isNewest) R.string.undo_newest else R.string.undo_older))
        SideButton(
            text = stringResource(R.string.undo_show),
            onClick = { actions.show(change.batchId) },
            name = AnnotatedString(stringResource(R.string.undo_show_named, change.titlePl)),
        )
    }
}

@Composable
private fun madeText(change: LibraryChange) =
    stringResource(if (change.isManual) R.string.undo_made_manually else R.string.undo_made, polishTime(change.madeAt))

@Composable
private fun Preview(step: UndoStep.Preview, actions: UndoActions, modifier: Modifier) {
    val preview = step.preview
    val sections = remember(preview) { preview.records.groupBy { it.effect }.toSortedMap() }
    val listState = rememberLazyListState()
    LaunchedEffect(preview) { if (step.isInterrupted) listState.scrollToItem(0) }
    StepList(R.string.undo_preview, actions::back, modifier, listState) {
        item { EffectsCard(step, actions) }
        for ((effect, records) in sections) {
            item(key = effect) { SectionTitle("${stringResource(effect.section)} · ${records.size}") }
            items(records, key = { "${it.type} ${it.key}" }, contentType = { it.type }) { UndoneCard(it) }
        }
    }
}

/** Everything needed to decide. The button exists only when undoing is safe. */
@Composable
private fun EffectsCard(step: UndoStep.Preview, actions: UndoActions) {
    val preview = step.preview
    InfoCard(preview.change.titlePl) {
        Secondary(madeText(preview.change))
        if (step.isInterrupted) Notice(stringResource(R.string.undo_interrupted), isError = true)
        for (type in RecordType.entries) {
            val effects = preview.records.filter { it.type == type }.map { it.effect }
            if (effects.isEmpty()) continue
            val counts = UndoCounts.of(effects)
            Text(
                stringResource(
                    R.string.undo_counts, stringResource(type.plural), counts.withdrawn, counts.restored, counts.changed,
                ),
            )
        }
        if (preview.isAllowed) {
            Text(stringResource(R.string.undo_learning))
            UndoButton(preview, actions)
        } else {
            Blockers(preview)
        }
        if (step.failed) Notice(stringResource(R.string.undo_store_failed), isError = true)
    }
}

@Composable
private fun UndoButton(preview: UndoPreview, actions: UndoActions) {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    MainButton(stringResource(R.string.undo_undo), onClick = { isAsking = true })
    if (!isAsking) return
    AlertDialog(
        onDismissRequest = { isAsking = false },
        title = { Text(stringResource(R.string.undo_question)) },
        text = {
            Text("${preview.change.titlePl}\n${totalText(preview.counts)}\n${stringResource(R.string.approval_history)}")
        },
        confirmButton = {
            TextButton(
                onClick = {
                    isAsking = false
                    actions.undo()
                },
            ) { Text(stringResource(R.string.undo_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = { isAsking = false }) { Text(stringResource(R.string.undo_dismiss)) }
        },
    )
}

@Composable
private fun Blockers(preview: UndoPreview) {
    Notice(stringResource(R.string.undo_blocked), isError = true)
    if (preview.undoFirst.isEmpty()) {
        Text(stringResource(R.string.undo_no_order))
    } else {
        val order = (preview.undoFirst + preview.change).mapIndexed { index, change -> "${index + 1}. ${change.titlePl}" }
        Text(stringResource(R.string.undo_order, order.joinToString("\n")))
    }
    for (blocker in preview.blockers.take(SHOWN_BLOCKERS)) {
        Text(blockerText(blocker), color = MaterialTheme.colorScheme.error)
        val source = blocker.source?.takeIf { it.batchId != preview.change.batchId } ?: continue
        Secondary(
            if (source.isManual) {
                stringResource(R.string.undo_blocker_manual)
            } else {
                stringResource(R.string.undo_blocker_source, source.titlePl)
            },
        )
    }
    if (preview.blockers.size > SHOWN_BLOCKERS) {
        Secondary(stringResource(R.string.undo_blockers_shown, SHOWN_BLOCKERS, preview.blockers.size))
    }
}

private const val SHOWN_BLOCKERS = 20

@Composable
private fun blockerText(blocker: UndoBlocker): String {
    val type = stringResource(blocker.type.singular)
    return when (blocker) {
        is UndoBlocker.ChangedLater -> stringResource(R.string.undo_changed_later, type, blocker.key)
        is UndoBlocker.StillNeeds -> stringResource(R.string.undo_still_needs, type, blocker.key, blocker.neededKey)
    }
}

@Composable
private fun totalText(counts: UndoCounts) =
    stringResource(R.string.undo_total, counts.withdrawn, counts.restored, counts.changed)

@Composable
private fun UndoneCard(record: UndoneRecord) {
    RecordCard {
        Secondary(stringResource(record.type.singular))
        Text(record.key, fontWeight = FontWeight.Bold)
        when (record.effect) {
            UndoEffect.WITHDRAWN -> Fields(before = null, after = record.now)
            UndoEffect.RESTORED -> Fields(before = null, after = record.after)
            UndoEffect.CHANGED -> Fields(record.now, record.after)
        }
        AffectedRecords(record.affected)
    }
}

@get:StringRes
private val UndoEffect.section: Int
    get() = when (this) {
        UndoEffect.WITHDRAWN -> R.string.undo_section_withdrawn
        UndoEffect.RESTORED -> R.string.undo_section_restored
        UndoEffect.CHANGED -> R.string.undo_section_changed
    }
