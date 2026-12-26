package io.github.maershal.spanigation.ui.grammar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.grammar.BorderSide
import io.github.maershal.spanigation.domain.grammar.Branch
import io.github.maershal.spanigation.domain.grammar.GrammarBlock
import io.github.maershal.spanigation.domain.grammar.PictureContent
import io.github.maershal.spanigation.domain.grammar.PictureScene
import io.github.maershal.spanigation.domain.grammar.SceneArt
import io.github.maershal.spanigation.domain.grammar.SceneAxis
import io.github.maershal.spanigation.domain.grammar.SyllableWord
import io.github.maershal.spanigation.domain.grammar.TextSpan
import io.github.maershal.spanigation.domain.grammar.TileTone
import io.github.maershal.spanigation.domain.grammar.WordTile
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.SpanishLocale
import io.github.maershal.spanigation.ui.fitInOneRow
import io.github.maershal.spanigation.ui.practice.STACKING_SCALE
import io.github.maershal.spanigation.ui.practice.spanishInPolish
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.textWidth
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.SpanigationTheme

private val GAP = 8.dp
private val TILE_GAP = 6.dp
private val TILE_PADDING = 12.dp
private val TILE_SHAPE = RoundedCornerShape(10.dp)

/** The column of the second word of a border is wider, because the border leaves it fewer of them. */
private const val SECOND_SIDE_WEIGHT = 1.3f

/** A drawing with its texts. A screen reader hears only the texts, scene by scene. */
@Composable
internal fun PictureBlock(picture: GrammarBlock.Picture) {
    Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
        Text(picture.titlePl, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        when (val content = picture.content) {
            is PictureContent.Scenes -> Scenes(content)
            is PictureContent.Syllables -> Syllables(content)
            is PictureContent.Branches -> Branches(content)
            is PictureContent.Border -> Border(content)
        }
    }
}

private val isEnlarged: Boolean @Composable get() = LocalDensity.current.fontScale > STACKING_SCALE

@Composable
private fun Panel(modifier: Modifier = Modifier, isCentered: Boolean = true, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier = modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.background, MaterialTheme.shapes.small)
        .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    horizontalAlignment = if (isCentered) Alignment.CenterHorizontally else Alignment.Start,
    content = content,
)

@Composable
private fun Quiet(text: String, modifier: Modifier = Modifier, isCentered: Boolean = true) = Text(
    text = text,
    modifier = modifier,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = if (isCentered) TextAlign.Center else TextAlign.Start,
)

/** A Spanish sentence with its bold pieces marked by weight, colour and a line. */
@Composable
private fun Sentence(text: List<TextSpan>, isCentered: Boolean = true) {
    val mark = SpanStyle(MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)
    Text(
        text = buildAnnotatedString {
            for (span in text) {
                val style = if (span.isBold) mark else SpanStyle()
                withStyle(if (span.isSpanish) style.copy(localeList = SpanishLocale) else style) { append(span.text) }
            }
        },
        style = MaterialTheme.typography.titleMedium,
        textAlign = if (isCentered) TextAlign.Center else TextAlign.Start,
    )
}

// Scenes

@Composable
private fun Scenes(content: PictureContent.Scenes) {
    content.axis?.let { AxisNames(it) }
    var index = 0
    while (index < content.scenes.size) {
        val scene = content.scenes[index]
        val next = content.scenes.getOrNull(index + 1)
        if (!isEnlarged && next != null && scene.isNarrow && next.isNarrow) {
            Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(GAP)) {
                Scene(scene, Modifier.weight(1f).fillMaxHeight())
                Scene(next, Modifier.weight(1f).fillMaxHeight())
            }
            index += 2
        } else {
            Scene(scene)
            index++
        }
    }
}

private val PictureScene.isNarrow: Boolean get() = art?.isWide == false

