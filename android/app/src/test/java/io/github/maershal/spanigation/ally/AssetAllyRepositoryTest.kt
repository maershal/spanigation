package io.github.maershal.spanigation.ally

import io.github.maershal.spanigation.data.ally.AssetAllyRepository
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetAllyRepositoryTest {
    private val text = AllyFile.file.readText()

    private fun read(text: String) = runBlocking { AssetAllyRepository { text.byteInputStream() }.deck() }

    @Test
    fun brokenFilesAreRefused() {
        val changes = listOf(
            "\"schemaVersion\": 1" to "\"schemaVersion\": 2",
            "\"verdict\": \"ALLY\"" to "\"verdict\": \"FRIEND\"",
            "\"highlightEnd\": 20" to "\"highlightEnd\": 999",
            "\"highlightEnd\": 20" to "\"highlightEnd\": 10",
            "\"id\": \"desde-02\"" to "\"id\": \"desde-01\"",
            "\"cueId\": \"desde\"" to "\"cueId\": \"\"",
            "\"text\": \"Mieszkam tu \"" to "\"text\": \"Mieszkam  tu \"",
            "\"text\": \"Mieszkam tu \"" to "\"text\": \"<b>Mieszkam tu \"",
            "\"whyPl\"" to "\"why\"",
        )
        for ((old, new) in changes) {
            assertTrue(old, old in text)
            assertThrows(new, IllegalArgumentException::class.java) { read(text.replaceFirst(old, new)) }
        }
    }

    @Test
    fun fileIsReadOnceAndAgainOnlyAfterAFailure() {
        var opened = 0
        val repository = AssetAllyRepository {
            opened++
            if (opened == 1) throw IOException() else text.byteInputStream()
        }
        assertThrows(IOException::class.java) { runBlocking { repository.deck() } }
        val deck = runBlocking { repository.deck() }
        assertSame(deck, runBlocking { repository.deck() })
        assertEquals(2, opened)
    }
}
