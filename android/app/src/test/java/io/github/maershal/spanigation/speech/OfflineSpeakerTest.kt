package io.github.maershal.spanigation.speech

import io.github.maershal.spanigation.data.speech.EngineVoice
import io.github.maershal.spanigation.data.speech.OfflineSpeaker
import io.github.maershal.spanigation.data.speech.SpeechEngine
import io.github.maershal.spanigation.data.speech.SpeechEvents
import java.util.Locale
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Runnable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rules only, with a fake engine. A real voice is a matter for the device tests. */
class OfflineSpeakerTest {
    /** Runs nothing until it is told to, so a test decides what comes late. */
    private class Queue : CoroutineDispatcher() {
        private val tasks = ArrayDeque<Runnable>()
        override fun dispatch(context: CoroutineContext, block: Runnable) = tasks.plusAssign(block)
        fun run(): Boolean = tasks.isNotEmpty().also { while (tasks.isNotEmpty()) tasks.removeFirst().run() }
    }

    private class FakeEngine(val events: SpeechEvents, var voices: () -> List<EngineVoice>) : SpeechEngine {
        /** ID and text. */
        val spoken = mutableListOf<Pair<String, String>>()
        var stops = 0
        var isShutDown = false
        var speaks: () -> Boolean = { true }
        val rates = mutableListOf<Float>()
        var acceptsRate: () -> Boolean = { true }
        override fun voices() = voices.invoke()
        override fun setRate(rate: Float): Boolean { rates += rate; return acceptsRate() }
        override fun speak(text: String, id: String) = speaks().also { if (it) spoken += id to text }
        override fun stop() { stops++ }
        override fun shutdown() { isShutDown = true }
    }

    private val main = Queue()
    private val background = Queue()
    private val engines = mutableListOf<FakeEngine>()
    private var voices: () -> List<EngineVoice> = { listOf(voice("es-ES")) }
    private val speaker = OfflineSpeaker(CoroutineScope(main), background) { events ->
        FakeEngine(events, voices).also { engines += it }
    }
    private val isAvailable get() = speaker.isAvailable.value

    private fun voice(
        tag: String,
        needsNetwork: Boolean = false,
        features: Set<String> = emptySet(),
        quality: Int = 400,
        select: () -> Boolean = { true },
    ) = EngineVoice(tag, quality, Locale.forLanguageTag(tag), needsNetwork, features, select)

    private fun settle() {
        do { val worked = main.run() or background.run() } while (worked)
    }

    private fun connect(): FakeEngine {
        speaker.prepare()
        engines.last().events.connected(true)
        settle()
        return engines.last()
    }

    @Test
    fun voiceIsOfferedOnlyOnceItHasBeenChosen() {
        speaker.prepare()
        settle()
        assertFalse("Not connected yet", isAvailable)
        engines.single().events.connected(true)
        main.run()
        assertFalse("Connected, but no voice is confirmed", isAvailable)
        settle()
        assertTrue(isAvailable)

        speaker.prepare()
        assertFalse("Uncertain again after a return to the app", isAvailable)
        speaker.toggle("conseguir")
        settle()
        assertTrue(isAvailable)
        assertEquals("The same connection, and nothing is read later", 1, engines.size)
        assertEquals(emptyList<Any>(), engines.single().spoken)
    }

    @Test
    fun rateIsGivenToTheEngineAndAgainAfterANewConnection() {
        speaker.setRate(0.75f)
        speaker.prepare()
        settle()
        assertEquals("Not connected yet", emptyList<Float>(), engines.single().rates)
        val first = connect()
        assertEquals(0.75f, first.rates.last())
        speaker.setRate(1.25f)
        assertEquals(1.25f, first.rates.last())

        first.events.connected(false)
        settle()
        assertFalse(isAvailable)
        val second = connect()
        assertEquals(2, engines.size)
        assertEquals("Nobody has to set it again", 1.25f, second.rates.last())

        for (refusal in listOf({ false }, { error("test") })) {
            second.acceptsRate = refusal
            speaker.setRate(1f)
            assertTrue("Still worth listening to", isAvailable)
        }
        speaker.toggle("conseguir")
        assertEquals("conseguir", second.spoken.single().second)
    }

    @Test
    fun noOtherVoiceReplacesTheOneOfSpain() {
        val unsuitable = listOf(
            voice("es-MX", quality = 500), voice("es-US"),
            voice("es-ES", needsNetwork = true), voice("es-ES", features = setOf("notInstalled")),
        )
        var selected = 0
        for (list in unsuitable.map(::listOf) + listOf(unsuitable, emptyList())) {
            voices = { list.map { EngineVoice(it.name, it.quality, it.locale, it.needsNetwork, it.features) { selected++; true } } }
            connect()
            assertFalse(isAvailable)
            speaker.toggle("conseguir")
            assertEquals(emptyList<Any>(), engines.last().spoken)
        }
        assertEquals(0, selected)
        voices = { unsuitable + voice("es-ES") }
        connect()
        assertTrue(isAvailable)
    }

