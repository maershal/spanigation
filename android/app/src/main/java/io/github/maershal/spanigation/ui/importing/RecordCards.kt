package io.github.maershal.spanigation.ui.importing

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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.library.Affected

// What the preview of a pack and the preview of undoing one have in common.

/** Like ScreenColumn, but lazy: a large pack has thousands of records. */
@Composable
internal fun StepList(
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

/** Two versions of one record; a null [before] shows only the other one. */
@Composable
internal fun Fields(before: Any?, after: Any) {
    val old = before?.let { fieldsOf(it) }
    fieldsOf(after).forEachIndexed { index, field ->
        val oldValue = old?.get(index)?.value
        if (oldValue == null || oldValue == field.value) {
            Labelled(stringResource(field.label), field.value)
        } else {
            BeforeAndAfter(stringResource(field.label), oldValue, field.value)
        }
    }
}

@Composable
internal fun AffectedRecords(affected: Affected) {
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
internal fun RecordCard(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
}

@Composable
internal fun Secondary(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun Notice(text: String, isError: Boolean = false) {
    Text(
        text = text,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}
