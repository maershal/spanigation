package io.github.maershal.spanigation.content

import io.github.maershal.spanigation.data.content.JsonContentPackReader
import io.github.maershal.spanigation.data.content.decodeCancellably
import io.github.maershal.spanigation.domain.content.ContentPackReader.Companion.MAX_BYTES
import io.github.maershal.spanigation.domain.content.IssueCode
import io.github.maershal.spanigation.domain.content.PackResult
import java.io.FileNotFoundException
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reading a picked document: its size is unknown, it can break or never end. */
class PackFileReadingTest {
    private val reader = JsonContentPackReader()

    /** Never tells its size and gives a few bytes at a time, also from the middle of a letter. */
    private class Trickle(input: InputStream) : FilterInputStream(input) {
        var given = 0
        var isClosed = false
        override fun available() = 0
        override fun read(b: ByteArray, off: Int, len: Int): Int =
            super.read(b, off, minOf(len, 7_919)).also { if (it > 0) given += it }
        override fun close() {
            isClosed = true
            super.close()
        }
    }

    private fun decode(input: InputStream): PackResult<String> = runBlocking { decodeCancellably(reader) { input } }

    private fun refusal(input: InputStream): IssueCode = (decode(input) as PackResult.Rejected).issues.single().code

    @Test
    fun textIsKeptExactly() {
        val input = Trickle(Packs.madrid.byteInputStream())
        assertEquals(Packs.madrid, accepted(decode(input)))
        assertTrue(input.isClosed)
    }

    @Test
    fun limitCountsRealBytes() {
        val largest = Packs.madrid.toByteArray().let { it + ByteArray(MAX_BYTES - it.size) { ' '.code.toByte() } }
        accepted(reader.read(accepted(decode(Trickle(largest.inputStream())))))

        val tooLarge = Trickle((largest + ' '.code.toByte()).inputStream())
        assertEquals(IssueCode.TOO_LARGE, refusal(tooLarge))
        assertTrue(tooLarge.isClosed)

        val endless = Trickle(object : InputStream() {
            override fun read() = ' '.code
        })
        assertEquals(IssueCode.TOO_LARGE, refusal(endless))
        assertEquals("The rest is left alone", MAX_BYTES + 1, endless.given)
    }

    @Test
    fun wrongEncodingIsRefused() {
        assertEquals(IssueCode.INVALID_ENCODING, refusal(Packs.madrid.toByteArray(Charsets.ISO_8859_1).inputStream()))
        assertEquals(IssueCode.INVALID_ENCODING, refusal(Packs.madrid.toByteArray(Charsets.UTF_16).inputStream()))
    }

    @Test
    fun brokenOrMissingDocumentIsReported() {
        val broken = object : FilterInputStream(Packs.madrid.byteInputStream()) {
            private var reads = 0
            override fun read(b: ByteArray, off: Int, len: Int): Int =
                if (reads++ == 0) super.read(b, off, 10) else throw IOException("test")
        }
        assertEquals(IssueCode.READ_FAILED, refusal(broken))
        val missing = runBlocking { decodeCancellably(reader) { throw FileNotFoundException() } } as PackResult.Rejected
        assertEquals(IssueCode.READ_FAILED, missing.issues.single().code)
    }

    /** A provider in the cloud can keep a read waiting for as long as it likes. */
    @Test
    fun cancellingClosesABlockedDocument() = runBlocking {
        val started = CountDownLatch(1)
        val closed = CountDownLatch(1)
        val signals = AtomicInteger()
        val blocked = object : InputStream() {
            override fun read(): Int {
                started.countDown()
                closed.await(10, TimeUnit.SECONDS)
                throw IOException("closed")
            }
            override fun close() = closed.countDown()
        }
        val reading = async(Dispatchers.Default) { decodeCancellably(reader, { signals.incrementAndGet() }) { blocked } }
        assertTrue(started.await(5, TimeUnit.SECONDS))
        withTimeout(5_000) { reading.cancelAndJoin() }
        assertTrue(reading.isCancelled)
        assertEquals(0, closed.count)
        assertEquals(1, signals.get())
    }

    @Test
    fun cancellingStopsAnEndlessDocument() = runBlocking {
        val started = CountDownLatch(1)
        val endless = object : InputStream() {
            override fun read(): Int = error("Not used")
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                started.countDown()
                Thread.sleep(1)
                b[off] = ' '.code.toByte()
                return 1
            }
        }
        val reading = async(Dispatchers.Default) { decodeCancellably(reader) { endless } }
        assertTrue(started.await(5, TimeUnit.SECONDS))
        withTimeout(5_000) { reading.cancelAndJoin() }
        assertTrue(reading.isCancelled)
    }
}
