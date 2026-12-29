package io.github.maershal.spanigation.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.course.CourseCatalog
import io.github.maershal.spanigation.domain.course.CourseStep
import io.github.maershal.spanigation.domain.course.CourseSummary
import io.github.maershal.spanigation.domain.exercises.GrammarExercise
import io.github.maershal.spanigation.domain.learning.PracticeOverview
import io.github.maershal.spanigation.domain.learning.TimedRound
import io.github.maershal.spanigation.domain.learning.WeeklyInsight
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.ui.CardIconButton
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.course.titleOf
import io.github.maershal.spanigation.ui.polishDay
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.polishWeekday
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.practiceset.joined
import io.github.maershal.spanigation.ui.practiceset.kindsOf
import io.github.maershal.spanigation.ui.practiceset.namesOf
import io.github.maershal.spanigation.ui.practiceset.personsOf
import io.github.maershal.spanigation.ui.progress.DailyGoal
import io.github.maershal.spanigation.ui.progress.GoalWall
import io.github.maershal.spanigation.ui.progress.ShareBar
import io.github.maershal.spanigation.ui.progress.highlightOf
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.LocalDate

class HomeActions(
    val onStart: () -> Unit = {},
    /** A round of new forms although today's are done. */
    val onMoreNew: () -> Unit = {},
    val onStartTimed: (TimedRound) -> Unit = {},
    val onResume: () -> Unit = {},
    val onEndRound: (sessionId: String) -> Unit = {},
    val onSettings: () -> Unit = {},
    val onImport: () -> Unit = {},
    val onChangeSet: () -> Unit = {},
    /** Opens the library at what is switched off in practice. */
    val onShowSwitchedOff: () -> Unit = {},
    val onCoursePath: () -> Unit = {},
    val onGrammar: (GrammarExercise) -> Unit = {},
    val onProgress: () -> Unit = {},
)

/**
 * "Dzisiaj": the goal of the day with the main action and its set, then the path and one exercise. Mistakes and hard
 * forms wait in "Postępy", sentences in "Quizy".
 */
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
                Hero(state) {
                    Practice(practice, actions)
                    SetLine(practice, actions.onChangeSet)
                }
                if (state.command.failed) {
                    Text(
                        text = stringResource(R.string.today_save_failed),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                state.insight?.let { highlightOf(it) }?.let { InsightRow(it, actions.onProgress) }
                if (state.deck is StarterDeckState.Ready) {
                    state.course?.let { CourseCard(it, actions.onCoursePath) }
                    // The way back to an open round has nothing beside it.
                    if (practice.overview.open == null) state.grammar?.let { GrammarCard(it, actions) }
                }
            }
            PracticeInfo.Switching -> Hero(state) { HeroText(stringResource(R.string.today_switching)) }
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
            state.wall?.let { GoalMosaic(it.goal, state.streak, it.tileTenses) }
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
        size > 0 -> NextRound(practice, actions)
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

/** The length is chosen first, so that one button starts every round. The choice is for one round only. */
@Composable
private fun NextRound(practice: PracticeInfo.Ready, actions: HomeActions) {
    val overview = practice.overview
    val size = overview.nextRoundSize
    var minutes by rememberSaveable { mutableStateOf<Int?>(null) }
    val timed = practice.timedRounds.find { it.minutes == minutes }
    if (practice.timedRounds.isNotEmpty()) Lengths(practice.timedRounds, timed) { minutes = it?.minutes }
    MainButton(
        text = if (timed != null || size == overview.roundSize) {
            stringResource(R.string.today_start)
        } else {
            stringResource(R.string.today_start_short, size)
        },
        onClick = {
            minutes = null
            if (timed != null) actions.onStartTimed(timed) else actions.onStart()
        },
    )
    val cards = timed?.cards ?: size
    val count = stringResource(polishPlural(cards, R.string.cards_one, R.string.cards_few, R.string.cards_many), cards)
    HeroText(if (overview.nextRoundIsMixed) "$count · ${stringResource(R.string.today_mixed)}" else count)
}

/** The usual length and those for the time at hand. */
@Composable
private fun Lengths(rounds: List<TimedRound>, selected: TimedRound?, onSelect: (TimedRound?) -> Unit) {
    val palette = LocalPalette.current
    val choices = listOf(null) + rounds
    // Enlarged words have room only in pairs.
    val perRow = if (LocalDensity.current.fontScale > STACKING_SCALE) 2 else choices.size
    Column(
        modifier = Modifier.fillMaxWidth().background(palette.heroDeep, MaterialTheme.shapes.small).padding(4.dp).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (row in choices.chunked(perRow)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
                for (choice in row) Length(choice, choice == selected, Modifier.weight(1f)) { onSelect(choice) }
            }
        }
    }
}

