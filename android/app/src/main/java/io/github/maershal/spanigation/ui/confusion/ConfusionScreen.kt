package io.github.maershal.spanigation.ui.confusion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.Confusion
import io.github.maershal.spanigation.domain.learning.ConfusionHistory
import io.github.maershal.spanigation.domain.learning.FormMistake
import io.github.maershal.spanigation.domain.learning.MistakenForm
import io.github.maershal.spanigation.domain.learning.ProgressPeriod
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.WithTenseTile
import io.github.maershal.spanigation.ui.grammar.GuideLinks
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.practice.Choices
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.practice.spanishInPolish
import io.github.maershal.spanigation.ui.progress.BarRow
import io.github.maershal.spanigation.ui.progress.Secondary
import io.github.maershal.spanigation.ui.pronounsLabel
import io.github.maershal.spanigation.ui.slotLabel
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

class ConfusionActions(
    val onPeriod: (ProgressPeriod) -> Unit = {},
    /** Starts a round with these forms. */
    val onPractise: (formIds: List<String>) -> Unit = {},
    /** Goes on with the round left open. */
    val onResume: () -> Unit = {},
    /** The notice about a round that has not started was read. */
    val onSettled: () -> Unit = {},
    val onBack: () -> Unit = {},
)

/** The longest list of one kind. Rarer confusions say little and would only make the screen longer. */
internal const val SHOWN = 10

/** A narrower screen lists the pairs of tenses, as with enlarged text, because the grid would hardly fit. */
private val GRID_SCREEN = 340.dp

/** "Macierz pomyłek": which tenses, persons and forms are typed instead of others. */
@Composable
fun ConfusionScreen(
    state: ConfusionState,
    actions: ConfusionActions,
    modifier: Modifier = Modifier,
    guides: GuideLinks = GuideLinks(),
) {
    BoxWithConstraints(modifier) {
        val hasGrid = maxWidth >= GRID_SCREEN && LocalDensity.current.fontScale <= STACKING_SCALE
        Content(state, actions, guides, hasGrid)
    }
    StartNotice(state.start, actions.onResume, actions.onSettled)
}

@Composable
private fun Content(state: ConfusionState, actions: ConfusionActions, guides: GuideLinks, hasGrid: Boolean) {
    ScreenColumn {
        ScreenHeader(stringResource(R.string.confusion_title), R.string.progress_back, actions.onBack)
        when (val content = state.content) {
            ConfusionContent.Loading -> Unit
            ConfusionContent.Failed -> Text(
                text = stringResource(R.string.today_read_failed),
                color = MaterialTheme.colorScheme.error,
            )
            ConfusionContent.Empty -> InfoCard(title = stringResource(R.string.confusion_none)) {
                Text(stringResource(R.string.confusion_none_about))
            }
            is ConfusionContent.Ready -> {
                Choices(ConfusionState.PERIODS, state.period, actions.onPeriod) {
                    stringResource(if (it == ProgressPeriod.ALL) R.string.confusion_all else R.string.confusion_month)
                }
                Confusions(content, actions, guides, hasGrid)
            }
        }
    }
}

@Composable
private fun Confusions(content: ConfusionContent.Ready, actions: ConfusionActions, guides: GuideLinks, hasGrid: Boolean) {
    val matrix = content.matrix
    if (matrix.isEmpty) {
        Text(stringResource(R.string.confusion_none_in_period))
        return
    }
    if (content.round.isNotEmpty()) {
        val size = content.round.size
        val cards = stringResource(polishPlural(size, R.string.cards_one, R.string.cards_few, R.string.cards_many), size)
        MainButton(stringResource(R.string.sniper_start, cards), onClick = { actions.onPractise(content.round) })
        Secondary(stringResource(R.string.sniper_about))
    } else if (matrix.forms.isNotEmpty()) {
        Secondary(stringResource(R.string.sniper_switched_off))
    }
    if (matrix.tenses.isNotEmpty()) {
        TenseConfusions(content, hasGrid, actions.onPractise, guides)
    }
    if (matrix.persons.isNotEmpty()) {
        PersonsCard(matrix.persons)
    }
    if (matrix.forms.isNotEmpty()) FormsCard(content, actions.onPractise)
    if (matrix.legacyForms.isNotEmpty()) LegacyCard(content)
}

@Composable
private fun PersonsCard(pairs: List<Confusion<Person>>) {
    @Composable
    fun name(person: Person) =
        if (person == Person.NONE) AnnotatedString(stringResource(R.string.confusion_no_person)) else spanish(pronounsLabel(person.pronouns))

    InfoCard(title = stringResource(R.string.set_persons)) {
        Secondary(stringResource(R.string.confusion_direction))
        val most = pairs.first().count
        for (pair in pairs.take(SHOWN)) {
            val expected = name(pair.expected)
            val typed = name(pair.typed)
            val label = buildAnnotatedString {
                append(expected)
                append(" → ")
                append(typed)
            }
            BarRow(label, stringResource(R.string.confusion_count, countText(pair.count)), hundredths(pair.count), hundredths(most))
        }
        SharedNotice(pairs)
    }
}

/** Says where parts of mistakes come from, if there are any. */
@Composable
internal fun SharedNotice(pairs: List<Confusion<*>>) {
    if (pairs.any { hundredths(it.count) % 100 != 0 }) Secondary(stringResource(R.string.confusion_shared))
}

internal fun hundredths(count: Double) = (count * 100).roundToInt()

/** A whole number, or one decimal place with a comma. */
internal fun countText(count: Double): String =
    String.format(Locale.forLanguageTag("pl-PL"), "%.1f", count).removeSuffix(",0")

