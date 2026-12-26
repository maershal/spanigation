package io.github.maershal.spanigation.ui.grammar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.domain.grammar.SceneArt
import io.github.maershal.spanigation.ui.theme.LocalPalette
import io.github.maershal.spanigation.ui.theme.Palette

/** What a part of a drawing stands for, which gives it its colour. */
private enum class Ink {
    /** The one who acts or receives, and every arrow. */
    PERSON,

    /** The thing that the sentence is about, and the present moment. */
    THING,

    /** Everything around. */
    PLACE,

    /** The inside of a place. */
    INSIDE,

    /** A sheet of paper. */
    PAPER,

    /** Lines on a [THING]. */
    ON_THING;

    fun color(palette: Palette): Color = when (this) {
        PERSON -> palette.primary
        THING -> palette.accent
        PLACE -> palette.secondaryText
        INSIDE -> palette.selection
        PAPER -> palette.card
        ON_THING -> palette.onAccent
    }
}

/** A part given as an SVG path. Without a [stroke] it is filled. */
private class Part(path: String, val ink: Ink, val stroke: Float? = null, val dash: Float? = null, val hasRoundEnds: Boolean = true) {
    val path: Path = PathParser().parsePathString(path).toPath()
}

/** Sizes are in dp. A wide drawing is scaled to the width of its card. */
private class Drawing(val width: Float, val height: Float, val parts: List<Part>)

private const val WIDE = 306f
private const val NARROW = 120f
private const val NARROW_HEIGHT = 72f

/** Where the present lies in drawings along an axis: under its name above them. */
private const val NOW_AT_END = 288f
private const val NOW_IN_MIDDLE = WIDE / 2

/** Only for the eye: the texts next to it say the same. */
@Composable
internal fun SceneDrawing(art: SceneArt, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val drawing = remember(art) { drawingOf(art) }
    val size = with(drawing) {
        if (art.isWide) Modifier.fillMaxWidth().aspectRatio(width / height) else Modifier.size(width.dp, height.dp)
    }
    Canvas(modifier.then(size)) {
        scale(this.size.width / drawing.width, pivot = Offset.Zero) {
            for (part in drawing.parts) {
                val style = part.stroke?.let { width ->
                    Stroke(
                        width = width,
                        cap = if (part.hasRoundEnds) StrokeCap.Round else StrokeCap.Butt,
                        join = StrokeJoin.Round,
                        pathEffect = part.dash?.let { PathEffect.dashPathEffect(floatArrayOf(it, it)) },
                    )
                }
                drawPath(part.path, part.ink.color(palette), style = style ?: Fill)
            }
        }
    }
}

private fun wide(height: Float, vararg parts: List<Part>) = Drawing(WIDE, height, parts.toList().flatten())

private fun narrow(vararg parts: List<Part>) = Drawing(NARROW, NARROW_HEIGHT, parts.toList().flatten())

