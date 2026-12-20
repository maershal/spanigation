package io.github.maershal.spanigation.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.maershal.spanigation.domain.learning.ItemKind

@Dao
interface LearningDao {
    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun session(id: String): SessionEntity?

    @Query("SELECT * FROM session_occurrences WHERE sessionId = :sessionId AND position = :position")
    suspend fun occurrence(sessionId: String, position: Int): OccurrenceEntity?

    @Query("SELECT * FROM attempts WHERE sessionId = :sessionId AND position = :position")
    suspend fun attempt(sessionId: String, position: Int): AttemptEntity?

    @Query("SELECT * FROM attempts WHERE seq = :seq")
    suspend fun attempt(seq: Long): AttemptEntity?

    @Insert
    suspend fun insertAttempt(row: AttemptEntity): Long

    @Query("UPDATE attempts SET voidedAt = :now WHERE seq = :seq AND voidedAt IS NULL")
    suspend fun voidAttempt(seq: Long, now: Long): Int

    @Query("UPDATE session_occurrences SET phase = :phase WHERE sessionId = :sessionId AND position = :position")
    suspend fun setPhase(sessionId: String, position: Int, phase: OccurrencePhase)

    /** Raises the version as well, so that a draft save still on its way cannot replace the graded text. */
    @Query(
        """
        UPDATE session_occurrences SET draftText = :text, draftCursor = :cursor, draftVersion = draftVersion + 1
        WHERE sessionId = :sessionId AND position = :position
        """,
    )
    suspend fun keepGradedText(sessionId: String, position: Int, text: String, cursor: Int)

    @Query("UPDATE sessions SET currentPosition = :position WHERE id = :id")
    suspend fun moveTo(id: String, position: Int)

    @Query("SELECT formId FROM exercise_forms WHERE exerciseId = :exerciseId AND position = 0")
    suspend fun targetForm(exerciseId: String): String?

    @Transaction
    @Query(
        """
        SELECT * FROM forms WHERE active AND id <> :formId
            AND verbId = (SELECT verbId FROM forms WHERE id = :formId)
        ORDER BY id
        """,
    )
    suspend fun otherFormsOfVerb(formId: String): List<FormWithAnswers>

    @Query("SELECT * FROM review_states WHERE kind = :kind AND itemId = :itemId")
    suspend fun state(kind: ItemKind, itemId: String): ReviewStateEntity?

    @Upsert
    suspend fun putState(row: ReviewStateEntity)

    @Query("DELETE FROM review_states WHERE kind = :kind AND itemId = :itemId")
    suspend fun deleteState(kind: ItemKind, itemId: String)

    @Query("DELETE FROM review_states")
    suspend fun deleteStates()

    /** Attempts that count for the schedule: not voided and not from a placement test. */
    @Query(
        """
        SELECT a.kind, a.itemId, a.seq, a.localDay, a.result, a.helped
        FROM attempts a JOIN sessions s ON s.id = a.sessionId
        WHERE a.kind = :kind AND a.itemId = :itemId AND a.voidedAt IS NULL AND s.kind <> 'PLACEMENT_TEST'
        ORDER BY a.seq
        """,
    )
    suspend fun events(kind: ItemKind, itemId: String): List<EventRow>

    @Query(
        """
        SELECT a.kind, a.itemId, a.seq, a.localDay, a.result, a.helped
        FROM attempts a JOIN sessions s ON s.id = a.sessionId
        WHERE a.voidedAt IS NULL AND s.kind <> 'PLACEMENT_TEST'
        ORDER BY a.kind, a.itemId, a.seq
        """,
    )
    suspend fun allEvents(): List<EventRow>
}

data class EventRow(
    val kind: ItemKind,
    val itemId: String,
    val seq: Long,
    val localDay: Long,
    val result: AttemptResult,
    val helped: Boolean,
)
