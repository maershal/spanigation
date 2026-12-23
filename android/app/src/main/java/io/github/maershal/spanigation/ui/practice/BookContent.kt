package io.github.maershal.spanigation.ui.practice

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.BuildBlock
import io.github.maershal.spanigation.domain.content.CategoryNote
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.BookPage
import io.github.maershal.spanigation.domain.library.BookRow
import io.github.maershal.spanigation.domain.library.ExplainedAnswer
import io.github.maershal.spanigation.ui.BackButton
import io.github.maershal.spanigation.ui.FoldArrow
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.SpanishLocale
import io.github.maershal.spanigation.ui.categoryLabel
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.LocalPalette

/** The whole tense of one verb with any number of persons unfolded, and below it the note about the tense. */
@Composable
internal fun BookContent(
    book: PracticeStep.Book,
    state: PracticeState,
    actions: PracticeActions,
    onAllTenses: (verbId: String, tense: VerbCategory) -> Unit,
) {
    val close = { actions.closeBook(book.key) }
    val focus = remember { FocusRequester() }
    val tensesFocus = remember { FocusRequester() }
    var isLeftForTenses by rememberSaveable { mutableStateOf(false) }
    val listen: ((String) -> Unit)? = if (state.canListen) actions::listen else null

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(close, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.book_back_top)) }
        ListenButton(book.page.verb.lemma, book.page.verb.lemma, listen)
    }
    VerbHeading(book.page.verb, Modifier.focusRequester(focus).focusable())
    if (state.failed) FailureNotice(actions::retry)
    if (book.hasOtherTenses) {
        SideButton(
            text = stringResource(R.string.book_all_tenses),
            onClick = {
                isLeftForTenses = true
                onAllTenses(book.page.verb.id, book.page.category)
            },
            // Buttons normally take no focus on a touch screen.
            modifier = Modifier.focusRequester(tensesFocus).focusProperties { canFocus = true },
        )
    }

    InfoCard(stringResource(R.string.book_build_title)) {
        Text(spanish(categoryLabel(book.page.category)), fontWeight = FontWeight.Bold)
        BookRows(
            page = book.page,
            openForms = book.openForms,
            onToggle = { formId, isOpen -> actions.setUnfolded(book.key, formId, isOpen) },
            listen = listen,
            askedForm = book.questionForm,
        )
    }
    InfoCard(stringResource(R.string.book_note_title)) {
        val note = book.page.note
        if (note == null) Text(stringResource(R.string.book_no_note)) else Note(note, listen)
    }
    MainButton(stringResource(R.string.book_back), onClick = close)

    LaunchedEffect(Unit) {
        if (isLeftForTenses && book.hasOtherTenses) tensesFocus.requestFocus() else focus.requestFocus()
        isLeftForTenses = false
    }
}

/**
 * A row for every person of one tense below a line. The space inside a row belongs to it, so all of it can be tapped.
 * [askedForm] is marked as the one from the card.
 * With [namesTense] the listening buttons name the tense too, because the same form may serve two of them.
 */
@Composable
internal fun BookRows(
    page: BookPage,
    openForms: Set<String>,
    onToggle: (formId: String, isOpen: Boolean) -> Unit,
    listen: ((String) -> Unit)?,
    askedForm: String? = null,
    namesTense: Boolean = false,
) {
    Column {
        for (row in page.rows) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            val formId = row.slot.formId
            val isAsked = formId == askedForm
            when (row) {
                is BookRow.Form -> FormRow(
                    row = row,
                    isAsked = isAsked,
                    isOpen = formId in openForms,
                    onToggle = { isOpen -> onToggle(formId, isOpen) },
                    listen = listen,
                    namesTense = namesTense,
                )
                is BookRow.DoesNotExist ->
                    EmptyRow(row.slot, isAsked, stringResource(R.string.book_not_applicable, row.reasonPl))
                is BookRow.NoData -> EmptyRow(row.slot, isAsked, stringResource(R.string.book_no_data))
            }
        }
    }
}

