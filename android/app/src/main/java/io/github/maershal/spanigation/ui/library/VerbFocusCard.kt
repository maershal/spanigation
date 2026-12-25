package io.github.maershal.spanigation.ui.library

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.Mastery
import io.github.maershal.spanigation.domain.library.VerbEntry
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.PersonCells
import io.github.maershal.spanigation.ui.TenseTile
import io.github.maershal.spanigation.ui.polishDay
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.practice.spanishInPolish
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.LocalPalette

/** What the screen of a verb shows about learning it. [onPractise] is null where another round would get in the way. */
class VerbFocus(
    val state: VerbFocusState = VerbFocusState(),
    val onPractise: ((replaceOpen: Boolean) -> Unit)? = null,
    val onSettled: () -> Unit = {},
)

/** The start of a round with this verb alone, and the notices about it. */
@Composable
internal fun FocusStartRow(lemma: String, focus: VerbFocus) {
    val onPractise = focus.onPractise ?: return
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
        MainButton(spanishInPolish(R.string.focus_start, lemma), onClick = { onPractise(false) })
        val notice = when (val start = focus.state.start) {
            is FocusStart.NothingToAsk -> if (start.nextDueDay == null) {
                stringResource(R.string.focus_nothing)
            } else {
                stringResource(R.string.focus_all_done, polishDay(start.nextDueDay))
            }
            FocusStart.Failed -> stringResource(R.string.today_save_failed)
            else -> null
        }
        if (notice != null) {
            val hasFailed = focus.state.start == FocusStart.Failed
            Text(
                text = notice,
                color = if (hasFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
    if (focus.state.start == FocusStart.AsksToReplace) {
        AlertDialog(
            onDismissRequest = focus.onSettled,
            title = { Text(stringResource(R.string.focus_replace_question)) },
            text = { Text(stringResource(R.string.focus_replace_about)) },
            confirmButton = {
                TextButton(onClick = { onPractise(true) }) { Text(stringResource(R.string.focus_replace_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = focus.onSettled) { Text(stringResource(R.string.import_cancel)) }
            },
        )
    }
}

/** One row for a tense and one square for each of its forms, at the place of its person. */
@Composable
internal fun MasteryCard(entry: VerbEntry, tenses: List<VerbCategory>, mastery: Map<String, Mastery>) {
    InfoCard {
        Text(
            text = stringResource(R.string.mastery_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        for (tense in tenses) {
            val levels = entry.forms.filter { it.slot.category == tense }
                .associate { it.slot.person to (mastery[it.id] ?: Mastery.NEW) }
            if (levels.isNotEmpty()) TenseRow(tense, levels)
        }
        FlowRow(
            modifier = Modifier.clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (level in Mastery.entries) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Square(level)
                    Text(stringResource(level.label), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

private val Mastery.label: Int
    get() = when (this) {
        Mastery.NEW -> R.string.mastery_new
        Mastery.LEARNING -> R.string.mastery_learning
        Mastery.SURE -> R.string.mastery_sure
    }

@Composable
private fun TenseRow(tense: VerbCategory, levels: Map<Person, Mastery>) {
    fun count(level: Mastery) = levels.values.count { it == level }
    val counts = stringResource(R.string.mastery_counts, count(Mastery.SURE), count(Mastery.LEARNING), count(Mastery.NEW))
    val name = spanish(tense.nameEs)
    val sentence = Modifier.fillMaxWidth().clearAndSetSemantics {
        text = name
        contentDescription = counts
    }
    val squares = @Composable {
        val single = levels[Person.NONE]
        if (single != null) {
            Square(single)
        } else {
            PersonCells(gap = 4.dp) { person ->
                val level = levels[person]
                if (level != null) Square(level) else Spacer(Modifier.size(SQUARE))
            }
        }
    }
    if (LocalDensity.current.fontScale > STACKING_SCALE) {
        Column(sentence, Arrangement.spacedBy(4.dp)) {
            TenseTile(tense, 32.dp)
            Text(name, style = MaterialTheme.typography.bodyMedium)
            squares()
        }
    } else {
        Row(sentence, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            TenseTile(tense, 32.dp)
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            squares()
        }
    }
}

private val SQUARE = 16.dp

/** Empty, half full or full, so the colour is never the only difference. */
@Composable
private fun Square(level: Mastery) {
    val palette = LocalPalette.current
    val color = when (level) {
        Mastery.NEW -> palette.secondaryText
        Mastery.LEARNING -> palette.help
        Mastery.SURE -> palette.success
    }
    Canvas(Modifier.size(SQUARE)) {
        val corner = CornerRadius(4.dp.toPx())
        val line = 1.5.dp.toPx()
        val filledFrom = when (level) {
            Mastery.NEW -> size.height
            Mastery.LEARNING -> size.height / 2
            Mastery.SURE -> 0f
        }
        clipRect(top = filledFrom) { drawRoundRect(color, cornerRadius = corner) }
        inset(line / 2) { drawRoundRect(color, cornerRadius = corner, style = Stroke(line)) }
    }
}
