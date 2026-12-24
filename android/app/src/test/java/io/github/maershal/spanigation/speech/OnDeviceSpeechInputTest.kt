package io.github.maershal.spanigation.speech

import io.github.maershal.spanigation.data.speech.OnDeviceSpeechInput
import io.github.maershal.spanigation.data.speech.RecognitionEngine
import io.github.maershal.spanigation.data.speech.RecognitionEvents
import io.github.maershal.spanigation.data.speech.RecognitionLanguages
import io.github.maershal.spanigation.data.speech.supportOf
import io.github.maershal.spanigation.domain.speech.Heard
import io.github.maershal.spanigation.domain.speech.SpeechSupport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rules only, with a fake service. Real recognition is a matter for a phone. */
class OnDeviceSpeechInputTest {
    private class FakeEngine(val events: RecognitionEvents) : RecognitionEngine {
        val calls = mutableListOf<String>()
        var onCheck: () -> Unit = {}
        var onStart: () -> Unit = {}
        override fun checkLanguages() { calls += "check"; onCheck() }
        override fun download() { calls += "download" }
        override fun start() { calls += "start"; onStart() }
        override fun stop() { calls += "stop" }
        override fun cancel() { calls += "cancel" }
        override fun destroy() { calls += "destroy" }
    }

    private val engines = mutableListOf<FakeEngine>()
    private val heard = mutableListOf<Heard>()
    private val castilian = RecognitionLanguages(installed = listOf("en-US", "es-ES"))
    private val input = OnDeviceSpeechInput { events -> FakeEngine(events).also { engines += it } }

    private fun ready(): FakeEngine {
        input.prepare()
        engines.last().events.languages(castilian)
        assertEquals(SpeechSupport.READY, input.support.value)
        return engines.last()
    }

    @Test
    fun onlyInstalledCastilianWithoutNetworkIsReady() {
        assertEquals(SpeechSupport.READY, supportOf(castilian))
        assertEquals(SpeechSupport.READY, supportOf(RecognitionLanguages(installed = listOf("es_ES"))))
        assertEquals("It could send the voice away", SpeechSupport.UNAVAILABLE, supportOf(castilian.copy(online = listOf("es-ES"))))
        assertEquals(SpeechSupport.UNAVAILABLE, supportOf(RecognitionLanguages(installed = listOf("es-US", "es-MX", "es"))))
        assertEquals(SpeechSupport.LANGUAGE_PENDING, supportOf(RecognitionLanguages(pending = listOf("es-ES"), downloadable = listOf("es-ES"))))
        assertEquals(SpeechSupport.LANGUAGE_MISSING, supportOf(RecognitionLanguages(downloadable = listOf("es-ES"))))
        assertEquals(SpeechSupport.UNAVAILABLE, supportOf(RecognitionLanguages()))
    }

    @Test
    fun phoneWithoutTheServiceNeverListens() {
        val without = OnDeviceSpeechInput { null }
        without.prepare()
        assertEquals(SpeechSupport.UNAVAILABLE, without.support.value)
        without.listen { heard += it }
        assertEquals(listOf<Heard>(Heard.Failed), heard)
    }

    @Test
    fun oneAnswerIsReportedOnce() {
        val engine = ready()
        input.listen { heard += it }
        assertTrue("start" in engine.calls)
        input.finish()
        assertTrue("stop" in engine.calls)
        val words = Heard.Words(listOf("consiguió"))
        engine.events.ended(words)
        engine.events.ended(words)
        engine.events.ended(Heard.Failed)
        assertEquals(listOf<Heard>(words), heard)
        assertEquals(1, engines.size)
    }

    @Test
    fun cancelledAnswerIsNeverHeard() {
        val first = ready()
        input.listen { heard += it }
        input.cancel()
        assertTrue(first.calls.containsAll(listOf("cancel", "destroy")))
        first.events.ended(Heard.Words(listOf("consiguió")))
        assertEquals(emptyList<Heard>(), heard)

        input.listen { heard += it }
        assertEquals("start", engines.last().calls.last())
        input.release()
        engines.last().events.ended(Heard.Nothing)
        assertEquals(emptyList<Heard>(), heard)
        assertEquals("destroy", engines.last().calls.last())
    }

