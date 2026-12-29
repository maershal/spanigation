package io.github.maershal.spanigation.ui.cheatsheet

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.formation
import io.github.maershal.spanigation.domain.grammar.GrammarBlock
import io.github.maershal.spanigation.domain.grammar.GrammarGuide
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.ui.WithTenseTile
import io.github.maershal.spanigation.ui.categoryLabel
import io.github.maershal.spanigation.ui.grammar.CalloutBox
import io.github.maershal.spanigation.ui.grammar.DraftLabel
import io.github.maershal.spanigation.ui.grammar.PictureBlock
import io.github.maershal.spanigation.ui.grammar.TableBlock
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.tenses.Cues
import io.github.maershal.spanigation.ui.tenses.ExampleForm
import io.github.maershal.spanigation.ui.tenses.Formation
import io.github.maershal.spanigation.ui.tenses.TenseRow
import io.github.maershal.spanigation.ui.tenses.mixed

/** Guides that the cheat sheet can show. Empty until they have been read; the tenses need nothing. */
val LocalCheatSheetGuides = staticCompositionLocalOf<List<GrammarGuide>> { emptyList() }

/**
 * What the cheat sheet opens at. A topic must never tell more than the question itself: where it would, e.g. where the
 * tense is hidden, the sheet opens at one of the two lists instead.
 */
sealed interface CheatTopic {
    data class Tense(val category: VerbCategory) : CheatTopic

    data class Guide(val id: String) : CheatTopic

    /** All topics, tenses first. */
    data object Tenses : CheatTopic

    /** All topics, guides first. */
    data object Guides : CheatTopic
}

/** For the header of an exercise. Rounds that pass a step or a test must not have it. */
@Composable
internal fun CheatSheetButton(onClick: () -> Unit) {
    IconButton(onClick, Modifier.size(48.dp)) {
        Icon(painterResource(R.drawable.ic_cheat_sheet), stringResource(R.string.cheat_sheet_open))
    }
}

/** The button together with its sheet, for exercises that store no grades, so looking there changes nothing. */
@Composable
internal fun CheatSheetButton(topic: CheatTopic) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    CheatSheetButton { isOpen = true }
    if (isOpen) CheatSheet(topic, countsAsHelp = false, onClose = { isOpen = false })
}

/** Rules in short, above the exercise, which stays as it was. With [countsAsHelp] it says what looking here has cost. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CheatSheet(topic: CheatTopic, countsAsHelp: Boolean, onClose: () -> Unit) {
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        CheatSheetContent(topic, countsAsHelp, onClose)
    }
}

@Composable
private fun CheatSheetContent(topic: CheatTopic, countsAsHelp: Boolean, onClose: () -> Unit) {
    val guides = LocalCheatSheetGuides.current
    var tenseCode by rememberSaveable { mutableStateOf((topic as? CheatTopic.Tense)?.category?.code) }
    var guideId by rememberSaveable { mutableStateOf((topic as? CheatTopic.Guide)?.id) }
    val tense = tenseCode?.let(VerbCategory::fromCode)
    val guide = guides.find { it.id == guideId }
    // Another topic starts at the top.
    key(tense, guide?.id) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.cheat_sheet),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                TextButton(onClose, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.sniper_close)) }
            }
            if (countsAsHelp) {
                Text(
                    text = stringResource(R.string.cheat_sheet_is_help),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            when {
                tense != null -> TensePage(tense)
                guide != null -> GuidePage(guide)
                topic == CheatTopic.Guides -> {
                    GuideList(guides) { guideId = it }
                    TenseList { tenseCode = it.code }
                }
                else -> {
                    TenseList { tenseCode = it.code }
                    GuideList(guides) { guideId = it }
                }
            }
            if (tense != null || guide != null) {
                TextButton(
                    onClick = {
                        tenseCode = null
                        guideId = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.cheat_sheet_all)) }
            }
        }
    }
}

@Composable
private fun Heading(text: String) =
    Text(text, Modifier.padding(top = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)

@Composable
private fun TenseList(onOpen: (VerbCategory) -> Unit) {
    Heading(stringResource(R.string.guide_hub_found_tenses))
    Column {
        val (advanced, basic) = VerbCategory.entries.partition { it.isAdvanced }
        for (tense in basic + advanced) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            TenseRow(tense) { onOpen(tense) }
        }
    }
}

@Composable
private fun GuideList(guides: List<GrammarGuide>, onOpen: (guideId: String) -> Unit) {
    if (guides.isEmpty()) return
    Heading(stringResource(R.string.guide_hub_found_guides))
    Column {
        for (guide in guides) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onOpen(guide.id) }
                    .heightIn(min = 56.dp)
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(guide.titlePl, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TensePage(tense: VerbCategory) {
    WithTenseTile(tense, 36.dp) {
        Text(spanish(categoryLabel(tense)), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
    }
    // Silent: the exercise below decides what may be read aloud.
    Formation(tense, listen = null)
    val formation = tense.formation
    if (formation.groups.isNotEmpty()) {
        Heading(stringResource(R.string.guide_irregular))
        for (group in formation.groups) {
            Column {
                Text(mixed(group.titlePl))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    for (example in group.examples) ExampleForm(example, onOpen = null)
                }
            }
        }
    }
    Heading(stringResource(R.string.guide_cues))
    Cues(formation.cues)
}

/** Only what can be taken in at a glance: drawings, tables and warnings. The rest of the guide is for reading. */
@Composable
private fun GuidePage(guide: GrammarGuide) {
    Heading(guide.titlePl)
    if (guide.trust != ContentTrust.APPROVED) DraftLabel()
    for (section in guide.sections) {
        val blocks = section.blocks.filter { it.isShort }
        if (blocks.isEmpty()) continue
        Text(
            text = section.titlePl,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 8.dp).semantics { heading() },
        )
        for (block in blocks) {
            when (block) {
                is GrammarBlock.ComparisonTable -> TableBlock(block)
                is GrammarBlock.Callout -> CalloutBox(block)
                is GrammarBlock.Picture -> PictureBlock(block)
                else -> Unit
            }
        }
    }
}

private val GrammarBlock.isShort: Boolean
    get() = this is GrammarBlock.ComparisonTable || this is GrammarBlock.Callout || this is GrammarBlock.Picture
