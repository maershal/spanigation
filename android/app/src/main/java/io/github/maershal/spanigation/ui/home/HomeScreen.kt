package io.github.maershal.spanigation.ui.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.course.CourseCatalog
import io.github.maershal.spanigation.domain.course.CourseStep
import io.github.maershal.spanigation.domain.course.CourseSummary
import io.github.maershal.spanigation.domain.exercises.GrammarExercise
import io.github.maershal.spanigation.domain.learning.HardForm
import io.github.maershal.spanigation.domain.learning.PracticeOverview
import io.github.maershal.spanigation.domain.learning.Score
import io.github.maershal.spanigation.domain.learning.TimedRound
import io.github.maershal.spanigation.domain.learning.WeeklyInsight
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.ui.CardIconButton
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.WithTenseTile
import io.github.maershal.spanigation.ui.course.titleOf
import io.github.maershal.spanigation.ui.polishDay
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.polishWeekday
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.practiceset.kindsOf
import io.github.maershal.spanigation.ui.practiceset.namesOf
import io.github.maershal.spanigation.ui.practiceset.personsOf
import io.github.maershal.spanigation.ui.progress.DailyGoal
import io.github.maershal.spanigation.ui.progress.GoalWall
import io.github.maershal.spanigation.ui.progress.ShareBar
import io.github.maershal.spanigation.ui.progress.highlightOf
import io.github.maershal.spanigation.ui.repeatMistakesText
import io.github.maershal.spanigation.ui.slotLabel
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.LocalDate

class HomeActions(
    val onStart: (correctionsOnly: Boolean) -> Unit = {},
    /** A round of new forms although today's are done. */
    val onMoreNew: () -> Unit = {},
    val onStartTimed: (TimedRound) -> Unit = {},
    val onResume: () -> Unit = {},
    val onEndRound: (sessionId: String) -> Unit = {},
    val onSettings: () -> Unit = {},
    val onImport: () -> Unit = {},
    val onChangeSet: () -> Unit = {},
    val onQuizzes: () -> Unit = {},
    val onOpenForm: (FormSlot) -> Unit = {},
    /** Opens the library at what is switched off in practice. */
    val onShowSwitchedOff: () -> Unit = {},
    val onCoursePath: () -> Unit = {},
    val onGrammar: (GrammarExercise) -> Unit = {},
    val onProgress: () -> Unit = {},
)

/** "Dzisiaj": the goal of the day with the main action, the set, and short ways to what is worth repeating. */
@Composable
fun HomeScreen(state: HomeState, actions: HomeActions, modifier: Modifier = Modifier) {
    ScreenColumn(modifier, spacing = 12.dp) {
        TitleRow(actions.onSettings)
        when (val practice = state.practice) {
            PracticeInfo.Loading -> if (state.wall != null) Hero(state) {}
            PracticeInfo.Failed -> Text(
                text = stringResource(R.string.today_read_failed),
                color = MaterialTheme.colorScheme.error,
            )
            // While the deck is being prepared, the notice below says so.
            is PracticeInfo.Ready -> if (state.deck != StarterDeckState.Preparing) {
                Hero(state) { Practice(practice, actions) }
                if (state.command.failed) {
                    Text(
                        text = stringResource(R.string.today_save_failed),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                state.insight?.let { highlightOf(it) }?.let { InsightRow(it, actions.onProgress) }
                SetCard(practice, actions.onChangeSet)
                if (state.deck is StarterDeckState.Ready) {
                    state.course?.let { CourseCard(it, actions.onCoursePath) }
                    // The way back to an open round has nothing beside it.
                    if (practice.overview.open == null) state.grammar?.let { GrammarCard(it, actions) }
                }
                Shortcuts(practice.overview, actions)
                state.recent?.hardest?.let { HardestForm(it, actions.onOpenForm) }
            }
            PracticeInfo.Switching -> {
                Hero(state) {}
                InfoCard(title = stringResource(R.string.today_set_title)) {
                    Text(stringResource(R.string.today_switching))
                }
            }
        }
        DeckNotice(state.deck)
        if (state.areUpdatesOffered) UpdatesNotice(actions.onImport)
    }
}

@Composable
private fun TitleRow(onSettings: () -> Unit) {
    // The app may be resumed on another day.
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val today = remember(lifecycle) { LocalDate.now() }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.home_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.semantics { heading() },
            )
            SecondaryText(AnnotatedString(polishWeekday(today)))
        }
        CardIconButton(R.drawable.ic_settings, stringResource(R.string.settings_title), onSettings)
    }
}

