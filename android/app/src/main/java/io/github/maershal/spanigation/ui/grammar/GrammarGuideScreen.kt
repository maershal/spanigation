package io.github.maershal.spanigation.ui.grammar

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.exercises.ExerciseGuideLinks
import io.github.maershal.spanigation.domain.gapquiz.GUIDES_WITH_GAPS
import io.github.maershal.spanigation.domain.gapquiz.GuideReviews
import io.github.maershal.spanigation.domain.grammar.CalloutKind
import io.github.maershal.spanigation.domain.grammar.GrammarBlock
import io.github.maershal.spanigation.domain.grammar.GrammarExample
import io.github.maershal.spanigation.domain.grammar.GrammarGuide
import io.github.maershal.spanigation.domain.grammar.GrammarGuideRef
import io.github.maershal.spanigation.domain.grammar.GrammarSection
import io.github.maershal.spanigation.domain.grammar.TextSpan
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.polishDay
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.practice.Example
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.practice.SwitchRow
import io.github.maershal.spanigation.ui.practice.spanishInPolish
import io.github.maershal.spanigation.ui.rememberKeptScrollState
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Where the links of a guide lead. */
class GrammarNavigation(
    val onBack: () -> Unit = {},
    val onOpenVerb: (verbId: String) -> Unit = {},
    val onOpenTense: (VerbCategory) -> Unit = {},
    val onOpenGuide: (guideId: String) -> Unit = {},
    val onResumeQuiz: () -> Unit = {},
    val onImport: () -> Unit = {},
    val onOpenGaps: (guideId: String) -> Unit = {},
    val onOpenAlly: (guideId: String) -> Unit = {},
    val onOpenDomino: (guideId: String) -> Unit = {},
)

private val PROGRESS_HEIGHT = 3.dp

/**
 * One guide with everything it is linked to. [titles] name the guides that its text leads to. It opens at the section with
 * [initialSectionId], if it has one, and offers [nextGuide] at its end.
 */
@Composable
fun GrammarGuideScreen(
    state: GrammarGuideState,
    actions: GrammarGuideActions,
    navigation: GrammarNavigation,
    titles: List<GrammarGuideRef>,
    @StringRes backLabel: Int,
    initialSectionId: String? = null,
    nextGuide: GrammarGuideRef? = null,
) {
    // Not saved: a new activity has to bring the page back to its place again.
    var hasJumped by remember { mutableStateOf(false) }
    val scroll = rememberKeptScrollState(canRestore = { !hasJumped })
    val jumpTo: suspend (Int) -> Unit = { place ->
        hasJumped = true
        scroll.scrollTo(place)
    }
    Box(Modifier.fillMaxSize()) {
        ScreenColumn(scroll = scroll) {
            GuideContent(state, actions, navigation, titles, backLabel, initialSectionId, nextGuide, jumpTo)
        }
        if (state.content is GrammarContent.Ready) ReadingProgress(scroll, Modifier.align(Alignment.TopCenter))
    }
}

/** How far the page is scrolled, only for the eye. Nothing is drawn while everything fits on the screen. */
@Composable
private fun ReadingProgress(scroll: ScrollState, modifier: Modifier) {
    val palette = LocalPalette.current
    Box(
        modifier
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .fillMaxWidth()
            .height(PROGRESS_HEIGHT)
            .clearAndSetSemantics {}
            // Read here and not above, so that scrolling only draws.
            .drawBehind {
                // Before the first layout the end is not known yet.
                if (scroll.maxValue !in 1..<Int.MAX_VALUE) return@drawBehind
                drawRect(palette.selection)
                val share = (scroll.value.toFloat() / scroll.maxValue).coerceIn(0f, 1f)
                drawRect(palette.primary, size = size.copy(width = size.width * share))
            },
    )
}

