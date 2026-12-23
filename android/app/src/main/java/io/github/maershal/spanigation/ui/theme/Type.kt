package io.github.maershal.spanigation.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun style(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
)

/** Sizes from section C: infinitive, person and result, screen title, category, body, labels. */
val AppTypography = Typography(
    headlineLarge = style(36, 44, FontWeight.Bold),
    headlineMedium = style(30, 38, FontWeight.Bold),
    headlineSmall = style(24, 32, FontWeight.Bold),
    titleLarge = style(20, 28, FontWeight.Bold),
    bodyLarge = style(16, 24),
    bodyMedium = style(14, 20),
    bodySmall = style(14, 20),
    labelLarge = style(16, 24, FontWeight.Medium),
    labelMedium = style(14, 20, FontWeight.Medium),
)
