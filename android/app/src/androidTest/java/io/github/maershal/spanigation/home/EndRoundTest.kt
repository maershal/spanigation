package io.github.maershal.spanigation.home

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.MemorySettings
import io.github.maershal.spanigation.data.learning.RoomProgressRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.db.MovableClock
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.ui.home.HomeViewModel
import java.time.ZoneOffset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EndRoundTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val clock = MovableClock("2026-12-20T10:00", ZoneOffset.UTC)
    private val sessions by lazy { RoomSessionRepository(db.database, db.repository, clock, { ZoneOffset.UTC }) { 7 } }

    /** "Dzisiaj" shows the round it has read last until it has read the one started from "Postępy". */
    @Test
    fun roundStartedElsewhereEndsAlsoWhenTheScreenStillShowsTheOneBefore() {
        val shown = runBlocking {
            db.loadStarterDeck()
            sessions.start(SessionRequest(ItemKind.FORM))
            val first = checkNotNull(sessions.resume(ItemKind.FORM)).id
            sessions.close(first)
            sessions.start(SessionRequest(ItemKind.FORM, SessionFilter(FormFilter(categories = setOf(VerbCategory.PRETERITE)))))
            first
        }
        assertNotEquals(shown, open())

        val home = HomeViewModel(
            db.repository, MutableStateFlow(StarterDeckState.Ready(loadedNow = false)), flowOf(emptyList()), sessions, MemorySettings(),
            RoomProgressRepository(db.database, clock, { ZoneOffset.UTC }),
        )
        compose.setContent {}
        compose.runOnIdle { home.endRound(shown) }
        compose.waitUntil(10_000) {
            compose.waitForIdle()
            open() == null
        }
    }

    private fun open(): String? = runBlocking { sessions.resume(ItemKind.FORM)?.id }
}