private fun drawingOf(art: SceneArt): Drawing = when (art) {
    SceneArt.TOWARDS_PARK -> wide(62f, person(16, 58), arrow(38, 158, 40), park(174), trees(30))
    SceneArt.THROUGH_PARK -> wide(
        62f, person(16, 58), park(86), trees(24, left = 86),
        filled(Ink.PERSON, arrowhead(294, 48)),
        line(Ink.PERSON, "M38 44C80 34 110 54 150 48S230 38 286 47", 3.5f),
    )
    SceneArt.SINCE_MOMENT -> wide(28f, bar(70), filled(Ink.THING, circle(80, 14, 6)), now(NOW_AT_END, 28))
    SceneArt.SINCE_LENGTH -> wide(
        40f, bar(24), line(Ink.PLACE, "M25 30v7H${NOW_AT_END - 3}v-7", 2f), now(NOW_AT_END, 40),
    )
    SceneArt.AGO -> wide(
        28f, filled(Ink.PERSON, circle(34, 14, 9)), dashed("M54 14H${NOW_AT_END - 8}"), now(NOW_AT_END, 28),
    )
    SceneArt.COFFEE_TO_ME -> wide(56f, cup(60f, 34f), arrow(100, 212, 32), person(244, 52))
    SceneArt.BOOK_TO_ANA -> wide(
        56f, person(28, 52, Ink.PLACE), arrow(52, 108, 32), book(148, 32), arrow(184, 240, 32), person(276, 52),
    )
    SceneArt.RAIN_POSSIBLE -> wide(48f, now(NOW_IN_MIDDLE, 48), filled(Ink.PERSON, cloud(248)), line(Ink.PERSON, rain(248), 3f))
    SceneArt.RAIN_IMAGINED -> wide(48f, now(NOW_IN_MIDDLE, 48), dashed(cloud(248)), line(Ink.PLACE, rain(248), 2f))
    SceneArt.RAIN_PAST -> wide(48f, now(NOW_IN_MIDDLE, 48), dashed(cloud(58)), line(Ink.PLACE, rain(58), 2f))
    SceneArt.HOUSE -> narrow(filled(Ink.THING, house(38, 70, 44, 28)))
    SceneArt.HOUSES -> narrow(filled(Ink.THING, house(0, 70, 36, 24)), filled(Ink.THING, house(42, 70, 36, 24)), filled(Ink.THING, house(84, 70, 36, 24)))
    SceneArt.INTO_HOUSE -> narrow(place(house(65, 70, 54, 42)), person(12, 70), arrow(28, 54, 50))
    SceneArt.IN_HOUSE -> narrow(place(house(28, 71, 64, 46)), person(60, 68))
    SceneArt.OUT_OF_HOUSE -> narrow(place(house(1, 70, 54, 42)), arrow(44, 86, 50), person(107, 70))
    SceneArt.TOGETHER -> narrow(person(24, 70), person(64, 70, Ink.PLACE), person(96, 70, Ink.PLACE))
    SceneArt.BUILDING -> narrow(
        theatre(),
        filled(Ink.THING, "M60 0a10 10 0 0 1 10 10c0 7 -10 13 -10 13s-10 -6 -10 -13a10 10 0 0 1 10 -10z"),
        filled(Ink.PAPER, circle(60, 10, 3.5f)),
    )
    SceneArt.CONCERT -> narrow(
        theatre(),
        line(Ink.THING, "M50 16v-13l20 -3v13", 2.5f),
        filled(Ink.THING, circle(46.5f, 16f, 4f) + circle(66.5f, 13f, 4f)),
    )
    SceneArt.BREAD -> narrow(
        filled(Ink.THING, "M26 50a14 14 0 0 1 4 -27h60a14 14 0 0 1 4 27z"),
        line(Ink.ON_THING, "M44 29l6 14M60 29l6 14M76 29l6 14", 2f),
    )
    SceneArt.CAN -> narrow(
        filled(Ink.PERSON, "M43 14h34v44a5 5 0 0 1 -5 5h-24a5 5 0 0 1 -5 -5z"),
        filled(Ink.THING, "M43 28h34v18h-34z"),
        filled(Ink.PLACE, "M43 14a17 5 0 1 0 34 0a17 5 0 1 0 -34 0z"),
    )
    SceneArt.BEND -> {
        val road = "M30 66C30 28 58 32 64 30S88 24 88 6"
        narrow(
            listOf(Part(road, Ink.PLACE, 18f, hasRoundEnds = false)),
            listOf(Part(road, Ink.THING, 2f, dash = 7f, hasRoundEnds = false)),
        )
    }
    SceneArt.SIGNATURE -> narrow(
        filled(Ink.PAPER, "M30 12h60a6 6 0 0 1 6 6v36a6 6 0 0 1 -6 6h-60a6 6 0 0 1 -6 -6v-36a6 6 0 0 1 6 -6z"),
        line(Ink.PERSON, "M36 44c6 -30 14 -26 8 -6c-3 14 6 -10 11 -8c4 2 -4 12 2 10s8 -14 12 -10s-4 12 14 4", 2.5f),
        line(Ink.PLACE, "M34 52h52", 1f),
    )
    SceneArt.FOLDER -> narrow(filled(Ink.THING, "M28 58v-42h22l7 8h35v34z"), filled(Ink.PERSON, "M28 58l8 -24h64l-8 24z"))
    SceneArt.CLOTHES -> narrow(
        filled(Ink.PERSON, "M26 16q10 8 20 0l17 10l-7 13l-7 -4v22h-26v-22l-7 4l-7 -13z"),
        filled(Ink.THING, "M74 16h30l4 41h-13l-6 -25l-6 25h-13z"),
    )
}

