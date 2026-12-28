package io.github.maershal.spanigation.ui.crossword

import android.view.accessibility.AccessibilityManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.MAX_ANSWER_LENGTH
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.exercises.CROSSWORD_SIZE
import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.domain.exercises.CrosswordBoard
import io.github.maershal.spanigation.domain.exercises.CrosswordDirection
import io.github.maershal.spanigation.domain.exercises.CrosswordForm
import io.github.maershal.spanigation.domain.exercises.CrosswordGame
import io.github.maershal.spanigation.domain.exercises.CrosswordPlace
import io.github.maershal.spanigation.domain.exercises.PlacedForm
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.SpanishLocale
import io.github.maershal.spanigation.ui.TenseTile
import io.github.maershal.spanigation.ui.confusion.StartNotice
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.practice.AboveKeyboard
import io.github.maershal.spanigation.ui.practice.AccentBar
import io.github.maershal.spanigation.ui.practice.ChoiceButton
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.practice.SideBySide
import io.github.maershal.spanigation.ui.practice.WithoutSuggestions
import io.github.maershal.spanigation.ui.practice.insert
import io.github.maershal.spanigation.ui.practice.keepWithinLimit
import io.github.maershal.spanigation.ui.practice.toggleAccent
import io.github.maershal.spanigation.ui.pronounsLabel
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.sudoku.shortName
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.LocalDate
import kotlinx.coroutines.flow.drop

/** "Krzyżówka": forms that cross, each asked for by its infinitive, tense and person. */
@Composable
fun CrosswordScreen(
    state: CrosswordState,
    actions: CrosswordActions,
    onBack: () -> Unit,
    onImport: () -> Unit,
    onResumeRound: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val content = state.content
    // Another board starts at the top of the page.
    key(state.tab, (content as? CrosswordContent.Board)?.number) {
        ScreenColumn(modifier, spacing = 12.dp) {
            ScreenHeader(stringResource(R.string.crossword_title), R.string.quiz_back, onBack)
            SideBySide { itemModifier ->
                for (tab in CrosswordTab.entries) {
                    val name = if (tab == CrosswordTab.DAILY) R.string.crossword_daily else R.string.crossword_custom
                    ChoiceButton(AnnotatedString(stringResource(name)), tab == state.tab, { actions.openTab(tab) }, itemModifier)
                }
            }
            if (state.saveFailed) {
                InfoCard {
                    Problem(stringResource(R.string.today_save_failed))
                    SideButton(stringResource(R.string.practice_retry), actions::save)
                }
            }
            when (content) {
                CrosswordContent.Loading -> Unit
                CrosswordContent.Failed -> {
                    Problem(stringResource(R.string.crossword_failed))
                    SideButton(stringResource(R.string.practice_retry), actions::retry)
                }
                CrosswordContent.Unavailable -> InfoCard(title = stringResource(R.string.crossword_empty_title)) {
                    Text(stringResource(R.string.crossword_empty))
                    MainButton(stringResource(R.string.library_import), onImport)
                }
                is CrosswordContent.Board -> Board(content, actions)
            }
        }
    }
    StartNotice(state.start, onResumeRound, actions::settle)
}

/** Where the grid and the panel are, so that the keyboard can leave the active word in sight. */
private class Places {
    var grid: LayoutCoordinates? = null
    var panel: LayoutCoordinates? = null

    /** How far above the panel the word in [cells] begins, in pixels. */
    fun above(cells: List<CellPos>): Float {
        val from = grid?.takeIf { it.isAttached } ?: return 0f
        val to = panel?.takeIf { it.isAttached } ?: return 0f
        val top = from.size.height * cells.first().row / CROSSWORD_SIZE.toFloat()
        return -to.localPositionOf(from, Offset(0f, top)).y
    }
}

