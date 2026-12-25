package io.github.maershal.spanigation.data.backup

import android.content.Context
import android.util.Log
import java.io.File
import java.io.IOException

/**
 * Swaps a database that cannot be opened for a restored one. The restored one is built aside under [newName], and only
 * a finished one is put in place. The old file is kept in `damaged` and never deleted.
 */
internal class DatabaseFiles(private val context: Context, private val name: String) {
    val newName = "restored-$name"
    private val damaged = File(context.noBackupFilesDir, "damaged")

    /**
     * Call it at the start, before the database is opened. A process that died between the two halves of [swap] left no
     * database but a finished new one. A new one next to the old database was never finished.
     */
    fun completeSwap() {
        if (!file(newName).exists()) return
        if (file(name).exists()) {
            context.deleteDatabase(newName)
            return
        }
        try {
            // The old log may still be here, and SQLite would mix it into the new file.
            damaged.list()?.maxOrNull()?.let { moveOld(File(damaged, it)) }
            putInPlace()
        } catch (e: IOException) {
            // The app then starts with an empty library, which is still better than not starting at all.
            Log.e("DatabaseFiles", "Not put in place: ${e.javaClass.simpleName}")
        }
    }

    /** Both databases have to be closed. After a failure the old files are where they were. */
    fun swap(folder: String) {
        if (file("$newName-wal").length() > 0) throw IOException("Not closed")
        val target = File(damaged, folder)
        if (!target.mkdirs()) throw IOException("No folder")
        try {
            moveOld(target)
            putInPlace()
        } catch (e: IOException) {
            for (suffix in SUFFIXES) File(target, name + suffix).let { if (it.exists()) move(it, file(name + suffix)) }
            target.delete()
            throw e
        }
    }

    /** The database itself goes first: its absence tells [completeSwap] that the new one is finished. */
    private fun moveOld(target: File) {
        for (suffix in SUFFIXES) file(name + suffix).let { if (it.exists()) move(it, File(target, name + suffix)) }
    }

    private fun putInPlace() = move(file(newName), file(name))

    private fun file(name: String): File = context.getDatabasePath(name)

    private fun move(from: File, to: File) {
        if (!from.renameTo(to)) throw IOException("Not moved")
    }

    private companion object {
        val SUFFIXES = listOf("", "-wal", "-shm")
    }
}
