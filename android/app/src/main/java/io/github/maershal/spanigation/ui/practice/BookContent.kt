package io.github.maershal.spanigation.ui.practice

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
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
import io.github.maershal.spanigation.domain.content.ExampleRegister
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.BookPage
import io.github.maershal.spanigation.domain.library.BookRow
import io.github.maershal.spanigation.domain.library.ChangeKind
import io.github.maershal.spanigation.domain.library.ExplainedAnswer
import io.github.maershal.spanigation.domain.library.FormChange
import io.github.maershal.spanigation.domain.library.PracticeExclusions
import io.github.maershal.spanigation.domain.library.ShownExample
import io.github.maershal.spanigation.domain.library.VerbMarks
import io.github.maershal.spanigation.domain.library.isSeparateWord
import io.github.maershal.spanigation.ui.BackButton
import io.github.maershal.spanigation.ui.FoldArrow
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.SpanishLocale
import io.github.maershal.spanigation.ui.categoryLabel
import io.github.maershal.spanigation.ui.fitInOneRow
import io.github.maershal.spanigation.ui.grammar.GuideLinks
import io.github.maershal.spanigation.ui.grammar.RelatedGuides
import io.github.maershal.spanigation.ui.pronounsLabel
import io.github.maershal.spanigation.ui.slotLabel
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.tenses.Formation
import io.github.maershal.spanigation.ui.theme.LocalPalette

/**
 * The whole tense of one verb with any number of persons unfolded, and below it the note about the tense.
 * [marks] are null until they have been read; their switches and the star appear with them.
 */