@Composable
private fun GuideContent(
    state: GrammarGuideState,
    actions: GrammarGuideActions,
    navigation: GrammarNavigation,
    titles: List<GrammarGuideRef>,
    @StringRes backLabel: Int,
    initialSectionId: String?,
    nextGuide: GrammarGuideRef?,
    jumpTo: suspend (place: Int) -> Unit,
) {
    when (val content = state.content) {
        GrammarContent.Loading -> ScreenHeader(stringResource(R.string.grammar_title), backLabel, navigation.onBack)
        GrammarContent.Failed -> {
            ScreenHeader(stringResource(R.string.grammar_title), backLabel, navigation.onBack)
            Text(
                text = stringResource(R.string.grammar_failed),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            SideButton(stringResource(R.string.practice_retry), actions::retry)
        }
        is GrammarContent.Ready -> Guide(content, state, actions, navigation, titles, backLabel, initialSectionId, nextGuide, jumpTo)
    }
}

@Composable
private fun Guide(
    content: GrammarContent.Ready,
    state: GrammarGuideState,
    actions: GrammarGuideActions,
    navigation: GrammarNavigation,
    titles: List<GrammarGuideRef>,
    @StringRes backLabel: Int,
    initialSectionId: String?,
    nextGuide: GrammarGuideRef?,
    jumpTo: suspend (place: Int) -> Unit,
) {
    val guide = content.guide
    val scope = rememberCoroutineScope()
    // Where each section starts within the page, however far it is scrolled.
    val places = remember(guide.id) { mutableStateMapOf<String, Int>() }
    var hasOpenedSection by rememberSaveable(guide.id, initialSectionId) { mutableStateOf(false) }
    val initialPlace = initialSectionId?.let { places[it] }
    LaunchedEffect(initialPlace) {
        if (initialPlace != null && !hasOpenedSection) {
            hasOpenedSection = true
            jumpTo(initialPlace)
        }
    }
    val listen: ((String) -> Unit)? = if (state.canListen) actions::listen else null
    ScreenHeader(guide.titlePl, backLabel, navigation.onBack)
    InfoCard {
        if (guide.trust != ContentTrust.APPROVED) DraftLabel()
        Text(guide.summaryPl)
        Quiet(stringResource(R.string.grammar_level, guide.level.name))
    }
    if (guide.sections.size > 1) {
        SectionChips(guide.sections) { section -> places[section.id]?.let { scope.launch { jumpTo(it) } } }
    }
    for (section in guide.sections) {
        // Called with every scroll, although the place within the page stays the same.
        val measured = Modifier.fillMaxWidth().onGloballyPositioned {
            val place = it.positionInParent().y.roundToInt()
            if (places[section.id] != place) places[section.id] = place
        }
        Box(measured) {
            InfoCard(section.titlePl) {
                for (block in section.blocks) {
                    when (block) {
                        is GrammarBlock.Prose -> Text(block.text.annotated())
                        is GrammarBlock.ComparisonTable -> TableBlock(block)
                        is GrammarBlock.Callout -> CalloutBox(block)
                        is GrammarBlock.ExampleList -> for (example in block.items) {
                            Example(example.es, example.pl, example.whyPl, listen) { Text(highlighted(example)) }
                        }
                        is GrammarBlock.TimeSlider -> TimeSliderBlock(block, listen, actions::stopListening)
                        is GrammarBlock.Picture -> PictureBlock(block)
                        is GrammarBlock.InlineQuizRef -> QuizCard(block, content.quiz, state.startFailed, actions, navigation)
                        is GrammarBlock.CrossLink -> {
                            Text(block.text.annotated())
                            titles.find { it.id == block.guideId }?.let { target ->
                                val name = AnnotatedString(stringResource(R.string.grammar_open, target.titlePl))
                                SideButton(target.titlePl, { navigation.onOpenGuide(target.id) }, name = name, icon = R.drawable.ic_book)
                            }
                        }
                    }
                }
            }
        }
    }
    if (guide.id in GUIDES_WITH_GAPS) {
        InfoCard(stringResource(R.string.grammar_check_yourself)) {
            Quiet(stringResource(R.string.gap_quiz_summary))
            MainButton(stringResource(R.string.grammar_start_gaps), { navigation.onOpenGaps(guide.id) })
            state.reviews?.let { GapReviews(it, state.isTracked, actions::setTracked) }
            if (state.trackSaveFailed) SaveFailed()
        }
    }
    ExercisesCard(guide.id, navigation)
    InfoCard {
        SwitchRow(R.string.grammar_mark_read, state.isRead, actions::setRead)
        if (state.readSaveFailed) SaveFailed()
    }
    if (nextGuide != null) {
        InfoCard(stringResource(R.string.grammar_next_in_topic)) {
            SideButton(nextGuide.titlePl, { navigation.onOpenGuide(nextGuide.id) }, icon = R.drawable.ic_book)
        }
    }
    if (content.verbs.isNotEmpty()) {
        InfoCard(stringResource(R.string.grammar_verbs)) {
            Chips(content.verbs.map { it.lemma }, R.string.grammar_open_verb) { navigation.onOpenVerb(content.verbs[it].id) }
        }
    }
    if (guide.relatedCategories.isNotEmpty()) {
        InfoCard(stringResource(R.string.grammar_tenses)) {
            Chips(guide.relatedCategories.map { it.nameEs }, R.string.grammar_open_tense) {
                navigation.onOpenTense(guide.relatedCategories[it])
            }
        }
    }
}

/** Whether the questions of the guide come back, and when the next ones do. */
@Composable
private fun GapReviews(reviews: GuideReviews, isTracked: Boolean, onChange: (Boolean) -> Unit) {
    SwitchRow(R.string.grammar_track, isTracked, onChange)
    val nextDueDay = reviews.nextDueDay
    Quiet(
        when {
            reviews.waiting > 0 -> waitingQuestions(reviews.waiting)
            nextDueDay != null -> stringResource(R.string.gap_quiz_next_day, polishDay(nextDueDay))
            else -> stringResource(
                polishPlural(reviews.new, R.string.gap_quiz_new_one, R.string.gap_quiz_new_few, R.string.gap_quiz_new_many), reviews.new,
            )
        },
    )
}

/** E.g. *Na dziś: 4 pytania*. */
@Composable
internal fun waitingQuestions(count: Int): String = stringResource(
    polishPlural(count, R.string.gap_quiz_waiting_one, R.string.gap_quiz_waiting_few, R.string.gap_quiz_waiting_many), count,
)

/** The way to every section, in one line that scrolls sideways, or in more lines when the text is enlarged. */
@Composable
private fun SectionChips(sections: List<GrammarSection>, onJump: (GrammarSection) -> Unit) {
    val chips = @Composable {
        for (section in sections) {
            val label = stringResource(R.string.grammar_jump_to_section, section.titlePl)
            Chip(AnnotatedString(section.titlePl), AnnotatedString(label)) { onJump(section) }
        }
    }
    if (LocalDensity.current.fontScale > STACKING_SCALE) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { chips() }
    } else {
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) { chips() }
    }
}