private fun filled(ink: Ink, path: String) = listOf(Part(path, ink))

private fun line(ink: Ink, path: String, width: Float) = listOf(Part(path, ink, width))

private fun dashed(path: String) = listOf(Part(path, Ink.PLACE, 2f, dash = 5f))

private fun place(path: String) = filled(Ink.INSIDE, path) + line(Ink.PLACE, path, 1.5f)

/** Drawn clockwise like every other part, because parts that overlap the other way round would leave a hole. */
private fun circle(x: Number, y: Number, radius: Number): String {
    val r = radius.toFloat()
    return "M${x.toFloat() - r} ${y}a$r $r 0 1 1 ${2 * r} 0a$r $r 0 1 1 ${-2 * r} 0z"
}

/** 44 high, standing on [y]. */
private fun person(x: Int, y: Int, ink: Ink = Ink.PERSON) =
    filled(ink, circle(x, y - 36, 8) + "M${x - 12} ${y}v-10a12 12 0 0 1 24 0v10z")

private fun arrowhead(x: Int, y: Int) = "M${x - 12} ${y - 7}l13 7l-13 7z"

private fun arrow(from: Int, to: Int, y: Int) =
    line(Ink.PERSON, "M$from ${y}H${to - 10}", 3.5f) + filled(Ink.PERSON, arrowhead(to, y))

private fun house(x: Int, y: Int, width: Int, wall: Int) =
    "M$x ${y}v-${wall}l${width / 2} -${width * 2 / 5}l${width / 2} ${width * 2 / 5}v${wall}z"

private fun park(x: Int) = place("M${x + 14} 2h92a14 14 0 0 1 14 14v30a14 14 0 0 1 -14 14h-92a14 14 0 0 1 -14 -14v-30a14 14 0 0 1 14 -14z")

private fun trees(y: Int, left: Int = 174) = listOf(24, 60, 96).flatMap { x ->
    filled(Ink.PLACE, circle(left + x, y - 6, 10) + "M${left + x - 2} ${y}h4v13h-4z")
}

/** Something that has lasted from [start] until now. */
private fun bar(start: Int) = filled(Ink.PERSON, "M${start + 10} 4H${NOW_AT_END}v20H${start + 10}a10 10 0 0 1 0 -20z")

private fun now(x: Float, height: Int) = line(Ink.THING, "M$x 1.5V${height - 1.5f}", 3f)

private fun cup(x: Float, y: Float) =
    filled(Ink.THING, "M${x - 17} ${y - 13}h30v14a11 11 0 0 1 -11 11h-8a11 11 0 0 1 -11 -11z") +
        line(Ink.THING, "M${x + 13} ${y - 9}h4a6 6 0 0 1 0 12h-4M${x - 9} ${y - 19}q-4 -5 0 -10M${x + 3} ${y - 19}q-4 -5 0 -10", 3f)

private fun book(x: Int, y: Int) =
    filled(Ink.THING, "M${x - 18} ${y - 12}q10 -4 18 1q8 -5 18 -1v24q-10 -4 -18 1q-8 -5 -18 -1z") +
        line(Ink.ON_THING, "M$x ${y - 11}v24", 2f)

private fun cloud(x: Int) = "M${x - 20} 31a10 10 0 0 1 1 -20a14 14 0 0 1 26 -3a11.500 11.500 0 0 1 11 23z"

private fun rain(x: Int) = "M${x - 12} 38l-3 7M$x 38l-3 7M${x + 12} 38l-3 7"

private fun theatre() = place("M18 40l42 -20l42 20z") +
    filled(Ink.PLACE, "M18 66h84v6h-84z" + listOf(25, 45, 65, 85).joinToString("") { "M$it 42h10v22h-10z" })
