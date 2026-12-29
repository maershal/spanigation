package io.github.maershal.spanigation.ui.story

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.story.StoryLine
import io.github.maershal.spanigation.domain.story.StoryQuestion
import io.github.maershal.spanigation.domain.story.StoryRun
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.grammar.DraftLabel
import io.github.maershal.spanigation.ui.practice.ListenButton
import io.github.maershal.spanigation.ui.practice.SideBySide
import io.github.maershal.spanigation.ui.progress.ShareBar
import io.github.maershal.spanigation.ui.pronounsLabel
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.theme.LocalPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads the encoded picture of a scene. */
typealias PictureSource = suspend (storyId: String, sceneId: String) -> ByteArray

/** An episode: scenes that go on once their gaps are filled, then questions about them, then a summary. */
@Composable
fun StoryScreen(state: StoryState, actions: StoryActions, picture: PictureSource, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val run = state.run
    // Every page starts at its top.
    key(run?.page) {
        ScreenColumn(modifier, spacing = 12.dp) {
            ScreenHeader(
                title = if (run == null) stringResource(R.string.story_title) else stringResource(R.string.story_episode, run.story.milestone),
                backLabel = R.string.story_back,
                onBack = onBack,
            )
            if (run != null && run.story.trust != ContentTrust.APPROVED) DraftLabel()
            val question = run?.question
            when {
                state.failed -> {
                    Text(
                        text = stringResource(R.string.story_failed),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    SideButton(stringResource(R.string.practice_retry), actions::retry)
                }
                run == null -> Unit
                run.scene != null -> Scene(run, state, actions, picture)
                question != null -> Question(run, question, actions)
                else -> Summary(run, actions, onBack)
            }
        }
    }
}

@Composable
private fun Scene(run: StoryRun, state: StoryState, actions: StoryActions, picture: PictureSource) {
    val scene = run.scene ?: return
    val focus = remember { FocusRequester() }
    if (run.page == 0) {
        Column {
            Text(spanish(run.story.titleEs), style = MaterialTheme.typography.titleLarge)
            Text(run.story.titlePl, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Place(run, stringResource(R.string.story_scene, run.page + 1, run.story.scenes.size))
    ScenePicture(run.story.id, scene.id, picture, Modifier.clip(MaterialTheme.shapes.medium))
    Text(
        text = scene.placePl,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.focusRequester(focus).focusable().semantics { heading() },
    )
    if (run.page == 0) {
        Text(
            text = stringResource(R.string.story_tap_line),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val listen = if (state.canListen) actions::listen else null
    val speakers = run.story.scenes.flatMap { it.lines }.mapNotNull { it.speaker }.distinct()
    for (line in run.shownLines) {
        key(line.id) {
            if (line == run.openLine) {
                OpenLine(line, state.lemmas[line.gap?.slot?.verbId].orEmpty(), run.options.getValue(line.id), speakers, actions)
            } else {
                ReadLine(line, run.choices[line.id], run.isRight(line), speakers, listen)
            }
        }
    }
    if (run.canGoOn) {
        if (listen != null) {
            SideButton(
                text = stringResource(R.string.story_listen_scene),
                onClick = { listen(scene.lines.joinToString(" ") { it.wholeEs }) },
                icon = R.drawable.ic_volume,
            )
        }
        val isLast = run.page == run.story.scenes.lastIndex
        MainButton(stringResource(if (isLast) R.string.story_to_questions else R.string.practice_next), { actions.next(run.page) })
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
private fun Place(run: StoryRun, label: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        ShareBar(run.page + 1, run.story.scenes.size + run.story.questions.size)
    }
}

/** Decorative: the place and the lines below say what happens. */
@Composable
internal fun ScenePicture(storyId: String, sceneId: String, picture: PictureSource, modifier: Modifier = Modifier) {
    val bitmap by produceState<ImageBitmap?>(null, storyId, sceneId) {
        value = try {
            val bytes = picture(storyId, sceneId)
            withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The story can be read without it.
            null
        }
    }
    // Keeps the place of the picture, so nothing moves once it has been read.
    Box(modifier.fillMaxWidth().aspectRatio(16f / 9f).background(LocalPalette.current.selection)) {
        bitmap?.let { Image(it, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

/** The narrator takes the whole width. Of the others the first one speaks from the left and the rest from the right. */
@Composable
private fun Bubble(line: StoryLine, speakers: List<String>, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val palette = LocalPalette.current
    val speaker = line.speaker
    val isLeft = speaker == null || speakers.indexOf(speaker) == 0
    Box(Modifier.fillMaxWidth().padding(start = if (isLeft) 0.dp else 32.dp, end = if (isLeft && speaker != null) 32.dp else 0.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = when {
                speaker == null -> palette.background
                isLeft -> palette.card
                else -> palette.selection
            },
            border = if (speaker == null) BorderStroke(1.dp, palette.primary.copy(alpha = 0.25f)) else null,
        ) {
            Column(modifier.padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 12.dp), Arrangement.spacedBy(4.dp)) {
                if (speaker != null) {
                    Text(spanish(speaker), style = MaterialTheme.typography.labelLarge, color = palette.primary)
                }
                content()
            }
        }
    }
}

/** A tap shows or hides the translation. */
@Composable
private fun ReadLine(line: StoryLine, choice: String?, isRight: Boolean?, speakers: List<String>, listen: ((String) -> Unit)?) {
    var isTranslated by rememberSaveable { mutableStateOf(false) }
    val palette = LocalPalette.current
    val label = stringResource(if (isTranslated) R.string.story_hide_translation else R.string.story_show_translation)
    Bubble(line, speakers, Modifier.clickable(onClickLabel = label, role = Role.Button) { isTranslated = !isTranslated }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (isRight == null) spanish(line.wholeEs) else filled(line),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            ListenButton(line.wholeEs, line.wholeEs, listen)
        }
        if (isTranslated) Text(line.pl, color = palette.secondaryText)
        val gap = line.gap
        if (isRight != null && gap != null) {
            Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                if (isRight) {
                    Text(stringResource(R.string.story_right), color = palette.success, fontWeight = FontWeight.Bold)
                } else {
                    Text(
                        text = buildAnnotatedString {
                            append(stringResource(R.string.story_wrong))
                            append(" ")
                            append(spanish(choice.orEmpty()))
                        },
                        color = palette.error,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(gap.whyPl, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun filled(line: StoryLine): AnnotatedString = buildAnnotatedString {
    append(spanish(line.before))
    withStyle(SpanStyle(LocalPalette.current.primary, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)) {
        append(spanish(line.gap?.answer.orEmpty()))
    }
    append(spanish(line.after))
}

@Composable
private fun OpenLine(line: StoryLine, lemma: String, options: List<String>, speakers: List<String>, actions: StoryActions) {
    val gapName = stringResource(R.string.quiz_gap)
    val spoken = buildAnnotatedString {
        append(spanish(line.before))
        append(gapName)
        append(spanish(line.after))
    }
    Bubble(line, speakers) {
        Text(
            text = spanish(line.textEs),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.clearAndSetSemantics { text = spoken },
        )
        val slot = line.gap?.slot
        if (slot != null) {
            Text(
                text = spanish(listOf(lemma, pronounsLabel(slot.category.pronouns(slot.person))).filter { it.isNotEmpty() }.joinToString(" · ")),
                style = MaterialTheme.typography.bodyMedium,
                color = LocalPalette.current.secondaryText,
            )
        }
    }
    // Long forms would break inside a word next to each other.
    if (options.all { it.length <= MAX_IN_ROW }) {
        SideBySide { itemModifier -> for (option in options) Option(spanish(option), itemModifier) { actions.choose(line.id, option) } }
    } else {
        for (option in options) Option(spanish(option), Modifier.fillMaxWidth()) { actions.choose(line.id, option) }
    }
}

private const val MAX_IN_ROW = 9

@Composable
private fun Option(text: AnnotatedString, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
    ) { Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center) }
}

@Composable
private fun Question(run: StoryRun, question: StoryQuestion, actions: StoryActions) {
    val palette = LocalPalette.current
    val focus = remember { FocusRequester() }
    val reply = run.replies[question.id]
    Place(run, stringResource(R.string.course_position, run.page - run.story.scenes.size + 1, run.story.questions.size))
    InfoCard {
        Text(
            text = spanish(question.textEs),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.focusRequester(focus).focusable().semantics { heading() },
        )
        if (reply != null) Text(question.pl, color = palette.secondaryText)
    }
    if (reply == null) {
        question.options.forEachIndexed { index, option ->
            Option(spanish(option), Modifier.fillMaxWidth()) { actions.reply(question.id, index) }
        }
    } else {
        val isRight = reply == question.correctIndex
        InfoCard {
            Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.padding(end = 8.dp).size(20.dp), tint = palette.success)
                    Text(spanish(question.options[question.correctIndex]), style = MaterialTheme.typography.titleMedium)
                }
                if (isRight) {
                    Text(stringResource(R.string.story_right), color = palette.success, fontWeight = FontWeight.Bold)
                } else {
                    Text(
                        text = buildAnnotatedString {
                            append(stringResource(R.string.story_wrong))
                            append(" ")
                            append(spanish(question.options[reply]))
                        },
                        color = palette.error,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(question.whyPl)
            }
        }
        MainButton(stringResource(R.string.practice_next), { actions.next(run.page) })
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
private fun Summary(run: StoryRun, actions: StoryActions, onBack: () -> Unit) {
    val focus = remember { FocusRequester() }
    InfoCard(title = stringResource(R.string.story_end)) {
        Column(Modifier.focusRequester(focus).focusable(), Arrangement.spacedBy(8.dp)) {
            val asked = run.askedLines.size
            if (asked > 0) {
                Text(stringResource(R.string.story_right_forms, asked - run.missedLines.size, asked), fontWeight = FontWeight.Bold)
            }
            Text(stringResource(R.string.story_right_replies, run.rightReplies, run.story.questions.size), fontWeight = FontWeight.Bold)
        }
        Text(stringResource(R.string.story_no_reviews), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (run.missedLines.isNotEmpty()) {
        InfoCard(title = stringResource(R.string.course_mistakes)) {
            run.missedLines.forEachIndexed { index, line ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
                    Text(filled(line))
                    Text(line.pl, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    MainButton(stringResource(R.string.story_to_milestone, run.story.milestone), onBack)
    SideButton(stringResource(R.string.story_again), actions::again)
    LaunchedEffect(Unit) { focus.requestFocus() }
}