@Composable
private fun Board(board: CrosswordContent.Board, actions: CrosswordActions) {
    val clue = board.clues[board.selected]
    val field = key(board.selected) { rememberTextFieldState(clue.takeIf { it.canBeTyped }?.text.orEmpty()) }
    val places = remember { Places() }
    val gridView = remember { BringIntoViewRequester() }
    val panelView = remember { BringIntoViewRequester() }
    val resultFocus = remember { FocusRequester() }
    val fieldFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val accessibility = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    var putCount by remember { mutableIntStateOf(0) }
    val picksAtStart = remember { board.picks }

    val kind = stringResource(if (board.day == null) R.string.crossword_custom else R.string.crossword_daily)
    Quiet(stringResource(R.string.crossword_status, kind, board.filled, board.clues.size))
    CrosswordGrid(board, actions::tap, Modifier.bringIntoViewRequester(gridView).onGloballyPositioned { places.grid = it })
    board.result?.let { Result(it, resultFocus, actions) }
    Box(Modifier.bringIntoViewRequester(panelView)) {
        InfoCard {
            Box(Modifier.onGloballyPositioned { places.panel = it }) {
                key(board.selected) {
                    if (clue.canBeTyped) {
                        ClueField(clue, field, fieldFocus, above = { places.above(clue.cells) }) { isLast ->
                            actions.put(field.text.toString(), isLast).also { isTaken ->
                                if (isTaken) {
                                    // Closes the keyboard, so that the board is in sight again.
                                    focusManager.clearFocus()
                                    putCount++
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ClueHeader(clue)
                            Text(spanish(clue.text), style = MaterialTheme.typography.titleLarge)
                            Status(clue.status)
                        }
                    }
                }
            }
            if (clue.canBeTyped) {
                SideBySide { itemModifier ->
                    SideButton(stringResource(R.string.crossword_show_letter), actions::showLetter, itemModifier)
                    SideButton(stringResource(R.string.crossword_show_form), actions::showForm, itemModifier)
                }
            }
        }
    }
    InfoCard {
        for (direction in CrosswordDirection.entries) {
            Text(
                text = stringResource(if (direction == CrosswordDirection.ACROSS) R.string.crossword_across else R.string.crossword_down),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            board.clues.forEachIndexed { index, item ->
                if (item.name.direction != direction) return@forEachIndexed
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                ClueRow(item, isSelected = index == board.selected) { actions.select(index) }
            }
        }
    }
    board.check?.let { CheckResult(it) }
    if (board.result == null) {
        MainButton(
            text = stringResource(R.string.crossword_check),
            onClick = {
                focusManager.clearFocus()
                actions.check(field.text.toString())
            },
        )
    }
    if (board.day == null && board.result == null) NewBoard(hasEntries = board.filled > 0, actions::newBoard)

    // A hint may have changed the text that was put in.
    LaunchedEffect(clue.text) {
        if (clue.canBeTyped && clue.text.isNotEmpty() && clue.text != field.text.toString()) field.setTextAndPlaceCursorAtEnd(clue.text)
    }
    LaunchedEffect(board.picks) {
        if (board.picks == picksAtStart) return@LaunchedEffect
        withFrameNanos {}
        // A screen reader has to read the panel first. Everyone else can start typing at once.
        if (clue.canBeTyped && accessibility?.isTouchExplorationEnabled != true) fieldFocus.requestFocus()
        panelView.bringIntoView()
    }
    // The keyboard and the panel may cover the board that has just changed. Once it is finished, the result comes into view.
    LaunchedEffect(putCount) {
        if (putCount > 0 && board.result == null) {
            withFrameNanos {}
            gridView.bringIntoView()
        }
    }
    LaunchedEffect(board.result != null) { if (board.result != null) resultFocus.requestFocus() }
}

/** The clue of the active word. A screen reader hears it whenever another word becomes active, with the letters in the grid. */
@Composable
private fun ClueHeader(clue: Clue) {
    val isStacked = LocalDensity.current.fontScale > STACKING_SCALE
    val known = clue.known.entries.joinToString { (place, letter) -> "${place + 1}. $letter" }
    val knownLabel = if (known.isEmpty()) null else stringResource(R.string.crossword_known, known)
    val spoken = spokenClue(clue) + AnnotatedString(knownLabel?.let { ". $it" }.orEmpty())
    val texts = @Composable {
        Column {
            Text(spanish(clue.lemma) + AnnotatedString(" – ${clue.pl}"), style = MaterialTheme.typography.titleMedium)
            Text(spanish("${shortName(clue.tense)} · ${pronounsLabel(clue.pronouns)}"), style = MaterialTheme.typography.bodyMedium)
        }
    }
    val place = @Composable { Quiet("${name(clue.name)} · ${letters(clue.length)}") }
    Column(
        Modifier.fillMaxWidth().clearAndSetSemantics {
            text = spoken
            heading()
            liveRegion = LiveRegionMode.Polite
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TenseTile(clue.tense, if (isStacked) 32.dp else 48.dp)
            if (isStacked) {
                place()
            } else {
                Column {
                    place()
                    texts()
                }
            }
        }
        if (isStacked) texts()
    }
}

private enum class FieldProblem { BLANK, LENGTH, TOO_LONG }

/** [onPut] tells whether the text was taken. [above] is as in [AboveKeyboard]. */
@Composable
private fun ClueField(clue: Clue, field: TextFieldState, focus: FocusRequester, above: () -> Float, onPut: (isLast: Boolean) -> Boolean) {
    val view = remember { BringIntoViewRequester() }
    var problem by remember { mutableStateOf<FieldProblem?>(null) }
    var problemCount by remember { mutableIntStateOf(0) }
    val report = { found: FieldProblem ->
        problem = found
        problemCount++
    }
    val put = { isLast: Boolean ->
        if (field.text.isBlank()) report(FieldProblem.BLANK) else if (!onPut(isLast)) report(FieldProblem.LENGTH)
    }
    val limit = remember { InputTransformation { if (!keepWithinLimit()) report(FieldProblem.TOO_LONG) } }
    val message = when (problem) {
        null -> null
        FieldProblem.BLANK -> stringResource(R.string.domino_blank)
        FieldProblem.LENGTH -> stringResource(R.string.crossword_wrong_length, letters(clue.length))
        FieldProblem.TOO_LONG -> stringResource(R.string.practice_too_long, MAX_ANSWER_LENGTH)
    }
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.drop(1).collect { problem = null } }

    val input = @Composable { modifier: Modifier ->
        WithoutSuggestions {
            OutlinedTextField(
                state = field,
                modifier = modifier.focusRequester(focus).semantics { if (message != null) error(message) },
                textStyle = MaterialTheme.typography.titleMedium.copy(localeList = SpanishLocale),
                placeholder = { Text(stringResource(R.string.practice_field)) },
                isError = message != null,
                inputTransformation = limit,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                    hintLocales = SpanishLocale,
                ),
                onKeyboardAction = { put(true) },
                lineLimits = TextFieldLineLimits.SingleLine,
                shape = MaterialTheme.shapes.small,
            )
        }
    }
    val button = @Composable { modifier: Modifier ->
        Button(
            onClick = { put(false) },
            modifier = modifier.heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.buttonColors(LocalPalette.current.selection, LocalPalette.current.primary),
        ) { Text(stringResource(R.string.domino_put)) }
    }
    AboveKeyboard(problemCount, view, above) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val isStacked = LocalDensity.current.fontScale > STACKING_SCALE
            // With enlarged text the clue and the field are what has to stay above the keyboard.
            Column(Modifier.bringIntoViewRequester(view), Arrangement.spacedBy(8.dp)) {
                ClueHeader(clue)
                if (isStacked) {
                    input(Modifier.fillMaxWidth())
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        input(Modifier.weight(1f))
                        button(Modifier)
                    }
                }
            }
            if (message != null) Problem(message)
            // Once the text in the field is another one, what is wrong with the old one says nothing about it.
            if (field.text.toString() == clue.text) {
                if (clue.status != ClueStatus.TYPED) Status(clue.status)
                if (clue.conflicts.isNotEmpty()) {
                    val names = clue.conflicts.map { name(it) }.joinToString()
                    Problem(stringResource(R.string.crossword_conflict, names), R.drawable.ic_conflict)
                }
                if (clue.contradictsHint) Problem(stringResource(R.string.crossword_conflict_hint), R.drawable.ic_conflict)
            }
            if (isStacked) button(Modifier.fillMaxWidth())
            AccentBar(
                text = field.text.toString(),
                onToggleAccent = { if (!field.toggleAccent(it)) report(FieldProblem.TOO_LONG) },
                onInsert = { if (!field.insert(it)) report(FieldProblem.TOO_LONG) },
            )
        }
    }
}