@Composable
private fun FormsCard(content: ConfusionContent.Ready, onPractise: (List<String>) -> Unit) {
    InfoCard(title = stringResource(R.string.confusion_forms)) {
        content.matrix.forms.take(SHOWN).forEachIndexed { index, confusion ->
            if (index > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(4.dp)) {
                val expected = content.forms[confusion.expected.formId]
                Text(
                    text = spanish(expected?.lemma ?: confusion.expected.verbId),
                    style = MaterialTheme.typography.titleMedium,
                )
                WithTenseTile(confusion.expected.category, 28.dp) {
                    Text(spanishInPolish(R.string.confusion_expected, expected.text(), slotLabel(confusion.expected)))
                }
                val typed = confusion.typed
                val text = content.forms.commonText(typed)
                if (typed.size == 1) {
                    WithTenseTile(typed.single().category, 28.dp) {
                        Text(spanishInPolish(R.string.confusion_typed, text, slotLabel(typed.single())))
                    }
                } else {
                    Text(spanishInPolish(R.string.confusion_typed_many, text, typed.size.toString()))
                    for (slot in typed) WithTenseTile(slot.category, 28.dp) { Text(spanish(slotLabel(slot))) }
                }
                Text(stringResource(R.string.confusion_count, confusion.count.toString()), fontWeight = FontWeight.Bold)
            }
            content.pairOf(confusion)?.let { pair ->
                SideButton(stringResource(R.string.confusion_practise), onClick = { onPractise(pair) })
            }
        }
    }
}

internal fun MistakenForm?.text(): String = this?.answers.orEmpty().joinToString(" / ")

/** The spelling that all [slots] have in common. The answer itself is never stored. */
internal fun Map<String, MistakenForm>.commonText(slots: List<FormSlot>): String {
    val answers = slots.map { this[it.formId]?.answers.orEmpty() }
    // The library may have changed since the answer.
    val common = answers.reduce { all, next -> all.filter { it in next } }.ifEmpty { answers.flatten().distinct() }
    return common.joinToString(" / ")
}

@Composable
private fun LegacyCard(content: ConfusionContent.Ready) {
    InfoCard(title = stringResource(R.string.confusion_legacy)) {
        Secondary(stringResource(R.string.confusion_legacy_about, content.matrix.legacyWithoutTarget))
        val most = content.matrix.legacyForms.first().count
        for (form in content.matrix.legacyForms.take(SHOWN)) {
            val lemma = content.forms[form.slot.formId]?.lemma ?: form.slot.verbId
            BarRow(
                spanish("$lemma · ${slotLabel(form.slot)}"),
                stringResource(R.string.confusion_count, form.count.toString()), form.count, most,
            )
        }
    }
}

/** A dialog, because the button of a pair may be far below the top of the screen. */
@Composable
internal fun StartNotice(start: SniperStart, onResume: () -> Unit, onSettled: () -> Unit) {
    val message = when (start) {
        SniperStart.READY, SniperStart.OPENED -> return
        SniperStart.BLOCKED -> R.string.sniper_blocked_about
        SniperStart.NOTHING -> R.string.sniper_nothing
        SniperStart.FAILED -> R.string.today_save_failed
    }
    val isBlocked = start == SniperStart.BLOCKED
    AlertDialog(
        onDismissRequest = onSettled,
        title = { Text(stringResource(if (isBlocked) R.string.sniper_blocked else R.string.sniper_not_started)) },
        text = { Text(stringResource(message)) },
        confirmButton = {
            if (isBlocked) {
                TextButton(
                    onClick = {
                        onSettled()
                        onResume()
                    },
                ) { Text(stringResource(R.string.sniper_resume)) }
            } else {
                TextButton(onSettled) { Text(stringResource(R.string.sniper_close)) }
            }
        },
        dismissButton = if (isBlocked) {
            { TextButton(onSettled) { Text(stringResource(R.string.sniper_close)) } }
        } else {
            null
        },
    )
}

private val PreviewContent = run {
    fun slot(tense: VerbCategory, person: Person) = FormSlot("hablar", tense, person)
    val today = LocalDate.of(2026, 12, 24)
    val present = slot(VerbCategory.PRESENT, Person.FIRST_SINGULAR)
    val preterite = slot(VerbCategory.PRETERITE, Person.THIRD_SINGULAR)
    val we = listOf(slot(VerbCategory.PRESENT, Person.FIRST_PLURAL), slot(VerbCategory.PRETERITE, Person.FIRST_PLURAL))
    val used = slot(VerbCategory.IMPERFECT, Person.FIRST_PLURAL)
    val answers = mapOf(present to "hablo", preterite to "habló", we[0] to "hablamos", we[1] to "hablamos", used to "hablábamos")
    ConfusionContent.of(
        ConfusionHistory(
            today,
            listOf(
                FormMistake(preterite, listOf(present), today), FormMistake(preterite, listOf(present), today),
                FormMistake(used, we, today), FormMistake(present, null, today),
            ),
            answers.entries.associate { (slot, text) ->
                slot.formId to MistakenForm(slot, "hablar", listOf(text), isActive = true, isSwitchedOn = true)
            },
        ),
        ProgressPeriod.MONTH,
    )
}

@Preview(locale = "pl", heightDp = 1800)
@Composable
private fun ConfusionScreenPreview() {
    SpanigationTheme(darkTheme = false) { ConfusionScreen(ConfusionState(PreviewContent), ConfusionActions()) }
}

@Preview(locale = "pl", widthDp = 320, heightDp = 3600, fontScale = 2f)
@Composable
private fun ConfusionScreenDarkLargeTextPreview() {
    SpanigationTheme(darkTheme = true) { ConfusionScreen(ConfusionState(PreviewContent), ConfusionActions()) }
}
