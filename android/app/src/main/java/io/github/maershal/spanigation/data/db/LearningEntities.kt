package io.github.maershal.spanigation.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.OccurrencePhase
import io.github.maershal.spanigation.domain.settings.AnswerMethod

// Learning history. `itemId` is a stable form or exercise ID, not a foreign key: which table it
// belongs to depends on the kind, and changes of content must never touch results.

/** Every kind may have an open round of its own. [COURSE] is a step of the path, with forms or with sentences. */
enum class SessionKind { PRACTICE, QUIZ, PLACEMENT_TEST, COURSE }

/**
 * [dueDay] and [lastDay] are local calendar days counted from 1970-01-01. No row means the item is new.
 * [stability] and [difficulty] are thousandths. They and [lastDay] are null together, and only in a row from before
 * version 11 that has not been counted again yet, see `rebuildOldStates`.
 */
@Entity(
    tableName = "review_states",
    primaryKeys = ["kind", "itemId"],
    foreignKeys = [ForeignKey(AttemptEntity::class, ["seq"], ["lastSeq"])],
    indices = [Index("kind", "dueDay", "step", "lastSeq"), Index("lastSeq")],
)
data class ReviewStateEntity(
    val kind: ItemKind,
    val itemId: String,
    val step: Int,
    val dueDay: Long,
    val lastSeq: Long,
    val stability: Long? = null,
    val difficulty: Long? = null,
    val lastDay: Long? = null,
)

/** A planned round. Its filters and order are frozen, so resuming never draws again. */
@Entity(
    tableName = "sessions",
    // SQLite allows many nulls in a unique index, so this permits one open session of each kind.
    indices = [Index("openKind", unique = true), Index("startedAt")],
)
data class SessionEntity(
    @PrimaryKey val id: String,
    val kind: SessionKind,
    /** Same as [kind] while the session is open, null afterwards. */
    val openKind: SessionKind?,
    val correctionsOnly: Boolean,
    /** Frozen filters as JSON. */
    val filters: String,
    val seed: Long,
    val plannerVersion: Int,
    val answerMethod: AnswerMethod,
    val currentPosition: Int,
    val startedAt: Long,
    val endedAt: Long?,
)

/** One question of a session together with everything needed to show it again after a restart. */
@Entity(
    tableName = "session_occurrences",
    primaryKeys = ["sessionId", "position"],
    foreignKeys = [ForeignKey(SessionEntity::class, ["id"], ["sessionId"])],
    indices = [Index("kind", "itemId")],
)
data class OccurrenceEntity(
    val sessionId: String,
    val position: Int,
    val kind: ItemKind,
    val itemId: String,
    /** The sentence due for correction that this one stands in for. */
    val substituteFor: String?,
    val contentRevision: Int,
    /** Accepted answers as JSON. A difference from the library means the key changed after planning. */
    val answerSnapshot: String,
    /** Drawn person label, e.g. *ella*; null for non-finite forms. */
    val pronoun: String?,
    val phase: OccurrencePhase,
    val answerMethod: AnswerMethod,
    val helped: Boolean,
    val draftText: String,
    val draftCursor: Int,
    /** A save with a lower version is stale and must be ignored. */
    val draftVersion: Long,
    /** Forms unfolded in the open book as a JSON list, possibly empty; null when the book is closed. */
    val openBookForms: String?,
)

enum class AttemptResult { CORRECT, WRONG, ACCENT, OTHER_FORM, DONT_KNOW }

/**
 * A grade. [seq] only grows and is never reused; it decides the order of attempts, not the clock.
 * The unique index makes a second valid grade for one occurrence impossible. It covers only rows that are not voided.
 * Room cannot say that in an annotation, so [SpanigationDatabase] creates the index itself, under the name Room expects.
 */
@Entity(
    tableName = "attempts",
    foreignKeys = [
        ForeignKey(OccurrenceEntity::class, ["sessionId", "position"], ["sessionId", "position"]),
    ],
    indices = [
        Index("sessionId", "position", unique = true),
        Index("kind", "itemId", "seq"),
        Index("localDay"),
    ],
)
data class AttemptEntity(
    @PrimaryKey(autoGenerate = true) val seq: Long = 0,
    val sessionId: String,
    val position: Int,
    val kind: ItemKind,
    val itemId: String,
    val result: AttemptResult,
    val helped: Boolean,
    val answerMethod: AnswerMethod,
    val gradedAt: Long,
    val zoneId: String,
    /** Local calendar day of grading, counted from 1970-01-01. */
    val localDay: Long,
    val gradingVersion: Int,
    val scheduleVersion: Int,
    // State before this attempt as it was then, kept for inspection. Voiding replays valid attempts instead.
    val previousStep: Int?,
    val previousDueDay: Long?,
    val previousSeq: Long?,
    val voidedAt: Long?,
    /**
     * For [AttemptResult.OTHER_FORM] the IDs of all forms spelled like the answer, as a JSON list, never the answer itself.
     * Null for every other result and for grades given before version 7.
     */
    @ColumnInfo(defaultValue = "NULL") val matchedFormIds: String? = null,
)
