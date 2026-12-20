package io.github.maershal.spanigation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.maershal.spanigation.ui.SpanigationApp
import io.github.maershal.spanigation.ui.theme.SpanigationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as SpanigationApplication).container
        setContent {
            SpanigationTheme {
                SpanigationApp(container)
            }
        }
    }
}
