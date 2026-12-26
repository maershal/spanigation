package io.github.maershal.spanigation

import android.app.Activity
import io.github.maershal.spanigation.domain.library.StarterDeckState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue

private const val FIRST_LOAD = 240_000L

/**
 * The first test after an installation stores the whole library, which takes long on a busy emulator. Only this wait is
 * long, so that a screen that is late by itself still fails its test.
 */
fun Activity.waitForFirstLoad() {
    val container = (application as SpanigationApplication).container
    val state = runBlocking {
        withTimeout(FIRST_LOAD) { container.starterDeck.first { it != StarterDeckState.Preparing } }
    }
    assertTrue("$state", state is StarterDeckState.Ready)
}