    /** The question about the permission pauses the app, and the answer arrives before the app is resumed. */
    @Test
    fun listensAlsoAfterRelease() {
        ready()
        input.release()
        input.listen { heard += it }
        assertEquals(2, engines.size)
        assertEquals("start", engines.last().calls.last())
    }

    @Test
    fun failureGetsANewConnectionButNeverLoops() {
        val first = ready()
        input.listen { heard += it }
        first.events.ended(Heard.Failed)
        assertEquals(listOf<Heard>(Heard.Failed), heard)
        val second = engines.last()
        assertEquals(listOf("check"), second.calls)

        second.events.ended(Heard.Failed)
        assertEquals("The service cannot be reached", SpeechSupport.UNAVAILABLE, input.support.value)
        assertEquals(2, engines.size)
        ready()
    }

    @Test
    fun brokenServiceThrowsNothing() {
        val engine = ready()
        engine.onStart = { error("test") }
        input.listen { heard += it }
        assertEquals(listOf<Heard>(Heard.Failed), heard)
        engine.onCheck = { error("test") }
        input.prepare()
        assertEquals(SpeechSupport.UNAVAILABLE, input.support.value)
    }

    @Test
    fun languageIsFetchedOnlyWhenItIsMissing() {
        input.prepare()
        val engine = engines.single()
        input.download()
        engine.events.languages(RecognitionLanguages(downloadable = listOf("es-ES")))
        assertEquals(listOf("check"), engine.calls)
        input.download()
        engine.events.downloadChanged()
        assertEquals(listOf("check", "download", "check"), engine.calls)
        engine.events.languages(castilian)
        assertEquals(SpeechSupport.READY, input.support.value)
    }

    @Test
    fun releaseKeepsWhatIsKnownAndPrepareChecksAgain() {
        ready()
        input.release()
        assertEquals(SpeechSupport.READY, input.support.value)
        input.warmUp()
        assertEquals("Nothing to find out", 1, engines.size)

        input.prepare()
        assertEquals("No jump while the system is asked again", SpeechSupport.READY, input.support.value)
        engines.last().events.languages(RecognitionLanguages(downloadable = listOf("es-ES")))
        assertEquals("The language has been removed", SpeechSupport.LANGUAGE_MISSING, input.support.value)
    }

    @Test
    fun warmUpLetsGoOfTheServiceAfterItsAnswer() {
        input.warmUp()
        input.warmUp()
        val engine = engines.single()
        assertEquals("No microphone", listOf("check"), engine.calls)
        engine.events.languages(castilian)
        assertEquals(SpeechSupport.READY, input.support.value)
        assertEquals("destroy", engine.calls.last())
        assertTrue("start" !in engine.calls)
    }

    @Test
    fun screenTakesOverAWarmUpThatIsStillRunning() {
        input.warmUp()
        input.prepare()
        val engine = engines.single()
        engine.events.languages(castilian)
        assertEquals(SpeechSupport.READY, input.support.value)
        assertEquals("Checked once and still connected", listOf("check"), engine.calls)
        input.listen { heard += it }
        assertEquals("start", engines.single().calls.last())
    }

    @Test
    fun warmUpWithoutAnAnswerStartsAgainAfterRelease() {
        input.warmUp()
        input.release()
        assertEquals("destroy", engines.single().calls.last())
        engines.single().events.languages(castilian)
        assertEquals("Too late", SpeechSupport.CHECKING, input.support.value)
        input.warmUp()
        assertEquals(2, engines.size)
        engines.last().events.ended(Heard.Failed)
        assertEquals("The service cannot be reached", SpeechSupport.UNAVAILABLE, input.support.value)
        assertEquals(2, engines.size)
    }
}
