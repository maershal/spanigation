package io.github.maershal.spanigation.ui.sudoku

import androidx.annotation.StringRes
import android.view.accessibility.AccessibilityManager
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.MAX_ANSWER_LENGTH
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.domain.exercises.SUDOKU_SIZES
import io.github.maershal.spanigation.domain.exercises.SUDOKU_TENSES
import io.github.maershal.spanigation.domain.exercises.SudokuDifficulty
import io.github.maershal.spanigation.domain.exercises.SudokuMode
import io.github.maershal.spanigation.domain.exercises.SudokuOptions
import io.github.maershal.spanigation.ui.FoldedCard
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.SpanishLocale
import io.github.maershal.spanigation.ui.cheatsheet.CheatSheetButton
import io.github.maershal.spanigation.ui.cheatsheet.CheatTopic
import io.github.maershal.spanigation.ui.confusion.StartNotice
import io.github.maershal.spanigation.ui.polishDay
import io.github.maershal.spanigation.ui.practice.AboveKeyboard
import io.github.maershal.spanigation.ui.practice.AccentBar
import io.github.maershal.spanigation.ui.practice.ChoiceButton
import io.github.maershal.spanigation.ui.practice.Choices
import io.github.maershal.spanigation.ui.practice.Equation
import io.github.maershal.spanigation.ui.practice.ListenButton
import io.github.maershal.spanigation.ui.practice.QuietButton
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.practice.Section
import io.github.maershal.spanigation.ui.practice.SideBySide
import io.github.maershal.spanigation.ui.practice.WithoutSuggestions
import io.github.maershal.spanigation.ui.practice.insert
import io.github.maershal.spanigation.ui.practice.keepWithinLimit
import io.github.maershal.spanigation.ui.practice.toggleAccent
import io.github.maershal.spanigation.ui.pronounsLabel
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.LocalDate
import kotlinx.coroutines.flow.drop