/** Stand over the drawings. Left out when they do not fit, because the sentences tell the time as well. */
@Composable
private fun AxisNames(axis: SceneAxis) {
    val style = MaterialTheme.typography.bodyMedium
    BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
        val names = listOfNotNull(axis.beforePl, axis.nowPl, axis.afterPl)
        if (!fitInOneRow(names, style, maxWidth, GAP, 2.dp)) return@BoxWithConstraints
        Row(verticalAlignment = Alignment.CenterVertically) {
            Quiet(axis.beforePl, Modifier.weight(1f), isCentered = false)
            val palette = LocalPalette.current
            Text(
                text = axis.nowPl,
                modifier = Modifier.background(palette.accent, RoundedCornerShape(13.dp)).padding(horizontal = 10.dp, vertical = 2.dp),
                color = palette.onAccent,
                style = style,
                fontWeight = FontWeight.Bold,
            )
            axis.afterPl?.let { name ->
                Box(Modifier.weight(1f), Alignment.CenterEnd) { Quiet(name) }
            }
        }
    }
}

@Composable
private fun Scene(scene: PictureScene, modifier: Modifier = Modifier) {
    val spoken = spokenScene(scene)
    val art = scene.art
    // Such a drawing continues the sentence, and any other comes before it.
    val isBelow = art?.isWide == true && scene.tiles.isEmpty()
    Panel(modifier.clearAndSetSemantics { text = spoken }, isCentered = !isBelow) {
        if (art != null && !isBelow) SceneDrawing(art, Modifier.padding(bottom = 4.dp))
        scene.labelPl?.let { Quiet(it, isCentered = !isBelow) }
        if (scene.tiles.isNotEmpty()) Tiles(scene.tiles, scene.becomes)
        if (scene.text.isNotEmpty()) Sentence(scene.text, isCentered = !isBelow)
        Quiet(scene.pl, isCentered = !isBelow)
        if (art != null && isBelow) SceneDrawing(art, Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun spokenScene(scene: PictureScene): AnnotatedString {
    fun List<WordTile>.joined() = joinToString(" ") { it.text }
    val tiles = when {
        scene.tiles.isEmpty() -> null
        scene.becomes.isEmpty() -> spanish(scene.tiles.joined())
        else -> spanishInPolish(R.string.picture_becomes, scene.tiles.joined(), scene.becomes.joined())
    }
    return sentences(listOfNotNull(scene.labelPl?.let(::AnnotatedString), tiles, scene.text.annotated(), AnnotatedString(scene.pl)))
}

/** One after another, with a pause between them. */
private fun sentences(texts: List<AnnotatedString>): AnnotatedString = buildAnnotatedString {
    for (part in texts.filter { it.isNotEmpty() }) {
        if (length > 0) append(if (toAnnotatedString().last() in ".?!…") " " else ". ")
        append(part)
    }
}

/** What the tiles turn into stays in one line together with its arrow. */
@Composable
private fun Tiles(tiles: List<WordTile>, becomes: List<WordTile>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(TILE_GAP, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(TILE_GAP),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        for (tile in tiles) Tile(tile.text, tile.tone)
        if (becomes.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(TILE_GAP), verticalAlignment = Alignment.CenterVertically) {
                BecomesArrow()
                for (tile in becomes) Tile(tile.text, tile.tone)
            }
        }
    }
}

@Composable
private fun BecomesArrow() {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(32.dp, 14.dp)) {
        val end = Offset(size.width - 2.dp.toPx(), center.y)
        val wing = 6.dp.toPx()
        val starts = listOf(Offset(2.dp.toPx(), center.y), Offset(end.x - wing, center.y - wing), Offset(end.x - wing, center.y + wing))
        for (start in starts) drawLine(color, start, end, 3.dp.toPx(), StrokeCap.Round)
    }
}

/** [plain] is the surface of a tile without a colour, which has to differ from the one under it. */
@Composable
private fun Tile(word: String, tone: TileTone, modifier: Modifier = Modifier, plain: Color = MaterialTheme.colorScheme.surface) {
    val palette = LocalPalette.current
    val (surface, color) = when (tone) {
        TileTone.PLAIN -> plain to palette.text
        TileTone.PERSON -> palette.primary to palette.onPrimary
        TileTone.THING -> palette.accent to palette.onAccent
    }
    Text(
        text = spanish(word),
        modifier = modifier.background(surface, TILE_SHAPE).padding(horizontal = TILE_PADDING, vertical = 6.dp),
        color = color,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
}

// Syllables

@Composable
private fun Syllables(content: PictureContent.Syllables) {
    val words = content.groups.flatMap { it.words }
    val bold = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
    val tile = textWidth(words.flatMap { it.syllables }.maxBy { it.length }, bold) + TILE_PADDING * 2 + 4.dp
    // A label may take more lines, but none of its words may break.
    val label = textWidth(words.flatMap { it.labelPl.split(' ') }.maxBy { it.length }, MaterialTheme.typography.bodyMedium)
    val columns = words.maxOf { it.syllables.size }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val isInRow = label + (tile + TILE_GAP) * columns <= maxWidth
        Column(verticalArrangement = Arrangement.spacedBy(TILE_GAP)) {
            content.groups.forEachIndexed { index, group ->
                Text(
                    text = group.titlePl,
                    modifier = Modifier.padding(top = if (index == 0) 0.dp else 8.dp),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium,
                )
                for (word in group.words) SyllableRow(word, tile, isInRow)
            }
        }
    }
}

/** Every word ends at the right edge, because the stress is counted from the end. */
@Composable
private fun SyllableRow(word: SyllableWord, tile: Dp, isInRow: Boolean) {
    val stress = spanishInPolish(R.string.picture_stress, word.word, word.syllables[word.stressed])
    val spoken = sentences(listOf(AnnotatedString(word.labelPl), stress))
    val semantics = Modifier.fillMaxWidth().clearAndSetSemantics { text = spoken }
    val tiles = @Composable {
        Row(horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
            word.syllables.forEachIndexed { index, syllable ->
                val tone = when {
                    index != word.stressed -> TileTone.PLAIN
                    word.isMarked -> TileTone.THING
                    else -> TileTone.PERSON
                }
                Tile(syllable, tone, Modifier.width(tile), plain = MaterialTheme.colorScheme.background)
            }
        }
    }
    if (isInRow) {
        Row(semantics, verticalAlignment = Alignment.CenterVertically) {
            Quiet(word.labelPl, Modifier.weight(1f), isCentered = false)
            tiles()
        }
    } else {
        Column(semantics, horizontalAlignment = Alignment.End) {
            Quiet(word.labelPl, Modifier.fillMaxWidth(), isCentered = false)
            tiles()
        }
    }
}

// Branches

@Composable
private fun Branches(content: PictureContent.Branches) {
    val palette = LocalPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.hero, MaterialTheme.shapes.small)
            .semantics(mergeDescendants = true) {}
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(content.startPl, color = palette.onHero, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(content.questionPl, color = palette.onHero, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
    if (isEnlarged) {
        for (branch in content.branches) BranchColumn(branch, Modifier.fillMaxWidth())
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(GAP)) {
            for (branch in content.branches) BranchColumn(branch, Modifier.weight(1f))
        }
    }
}

@Composable
private fun BranchColumn(branch: Branch, modifier: Modifier) {
    val line = MaterialTheme.colorScheme.outline
    Column(modifier, Arrangement.spacedBy(GAP), Alignment.CenterHorizontally) {
        // Joins the answer to the question above it.
        Canvas(Modifier.size(2.dp, 10.dp)) { drawRect(line) }
        Tile(branch.answer, TileTone.THING, Modifier.fillMaxWidth())
        for (case in branch.cases) {
            Panel(Modifier.semantics(mergeDescendants = true) {}) {
                Quiet(case.labelPl)
                Sentence(case.text)
            }
        }
        Quiet(branch.notePl)
    }
}

// Border

@Composable
private fun Border(content: PictureContent.Border) {
    val texts = content.sides.map { side ->
        val uses = side.uses.map { AnnotatedString("${it.wordPl} ${it.itemsPl.joinToString()}") }
        val example = side.example.annotated()
        sentences(listOf(spanish(side.word), AnnotatedString(side.notePl)) + uses + example)
    }
    val spoken = sentences(texts)
    BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics { text = spoken }) {
        val style = MaterialTheme.typography.bodyMedium
        val (first, second) = content.sides
        val weight = first.uses.size + second.uses.size * SECOND_SIDE_WEIGHT
        val column = (maxWidth - TILE_GAP * (first.uses.size + second.uses.size - 1)) / weight
        val fits = fitsIn(first, column, style) && fitsIn(second, column * SECOND_SIDE_WEIGHT, style)
        if (fits) BorderColumns(first, second, column) else StackedBorder(content.sides)
    }
}