@Composable
private fun Length(round: TimedRound?, isSelected: Boolean, modifier: Modifier, onSelect: () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (isSelected) palette.onHero else Color.Transparent)
            .selectable(isSelected, role = Role.RadioButton, onClick = onSelect)
            .heightIn(min = 48.dp)
            .padding(horizontal = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (round == null) stringResource(R.string.today_usual) else stringResource(R.string.today_minutes, round.minutes),
            color = if (isSelected) palette.hero else palette.onHero,
            fontWeight = if (isSelected) FontWeight.Bold else null,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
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

/** What the button above asks about, and the way to change it. */
@Composable
private fun SetLine(practice: PracticeInfo.Ready, onChange: () -> Unit) {
    val overview = practice.overview
    val open = overview.open
    val style = MaterialTheme.typography.bodyMedium
    val about = @Composable { modifier: Modifier ->
        Column(modifier) {
            Text(stringResource(R.string.today_set_title), Modifier.semantics { heading() }, style = style, fontWeight = FontWeight.Bold)
            // A set may hold nothing at all, and then its own tenses still have to be named.
            val tenses = practice.set.categories.sorted().ifEmpty { overview.categories }
            if (tenses.isNotEmpty()) Text(namesOf(tenses), style = style)
            val rank = practice.set.maxRank?.let {
                AnnotatedString(stringResource(if (practice.set.includeUnranked) R.string.set_rank_and_unranked else R.string.set_rank, it))
            }
            joined(listOfNotNull(personsOf(practice.set, tenses), rank, kindsOf(practice.set)))?.let { Text(it, style = style) }
        }
    }
    val change = @Composable {
        TextButton(
            onClick = onChange,
            modifier = Modifier.heightIn(min = 48.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = LocalPalette.current.onHero),
        ) { Text(stringResource(R.string.set_change), textDecoration = TextDecoration.Underline) }
    }
    if (LocalDensity.current.fontScale > STACKING_SCALE) {
        Column {
            about(Modifier.fillMaxWidth())
            change()
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            about(Modifier.weight(1f))
            change()
        }
    }
    if (open != null && (open.filter.isSniper || open.filter.forms != practice.set)) {
        val note = when {
            open.filter.isSniper -> R.string.today_sniper
            open.filter.forms.verbId != null -> R.string.today_one_verb
            else -> R.string.today_set_later
        }
        Text(stringResource(note), style = style)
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
    WayCard(stringResource(R.string.today_grammar), onOpen = { actions.onGrammar(exercise) }) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
        SecondaryText(AnnotatedString(stringResource(about)))
    }
}

/** A card that opens another screen as a whole. */
@Composable
private fun WayCard(title: String, onOpen: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().semantics { role = Role.Button },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(Modifier.padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                content()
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

/** The way to the path, which is optional: nothing on this screen depends on it. */
@Composable
private fun CourseCard(course: CourseSummary, onOpen: () -> Unit) {
    val total = CourseCatalog.levels.size
    WayCard(stringResource(R.string.course_title), onOpen) {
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
    streak = 3,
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
