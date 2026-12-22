package io.github.maershal.spanigation.data.content

import android.content.ContentResolver
import android.net.Uri
import android.os.CancellationSignal
import androidx.core.net.toUri
import io.github.maershal.spanigation.domain.content.ContentPackReader
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.library.PackFiles
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream

/** Opens a document only through the address that the system picker has granted, for this one reading. */
class AndroidPackFiles(private val resolver: ContentResolver, private val reader: ContentPackReader) : PackFiles {

    override suspend fun read(address: String): PackResult<String> {
        val signal = CancellationSignal()
        return decodeCancellably(reader, onCancel = signal::cancel) { open(address.toUri(), signal) }
    }

    /** A document can belong to any app, so every way of failing to open it has to end as an [IOException]. */
    private fun open(uri: Uri, signal: CancellationSignal): InputStream = try {
        resolver.openAssetFileDescriptor(uri, "r", signal)?.createInputStream() ?: throw FileNotFoundException()
    } catch (e: IOException) {
        throw e
    } catch (e: RuntimeException) {
        throw IOException(e)
    }
}