@Composable
private fun FormRow(
    row: BookRow.Form,
    isAsked: Boolean,
    isOpen: Boolean,
    onToggle: (Boolean) -> Unit,
    listen: ((String) -> Unit)?,
    namesTense: Boolean,
) {
    val openState = stringResource(if (isOpen) R.string.unfolded else R.string.folded)
    val view = remember { BringIntoViewRequester() }
    val helpColor = LocalPalette.current.help
    Column(Modifier.bringIntoViewRequester(view)) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { onToggle(!isOpen) }
                .semantics { stateDescription = openState }
                .heightIn(min = 48.dp)
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.Center,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FoldArrow(isOpen)
                PersonLabel(row.slot, isAsked)
            }
            Text(
                text = buildAnnotatedString {
                    row.answers.forEachIndexed { index, answer ->
                        if (index > 0) append(" / ")
                        append(withChangesMarked(answer, helpColor))
                    }
                },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isAsked) FontWeight.Bold else FontWeight.Normal,
            )
        }
        if (isOpen) {
            Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (answer in row.answers) {
                    Explanation(answer, row.slot, showAnswer = row.answers.size > 1, listen, namesTense)
                }
            }
        }
    }
    // A book opened again with several persons unfolded starts at the person of the question.
    var wasOpen by remember { mutableStateOf(isOpen && !isAsked) }
    LaunchedEffect(isOpen) {
        val hasJustOpened = isOpen && !wasOpen
        wasOpen = isOpen
        if (hasJustOpened) {
            // The details are not laid out before the next frame.
            withFrameNanos {}
            view.bringIntoView()
        }
    }
}

/** There is nothing to unfold, so the row is not a button. */
@Composable
private fun EmptyRow(slot: FormSlot, isAsked: Boolean, text: String) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 8.dp)) {
        PersonLabel(slot, isAsked)
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PersonLabel(slot: FormSlot, isAsked: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (isAsked) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = stringResource(R.string.book_asked),
                modifier = Modifier.padding(end = 4.dp).size(16.dp),
            )
        }
        Text(
            text = personName(slot)?.let(::spanish) ?: AnnotatedString(stringResource(R.string.book_no_person)),
            fontWeight = if (isAsked) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

/** Null for a form without a person. */
private fun personName(slot: FormSlot): String? {
    val pronouns = slot.category.pronouns(slot.person)
    return when (pronouns.size) {
        0 -> null
        // Short for nosotros, nosotras and for vosotros, vosotras.
        2 -> "${pronouns.first()}/as"
        else -> pronouns.joinToString(" / ")
    }
}

/** Letters that replace others are bold as well, because colour alone must not carry information. */
private fun withChangesMarked(answer: ExplainedAnswer, color: Color): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(localeList = SpanishLocale)) {
        val blocks = answer.build?.blocks
        if (blocks == null) append(answer.answer)
        for (block in blocks.orEmpty()) {
            if (block is BuildBlock.Replace) {
                withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) { append(block.output) }
            } else {
                append(block.output)
            }
        }
    }
}

@Composable
private fun Explanation(
    answer: ExplainedAnswer,
    slot: FormSlot,
    showAnswer: Boolean,
    listen: ((String) -> Unit)?,
    namesTense: Boolean,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showAnswer) Text(spanish(answer.answer), fontWeight = FontWeight.Bold)
        val build = answer.build
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (build == null) {
                Text(
                    text = stringResource(R.string.book_no_build),
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                // A screen reader gets the rule instead: one sentence rather than a list of fragments.
                FlowRow(
                    // The weight leaves room for the button, however many blocks there are.
                    modifier = Modifier.weight(1f).clearAndSetSemantics {},
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (block in build.blocks) Block(block)
                }
            }
            // The form alone would not do: one form often serves several persons.
            val tense = slot.category.nameEs.takeIf { namesTense }
            ListenButton(answer.answer, listOfNotNull(answer.answer, personName(slot), tense).joinToString(), listen)
        }
        if (build != null) Text(build.rulePl)
    }
}