/** A screen reader hears [spoken] instead of [name]. */
@Composable
private fun Chip(name: AnnotatedString, spoken: AnnotatedString, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) { Text(name, Modifier.clearAndSetSemantics { text = spoken }) }
}

/** Exercises with cards or sentences about this guide. Nothing at all without any. */
@Composable
private fun ExercisesCard(guideId: String, navigation: GrammarNavigation) {
    val hasAlly = ExerciseGuideLinks.allyCuesForGuide(guideId).isNotEmpty()
    val hasDomino = ExerciseGuideLinks.dominoTemplatesForGuide(guideId).isNotEmpty()
    if (!hasAlly && !hasDomino) return
    InfoCard(stringResource(R.string.grammar_practice_exercises)) {
        if (hasAlly) SideButton(stringResource(R.string.ally_title), { navigation.onOpenAlly(guideId) })
        if (hasDomino) SideButton(stringResource(R.string.domino_title), { navigation.onOpenDomino(guideId) })
    }
}

/** Spanish names as buttons. A screen reader hears [spoken] with the name in it. */
@Composable
private fun Chips(names: List<String>, @StringRes spoken: Int, onOpen: (index: Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        names.forEachIndexed { index, name ->
            Chip(spanish(name), spanishInPolish(spoken, name)) { onOpen(index) }
        }
    }
}

