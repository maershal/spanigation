package io.github.maershal.spanigation.speech

import io.github.maershal.spanigation.data.speech.isOfflineCastilian
import java.util.Locale
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineVoiceTest {
    private fun accepts(tag: String, needsNetwork: Boolean = false, features: Set<String> = emptySet()) =
        isOfflineCastilian(Locale.forLanguageTag(tag), needsNetwork, features)

    @Test
    fun onlyInstalledOfflineVoiceOfSpainIsUsed() {
        assertTrue(accepts("es-ES"))
        assertTrue(isOfflineCastilian(Locale.Builder().setLanguage("spa").setRegion("ES").build(), false, emptySet()))
        for (other in listOf("es-US", "es-MX", "es", "ca-ES", "pl-PL")) assertFalse(other, accepts(other))
        assertFalse(accepts("es-ES", needsNetwork = true))
        assertFalse(accepts("es-ES", features = setOf("notInstalled")))
    }
}