@Composable
private fun Block(block: BuildBlock) {
    val palette = LocalPalette.current
    val neutral = MaterialTheme.colorScheme.onSurface
    when (block) {
        is BuildBlock.Keep -> BlockChip(block.text.spacesShown(), R.string.block_keep, neutral, isMarked = false)
        is BuildBlock.Replace ->
            BlockChip("${block.from.spacesShown()} → ${block.to.spacesShown()}", R.string.block_replace, palette.help)
        is BuildBlock.Remove ->
            BlockChip(block.text.spacesShown(), R.string.block_remove, palette.error, decoration = TextDecoration.LineThrough)
        is BuildBlock.Add -> BlockChip("+ ${block.text.spacesShown()}", R.string.block_add, palette.success)
    }
}

@Composable
private fun BlockChip(
    text: String,
    caption: Int,
    color: Color,
    isMarked: Boolean = true,
    decoration: TextDecoration? = null,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background, shape)
            .then(if (isMarked) Modifier.border(1.dp, color, shape) else Modifier)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = text,
            color = color,
            fontWeight = if (isMarked) FontWeight.Bold else FontWeight.Normal,
            textDecoration = decoration,
        )
        Text(stringResource(caption), color = color, style = MaterialTheme.typography.bodyMedium)
    }
}

/** A space at the edge of a block, as in *habéis + vuelto*, would be invisible otherwise. */
private fun String.spacesShown() = replace(' ', '␣')

@Composable
internal fun Note(note: CategoryNote, listen: ((String) -> Unit)?) {
    val sections = listOf(
        R.string.note_meaning to note.meaningPl,
        R.string.note_cues to note.cuesPl,
        R.string.note_contrast to note.contrastPl,
        R.string.note_pitfall to note.pitfallPl,
    )
    for ((title, text) in sections) {
        NoteHeading(title)
        Text(text)
    }
    NoteHeading(R.string.note_examples)
    for (example in note.examples) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
        Row {
            Column(
                modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(spanish(example.es), fontWeight = FontWeight.Bold)
                Text(example.pl, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.note_why, example.whyPl))
            }
            ListenButton(example.es, example.es, listen)
        }
    }
}

/** Stands closer to its own text than to the section above, so that the sections do not run together. */
@Composable
private fun NoteHeading(title: Int) {
    Text(
        text = stringResource(title),
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
    )
}

/**
 * The top of the table of tenses: the way back, the verb with its meaning, and the button that reads it.
 * [modifier] belongs to the verb, which is one stop for a screen reader. Enlarged text gives it a line of its own.
 */
@Composable
internal fun VerbHeader(
    verb: Verb,
    @StringRes backLabel: Int,
    onBack: () -> Unit,
    listen: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val name = @Composable { place: Modifier ->
        Column(place.then(modifier).semantics(mergeDescendants = true) {}) {
            Text(spanish(verb.lemma), style = MaterialTheme.typography.headlineSmall)
            Text(verb.pl, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (LocalDensity.current.fontScale > STACKING_SCALE) {
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                BackButton(backLabel, onBack)
                ListenButton(verb.lemma, verb.lemma, listen)
            }
            name(Modifier.fillMaxWidth())
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton(backLabel, onBack)
            name(Modifier.weight(1f))
            ListenButton(verb.lemma, verb.lemma, listen)
        }
    }
}

/**
 * Absent when the phone has no suitable voice, which is when [listen] is null.
 * A screen reader hears [name] as well, because the book has many of these buttons.
 */
@Composable
internal fun ListenButton(text: String, name: String, listen: ((String) -> Unit)?) {
    if (listen == null) return
    val label = spanishInPolish(R.string.listen_to, name)
    // A text rather than a content description, which would lose the language of the Spanish words.
    IconButton(onClick = { listen(text) }, modifier = Modifier.size(48.dp).semantics { this.text = label }) {
        Icon(painterResource(R.drawable.ic_volume), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}
