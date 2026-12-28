package io.github.maershal.spanigation.ui.domino

import android.view.accessibility.AccessibilityManager
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldLabelPosition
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.MAX_ANSWER_LENGTH
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.domino.DominoOutcome
import io.github.maershal.spanigation.domain.grammar.GrammarGuideRef
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.PersonGrid
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.SpanishLocale
import io.github.maershal.spanigation.ui.cheatsheet.CheatSheetButton
import io.github.maershal.spanigation.ui.cheatsheet.CheatTopic
import io.github.maershal.spanigation.ui.grammar.DraftLabel
import io.github.maershal.spanigation.ui.grammar.RelatedGuides
import io.github.maershal.spanigation.ui.grammar.withIds
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.practice.AboveKeyboard
import io.github.maershal.spanigation.ui.practice.AccentBar
import io.github.maershal.spanigation.ui.practice.ChoiceButton
import io.github.maershal.spanigation.ui.practice.ListenButton
import io.github.maershal.spanigation.ui.practice.Mark
import io.github.maershal.spanigation.ui.practice.ProgressBar
import io.github.maershal.spanigation.ui.practice.QuietButton
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.practice.SideBySide
import io.github.maershal.spanigation.ui.practice.WithoutSuggestions
import io.github.maershal.spanigation.ui.practice.insert
import io.github.maershal.spanigation.ui.practice.keepWithinLimit
import io.github.maershal.spanigation.ui.practice.spanishInPolish
import io.github.maershal.spanigation.ui.practice.toggleAccent
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import kotlinx.coroutines.flow.drop

/**
 * "Domino": the subject of a sentence changes, and so does every word that depends on it. A solution links to those of
 * its guides that are among [guides].
 */
@Composable
fun DominoScreen(
    state: DominoState,
    actions: DominoActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    guides: List<GrammarGuideRef> = emptyList(),
    onOpenGuide: (guideId: String) -> Unit = {},
    @StringRes backLabel: Int = R.string.quiz_back,
) {
    val step = state.step
    // A new sentence starts at the top of the page.
    key((step as? DominoStep.Sentence)?.id) {
        ScreenColumn(modifier, spacing = 12.dp) {
            ScreenHeader(stringResource(R.string.domino_title), backLabel, onBack) {
                // The guide of a sentence could point at its trap, so it is named only with the solution.
                if (step is DominoStep.Sentence) CheatSheetButton(CheatTopic.Tenses)
            }
            if (state.isDraft) DraftLabel()
            when (step) {
                DominoStep.Loading, DominoStep.Closed -> Unit
                DominoStep.Failed -> {
                    Text(
                        text = stringResource(R.string.domino_failed),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    SideButton(stringResource(R.string.practice_retry), actions::retry)
                }
                DominoStep.Empty -> InfoCard(title = stringResource(R.string.domino_empty_title)) {
                    Text(stringResource(R.string.domino_empty))
                }
                is DominoStep.Sentence -> Sentence(step, state.canListen, actions, guides, onOpenGuide)
            }
        }
    }
}

@Composable
private fun Sentence(
    sentence: DominoStep.Sentence,
    canListen: Boolean,
    actions: DominoActions,
    guides: List<GrammarGuideRef>,
    onOpenGuide: (guideId: String) -> Unit,
) {
    val solution = sentence.solution
    val taskFocus = remember { FocusRequester() }
    val solutionFocus = remember { FocusRequester() }
    val tileViews = remember(sentence.id, sentence.tiles.size) { List(sentence.tiles.size) { BringIntoViewRequester() } }
    var lastPutTile by remember(sentence.id) { mutableIntStateOf(0) }
    var putCount by remember(sentence.id) { mutableIntStateOf(0) }

    Progress(sentence)
    TaskCard(sentence, taskFocus)
    FlowRow(Modifier.fillMaxWidth()) {
        sentence.tiles.forEachIndexed { index, tile ->
            Tile(
                tile = tile,
                onOpen = { actions.open(sentence.id, index) }.takeIf { solution == null },
                modifier = Modifier.bringIntoViewRequester(tileViews[index]),
            )
        }
    }
    val panel = sentence.panel
    if (panel != null) {
        key(panel.tile) {
            Panel(panel, sentence.id, actions, onPutTile = {
                lastPutTile = it
                putCount++
            })
        }
    }
    Text(sentence.promptPl, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (solution == null) {
        Notices(sentence.notices, sentence.noticeCount)
        SideBySide { itemModifier ->
            QuietButton(R.string.practice_hint, { actions.hint(sentence.id) }, itemModifier)
            QuietButton(R.string.domino_show_all, { actions.showAll(sentence.id) }, itemModifier)
        }
        MainButton(
            text = stringResource(if (sentence.isChecked) R.string.domino_check_again else R.string.practice_check),
            onClick = { actions.check(sentence.id) },
        )
    } else {
        Solution(solution, solutionFocus, actions::listen.takeIf { canListen }, guides.withIds(solution.guideIds), onOpenGuide)
        val result = solution.result
        if (result == null) {
            MainButton(stringResource(R.string.domino_next), onClick = { actions.next(sentence.id) })
        } else {
            Result(result)
            MainButton(stringResource(R.string.summary_finish), actions::finish)
            SideButton(stringResource(R.string.summary_new_round), actions::newRound)
        }
    }

    // On a small screen the tile is above the panel that has just changed it.
    LaunchedEffect(putCount) {
        if (putCount > 0) {
            withFrameNanos {}
            tileViews.getOrNull(lastPutTile)?.bringIntoView()
        }
    }
    // A screen reader reads the new task first, and then the whole sentence.
    LaunchedEffect(sentence.id, solution != null) {
        (if (solution == null) taskFocus else solutionFocus).requestFocus()
    }
}

/** The number of tiles still to change is never here, because it would give them away. */
@Composable
private fun Progress(sentence: DominoStep.Sentence) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = stringResource(R.string.quiz_position, sentence.position + 1, sentence.marks.size),
                style = MaterialTheme.typography.labelMedium,
            )
            Text(
                text = stringResource(R.string.domino_changed, sentence.changed),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ProgressBar(sentence.marks, sentence.position)
    }
}