@Composable
private fun ClueRow(clue: Clue, isSelected: Boolean, onSelect: () -> Unit) {
    val palette = LocalPalette.current
    val status = stringResource(clue.status.label)
    val spoken = buildAnnotatedString {
        append(spokenClue(clue))
        append(", $status")
        if (clue.text.isNotEmpty()) {
            append(": ")
            append(spanish(clue.text))
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(if (isSelected) palette.selection else Color.Transparent)
            .selectable(isSelected, role = Role.Button, onClick = onSelect)
            .semantics { text = spoken }
            .heightIn(min = 56.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .clearAndSetSemantics {}
                .clip(MaterialTheme.shapes.small)
                .background(if (isSelected) palette.primary else Color.Transparent)
                .widthIn(min = 32.dp)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "${clue.name.number}",
                color = if (isSelected) palette.onPrimary else palette.text,
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
            )
        }
        Column(Modifier.weight(1f).clearAndSetSemantics {}) {
            Text(spanish("${clue.lemma} · ${shortName(clue.tense)}"), style = MaterialTheme.typography.titleSmall)
            Quiet(spanish(pronounsLabel(clue.pronouns)) + AnnotatedString(" · ${letters(clue.length)}"))
            Status(clue.status)
        }
    }
}

/** Colour, icon and text together. An empty word needs none of them. */
@Composable
private fun Status(status: ClueStatus) {
    if (status == ClueStatus.EMPTY) return
    val palette = LocalPalette.current
    val color = when (status) {
        ClueStatus.EMPTY, ClueStatus.TYPED -> palette.secondaryText
        ClueStatus.RIGHT, ClueStatus.SHOWN -> palette.success
        ClueStatus.ACCENT -> palette.help
        ClueStatus.WRONG -> palette.error
    }
    Labelled(stringResource(status.label), status.icon, color)
}