/** "Sudoku czasowników": forms are given, and who and what they belong to has to be worked out. */
@Composable
fun VerbSudokuScreen(
    state: VerbSudokuState,
    actions: VerbSudokuActions,
    onBack: () -> Unit,
    onImport: () -> Unit,
    onResumeRound: () -> Unit,
    modifier: Modifier = Modifier,
    @StringRes backLabel: Int = R.string.quiz_back,
) {
    val content = state.content
    // Another board starts at the top of the page.
    key(state.tab, (content as? SudokuContent.Board)?.number) {
        ScreenColumn(modifier, spacing = 12.dp) {
            ScreenHeader(stringResource(R.string.sudoku_title), backLabel, onBack) {
                if (content is SudokuContent.Board) CheatSheetButton(CheatTopic.Tenses)
            }
            SideBySide { itemModifier ->
                for (tab in SudokuTab.entries) {
                    val name = if (tab == SudokuTab.DAILY) R.string.sudoku_daily else R.string.sudoku_custom
                    ChoiceButton(AnnotatedString(stringResource(name)), tab == state.tab, { actions.openTab(tab) }, itemModifier)
                }
            }
            if (state.saveFailed) SaveFailed(actions::save)
            when (content) {
                SudokuContent.Loading -> Unit
                SudokuContent.Failed -> {
                    Text(
                        text = stringResource(R.string.sudoku_failed),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    SideButton(stringResource(R.string.practice_retry), actions::retry)
                }
                SudokuContent.Unavailable -> InfoCard(title = stringResource(R.string.sudoku_empty_title)) {
                    Text(stringResource(R.string.sudoku_empty))
                    MainButton(stringResource(R.string.library_import), onImport)
                }
                is SudokuContent.Setup -> Setup(content, actions)
                is SudokuContent.Board -> Board(content, state.seconds, actions)
            }
        }
    }
    val explanation = (content as? SudokuContent.Board)?.explanation
    if (explanation != null) ExplanationSheet(explanation, actions::listen.takeIf { state.canListen }, actions::closeExplanation)
    StartNotice(state.start, onResumeRound, actions::settle)
}

@Composable
private fun SaveFailed(onRetry: () -> Unit) {
    InfoCard {
        Text(
            text = stringResource(R.string.today_save_failed),
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        SideButton(stringResource(R.string.practice_retry), onRetry)
    }
}

@Composable
private fun Setup(setup: SudokuContent.Setup, actions: VerbSudokuActions) {
    val options = setup.options
    InfoCard {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Section(R.string.sudoku_mode) {
                Choices(SudokuMode.entries, options.mode, { actions.choose(options.copy(mode = it)) }) { stringResource(it.label) }
                Quiet(stringResource(options.mode.rule))
            }
            if (options.mode == SudokuMode.SINGLE_TENSE && setup.tenses.isNotEmpty()) {
                Section(R.string.sudoku_tense) {
                    Choices(setup.tenses, options.tense, { actions.choose(options.copy(tense = it)) }) { shortName(checkNotNull(it)) }
                }
            }
            Section(R.string.sudoku_size) {
                Choices(SUDOKU_SIZES, options.columns, { actions.choose(options.copy(columns = it)) }) { stringResource(R.string.sudoku_size_of, it) }
            }
            Section(R.string.sudoku_difficulty) {
                Choices(SudokuDifficulty.entries, options.difficulty, { actions.choose(options.copy(difficulty = it)) }) {
                    stringResource(it.label)
                }
            }
            Section(R.string.sudoku_pool) {
                Choices(listOf(true, false), options.topOnly, { actions.choose(options.copy(topOnly = it)) }) {
                    stringResource(if (it) R.string.sudoku_pool_top else R.string.sudoku_pool_all)
                }
            }
        }
    }
    if (setup.isTooSmall) {
        Text(
            text = stringResource(R.string.sudoku_too_small),
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    MainButton(stringResource(R.string.sudoku_create), actions::create)
    if (setup.canReturn) SideButton(stringResource(R.string.sudoku_return), actions::returnToBoard)
}

@Composable
private fun Board(board: SudokuContent.Board, seconds: Int, actions: VerbSudokuActions) {
    val selected = board.selected
    val cell = selected?.let { board.cells[it.row][it.column] }
    // A corrected cell gets a new field, which begins with the text in it.
    val field = key(selected) { rememberTextFieldState(cell?.takeIf { it.canBeTyped }?.text.orEmpty()) }
    val gridView = remember { BringIntoViewRequester() }
    val resultFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var putCount by remember { mutableIntStateOf(0) }

    StatusLine(board, seconds)
    VerbSudokuGrid(board, actions, Modifier.bringIntoViewRequester(gridView))
    board.result?.let { Result(it, seconds, resultFocus, actions) }
    if (selected != null && cell != null) {
        key(selected) {
            CellPanel(board, selected, cell, field, actions) {
                putCount++
                actions.put(field.text.toString(), isLast = it)
            }
        }
    } else if (board.result == null) {
        Quiet(stringResource(R.string.sudoku_tap))
    }
    board.check?.let { CheckResult(it) }
    if (board.result == null) {
        MainButton(
            text = stringResource(R.string.sudoku_check),
            onClick = {
                focusManager.clearFocus()
                putCount++
                actions.check(field.text.toString())
            },
        )
    }
    FoldedCard(stringResource(R.string.sudoku_rules)) {
        Text(stringResource(R.string.sudoku_rules_rows))
        Text(stringResource(board.mode.rule))
        Text(stringResource(R.string.sudoku_rules_tenses))
        Text(spanish(SUDOKU_TENSES.map { shortName(it) }.joinToString()))
        Text(stringResource(R.string.sudoku_rules_hints))
        Text(stringResource(R.string.sudoku_rules_cheat_sheet))
    }
    if (board.day == null) SideButton(stringResource(R.string.sudoku_change), actions::changeOptions)

    // The keyboard and the panel may cover the board that has just changed.
    LaunchedEffect(putCount) {
        if (putCount > 0) {
            withFrameNanos {}
            gridView.bringIntoView()
        }
    }
    LaunchedEffect(board.result != null) { if (board.result != null) resultFocus.requestFocus() }
}

/** Says nothing about hidden verbs and tenses, only what kind of a board it is. */
@Composable
private fun StatusLine(board: SudokuContent.Board, seconds: Int) {
    val kind = if (board.day == null) stringResource(R.string.sudoku_custom) else stringResource(R.string.sudoku_daily_of, polishDay(board.day))
    val size = stringResource(R.string.sudoku_size_of, board.columns.size)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Quiet(
            listOf(kind, size, stringResource(board.difficulty.label), stringResource(board.mode.label)).joinToString(" · "),
            Modifier.padding(end = 12.dp),
        )
        val time = clock(seconds)
        val spoken = stringResource(R.string.sudoku_time, time)
        Row(
            modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = spoken },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_timer), contentDescription = null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(time, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** What can be done with the chosen cell. */
@Composable
private fun CellPanel(
    board: SudokuContent.Board,
    position: CellPos,
    cell: CellState,
    field: TextFieldState,
    actions: VerbSudokuActions,
    onPut: (isLast: Boolean) -> Unit,
) {
    val row = board.rows[position.row]
    val column = board.columns[position.column]
    InfoCard {
        Text(
            text = cellName(position, row, column),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
        )
        if (!cell.canBeTyped) {
            Text(spanish(cell.text), style = MaterialTheme.typography.titleLarge)
        } else {
            SideBySide { itemModifier ->
                if (row == null || column == null) SideButton(stringResource(R.string.sudoku_show_label), actions::showLabel, itemModifier)
                SideButton(stringResource(R.string.sudoku_show_form), actions::showForm, itemModifier)
            }
            CellField(field, onPut)
        }
        if (cell.canBeExplained) {
            QuietButton(if (cell.isKnown) R.string.sudoku_explain else R.string.sudoku_explain_for_time, actions::explain)
        }
    }
}

private enum class FieldProblem { BLANK, TOO_LONG }

@Composable
private fun CellField(field: TextFieldState, onPut: (isLast: Boolean) -> Unit) {
    val view = remember { BringIntoViewRequester() }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val accessibility = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    var problem by remember { mutableStateOf<FieldProblem?>(null) }
    var problemCount by remember { mutableIntStateOf(0) }
    val report = { found: FieldProblem ->
        problem = found
        problemCount++
    }
    val put = { isLast: Boolean ->
        if (field.text.isBlank()) {
            report(FieldProblem.BLANK)
        } else {
            // Closes the keyboard, so that the board is in sight again.
            focusManager.clearFocus()
            onPut(isLast)
        }
    }
    val limit = remember { InputTransformation { if (!keepWithinLimit()) report(FieldProblem.TOO_LONG) } }
    val message = when (problem) {
        null -> null
        FieldProblem.BLANK -> stringResource(R.string.domino_blank)
        FieldProblem.TOO_LONG -> stringResource(R.string.practice_too_long, MAX_ANSWER_LENGTH)
    }
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.drop(1).collect { problem = null } }
    // A screen reader has to read the panel first. Everyone else can start typing at once.
    LaunchedEffect(Unit) { if (accessibility?.isTouchExplorationEnabled != true) focus.requestFocus() }

    val input = @Composable { modifier: Modifier ->
        WithoutSuggestions {
            OutlinedTextField(
                state = field,
                modifier = modifier.bringIntoViewRequester(view).focusRequester(focus).semantics { if (message != null) error(message) },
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
    AboveKeyboard(problemCount, view) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (LocalDensity.current.fontScale > STACKING_SCALE) {
                input(Modifier.fillMaxWidth())
                button(Modifier.fillMaxWidth())
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    input(Modifier.weight(1f))
                    button(Modifier)
                }
            }
            if (message != null) {
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            AccentBar(
                text = field.text.toString(),
                onToggleAccent = { if (!field.toggleAccent(it)) report(FieldProblem.TOO_LONG) },
                onInsert = { if (!field.insert(it)) report(FieldProblem.TOO_LONG) },
            )
        }
    }
}

@Composable
private fun CheckResult(check: SudokuCheck) {
    val isEmpty = check.right + check.accents + check.wrong == 0
    // A new node for every check, so that a screen reader reads the same result again.
    key(check.number) {
        Text(
            text = if (isEmpty) stringResource(R.string.sudoku_nothing_to_check) else stringResource(R.string.sudoku_checked, check.right, check.accents, check.wrong),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun Result(result: SudokuResult, seconds: Int, focus: FocusRequester, actions: VerbSudokuActions) {
    InfoCard {
        Text(
            text = stringResource(R.string.sudoku_finished),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.focusRequester(focus).focusable().semantics { heading() },
        )
        Text(stringResource(R.string.sudoku_result_time, clock(seconds)), fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.sudoku_result_hints, result.hints))
        Text(stringResource(R.string.sudoku_result_mistakes, result.mistakes))
        if (result.mistakes > 0) {
            val label = if (result.practice < result.mistakes) {
                stringResource(R.string.sudoku_practise_part, result.practice, result.mistakes)
            } else {
                stringResource(R.string.sudoku_practise)
            }
            MainButton(label, actions::practise)
        }
        SideButton(stringResource(R.string.sudoku_new), actions::newBoard)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExplanationSheet(explanation: SudokuExplanation, listen: ((String) -> Unit)?, onClose: () -> Unit) {
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            for (answer in explanation.answers) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(spanish(answer.answer), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
                    ListenButton(answer.answer, answer.answer, listen)
                }
                val build = answer.build
                val change = answer.change
                when {
                    explanation.step == ExplanationStep.LOADING -> Unit
                    explanation.step == ExplanationStep.FAILED ->
                        Text(stringResource(R.string.sudoku_explain_failed), color = MaterialTheme.colorScheme.error)
                    build != null && change != null -> {
                        Equation(change)
                        Text(build.rulePl)
                    }
                    else -> Quiet(stringResource(R.string.book_no_build))
                }
            }
            TextButton(onClose, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.sniper_close)) }
        }
    }
}

@Composable
private fun Quiet(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

private fun clock(seconds: Int): String = "%02d:%02d".format(java.util.Locale.ROOT, seconds / 60, seconds % 60)

private val SudokuMode.label: Int
    get() = when (this) {
        SudokuMode.SINGLE_VERB -> R.string.sudoku_mode_verb
        SudokuMode.SINGLE_TENSE -> R.string.sudoku_mode_tense
        SudokuMode.MIXED -> R.string.sudoku_mode_mixed
    }

/** What the player may rely on. The solver counts solutions under the same rule. */
private val SudokuMode.rule: Int
    get() = when (this) {
        SudokuMode.SINGLE_VERB -> R.string.sudoku_mode_verb_about
        SudokuMode.SINGLE_TENSE -> R.string.sudoku_mode_tense_about
        SudokuMode.MIXED -> R.string.sudoku_mode_mixed_about
    }

private val SudokuDifficulty.label: Int
    get() = when (this) {
        SudokuDifficulty.EASY -> R.string.sudoku_easy
        SudokuDifficulty.MEDIUM -> R.string.sudoku_medium
        SudokuDifficulty.HARD -> R.string.sudoku_hard
    }

private object NoActions : VerbSudokuActions {
    override fun openTab(tab: SudokuTab) = Unit
    override fun choose(options: SudokuOptions) = Unit
    override fun create() = Unit
    override fun changeOptions() = Unit
    override fun returnToBoard() = Unit
    override fun select(cell: CellPos) = Unit
    override fun put(text: String, isLast: Boolean) = Unit
    override fun check(pending: String) = Unit
    override fun showRow(row: Int) = Unit
    override fun showColumn(column: Int) = Unit
    override fun showLabel() = Unit
    override fun showForm() = Unit
    override fun explain() = Unit
    override fun closeExplanation() = Unit
    override fun listen(text: String) = Unit
    override fun newBoard() = Unit
    override fun practise() = Unit
    override fun settle() = Unit
    override fun save() = Unit
    override fun retry() = Unit
    override fun resume() = Unit
    override fun pause() = Unit
}

private val PreviewBoard = run {
    fun clue(text: String) = CellState(CellStatus.CLUE, text)
    fun right(text: String) = CellState(CellStatus.RIGHT, text)
    val empty = CellState(CellStatus.EMPTY)
    SudokuContent.Board(
        number = 1, day = LocalDate.of(2026, 12, 26), mode = SudokuMode.MIXED, difficulty = SudokuDifficulty.MEDIUM,
        rows = listOf(Person.THIRD_SINGULAR, null, null, null, null, null),
        columns = listOf(ColumnName("tomar", VerbCategory.PRESENT), null, null),
        cells = listOf(
            listOf(clue("toma"), right("comió"), right("vivirá")),
            listOf(right("tomas"), clue("comiste"), empty),
            listOf(clue("tomo"), CellState(CellStatus.ACCENT, "comi"), empty),
            listOf(clue("tomáis"), empty, empty),
            listOf(empty, CellState(CellStatus.WRONG, "comemos"), clue("viviremos")),
            listOf(clue("toman"), clue("comieron"), empty),
        ),
        selected = CellPos(2, 2), check = SudokuCheck(3, 1, 1, 1), explanation = null, result = null,
    )
}

@Preview(locale = "pl", heightDp = 1100)
@Composable
private fun VerbSudokuScreenPreview() {
    SpanigationTheme(darkTheme = false) { VerbSudokuScreen(VerbSudokuState(content = PreviewBoard, seconds = 102), NoActions, {}, {}, {}) }
}

@Preview(locale = "pl", widthDp = 320, heightDp = 2400, fontScale = 2f)
@Composable
private fun VerbSudokuScreenLargeTextPreview() {
    SpanigationTheme(darkTheme = true) { VerbSudokuScreen(VerbSudokuState(content = PreviewBoard, seconds = 102), NoActions, {}, {}, {}) }
}
