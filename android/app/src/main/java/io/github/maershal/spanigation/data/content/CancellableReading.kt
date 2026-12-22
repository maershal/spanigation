package io.github.maershal.spanigation.data.content

import io.github.maershal.spanigation.domain.content.ContentPackReader
import io.github.maershal.spanigation.domain.content.PackResult
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Decodes what [open] gives and closes it. A blocked read does not notice a cancelled coroutine, so cancelling
 * also calls [onCancel] and closes the stream from another thread.
 */
internal suspend fun decodeCancellably(
    reader: ContentPackReader,
    onCancel: () -> Unit = {},
    open: () -> InputStream,
): PackResult<String> = withContext(Dispatchers.IO) {
    val opened = AtomicReference<InputStream?>()
    coroutineScope {
        // Also runs after an ordinary end, when there is nothing left to stop.
        val stopper = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                onCancel()
                opened.get()?.closeQuietly()
            }
        }
        val result = try {
            val input = open()
            opened.set(input)
            try {
                reader.decode(StoppingInput(input, this))
            } finally {
                input.closeQuietly()
            }
        } catch (_: IOException) {
            // To the user, a document that cannot be opened is the same as one that breaks while being read.
            reader.decode(BrokenInput)
        }
        // Closing the stream makes a cancelled read look like a broken one.
        ensureActive()
        stopper.cancel()
        result
    }
}

private class StoppingInput(input: InputStream, private val scope: CoroutineScope) : FilterInputStream(input) {
    override fun read(b: ByteArray, off: Int, len: Int): Int {
        scope.ensureActive()
        return super.read(b, off, len)
    }
}

private object BrokenInput : InputStream() {
    override fun read(): Int = throw IOException()
}

private fun InputStream.closeQuietly() = try {
    close()
} catch (_: IOException) {
    // Everything needed has been read, or nothing is needed any more.
}