@Composable
private fun Labelled(text: String, @DrawableRes icon: Int?, color: Color, modifier: Modifier = Modifier) {
    Row(modifier, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        icon?.let { Icon(painterResource(it), contentDescription = null, Modifier.size(18.dp), tint = color) }
        Text(text, color = color, style = MaterialTheme.typography.bodyMedium)
    }
}

@get:DrawableRes
private val ClueStatus.icon: Int?
    get() = when (this) {
        ClueStatus.EMPTY, ClueStatus.TYPED -> null
        ClueStatus.RIGHT, ClueStatus.SHOWN -> R.drawable.ic_check
        ClueStatus.ACCENT -> R.drawable.ic_change
        ClueStatus.WRONG -> R.drawable.ic_clear
    }

@get:StringRes
private val ClueStatus.label: Int
    get() = when (this) {
        ClueStatus.EMPTY -> R.string.crossword_state_empty
        ClueStatus.TYPED -> R.string.crossword_state_typed
        ClueStatus.RIGHT -> R.string.crossword_state_right
        ClueStatus.SHOWN -> R.string.crossword_state_shown
        ClueStatus.ACCENT -> R.string.crossword_state_accent
        ClueStatus.WRONG -> R.string.crossword_state_wrong
    }

@Composable
private fun CheckResult(check: CrosswordCheck) {
    val isEmpty = check.right + check.accents + check.wrong == 0
    // A new node for every check, so that a screen reader reads the same result again.
    key(check.number) {
        Text(
            text = if (isEmpty) stringResource(R.string.crossword_nothing_to_check) else stringResource(R.string.crossword_checked, check.right, check.accents, check.wrong),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun Result(result: CrosswordResult, focus: FocusRequester, actions: CrosswordActions) {
    InfoCard {
        Text(
            text = stringResource(R.string.crossword_finished),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.focusRequester(focus).focusable().semantics { heading() },
        )
        Text(stringResource(R.string.crossword_result_mistakes, result.mistakes))
        if (result.mistakes > 0) MainButton(stringResource(R.string.crossword_practise), actions::practise)
        SideButton(stringResource(R.string.crossword_new), actions::newBoard)
    }
}

/** Asks first when there is something to lose. */
@Composable
private fun NewBoard(hasEntries: Boolean, onNew: () -> Unit) {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    SideButton(stringResource(R.string.crossword_new), { if (hasEntries) isAsking = true else onNew() })
    if (isAsking) {
        AlertDialog(
            onDismissRequest = { isAsking = false },
            title = { Text(stringResource(R.string.crossword_new_title)) },
            text = { Text(stringResource(R.string.crossword_new_about)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        isAsking = false
                        onNew()
                    },
                ) { Text(stringResource(R.string.crossword_new_confirm)) }
            },
            dismissButton = { TextButton({ isAsking = false }) { Text(stringResource(R.string.crossword_new_cancel)) } },
        )
    }
}

@Composable
private fun Problem(text: String, @DrawableRes icon: Int? = null) =
    Labelled(text, icon, MaterialTheme.colorScheme.error, Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite })

@Composable
private fun Quiet(text: String) = Quiet(AnnotatedString(text))

@Composable
private fun Quiet(text: AnnotatedString) =
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun name(word: ClueName): String =
    stringResource(if (word.direction == CrosswordDirection.ACROSS) R.string.crossword_name_across else R.string.crossword_name_down, word.number)

@Composable
private fun letters(count: Int): String = stringResource(
    polishPlural(count, R.string.crossword_letters_one, R.string.crossword_letters_few, R.string.crossword_letters_many), count,
)

/** E.g. *6 poziomo, 9 liter, existir, Condicional simple, él / ella / usted*. */
@Composable
private fun spokenClue(clue: Clue): AnnotatedString = AnnotatedString("${name(clue.name)}, ${letters(clue.length)}, ") +
    spanish("${clue.lemma}, ${shortName(clue.tense)}, ${pronounsLabel(clue.pronouns)}")

private object NoActions : CrosswordActions {
    override fun openTab(tab: CrosswordTab) = Unit
    override fun select(word: Int) = Unit
    override fun tap(cell: CellPos) = Unit
    override fun put(text: String, isLast: Boolean) = true
    override fun check(pending: String) = Unit
    override fun showLetter() = Unit
    override fun showForm() = Unit
    override fun newBoard() = Unit
    override fun practise() = Unit
    override fun settle() = Unit
    override fun save() = Unit
    override fun retry() = Unit
}

private val PreviewBoard = run {
    fun placed(word: String, lemma: String, pl: String, tense: VerbCategory, person: Person, row: Int, column: Int, direction: CrosswordDirection) =
        PlacedForm(CrosswordForm(word, lemma, lemma, pl, 1, tense, person, word), CrosswordPlace(row, column, direction))
    val board = CrosswordBoard.of(
        listOf(
            placed("existiría", "existir", "istnieć", VerbCategory.CONDITIONAL, Person.THIRD_SINGULAR, 4, 0, CrosswordDirection.ACROSS),
            placed("pasaron", "pasar", "spędzać", VerbCategory.PRETERITE, Person.THIRD_PLURAL, 2, 3, CrosswordDirection.DOWN),
            placed("tenía", "tener", "mieć", VerbCategory.IMPERFECT, Person.FIRST_SINGULAR, 3, 0, CrosswordDirection.DOWN),
            placed("pagues", "pagar", "płacić", VerbCategory.SUBJUNCTIVE_PRESENT, Person.SECOND_SINGULAR, 2, 3, CrosswordDirection.ACROSS),
        ),
    )
    val words = board.entries.map { it.word }
    val game = CrosswordGame(board).put(words.indexOf("pagues"), "pagues").put(words.indexOf("tenía"), "tenia").check()
        .put(words.indexOf("pasaron"), "tasaron")
    boardOf(game, number = 1, day = LocalDate.of(2026, 12, 28), selected = words.indexOf("existiría"))
}

@Preview(locale = "pl", heightDp = 1300)
@Composable
private fun CrosswordScreenPreview() {
    SpanigationTheme(darkTheme = false) { CrosswordScreen(CrosswordState(content = PreviewBoard), NoActions, {}, {}, {}) }
}

@Preview(locale = "pl", widthDp = 320, heightDp = 2600, fontScale = 2f)
@Composable
private fun CrosswordScreenLargeTextPreview() {
    SpanigationTheme(darkTheme = true) { CrosswordScreen(CrosswordState(content = PreviewBoard), NoActions, {}, {}, {}) }
}
