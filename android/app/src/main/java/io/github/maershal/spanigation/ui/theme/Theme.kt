package io.github.maershal.spanigation.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

/** Gives access to roles Material has no slot for, such as success and help. */
val LocalPalette = staticCompositionLocalOf { LightPalette }

@Composable
fun SpanigationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(
            colorScheme = palette.applyTo(if (darkTheme) darkColorScheme() else lightColorScheme()),
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

private fun Palette.applyTo(base: ColorScheme): ColorScheme = base.copy(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = selection,
    onPrimaryContainer = text,
    secondary = primary,
    onSecondary = onPrimary,
    secondaryContainer = selection,
    onSecondaryContainer = text,
    background = background,
    onBackground = text,
    surface = card,
    onSurface = text,
    surfaceVariant = card,
    onSurfaceVariant = secondaryText,
    surfaceTint = card,
    surfaceContainerLowest = card,
    surfaceContainerLow = card,
    surfaceContainer = card,
    surfaceContainerHigh = card,
    surfaceContainerHighest = card,
    outline = secondaryText,
    outlineVariant = secondaryText,
    error = error,
    onError = card,
)