@Composable
internal fun BookContent(
    book: PracticeStep.Book,
    marks: VerbMarks?,
    canListen: Boolean,
    failed: Boolean,
    actions: BookActions,
    onAllTenses: (verbId: String, tense: VerbCategory) -> Unit,
    guides: GuideLinks,
) {
    val close = { actions.closeBook(book.key) }
    val focus = remember { FocusRequester() }
    val tensesFocus = remember { FocusRequester() }
    var isLeftForTenses by rememberSaveable { mutableStateOf(false) }
    val listen: ((String) -> Unit)? = if (canListen) actions::listen else null

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        BackButton(R.string.book_back, close)
        Row {
            val verb = book.page.verb
            if (marks != null) FavoriteButton(verb.id in marks.favorites) { actions.setFavorite(verb.id, it) }
            ListenButton(verb.lemma, verb.lemma, listen)
        }
    }
    VerbHeading(book.page.verb, Modifier.focusRequester(focus).focusable())
    if (failed) FailureNotice(actions::retry)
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
            exclusions = marks?.exclusions,
            onPractice = actions::setFormInPractice,
        )
    }
    InfoCard(stringResource(R.string.book_note_title)) {
        Formation(book.page.category, listen)
        val note = book.page.note
        if (note == null) Text(stringResource(R.string.book_no_note)) else Note(note, listen)
        RelatedGuides(guides.links.of(book.page.verb.id, book.page.category), guides.onOpen)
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
 * Unfolded forms have a switch of practice, unless [exclusions] are null because nobody knows them yet.
 */
@Composable
internal fun BookRows(
    page: BookPage,
    openForms: Set<String>,
    onToggle: (formId: String, isOpen: Boolean) -> Unit,
    listen: ((String) -> Unit)?,
    askedForm: String? = null,
    namesTense: Boolean = false,
    exclusions: PracticeExclusions? = null,
    onPractice: (formId: String, isIn: Boolean) -> Unit = { _, _ -> },
) {
    val reasons = page.rows.map { (it as? BookRow.DoesNotExist)?.reasonPl }.distinct()
    val reason = reasons.singleOrNull()
    if (reason != null && page.rows.size > 1) {
        // The whole tense is left out for one reason, which need not be repeated for every person.
        Text(stringResource(R.string.book_not_applicable, reason), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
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
                    exclusions = exclusions,
                    onPractice = { isIn -> onPractice(formId, isIn) },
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
    exclusions: PracticeExclusions?,
    onPractice: (Boolean) -> Unit,
) {
    val openState = stringResource(if (isOpen) R.string.unfolded else R.string.folded)
    val view = remember { BringIntoViewRequester() }
    val helpColor = LocalPalette.current.help
    Column(Modifier.bringIntoViewRequester(view)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FlowRow(
                modifier = Modifier
                    .weight(1f)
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
            // Unfolded, every answer has a button of its own below.
            if (!isOpen) ListenButton(row.spoken(isOpen = false).single(), spokenName(row, namesTense), listen)
        }
        if (isOpen) {
            Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val isOnlyAnswer = row.answers.size == 1
                val switch: (@Composable () -> Unit)? = exclusions?.let {
                    { FormSwitch(row, isOn = row.slot.formId !in it.formIds, namesTense, onPractice) }
                }
                for (answer in row.answers) {
                    // Next to the only answer the switch takes no height of its own.
                    Explanation(answer, row.slot, showAnswer = !isOnlyAnswer, listen, namesTense, switch.takeIf { isOnlyAnswer })
                }
                if (!isOnlyAnswer) switch?.invoke()
                if (exclusions != null && row.slot.verbId in exclusions.verbIds) {
                    Text(
                        text = stringResource(R.string.switch_form_of_verb_off),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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

/** Shows the stored switch of this form alone, whatever its verb says. A screen reader hears which form it is about. */
@Composable
private fun FormSwitch(row: BookRow.Form, isOn: Boolean, namesTense: Boolean, onChange: (Boolean) -> Unit) {
    val name = spanishInPolish(R.string.switch_form_named, spokenName(row, namesTense))
    Row(
        modifier = Modifier.toggleable(isOn, role = Role.Switch, onValueChange = onChange).heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.switch_form),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.clearAndSetSemantics { text = name },
        )
        Switch(isOn, onCheckedChange = null)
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

/** The answers alone would not do: one form often serves several persons. */
private fun spokenName(row: BookRow.Form, namesTense: Boolean): String {
    val tense = row.slot.category.nameEs.takeIf { namesTense }
    return listOfNotNull(row.answers.joinToString("/") { it.answer }, personName(row.slot), tense).joinToString()
}

/** Null for a form without a person. */
private fun personName(slot: FormSlot): String? =
    slot.category.pronouns(slot.person).takeIf { it.isNotEmpty() }?.let(::pronounsLabel)

/** Letters that depart from the pattern are bold as well, because colour alone must not carry information. */
private fun withChangesMarked(answer: ExplainedAnswer, color: Color): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(localeList = SpanishLocale)) {
        val change = answer.change
        if (change == null) append(answer.answer)
        change?.parts?.forEachIndexed { index, part ->
            if (index in change.changed) {
                withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) { append(part.output) }
            } else {
                append(part.output)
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
    switch: (@Composable () -> Unit)?,
) {
    val change = answer.change
    // Tight, so that a whole tense with one person unfolded still fits on the screen.
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (showAnswer) Text(spanish(answer.answer), fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The weight leaves room for the button, however large the text is.
            FlowRow(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (change == null) {
                    Text(stringResource(R.string.book_no_build), color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    ChangeBadge(change.kind)
                }
                switch?.invoke()
            }
            // The form alone would not do: one form often serves several persons.
            val tense = slot.category.nameEs.takeIf { namesTense }
            ListenButton(answer.answer, listOfNotNull(answer.answer, personName(slot), tense).joinToString(), listen)
        }
        if (change != null) Equation(change)
        answer.build?.let { Text(it.rulePl) }
        if (answer.similar.isNotEmpty()) {
            Text(
                text = spanishInPolish(R.string.book_similar, answer.similar.take(MAX_SIMILAR).joinToString()),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private const val MAX_SIMILAR = 4

@Composable
internal fun ChangeBadge(kind: ChangeKind) {
    val palette = LocalPalette.current
    val (label, icon, color) = when (kind) {
        ChangeKind.REGULAR -> Triple(R.string.change_regular, R.drawable.ic_check, palette.success)
        ChangeKind.ACCENT -> Triple(R.string.change_accent, R.drawable.ic_change, palette.help)
        ChangeKind.SPELLING -> Triple(R.string.change_spelling, R.drawable.ic_change, palette.help)
        ChangeKind.STEM -> Triple(R.string.change_stem, R.drawable.ic_change, palette.help)
        ChangeKind.IRREGULAR -> Triple(R.string.change_irregular, R.drawable.ic_irregular, palette.error)
    }
    Row(
        modifier = Modifier
            .border(1.dp, color, RoundedCornerShape(12.dp))
            .padding(start = 8.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.padding(end = 6.dp).size(18.dp), tint = color)
        Text(stringResource(label), color = color, style = MaterialTheme.typography.labelLarge)
    }
}

/** What kind of verb it is. Says nothing about a verb whose regularity the library does not know. */
@Composable
internal fun VerbBadges(verb: Verb) {
    val palette = LocalPalette.current
    val regularity = when (verb.regularity) {
        Regularity.REGULAR -> Triple(R.string.badge_regular, R.drawable.ic_check, palette.success)
        Regularity.IRREGULAR -> Triple(R.string.badge_irregular, R.drawable.ic_irregular, palette.error)
        null -> null
    }
    val pronominal = Triple(R.string.badge_pronominal, null, MaterialTheme.colorScheme.onSurfaceVariant)
        .takeIf { verb.pronominal == true }
    val badges = listOfNotNull(regularity, pronominal)
    if (badges.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for ((label, icon, color) in badges) {
            Row(
                modifier = Modifier.border(1.dp, color, RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) {
                    Icon(painterResource(icon), contentDescription = null, Modifier.padding(end = 4.dp).size(12.dp), tint = color)
                }
                Text(stringResource(label), color = color, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/**
 * The way from the infinitive to the form as a sum: *ten + g − er + o*. A dot joins what was in the infinitive
 * already, so a plus always means added letters. A screen reader gets [description], or nothing when the rule follows as
 * one sentence, but never a list of fragments.
 */
@Composable
internal fun Equation(change: FormChange, description: AnnotatedString? = null) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background, RoundedCornerShape(12.dp))
            .clearAndSetSemantics { if (description != null) text = description }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        change.parts.forEachIndexed { index, part ->
            val previous = change.parts.getOrNull(index - 1)
            // The arrow may come from a taller font, which would push its part down.
            Term(part, previous, isChanged = index in change.changed, Modifier.alignByBaseline())
        }
    }
}

/** One part together with the sign before it, so that a line never ends with a sign. */
@Composable
private fun Term(part: BuildBlock, previous: BuildBlock?, isChanged: Boolean, modifier: Modifier) {
    val palette = LocalPalette.current
    val neutral = MaterialTheme.colorScheme.onSurface
    val color = when {
        part is BuildBlock.Remove -> palette.error
        part is BuildBlock.Replace || isChanged -> palette.help
        part is BuildBlock.Add -> palette.success
        else -> neutral
    }
    val sign = when {
        previous == null -> null
        part is BuildBlock.Remove -> "−"
        part is BuildBlock.Add || previous.isSeparateWord -> "+"
        else -> "·"
    }
    Text(
        text = buildAnnotatedString {
            val signColor = if (part is BuildBlock.Keep || part is BuildBlock.Replace) neutral else color
            if (sign != null) withStyle(SpanStyle(color = signColor)) { append("$sign ") }
            withStyle(
                SpanStyle(
                    color = color,
                    fontWeight = if (part is BuildBlock.Keep) FontWeight.Normal else FontWeight.Bold,
                    textDecoration = if (part is BuildBlock.Remove) TextDecoration.LineThrough else null,
                ),
            ) {
                append(
                    when (part) {
                        is BuildBlock.Keep -> part.text
                        is BuildBlock.Remove -> part.text
                        is BuildBlock.Add -> part.text.trim()
                        is BuildBlock.Replace -> "${part.from} → ${part.to}"
                    },
                )
            }
        },
        modifier = modifier,
        style = MaterialTheme.typography.titleLarge,
    )
}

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
        Example(example.es, example.pl, example.whyPl, listen) { Text(spanish(example.es), fontWeight = FontWeight.Bold) }
    }
}

/** One sentence below a line. [title] shows [es] in its own way. A screen reader stops once at the texts. */
@Composable
internal fun Example(es: String, pl: String, whyPl: String, listen: ((String) -> Unit)?, title: @Composable () -> Unit) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    Row {
        Column(
            modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            title()
            Text(pl, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.note_why, whyPl))
        }
        ListenButton(es, es, listen)
    }
}

/**
 * One sentence with its form marked. A [isBrief] one leaves out the name of the form, which stands above it already, and
 * the comment. A screen reader stops once at the texts.
 */
@Composable
internal fun ExampleSentence(example: ShownExample, listen: ((String) -> Unit)?, isBrief: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(
            modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val quiet = MaterialTheme.colorScheme.onSurfaceVariant
            if (!isBrief) {
                val register = example.register?.label?.let { stringResource(it) }
                Text(
                    text = buildAnnotatedString {
                        append(spanish(slotLabel(example.slot)))
                        if (register != null) append(" · $register")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = quiet,
                )
            }
            Text(markedSentence(example.es, example.marked))
            Text(example.pl, style = MaterialTheme.typography.bodyMedium, color = quiet)
            if (!isBrief) {
                example.whyPl?.let { Text(stringResource(R.string.note_why, it), style = MaterialTheme.typography.bodyMedium) }
            }
        }
        ListenButton(example.es, example.es, listen)
    }
}

/** Marked by the weight as well, because colour alone would not be enough. */
@Composable
internal fun markedSentence(es: String, marked: IntRange?): AnnotatedString {
    val style = SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    return buildAnnotatedString {
        append(spanish(es))
        if (marked != null) addStyle(style, marked.first, marked.last + 1)
    }
}

/** An ordinary sentence needs no label. */
@get:StringRes
private val ExampleRegister.label: Int?
    get() = when (this) {
        ExampleRegister.NEUTRAL -> null
        ExampleRegister.COLLOQUIAL -> R.string.register_colloquial
        ExampleRegister.FORMAL -> R.string.register_formal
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
 * The top of the table of tenses: the way back, the verb with its meaning, the button that reads it and the star.
 * [modifier] belongs to the verb, which is one stop for a screen reader. It gets a line of its own when the text is
 * enlarged or when the infinitive would break next to the buttons.
 */
@Composable
internal fun VerbHeader(
    verb: Verb,
    @StringRes backLabel: Int,
    onBack: () -> Unit,
    listen: ((String) -> Unit)?,
    isFavorite: Boolean,
    onFavorite: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = @Composable { place: Modifier ->
        Column(place.then(modifier).semantics(mergeDescendants = true) {}) {
            Text(spanish(verb.lemma), style = MaterialTheme.typography.headlineSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(verb.pl, color = MaterialTheme.colorScheme.onSurfaceVariant)
                VerbBadges(verb)
            }
        }
    }
    val buttons = @Composable {
        ListenButton(verb.lemma, verb.lemma, listen)
        FavoriteButton(isFavorite, onFavorite)
    }
    BoxWithConstraints {
        val besideButtons = maxWidth - 48.dp * if (listen == null) 2 else 3
        val fits = fitInOneRow(listOf(verb.lemma), MaterialTheme.typography.headlineSmall, besideButtons, 0.dp, 0.dp)
        if (LocalDensity.current.fontScale > STACKING_SCALE || !fits) {
            Column {
                Row(Modifier.fillMaxWidth()) {
                    BackButton(backLabel, onBack)
                    Spacer(Modifier.weight(1f))
                    buttons()
                }
                name(Modifier.fillMaxWidth())
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BackButton(backLabel, onBack)
                name(Modifier.weight(1f))
                buttons()
            }
        }
    }
}

/** The star of a verb. Its fill shows the state, and a screen reader hears what a tap would do. */
@Composable
internal fun FavoriteButton(isFavorite: Boolean, onChange: (Boolean) -> Unit) {
    val label = stringResource(if (isFavorite) R.string.favorite_remove else R.string.favorite_add)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .toggleable(isFavorite, role = Role.Checkbox, onValueChange = onChange),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(if (isFavorite) R.drawable.ic_star_filled else R.drawable.ic_star),
            contentDescription = label,
            tint = MaterialTheme.colorScheme.primary,
        )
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
