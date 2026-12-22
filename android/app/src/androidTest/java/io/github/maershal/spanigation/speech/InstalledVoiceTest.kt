package io.github.maershal.spanigation.speech

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.maershal.spanigation.data.speech.AndroidSpeechEngine
import io.github.maershal.spanigation.data.speech.OfflineSpeaker
import io.github.maershal.spanigation.data.speech.SpeechEngine
import io.github.maershal.spanigation.data.speech.SpeechEvents
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The real engine of the device. Skipped when it has no offline es-ES voice, which is never installed by a test.
 * It proves that the engine has read the texts, not how they sound.
 */
@RunWith(AndroidJUnit4::class)
class InstalledVoiceTest {
    @Test
    fun installedVoiceReadsStopsAndReadsAgain() = runBlocking {
        val spoken = Channel<String>(Channel.UNLIMITED)
        val finished = Channel<String>(Channel.UNLIMITED)
        lateinit var engine: SpeechEngine
        val speaker = OfflineSpeaker(CoroutineScope(SupervisorJob() + Dispatchers.Main), Dispatchers.IO.limitedParallelism(1)) {
            val events = object : SpeechEvents by it {
                override fun finished(id: String) {
                    it.finished(id)
                    finished.trySend(id)
                }
            }
            val real = AndroidSpeechEngine(InstrumentationRegistry.getInstrumentation().targetContext, events)
            engine = real
            object : SpeechEngine by real {
                override fun speak(text: String, id: String) = real.speak(text, id).also { spoken.trySend(id) }
            }
        }
        suspend fun toggle(text: String) = withContext(Dispatchers.Main) { speaker.toggle(text) }
        withContext(Dispatchers.Main) { speaker.prepare() }
        val isAvailable = withTimeoutOrNull(20_000) { speaker.isAvailable.first { it } } == true
        assumeTrue("No offline es-ES voice on this device", isAvailable)

        try {
            withTimeout(60_000) {
                toggle("conseguir")
                assertEquals("Read to the end", spoken.receive(), finished.receive())
                toggle("A las ocho comía pizza cuando llegó Javier.")
                toggle("A las ocho comía pizza cuando llegó Javier.")
                assertEquals("Stopped", spoken.receive(), finished.receive())
                toggle("A las ocho comía pizza cuando llegó Javier.")
                assertEquals("Read again", spoken.receive(), finished.receive())
            }
        } finally {
            engine.shutdown()
        }
    }
}
