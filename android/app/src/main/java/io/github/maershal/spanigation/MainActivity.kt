package io.github.maershal.spanigation

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.github.maershal.spanigation.domain.backup.StartupRestoreState
import io.github.maershal.spanigation.domain.settings.ThemeChoice
import io.github.maershal.spanigation.ui.LocalEffects
import io.github.maershal.spanigation.ui.SpanigationApp
import io.github.maershal.spanigation.ui.restore.UnfinishedRestoreScreen
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var isContentSet = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // The picture of the loading screen must not stay behind the app.
        setTheme(R.style.Theme_Spanigation)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        keepLoadingScreen()
        val container = (application as SpanigationApplication).container
        lifecycleScope.launch {
            // Reading takes a moment; until then the loading screen stays, so the wrong theme never flashes.
            // It happens before Compose starts: a composition that waits for a frame would never get one.
            // A restore that was interrupted may still have to replace the settings, the theme too.
            container.awaitStartupRestore()
            val stored = container.settings.settings.first()
            setContent {
                val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = stored)
                val darkTheme = when (settings.theme) {
                    ThemeChoice.SYSTEM -> isSystemInDarkTheme()
                    ThemeChoice.LIGHT -> false
                    ThemeChoice.DARK -> true
                }
                LaunchedEffect(darkTheme) { matchSystemBars(darkTheme) }
                SpanigationTheme(darkTheme) {
                    CompositionLocalProvider(LocalEffects provides settings.effects) {
                        val restore by container.restoreState.collectAsStateWithLifecycle()
                        if (restore == StartupRestoreState.READY) {
                            SpanigationApp(container)
                        } else {
                            UnfinishedRestoreScreen(onRetry = container::retryRestore)
                        }
                    }
                }
            }
            isContentSet = true
        }
    }

    override fun onResume() {
        super.onResume()
        (application as SpanigationApplication).container.onResume()
    }

    override fun onPause() {
        (application as SpanigationApplication).container.onPause()
        super.onPause()
    }

    /** The system removes the loading screen with the first drawn frame, so that frame waits for the content. */
    private fun keepLoadingScreen() {
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (isContentSet) content.viewTreeObserver.removeOnPreDrawListener(this)
                return isContentSet
            }
        })
    }

    /** Keeps system bar icons readable when the chosen theme differs from the system one. */
    private fun matchSystemBars(darkTheme: Boolean) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}
