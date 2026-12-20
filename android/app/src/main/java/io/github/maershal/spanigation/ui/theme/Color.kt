package io.github.maershal.spanigation.ui.theme

import androidx.compose.ui.graphics.Color

/** Colour roles from section C of the specification, independent of the wallpaper. */
data class Palette(
    val background: Color,
    val card: Color,
    val text: Color,
    val secondaryText: Color,
    val primary: Color,
    val onPrimary: Color,
    val selection: Color,
    val success: Color,
    val error: Color,
    val help: Color,
)

val LightPalette = Palette(
    background = Color(0xFFF2F5F4),
    card = Color(0xFFFFFFFF),
    text = Color(0xFF172D2C),
    secondaryText = Color(0xFF475E5B),
    primary = Color(0xFF006B60),
    onPrimary = Color(0xFFFFFFFF),
    selection = Color(0xFFDDF2EF),
    success = Color(0xFF00724F),
    error = Color(0xFFAF3E2A),
    help = Color(0xFF8A5100),
)

val DarkPalette = Palette(
    background = Color(0xFF131C1C),
    card = Color(0xFF1F2A2A),
    text = Color(0xFFEDF6F5),
    secondaryText = Color(0xFFBCCEC9),
    primary = Color(0xFF8DE3CE),
    onPrimary = Color(0xFF0A3029),
    selection = Color(0xFF284541),
    success = Color(0xFF8DE3AD),
    error = Color(0xFFFFB298),
    help = Color(0xFFFFCE8A),
)
