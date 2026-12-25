package io.github.maershal.spanigation.ui.theme

import androidx.compose.ui.graphics.Color

/** Colour roles from section C of the specification, independent of the wallpaper. */
data class Palette(
    val background: Color,
    val card: Color,
    val text: Color,
    val secondaryText: Color,
    /** Links, icons and focus. The main action has [accent] instead. */
    val primary: Color,
    val onPrimary: Color,
    val selection: Color,
    /** The one large surface of a screen: the goal of the day, the card of a round, the open section. */
    val hero: Color,
    val onHero: Color,
    /** A quieter surface on [hero], still for [onHero] texts. */
    val heroDeep: Color,
    /** Outlines on [hero]. */
    val heroLine: Color,
    /** The main action, and the solution on [hero]. */
    val accent: Color,
    val onAccent: Color,
    /** A vowel that can be tapped to accent it. The accent colour itself is too light for a light surface. */
    val vowel: Color,
    val success: Color,
    val error: Color,
    val help: Color,
)

private val Saffron = Color(0xFFFFC53D)
private val Ink = Color(0xFF131A3D)

val LightPalette = Palette(
    background = Color(0xFFEEF1FB),
    card = Color(0xFFFFFFFF),
    text = Color(0xFF10163A),
    secondaryText = Color(0xFF4A5380),
    primary = Color(0xFF2340D9),
    onPrimary = Color(0xFFFFFFFF),
    selection = Color(0xFFDDE3FF),
    hero = Color(0xFF2340D9),
    onHero = Color(0xFFFFFFFF),
    heroDeep = Color(0xFF1B2FA8),
    heroLine = Color(0xFF9AA8FF),
    accent = Saffron,
    onAccent = Ink,
    vowel = Color(0xFF2340D9),
    success = Color(0xFF00694A),
    error = Color(0xFFA8371F),
    help = Color(0xFF7D4A00),
)

val DarkPalette = Palette(
    background = Color(0xFF0D1230),
    card = Color(0xFF1A2150),
    text = Color(0xFFF2F4FF),
    secondaryText = Color(0xFFB6BEE8),
    primary = Color(0xFFAFBBFF),
    onPrimary = Color(0xFF0D1230),
    selection = Color(0xFF2B3780),
    hero = Color(0xFF2540DC),
    onHero = Color(0xFFFFFFFF),
    heroDeep = Color(0xFF1B2FA8),
    heroLine = Color(0xFF9AA8FF),
    accent = Saffron,
    onAccent = Ink,
    vowel = Saffron,
    success = Color(0xFF86E3BD),
    error = Color(0xFFFFA28C),
    help = Color(0xFFFFCE8A),
)
