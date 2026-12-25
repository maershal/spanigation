package io.github.maershal.spanigation.data.backup

import android.content.ContentResolver
import android.os.CancellationSignal
import android.provider.DocumentsContract
import androidx.core.net.toUri
import java.io.Closeable
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/** Documents that the user has picked. They can belong to any app, so every call may fail or block for long. */
interface BackupDocuments {
    /** Empties the document first. */
    fun write(address: String, signal: CancellationSignal): OutputStream

    fun read(address: String, signal: CancellationSignal): InputStream

    /** Returns false or throws when the document may still be there. */
    fun delete(address: String): Boolean
}

class AndroidBackupDocuments(private val resolver: ContentResolver) : BackupDocuments {
    override fun write(address: String, signal: CancellationSignal): OutputStream =
        resolver.openAssetFileDescriptor(address.toUri(), "wt", signal)?.createOutputStream() ?: throw FileNotFoundException()

    override fun read(address: String, signal: CancellationSignal): InputStream =
        resolver.openAssetFileDescriptor(address.toUri(), "r", signal)?.createInputStream() ?: throw FileNotFoundException()

    override fun delete(address: String): Boolean = DocumentsContract.deleteDocument(resolver, address.toUri())
}

/**
 * Opens a stream, uses and closes it. A blocked call does not notice a cancelled coroutine, so cancelling also stops
 * the opening and closes the stream from another thread. Call it on a thread that may block.
 */
internal suspend fun <S : Closeable, T> useCancellably(open: (CancellationSignal) -> S, use: suspend (S) -> T): T {
    val signal = CancellationSignal()
    val opened = AtomicReference<S?>()
    return coroutineScope {
        // Also runs after an ordinary end, when there is nothing left to stop.
        val stopper = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                signal.cancel()
                try {
                    opened.get()?.close()
                } catch (_: IOException) {
                    // Nobody needs this stream any more.
                }
            }
        }
        try {
            // A failure to close matters: it can mean that not everything was written.
            open(signal).also(opened::set).use { use(it) }
        } catch (e: Exception) {
            // Closing the stream makes a cancelled call look like a broken one.
            ensureActive()
            throw e
        } finally {
            stopper.cancel()
        }
    }
}