/** There is a button only for what really works now. */
@Composable
private fun QuizCard(
    quiz: GrammarBlock.InlineQuizRef,
    offer: QuizOffer,
    failed: Boolean,
    actions: GrammarGuideActions,
    navigation: GrammarNavigation,
) {
    Text(quiz.titlePl)
    when (offer) {
        QuizOffer.AfterRound -> Quiet(stringResource(R.string.grammar_quiz_after_round))
        QuizOffer.NotImported -> {
            Quiet(stringResource(R.string.grammar_quiz_missing))
            SideButton(stringResource(R.string.library_import), navigation.onImport)
        }
        QuizOffer.SwitchedOff -> Quiet(stringResource(R.string.grammar_quiz_switched_off))
        is QuizOffer.Ready -> {
            val label = polishPlural(
                offer.sentences, R.string.grammar_quiz_one, R.string.grammar_quiz_few, R.string.grammar_quiz_many,
            )
            MainButton(stringResource(label, offer.sentences), actions::startQuiz)
        }
        is QuizOffer.Done -> Quiet(stringResource(R.string.grammar_quiz_done, polishDay(offer.nextDueDay)))
        is QuizOffer.Open -> {
            Quiet(stringResource(R.string.grammar_quiz_open))
            SideButton(stringResource(R.string.quiz_resume, offer.question, offer.questions), navigation.onResumeQuiz)
        }
    }
    if (failed) SaveFailed()
}

@Composable
private fun SaveFailed() = Text(
    text = stringResource(R.string.today_save_failed),
    color = MaterialTheme.colorScheme.error,
    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
)

@Composable
private fun Quiet(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

private object NoActions : GrammarGuideActions {
    override fun listen(text: String) = Unit
    override fun stopListening() = Unit
    override fun startQuiz() = Unit
    override fun setRead(isRead: Boolean) = Unit
    override fun setTracked(isTracked: Boolean) = Unit
    override fun retry() = Unit
}

private val PreviewGuide = GrammarGuide(
    id = "ser-vs-estar", titlePl = "Ser vs estar", summaryPl = "Dwa czasowniki na jedno polskie „być”.", level = Level.A2,
    relatedVerbs = listOf("ser"), relatedCategories = listOf(VerbCategory.PRESENT), trust = ContentTrust.EXAMPLE,
    sections = listOf(
        GrammarSection(
            "wybor", "Od czego zależy wybór",
            listOf(
                GrammarBlock.ComparisonTable(
                    listOf(listOf(TextSpan("Z ser")), listOf(TextSpan("Z estar"))),
                    listOf(listOf(listOf(TextSpan("nudny")), listOf(TextSpan("znudzony")))),
                ),
                GrammarBlock.Callout(CalloutKind.TRAP, "Miejsce wydarzenia", listOf(TextSpan("Koncert to ser."))),
                GrammarBlock.ExampleList(listOf(GrammarExample("Mi hermano es listo.", 11, 19, "Mój brat jest bystry.", "Cecha."))),
                GrammarBlock.InlineQuizRef("Ser czy estar?", "Ser vs estar", listOf("a")),
            ),
        ),
    ),
)

@Preview(locale = "pl", heightDp = 1200)
@Composable
private fun GrammarGuidePreview() {
    val state = GrammarGuideState(GrammarContent.Ready(PreviewGuide, emptyList(), QuizOffer.Ready(5)), canListen = true)
    SpanigationTheme(darkTheme = false) { GrammarGuideScreen(state, NoActions, GrammarNavigation(), emptyList(), R.string.grammar_back) }
}

@Preview(locale = "pl", widthDp = 320, heightDp = 2000, fontScale = 2f)
@Composable
private fun GrammarGuideLargeTextPreview() {
    val state = GrammarGuideState(GrammarContent.Ready(PreviewGuide, emptyList(), QuizOffer.NotImported))
    SpanigationTheme(darkTheme = true) { GrammarGuideScreen(state, NoActions, GrammarNavigation(), emptyList(), R.string.grammar_back) }
}