/** Whether every word of [side] fits in its [column]. */
@Composable
private fun fitsIn(side: BorderSide, column: Dp, style: TextStyle): Boolean {
    val bold = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
    val wide = column * side.uses.size + TILE_GAP * (side.uses.size - 1)
    return fitInOneRow(side.uses.flatMap { it.itemsPl }, style, column, 0.dp, 0.dp, columns = 1) &&
        fitInOneRow(side.uses.map { it.wordPl }, bold, column, 0.dp, 0.dp, columns = 1) &&
        fitInOneRow(side.notePl.split(' '), style, wide, 0.dp, 0.dp, columns = 1) &&
        fitInOneRow(listOf(side.word), bold, wide, 0.dp, 4.dp)
}

@Composable
private fun BorderColumns(first: BorderSide, second: BorderSide, column: Dp) {
    val background = MaterialTheme.colorScheme.background
    val sides = listOf(first to column, second to column * SECOND_SIDE_WEIGHT)
    // A word on both sides of the border is written once.
    val words = sides.flatMap { (side, width) -> side.uses.map { it.wordPl to width } }.fold(emptyList<Pair<String, Dp>>()) { all, (word, width) ->
        val last = all.lastOrNull()
        if (last?.first == word) all.dropLast(1) + (word to last.second + TILE_GAP + width) else all + (word to width)
    }
    Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
        Row(horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
            for ((word, width) in words) {
                Text(
                    text = word,
                    modifier = Modifier.width(width).background(background, TILE_SHAPE).padding(vertical = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }
        }
        val line = MaterialTheme.colorScheme.outline
        val border = column * first.uses.size + TILE_GAP * (first.uses.size - 0.5f)
        Column(
            modifier = Modifier.drawBehind {
                val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
                drawLine(line, Offset(border.toPx(), 0f), Offset(border.toPx(), size.height), 2.dp.toPx(), pathEffect = dash)
            },
            verticalArrangement = Arrangement.spacedBy(GAP),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                for ((side, width) in sides) for (use in side.uses) {
                    Column(Modifier.width(width), horizontalAlignment = Alignment.CenterHorizontally) {
                        for (item in use.itemsPl) Text(item, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                sides.forEachIndexed { index, (side, width) ->
                    val whole = width * side.uses.size + TILE_GAP * (side.uses.size - 1)
                    Column(Modifier.width(whole), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) { SideTexts(side, index) }
                }
            }
        }
    }
}

@Composable
private fun SideTexts(side: BorderSide, index: Int) {
    val palette = LocalPalette.current
    Text(
        text = spanish(side.word),
        modifier = Modifier
            .fillMaxWidth()
            .background(if (index == 0) palette.primary else palette.accent, TILE_SHAPE)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        color = if (index == 0) palette.onPrimary else palette.onAccent,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
    Quiet(side.notePl)
    Sentence(side.example)
}

@Composable
private fun StackedBorder(sides: List<BorderSide>) {
    Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
        sides.forEachIndexed { index, side ->
            Panel {
                SideTexts(side, index)
                for (use in side.uses) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(use.wordPl) }
                            append(" ${use.itemsPl.joinToString()}")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

private val PreviewPicture = GrammarBlock.Picture(
    "Do celu czy przez środek",
    PictureContent.Scenes(
        listOf(
            PictureScene("Idę w stronę parku.", SceneArt.TOWARDS_PARK, text = listOf(TextSpan("Voy para el parque.", isSpanish = true))),
            PictureScene("chleb", SceneArt.BREAD, text = listOf(TextSpan("el pan", isSpanish = true))),
            PictureScene("puszka", SceneArt.CAN, text = listOf(TextSpan("la lata", isSpanish = true))),
        ),
    ),
)

@Preview(locale = "pl")
@Composable
private fun PicturePreview() = SpanigationTheme(darkTheme = false) { InfoCard { PictureBlock(PreviewPicture) } }

@Preview(locale = "pl", widthDp = 320, fontScale = 2f)
@Composable
private fun PictureLargeTextPreview() = SpanigationTheme(darkTheme = true) { InfoCard { PictureBlock(PreviewPicture) } }