@Composable
private fun Hero(state: HomeState, content: @Composable ColumnScope.() -> Unit) {
    val palette = LocalPalette.current
    Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.large, palette.hero, palette.onHero) {
        Column(Modifier.padding(18.dp), Arrangement.spacedBy(12.dp)) {
            state.wall?.let { GoalMosaic(it.goal, state.recent?.streak, it.tileTenses) }
            content()
        }
    }
}

/** The main action, or why there is none. */
@Composable
private fun ColumnScope.Practice(practice: PracticeInfo.Ready, actions: HomeActions) {
    val overview = practice.overview
    val open = overview.open
    val size = overview.nextRoundSize
    val nextDueDay = overview.nextDueDay
    when {
        open != null -> {
            MainButton(
                text = stringResource(R.string.today_resume, open.position + 1, open.questions.size),
                onClick = actions.onResume,
                modifier = Modifier.padding(top = 4.dp),
            )
            HeroLink(stringResource(R.string.today_end_round), onClick = { actions.onEndRound(open.id) })
            HeroText(stringResource(R.string.today_end_round_hint))
        }
        size > 0 -> {
            MainButton(
                text = if (size == overview.roundSize) {
                    stringResource(R.string.today_start)
                } else {
                    stringResource(R.string.today_start_short, size)
                },
                onClick = { actions.onStart(false) },
                modifier = Modifier.padding(top = 4.dp),
            )
            val count = stringResource(polishPlural(size, R.string.cards_one, R.string.cards_few, R.string.cards_many), size)
            HeroText(if (overview.nextRoundIsMixed) "$count · ${stringResource(R.string.today_mixed)}" else count)
            HeroText(stringResource(R.string.today_breakdown, overview.toFix, overview.due, overview.newToday))
            if (practice.timedRounds.isNotEmpty()) TimedRounds(practice.timedRounds, actions.onStartTimed)
        }
        overview.isNewLimitReached -> {
            NewLimitText(nextDueDay)
            HeroLink(stringResource(R.string.today_more_new), actions.onMoreNew)
        }
        nextDueDay != null -> Text(stringResource(R.string.today_all_done, polishDay(nextDueDay)))
        practice.isAllSwitchedOff -> {
            Text(stringResource(R.string.today_all_switched_off))
            HeroLink(stringResource(R.string.today_show_switched_off), actions.onShowSwitchedOff)
        }
        else -> Text(stringResource(if (practice.set != FormFilter()) R.string.set_empty else R.string.today_nothing))
    }
}

/** Today's new forms are done and there is nothing to repeat before [nextDueDay]. */
@Composable
internal fun NewLimitText(nextDueDay: LocalDate?) {
    Text(
        if (nextDueDay == null) {
            stringResource(R.string.today_new_done)
        } else {
            stringResource(R.string.today_new_done_due, polishDay(nextDueDay))
        },
    )
}

/** Shorter and longer rounds for the time at hand. */
@Composable
private fun TimedRounds(rounds: List<TimedRound>, onStart: (TimedRound) -> Unit) {
    val isStacked = LocalDensity.current.fontScale > STACKING_SCALE
    Column(Modifier.padding(top = 4.dp), Arrangement.spacedBy(8.dp)) {
        HeroText(stringResource(R.string.today_little_time))
        if (isStacked) {
            rounds.forEach { TimedButton(it, isStacked, Modifier.fillMaxWidth()) { onStart(it) } }
        } else {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
                rounds.forEach { TimedButton(it, isStacked, Modifier.weight(1f).fillMaxHeight()) { onStart(it) } }
            }
        }
    }
}

