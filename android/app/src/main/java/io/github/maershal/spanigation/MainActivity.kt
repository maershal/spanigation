package io.github.maershal.spanigation

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.maershal.spanigation.domain.settings.ThemeChoice
import io.github.maershal.spanigation.ui.SpanigationApp
import io.github.maershal.spanigation.ui.theme.SpanigationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as SpanigationApplication).container
        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            // Reading takes a moment; an empty frame is better than a flash of the wrong theme.
            val theme = settings?.theme ?: return@setContent
            val darkTheme = when (theme) {
                ThemeChoice.SYSTEM -> isSystemInDarkTheme()
                ThemeChoice.LIGHT -> false
                ThemeChoice.DARK -> true
            }
            LaunchedEffect(darkTheme) { matchSystemBars(darkTheme) }
            SpanigationTheme(darkTheme) {
                SpanigationApp(container)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        (application as SpanigationApplication).container.onResume()
    }

    /** Keeps system bar icons readable when the chosen theme differs from the system one. */
    private fun matchSystemBars(darkTheme: Boolean) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}
