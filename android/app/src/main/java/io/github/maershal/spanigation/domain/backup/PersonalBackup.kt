package io.github.maershal.spanigation.domain.backup

import java.time.Instant

/**
 * The private copy of everything that another installation needs to go on: the whole database and both files of
 * preferences. It is not a content pack and must never reach the importer of packs.
 */
interface PersonalBackup {
    /**
     * Stores texts still being typed, then writes the copy to a private file and checks it by reading it back.
     * Returns [BackupResult.Prepared], [BackupResult.DraftSaveFailed] or [BackupResult.Failed].
     */
    suspend fun prepare(): BackupResult

    /**
     * Copies the prepared file to the document that the user has picked and reads it from there again. Works also after
     * the process was killed while the picker was open. The private file is gone afterwards.
     *
     * An incomplete document is deleted, also after a cancellation. [onPartialFile] is called, on any thread, when it
     * may still be there.
     *
     * Returns [BackupResult.Saved], [BackupResult.Unchecked] or [BackupResult.Failed].
     */
    suspend fun save(address: String, onPartialFile: () -> Unit): BackupResult

    /** Deletes the prepared file, because the user has picked no place for it. */
    suspend fun discard()
}

sealed interface BackupResult {
    /** [fileName] is only a proposal for the picker. */
    data class Prepared(val fileName: String) : BackupResult

    /** The document was read back and is the same as the checked private file, byte for byte. */
    data class Saved(val bytes: Long, val counts: BackupCounts) : BackupResult

    /** Everything was written, but the document could not be read back or holds something else. */
    data object Unchecked : BackupResult

    /** A typed text could not be stored, so the copy would lack it. No file was made. */
    data object DraftSaveFailed : BackupResult

    data object Failed : BackupResult
}

/** The number of records of every kind, zeros included. Tables are named as in the database. */
data class BackupCounts(val perKind: Map<String, Int>) {
    val verbs get() = of("verbs")
    val forms get() = of("forms")
    val exercises get() = of("exercises")
    val attempts get() = of("attempts")
    val drafts get() = of("drafts")

    private fun of(kind: String) = perKind[kind] ?: 0
}

/** The first line of the file. Versions tell a later app how to read the records. */
data class BackupHeader(
    val createdAt: Instant,
    val appVersion: String,
    val isTrial: Boolean,
    val databaseVersion: Int,
    val gradingVersion: Int,
    val scheduleVersion: Int,
) {
    companion object {
        /** Any change that an older reader would misunderstand needs a new number. */
        const val BACKUP_VERSION = 1
    }
}

/** Why a file is not a complete and unchanged copy. */
enum class BackupProblem {
    NOT_A_BACKUP,
    UNSUPPORTED_VERSION,
    LINE_TOO_LONG,

    /** The file ends inside a line. */
    CUT_LINE,
    MALFORMED_LINE,
    MALFORMED_PREFERENCES,

    /** A second record of a kind that a file may hold only once. */
    REPEATED_RECORD,
    NO_SETTINGS,
    NO_END,
    TEXT_AFTER_END,
    WRONG_HASH,
    WRONG_COUNTS,
}

/** One stored preference together with its type, without which it could not be put back under the same key. */
sealed interface StoredPreference {
    data class StringValue(val value: String) : StoredPreference
    data class BooleanValue(val value: Boolean) : StoredPreference
    data class IntValue(val value: Int) : StoredPreference
    data class LongValue(val value: Long) : StoredPreference
    data class FloatValue(val value: Float) : StoredPreference
    data class DoubleValue(val value: Double) : StoredPreference
    data class StringSetValue(val value: Set<String>) : StoredPreference
}

/** Everything in one file of preferences, by the name of the key. Both calls fail when the file cannot be used. */
interface SettingsSnapshot {
    suspend fun snapshot(): Map<String, StoredPreference>

    /** Afterwards the file holds [values] and nothing else, each under a key of its type. */
    suspend fun replaceAll(values: Map<String, StoredPreference>)
}