/** Three buttons side by side have room for two short lines each, which are read as one. */
@Composable
private fun TimedButton(round: TimedRound, isInOneLine: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val time = stringResource(R.string.today_minutes, round.minutes)
    val cards = stringResource(polishPlural(round.cards, R.string.cards_one, R.string.cards_few, R.string.cards_many), round.cards)
    val text = "$time · $cards"
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.onHero),
        border = BorderStroke(1.dp, palette.onHero),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
    ) {
        if (isInOneLine) {
            Text(text, textAlign = TextAlign.Center)
        } else {
            Column(Modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(time, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Text(cards, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun HeroText(text: String) {
    Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
}

@Composable
private fun HeroLink(text: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = LocalPalette.current.onHero),
    ) { Text(text, textAlign = TextAlign.Center) }
}

@Composable
private fun SetCard(practice: PracticeInfo.Ready, onChange: () -> Unit) {
    val overview = practice.overview
    Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.medium, MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 16.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.today_set_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                TextButton(onChange, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.set_change)) }
            }
            Column(Modifier.padding(end = 12.dp), Arrangement.spacedBy(4.dp)) {
                // A set may hold nothing at all, and then its own tenses still have to be named.
                val tenses = practice.set.categories.sorted().ifEmpty { overview.categories }
                if (tenses.isNotEmpty()) Text(namesOf(tenses), style = MaterialTheme.typography.titleMedium)
                SecondaryText(personsOf(practice.set, tenses))
                practice.set.maxRank?.let { rank ->
                    val label = if (practice.set.includeUnranked) R.string.set_rank_and_unranked else R.string.set_rank
                    SecondaryText(AnnotatedString(stringResource(label, rank)))
                }
                kindsOf(practice.set)?.let { SecondaryText(it) }
                val open = overview.open
                if (open != null && (open.filter.isSniper || open.filter.forms != practice.set)) {
                    val note = when {
                        open.filter.isSniper -> R.string.today_sniper
                        open.filter.forms.verbId != null -> R.string.today_one_verb
                        else -> R.string.today_set_later
                    }
                    SecondaryText(AnnotatedString(stringResource(note)))
                }
            }
        }
    }
}

/** What went well lately, in one sentence. The rest stands in "Postępy", where a tap leads. */
@Composable
private fun InsightRow(text: AnnotatedString, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClickLabel = stringResource(R.string.insight_open), role = Role.Button, onClick = onOpen)
            .heightIn(min = 48.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** One short exercise for today. All of them are in "Quizy". */
@Composable
private fun GrammarCard(exercise: GrammarExercise, actions: HomeActions) {
    val (title, about) = when (exercise) {
        GrammarExercise.GAPS -> R.string.gap_quiz_title to R.string.today_grammar_gaps
        GrammarExercise.DOMINO -> R.string.domino_title to R.string.today_grammar_domino
        GrammarExercise.ALLY -> R.string.ally_title to R.string.today_grammar_ally
        GrammarExercise.SUDOKU -> R.string.sudoku_title to R.string.today_grammar_sudoku
        GrammarExercise.CROSSWORD -> R.string.crossword_title to R.string.today_grammar_crossword
    }
    Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.medium, MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp), Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.today_grammar),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            SecondaryText(AnnotatedString(stringResource(about)))
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = { actions.onGrammar(exercise) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) { Text(stringResource(R.string.today_grammar_start)) }
                TextButton(actions.onQuizzes, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.today_grammar_other)) }
            }
        }
    }
}