@Composable
private fun TaskCard(sentence: DominoStep.Sentence, focus: FocusRequester) {
    InfoCard {
        val task = @Composable { modifier: Modifier ->
            Column(modifier) {
                Text(
                    text = spanishInPolish(R.string.domino_task, sentence.fromLabel, sentence.toLabel),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.focusRequester(focus).focusable().semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.domino_instruction),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (LocalDensity.current.fontScale > STACKING_SCALE) {
            Persons(sentence)
            task(Modifier)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Persons(sentence)
                task(Modifier.weight(1f))
            }
        }
    }
}

/** Decorative: the pronouns next to it say the same. */
@Composable
private fun Persons(sentence: DominoStep.Sentence) {
    Row(
        modifier = Modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PersonBadge(sentence.from)
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PersonBadge(sentence.to)
    }
}

@Composable
private fun PersonBadge(person: Person) {
    Box(Modifier.background(LocalPalette.current.hero, RoundedCornerShape(12.dp)).padding(8.dp)) {
        // Every tense of this exercise has all six persons.
        PersonGrid(person, VerbCategory.PRESENT)
    }
}

/**
 * All tiles look the same until they are changed or checked. The frame stands around the tile in a place kept for it,
 * so nothing moves when it appears. Without [onOpen] the sentence is over.
 */
@Composable
private fun Tile(tile: TileState, onOpen: (() -> Unit)?, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val changed = tile.changed
    val frame = when {
        tile.needsWork && changed != null -> palette.error
        tile.needsWork -> palette.help
        else -> null
    }
    val openColor = palette.primary.takeIf { tile.isOpen }
    val name = if (changed == null) {
        spanish(tile.original.trim { it in PUNCTUATION })
    } else {
        spanishInPolish(R.string.domino_tile_changed, changed.trim { it in PUNCTUATION }, tile.original.trim { it in PUNCTUATION })
    }
    val state = if (tile.needsWork) stringResource(R.string.domino_tile_wrong) else null
    val shape = RoundedCornerShape(TILE_RADIUS)
    // Two lines of text, which a changed tile has.
    val oldWords = MaterialTheme.typography.labelMedium
    val words = MaterialTheme.typography.titleLarge
    val height = with(LocalDensity.current) { oldWords.lineHeight.toDp() + words.lineHeight.toDp() } + 12.dp
    Box(
        modifier = modifier
            .drawBehind {
                val color = frame ?: openColor ?: return@drawBehind
                val width = 2.dp.toPx()
                val dash = if (frame == null) null else PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
                drawRoundRect(
                    color = color,
                    topLeft = Offset(width / 2, width / 2),
                    size = Size(size.width - width, size.height - width),
                    cornerRadius = CornerRadius((TILE_RADIUS + TILE_FRAME).toPx() - width / 2),
                    style = Stroke(width, pathEffect = dash),
                )
            }
            .padding(TILE_FRAME)
            .clip(shape)
            .background(if (changed == null) palette.card else palette.hero)
            .then(if (onOpen == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onOpen))
            .semantics { if (state != null) stateDescription = state }
            .sizeIn(minWidth = 48.dp, minHeight = height)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.clearAndSetSemantics { text = name },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (changed == null) {
                Text(spanish(tile.original), color = palette.text, style = words)
            } else {
                Text(
                    text = spanish(tile.original),
                    color = palette.onHero,
                    style = oldWords.copy(textDecoration = TextDecoration.LineThrough),
                )
                Text(spanish(changed), color = palette.onHero, style = words, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private val TILE_RADIUS = 14.dp
private val TILE_FRAME = 4.dp
private const val PUNCTUATION = "¿?¡!.,"

@Composable
private fun Panel(panel: TilePanel, sentenceId: String, actions: DominoActions, onPutTile: (Int) -> Unit) {
    val view = remember { BringIntoViewRequester() }
    val put = { word: String ->
        actions.put(sentenceId, panel.tile, word)
        onPutTile(panel.tile)
    }
    Box(Modifier.bringIntoViewRequester(view)) {
        InfoCard {
            if (panel.options.isEmpty()) {
                Text(stringResource(R.string.domino_stays), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                return@InfoCard
            }
            Text(
                text = spanishInPolish(R.string.domino_choose, panel.word),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
            )
            if (panel.isTyping) {
                TypedForm(panel, onPut = put)
            } else {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (option in panel.options) {
                        ChoiceButton(
                            label = spanish(option.shown),
                            isSelected = option.word == panel.current,
                            onSelect = { put(option.word) },
                        )
                    }
                }
            }
            if (panel.canBeTyped) {
                QuietButton(
                    text = if (panel.isTyping) R.string.practice_choose else R.string.practice_typed,
                    onClick = { actions.setTyping(!panel.isTyping) },
                )
            }
        }
    }
    LaunchedEffect(Unit) { view.bringIntoView() }
}

private enum class FieldProblem { BLANK, TOO_LONG }

@Composable
private fun TypedForm(panel: TilePanel, onPut: (String) -> Unit) {
    val field = rememberTextFieldState(if (panel.options.any { it.word == panel.current }) "" else panel.current)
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
    val put: () -> Unit = {
        val typed = field.text.toString()
        if (typed.isBlank()) {
            report(FieldProblem.BLANK)
        } else {
            // Closes the keyboard, so that the sentence is in sight again.
            focusManager.clearFocus()
            onPut(typed.trim())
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

    Column(Modifier.bringIntoViewRequester(view), Arrangement.spacedBy(8.dp)) {
        WithoutSuggestions {
            OutlinedTextField(
                state = field,
                modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { if (message != null) error(message) },
                textStyle = MaterialTheme.typography.titleLarge.copy(localeList = SpanishLocale),
                labelPosition = TextFieldLabelPosition.Above(),
                label = { Text(stringResource(R.string.practice_field)) },
                isError = message != null,
                inputTransformation = limit,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                    hintLocales = SpanishLocale,
                ),
                onKeyboardAction = { put() },
                lineLimits = TextFieldLineLimits.SingleLine,
                shape = MaterialTheme.shapes.small,
            )
        }
        if (message != null) {
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
    AboveKeyboard(problemCount, view) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentBar(
                text = field.text.toString(),
                onToggleAccent = { if (!field.toggleAccent(it)) report(FieldProblem.TOO_LONG) },
                onInsert = { if (!field.insert(it)) report(FieldProblem.TOO_LONG) },
            )
            SideButton(stringResource(R.string.domino_put), put)
        }
    }
}

/** What the last check or hint has found. [count] tells apart two that found the same. */
@Composable
private fun Notices(notices: List<DominoNotice>, count: Int) {
    if (notices.isEmpty()) return
    val view = remember { BringIntoViewRequester() }
    val color = LocalPalette.current.help
    Box(Modifier.bringIntoViewRequester(view)) {
        InfoCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(R.drawable.ic_change), contentDescription = null, Modifier.size(24.dp), tint = color)
                Column(
                    modifier = Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (notice in notices) Text(notice.text(), color = color, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
    LaunchedEffect(count) { view.bringIntoView() }
}

@Composable
private fun DominoNotice.text(): AnnotatedString = when (this) {
    is DominoNotice.OneLeft -> spanishInPolish(R.string.domino_left_one, word)
    is DominoNotice.ManyLeft -> AnnotatedString(
        // One tile is always named, so the first of the three never comes up.
        stringResource(polishPlural(count, R.string.domino_left_many, R.string.domino_left_few, R.string.domino_left_many), count),
    )
    is DominoNotice.Stays -> spanishInPolish(R.string.domino_trap, word)
    is DominoNotice.WrongForm -> spanishInPolish(R.string.domino_wrong_form, word)
    is DominoNotice.WrongAccent -> spanishInPolish(R.string.domino_wrong_accent, word)
    is DominoNotice.LookAt -> spanishInPolish(R.string.domino_look_at, word)
    DominoNotice.NothingToHint -> AnnotatedString(stringResource(R.string.domino_nothing_to_hint))
}

@Composable
private fun Solution(
    solution: DominoSolution,
    focus: FocusRequester,
    listen: ((String) -> Unit)?,
    guides: List<GrammarGuideRef>,
    onOpenGuide: (guideId: String) -> Unit,
) {
    val isSolved = solution.outcome == DominoOutcome.SOLVED
    val palette = LocalPalette.current
    val color = if (isSolved) palette.success else palette.help
    InfoCard {
        Row(
            modifier = Modifier.focusRequester(focus).focusable(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(if (isSolved) R.drawable.ic_check else R.drawable.ic_book), contentDescription = null, tint = color)
            Text(
                text = stringResource(if (isSolved) R.string.domino_right else R.string.domino_shown),
                color = color,
                style = MaterialTheme.typography.titleLarge,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(spanish(solution.sentenceEs), Modifier.weight(1f), fontWeight = FontWeight.Bold)
            ListenButton(solution.sentenceEs, solution.sentenceEs, listen)
        }
        Text(solution.targetPl, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(solution.whyPl)
        RelatedGuides(guides, onOpenGuide)
    }
}

@Composable
private fun Result(result: DominoResult) {
    InfoCard(title = stringResource(R.string.domino_result_title)) {
        Text(stringResource(R.string.domino_result_solved, result.solved, result.total), fontWeight = FontWeight.Bold)
        if (result.shown > 0) Text(stringResource(R.string.domino_result_shown, result.shown))
    }
}

private object NoActions : DominoActions {
    override fun open(sentenceId: String, tile: Int) = Unit
    override fun setTyping(isTyping: Boolean) = Unit
    override fun put(sentenceId: String, tile: Int, word: String) = Unit
    override fun check(sentenceId: String) = Unit
    override fun hint(sentenceId: String) = Unit
    override fun showAll(sentenceId: String) = Unit
    override fun next(sentenceId: String) = Unit
    override fun listen(text: String) = Unit
    override fun newRound() = Unit
    override fun finish() = Unit
    override fun retry() = Unit
}

private val PreviewStep = DominoStep.Sentence(
    id = "preview", position = 1, marks = List(5) { if (it < 1) Mark.GRADED else Mark.WAITING },
    from = Person.FIRST_SINGULAR, fromLabel = "yo", to = Person.SECOND_PLURAL, toLabel = "vosotros",
    promptPl = "Żegnam się ze swoimi znajomymi i wracam do swojego hotelu.",
    tiles = listOf(
        TileState("Me", "Os"), TileState("despido", "despedís"), TileState("de"), TileState("mis", "vuestros"), TileState("amigos"),
        TileState("y"), TileState("vuelvo", "volvéis"), TileState("a"), TileState("mi", needsWork = true), TileState("hotel."),
    ),
    changed = 4, panel = null, notices = listOf(DominoNotice.OneLeft("mi")), noticeCount = 1, isChecked = true, solution = null,
)

@Preview(locale = "pl", heightDp = 900)
@Composable
private fun DominoScreenPreview() {
    SpanigationTheme(darkTheme = false) { DominoScreen(DominoState(PreviewStep, isDraft = true), NoActions, onBack = {}) }
}

@Preview(locale = "pl", widthDp = 320, heightDp = 1800, fontScale = 2f)
@Composable
private fun DominoScreenLargeTextPreview() {
    SpanigationTheme(darkTheme = true) { DominoScreen(DominoState(PreviewStep), NoActions, onBack = {}) }
}