    @Test
    fun brokenEngineOnlyHidesListening() {
        val failures = listOf<() -> List<EngineVoice>>(
            { listOf(voice("es-ES", select = { false })) },
            { listOf(voice("es-ES", select = { error("test") })) },
            { error("test") },
        )
        for (failure in failures) {
            voices = failure
            assertTrue("Given up, so the next attempt starts afresh", connect().isShutDown)
            assertFalse(isAvailable)
        }
        speaker.prepare()
        engines.last().events.connected(false)
        settle()
        assertFalse(isAvailable)

        voices = { listOf(voice("es-ES")) }
        for (speaks in listOf({ false }, { error("test") })) {
            val engine = connect()
            assertTrue(isAvailable)
            engine.speaks = speaks
            speaker.toggle("conseguir")
            assertFalse(isAvailable)
        }
        connect()
        assertTrue("Works again after the next return", isAvailable)
    }

    @Test
    fun constructionFailureIsHarmless() {
        val broken = OfflineSpeaker(CoroutineScope(main), background) { error("test") }
        broken.prepare()
        broken.toggle("conseguir")
        broken.stop()
        settle()
        assertFalse(broken.isAvailable.value)
        assertFalse(broken.isSearching.value)
    }

    @Test
    fun lateReportsOfAnEarlierSessionAreIgnored() {
        val old = connect()
        old.speaks = { false }
        speaker.toggle("conseguir")
        speaker.prepare()
        val new = engines.last()
        assertEquals(2, engines.size)
        old.events.connected(true)
        settle()
        assertFalse("Only the old engine has answered", isAvailable)
        new.events.connected(true)
        settle()
        old.events.connected(false)
        settle()
        assertTrue(isAvailable)
        speaker.toggle("conseguir")
        assertEquals("conseguir", new.spoken.single().second)
    }

    @Test
    fun searchThatEndsAfterAFailureDoesNotBringTheButtonBack() {
        val engine = connect()
        speaker.prepare()
        main.run()
        // The search is waiting in the background when the connection breaks.
        engine.events.connected(false)
        main.run()
        settle()
        assertFalse(isAvailable)
        assertTrue(engine.isShutDown)
    }

    @Test
    fun engineThatDiedInTheBackgroundIsReplacedOnReturn() {
        val dead = connect()
        dead.voices = { emptyList() }
        speaker.prepare()
        settle()
        assertTrue(dead.isShutDown)
        assertEquals(2, engines.size)
        engines.last().events.connected(true)
        settle()
        assertTrue(isAvailable)
    }

    @Test
    fun phoneWithoutAVoiceIsAskedOncePerReturn() {
        voices = { emptyList() }
        connect()
        settle()
        assertEquals(1, engines.size)
        voices = { listOf(voice("es-ES")) }
        connect()
        assertEquals(2, engines.size)
        assertTrue("Installed in the meantime", isAvailable)
    }

    /** An audio card waits for the end of the search before it says that there is no voice. */
    @Test
    fun searchEndsWithAVoiceOrWithoutOne() {
        fun state() = speaker.isSearching.value to isAvailable
        assertEquals("Nobody has looked yet", true to false, state())
        voices = { emptyList() }
        speaker.prepare()
        settle()
        assertEquals(true to false, state())
        engines.last().events.connected(true)
        settle()
        assertEquals("No voice", false to false, state())

        voices = { listOf(voice("es-ES")) }
        connect()
        assertEquals(false to true, state())
        speaker.prepare()
        assertEquals("Confirmed again after a return", true to false, state())
        settle()
        assertEquals(false to true, state())

        // The engine has died in the background, so another one is asked before giving up.
        engines.last().voices = { emptyList() }
        voices = { emptyList() }
        speaker.prepare()
        settle()
        assertEquals(true to false, state())
        engines.last().events.connected(false)
        settle()
        assertEquals(false to false, state())
    }

    @Test
    fun sameTextStopsAndAnotherReplaces() {
        val engine = connect()
        speaker.toggle("conseguir")
        speaker.toggle("conseguir")
        assertEquals(1, engine.stops)
        speaker.toggle("conseguir")
        speaker.toggle("conseguí")
        assertEquals("Replaced by the engine itself", 1, engine.stops)
        assertEquals(listOf("conseguir", "conseguir", "conseguí"), engine.spoken.map { it.second })
        speaker.stop()
        speaker.stop()
        assertEquals(2, engine.stops)
        engine.events.finished(engine.spoken.last().first)
        settle()
        speaker.toggle("conseguí")
        engine.events.finished(engine.spoken.last().first)
        settle()
        speaker.toggle("conseguí")
        assertEquals("Read to the end, so it starts again", 5, engine.spoken.size)
    }

    @Test
    fun lateEndOfTheFirstReadingDoesNotEndTheSecondOfTheSameText() {
        val engine = connect()
        speaker.toggle("conseguir")
        speaker.stop()
        speaker.toggle("conseguir")
        engine.events.finished(engine.spoken.first().first)
        settle()
        speaker.toggle("conseguir")
        assertEquals("The third tap stops", 2, engine.stops)
        assertEquals(2, engine.spoken.size)
    }
}