/** The way to the path, which is optional: nothing on this screen depends on it. */
@Composable
private fun CourseCard(course: CourseSummary, onOpen: () -> Unit) {
    val total = CourseCatalog.levels.size
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().semantics { role = Role.Button },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(Modifier.padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.course_title), style = MaterialTheme.typography.titleLarge)
                SecondaryText(
                    when (val current = course.current) {
                        null -> AnnotatedString(stringResource(R.string.course_all_passed, total))
                        is CourseStep.Milestone -> titleOf(current)
                        is CourseStep.Level -> buildAnnotatedString {
                            append(stringResource(R.string.course_level_of, current.number, total))
                            append(" · ")
                            append(titleOf(current))
                        }
                    },
                )
                ShareBar(course.passedLevels, total)
            }
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.padding(start = 8.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Repeating mistakes waits for the end of an open round, as every other new round does. */
@Composable
private fun Shortcuts(overview: PracticeOverview, actions: HomeActions) {
    val repeat = overview.toFix.takeIf { it > 0 && overview.open == null }
    val content = @Composable { modifier: Modifier ->
        if (repeat != null) {
            Shortcut(
                R.drawable.ic_repeat, LocalPalette.current.error, repeatMistakesText(repeat, overview.roundSize), modifier,
            ) { actions.onStart(true) }
        }
        Shortcut(
            R.drawable.ic_quiz, MaterialTheme.colorScheme.primary, stringResource(R.string.quiz_card_title), modifier, actions.onQuizzes,
        )
    }
    if (repeat == null || LocalDensity.current.fontScale > STACKING_SCALE) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { content(Modifier.fillMaxWidth()) }
    } else {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(12.dp)) {
            content(Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun Shortcut(@DrawableRes icon: Int, tint: Color, text: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick, modifier.semantics { role = Role.Button }, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
            Icon(painterResource(icon), contentDescription = null, tint = tint)
            // The number of forms stands in a line of its own, but is read together with the name.
            val lines = text.split(" · ")
            Column(Modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }) {
                Text(lines.first(), style = MaterialTheme.typography.titleMedium.copy(lineBreak = LineBreak.Heading))
                lines.drop(1).forEach { SecondaryText(AnnotatedString(it)) }
            }
        }
    }
}

/** Only names the form: showing it would spoil the next card that asks for it. */
@Composable
private fun HardestForm(form: HardForm, onOpen: (FormSlot) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button) { onOpen(form.slot) }
            .heightIn(min = 56.dp)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WithTenseTile(form.slot.category, 32.dp, Modifier.weight(1f)) {
            Column {
                SecondaryText(AnnotatedString(stringResource(R.string.today_hardest)))
                Text(spanish("${form.lemma} · ${slotLabel(form.slot)}"), style = MaterialTheme.typography.titleMedium)
            }
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DeckNotice(deck: StarterDeckState) {
    val (text, color) = when (deck) {
        StarterDeckState.Preparing -> R.string.library_preparing to MaterialTheme.colorScheme.onSurface
        StarterDeckState.AwaitingApproval -> R.string.library_awaiting_approval to MaterialTheme.colorScheme.onSurface
        is StarterDeckState.Failed -> R.string.library_failed to MaterialTheme.colorScheme.error
        is StarterDeckState.Ready -> return
    }
    InfoCard(title = stringResource(R.string.library_title)) { Text(stringResource(text), color = color) }
}

@Composable
private fun UpdatesNotice(onImport: () -> Unit) {
    InfoCard(title = stringResource(R.string.library_title)) {
        Text(stringResource(R.string.library_updates_offered))
        TextButton(onImport, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.library_import)) }
    }
}

@Composable
private fun SecondaryText(text: AnnotatedString) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private val PreviewState = HomeState(
    deck = StarterDeckState.Ready(loadedNow = true),
    practice = PracticeInfo.Ready(
        PracticeOverview(
            open = null, toFix = 4, due = 6, newCount = 64, nextDueDay = null,
            categories = listOf(VerbCategory.PRESENT, VerbCategory.PRETERITE), nextRoundIsMixed = true,
        ),
        timedRounds = listOf(TimedRound(3, 14), TimedRound(5, 24), TimedRound(10, 40)),
    ),
    wall = DailyGoal(answers = 12, goal = 20).let { GoalWall(it, it.tileCategories(VerbCategory.entries.take(4))) },
    course = CourseSummary(passedLevels = 9, current = CourseCatalog.step("L10")),
    grammar = GrammarExercise.GAPS,
    insight = WeeklyInsight(forMonth = 40, newForMonth = 14),
    recent = Recent(3, HardForm(FormSlot("hacer", VerbCategory.PRETERITE, Person.THIRD_SINGULAR), "hacer", Score(1, 5))),
)

@Preview(locale = "pl")
@Composable
private fun HomeScreenPreview() {
    SpanigationTheme(darkTheme = false) {
        HomeScreen(PreviewState, HomeActions())
    }
}

@Preview(locale = "pl", widthDp = 320, fontScale = 2f)
@Composable
private fun HomeScreenDarkLargeTextPreview() {
    SpanigationTheme(darkTheme = true) {
        HomeScreen(PreviewState, HomeActions())
    }
}
