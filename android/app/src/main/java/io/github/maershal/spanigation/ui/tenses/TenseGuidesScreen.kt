package io.github.maershal.spanigation.ui.tenses

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.FormExample
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.formation
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.SpanishLocale
import io.github.maershal.spanigation.ui.WithTenseTile
import io.github.maershal.spanigation.ui.categoryLabel
import io.github.maershal.spanigation.ui.grammar.GuideLinks
import io.github.maershal.spanigation.ui.grammar.RelatedGuides
import io.github.maershal.spanigation.ui.moodLabel
import io.github.maershal.spanigation.ui.practice.Note
import io.github.maershal.spanigation.ui.practice.spanishInPolish
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.SpanigationTheme

/**
 * Every tense with one sentence, the rare ones last, or all of them on a map. Needs nothing from the library.
 * [activeCategories] are the tenses chosen for practice; empty when the set does not choose any.
 */
@Composable
fun TenseGuidesScreen(
    onOpen: (VerbCategory) -> Unit,
    onBack: () -> Unit,
    activeCategories: Set<VerbCategory> = emptySet(),
    startsWithMap: Boolean = false,
    @StringRes backLabel: Int = R.string.guide_hub_back,
) {
    var showsMap by rememberSaveable { mutableStateOf(startsWithMap) }
    ScreenColumn {
        val title = if (showsMap) R.string.map_title else R.string.guides_title
        ScreenHeader(stringResource(title), backLabel, onBack) {
            IconButton({ showsMap = !showsMap }, Modifier.size(48.dp)) {
                Icon(
                    painter = painterResource(if (showsMap) R.drawable.ic_list else R.drawable.ic_grid),
                    contentDescription = stringResource(if (showsMap) R.string.map_show_list else R.string.map_show),
                )
            }
        }
        if (showsMap) {
            TenseMap(activeCategories, onOpen)
        } else {
            val (advanced, basic) = VerbCategory.entries.partition { it.isAdvanced }
            for ((mood, tenses) in basic.groupBy { it.group.moodLabel }) Tenses(mood, tenses, onOpen)
            Tenses(R.string.tenses_advanced, advanced, onOpen)
        }
    }
}

@Composable
private fun Tenses(@StringRes title: Int, tenses: List<VerbCategory>, onOpen: (VerbCategory) -> Unit) {
    InfoCard(stringResource(title)) {
        Column {
            for (tense in tenses) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                TenseRow(tense) { onOpen(tense) }
            }
        }
    }
}

/** The sign, the name and one sentence of a tense, leading to its guide. */
@Composable
internal fun TenseRow(tense: VerbCategory, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpen)
            .heightIn(min = 56.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WithTenseTile(tense, 36.dp, Modifier.weight(1f)) {
            Column {
                // At 200% on a small phone "Pluscuamperfecto" alone is wider than the line.
                Text(spanish(tense.nameEs), fontWeight = FontWeight.Bold, style = LocalTextStyle.current.copy(hyphens = Hyphens.Auto))
                Text(
                    text = anchorText(tense.formation.anchor),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The guide to one tense. What is not in the library yet is named as such, and the rest does not need it. */
@Composable
fun TenseGuideScreen(
    state: TenseGuideState,
    actions: TenseGuideActions,
    onOpenVerb: (verbId: String, tense: VerbCategory) -> Unit,
    onBack: () -> Unit,
    @StringRes backLabel: Int = R.string.guides_back,
    guides: GuideLinks = GuideLinks(),
) {
    val tense = state.tense
    val formation = tense.formation
    val listen: ((String) -> Unit)? = if (state.canListen) actions::listen else null
    val ready = state.content as? GuideContent.Ready
    ScreenColumn {
        ScreenHeader(stringResource(R.string.book_note_title), backLabel, onBack)
        InfoCard {
            WithTenseTile(tense, 36.dp) {
                Text(
                    text = spanish(categoryLabel(tense)),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Formation(tense, listen)
        }
        if (formation.groups.isNotEmpty()) {
            InfoCard(stringResource(R.string.guide_irregular)) {
                for (group in formation.groups) {
                    Text(mixed(group.titlePl), Modifier.padding(top = 8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (example in group.examples) {
                            val isKnown = example.verbId in ready?.verbIds.orEmpty()
                            ExampleForm(example, onOpen = { onOpenVerb(example.verbId, tense) }.takeIf { isKnown })
                        }
                    }
                }
            }
        }
        InfoCard(stringResource(R.string.guide_cues)) { Cues(formation.cues) }
        when (val content = state.content) {
            GuideContent.Loading -> Unit
            GuideContent.Failed -> {
                Text(
                    text = stringResource(R.string.guide_failed),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                SideButton(stringResource(R.string.practice_retry), actions::retry)
            }
            is GuideContent.Ready -> InfoCard(stringResource(R.string.guide_note)) {
                content.missing?.let { Text(stringResource(it)) }
                content.note?.let { Note(it, listen) }
            }
        }
        val related = guides.links.of(tense)
        if (related.isNotEmpty()) InfoCard { RelatedGuides(related, guides.onOpen) }
    }
}

private val GuideContent.Ready.missing: Int?
    get() = when {
        note == null && !hasForms -> R.string.guide_nothing_imported
        note == null -> R.string.guide_no_note
        !hasForms -> R.string.guide_no_forms
        else -> null
    }

/** The infinitive and its form. A button only when the verb can be opened, see [onOpen]. */
@Composable
internal fun ExampleForm(example: FormExample, onOpen: (() -> Unit)?) {
    val label = buildAnnotatedString {
        append(spanish("${example.lemma} "))
        append("→ ")
        append(AnnotatedString(example.answer, SpanStyle(fontWeight = FontWeight.Bold, localeList = SpanishLocale)))
    }
    // The arrow would be read out by its name.
    if (onOpen == null) {
        val name = spanish("${example.lemma}, ${example.answer}")
        Text(label, Modifier.padding(vertical = 4.dp).clearAndSetSemantics { text = name })
        return
    }
    val name = spanishInPolish(R.string.guide_open_verb, example.lemma, example.answer)
    OutlinedButton(
        onClick = onOpen,
        modifier = Modifier.heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) { Text(label, Modifier.clearAndSetSemantics { text = name }) }
}

private object NoActions : TenseGuideActions {
    override fun listen(text: String) = Unit
    override fun retry() = Unit
}

@Preview(locale = "pl", heightDp = 1800)
@Composable
private fun TenseGuidesPreview() {
    SpanigationTheme(darkTheme = true) { TenseGuidesScreen(onOpen = {}, onBack = {}) }
}

@Preview(locale = "pl", heightDp = 1800)
@Composable
private fun TenseGuidePreview() {
    val content = GuideContent.Ready(note = null, hasForms = false, verbIds = setOf("tener", "hacer"))
    SpanigationTheme(darkTheme = false) {
        TenseGuideScreen(TenseGuideState(VerbCategory.SUBJUNCTIVE_PRESENT, content, canListen = true), NoActions, { _, _ -> }, {})
    }
}

@Preview(locale = "pl", widthDp = 320, heightDp = 2400, fontScale = 2f)
@Composable
private fun TenseGuideLargeTextPreview() {
    val content = GuideContent.Ready(note = null, hasForms = false, verbIds = emptySet())
    SpanigationTheme(darkTheme = true) {
        TenseGuideScreen(TenseGuideState(VerbCategory.SUBJUNCTIVE_IMPERFECT, content), NoActions, { _, _ -> }, {})
    }
}
