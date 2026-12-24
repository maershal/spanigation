package io.github.maershal.spanigation.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.maershal.spanigation.R

/** For titles, infinitives and answers. Part of the app, so it needs no network. */
val DisplayFont = FontFamily(
    Font(R.font.bricolage_bold, FontWeight.Bold),
    Font(R.font.bricolage_extra_bold, FontWeight.ExtraBold),
)

val TextFont = FontFamily(
    Font(R.font.figtree_regular, FontWeight.Normal),
    Font(R.font.figtree_medium, FontWeight.Medium),
    Font(R.font.figtree_semi_bold, FontWeight.SemiBold),
    Font(R.font.figtree_bold, FontWeight.Bold),
)

private fun text(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = TextFont, fontWeight = weight, fontSize = size.sp, lineHeight = lineHeight.sp)

private fun display(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Bold) =
    TextStyle(fontFamily = DisplayFont, fontWeight = weight, fontSize = size.sp, lineHeight = lineHeight.sp)

/** Sizes from section C: number of the day, infinitive, person and result, screen title, category, body, labels. */
val AppTypography = Typography(
    displayLarge = display(60, 60, FontWeight.ExtraBold),
    headlineLarge = display(44, 52, FontWeight.ExtraBold),
    headlineMedium = display(34, 42),
    headlineSmall = display(28, 34, FontWeight.ExtraBold),
    titleLarge = display(20, 28),
    titleMedium = text(16, 24, FontWeight.SemiBold),
    titleSmall = text(14, 20, FontWeight.SemiBold),
    bodyLarge = text(16, 24),
    bodyMedium = text(14, 20),
    bodySmall = text(14, 20),
    labelLarge = text(16, 24, FontWeight.SemiBold),
    labelMedium = text(14, 20, FontWeight.Medium),
    labelSmall = text(14, 20, FontWeight.Medium),
)
