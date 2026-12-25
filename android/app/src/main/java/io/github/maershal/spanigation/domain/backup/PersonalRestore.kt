package io.github.maershal.spanigation.domain.backup

import java.time.Instant

/** What the owner compares before a restore. [grades] are the valid ones. */
data class RestoreCounts(
    val verbs: Int,
    val forms: Int,
    val exercises: Int,
    val examples: Int,
    val grades: Int,
    val schedules: Int,
    val guides: Int,
    val drafts: Int,
    val hasOpenRound: Boolean,
)

/** A backup that passed every check. [now] is null when the present database cannot be opened. */
data class RestorePreview(
    val createdAt: Instant,
    val appVersion: String,
    val isTrial: Boolean,
    val now: RestoreCounts?,
    val after: RestoreCounts,
)

enum class RestoreProblem {
    /** Incomplete, changed, contradictory or no backup at all. */
    DAMAGED,

    /** Made by a newer app, so this one cannot know what is in it. */
    NEWER,

    /** Shows content that nobody has approved, which the everyday build must not do. */
    EXAMPLE,

    /** The file could not be read or there was no room to check it. */
    FAILED,
}

sealed interface RestoreCheck {
    data class Accepted(val preview: RestorePreview) : RestoreCheck

    data class Refused(val problem: RestoreProblem) : RestoreCheck
}

enum class RestoreResult {
    /** Tables and preferences are those of the backup. */
    DONE,

    /** The tables are replaced and the preferences are not, see [StartupRestoreState.FAILED]. */
    UNFINISHED,

    /** The unreadable database was put aside for a new one, which only a new process can open. */
    RESTART_NEEDED,

    /** Everything is as before. */
    FAILED,

    /** Everything is as before, but this process has already closed the database and has to end. */
    FAILED_RESTART_NEEDED,
}

/** Replaces everything with a backup made by [PersonalBackup]. Never merges two histories. */
interface PersonalRestore {
    /**
     * Copies the document at [address] and checks the whole copy aside, without touching any data. Null checks the copy
     * made before again. Cancelling the caller stops the work and removes what it has made.
     */
    suspend fun check(address: String?): RestoreCheck

    /** Only after an accepted [check] and a confirmation. Finishes even if the caller is cancelled. */
    suspend fun replace(): RestoreResult

    /** Forgets the checked copy. */
    suspend fun discard()
}
