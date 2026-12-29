package io.github.maershal.spanigation.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.OccurrencePhase
import io.github.maershal.spanigation.domain.settings.AnswerMethod

@Dao
interface LearningDao {
    @Insert
    suspend fun insertSession(row: SessionEntity)

    @Insert
    suspend fun insertOccurrences(rows: List<OccurrenceEntity>)

    @Query("SELECT * FROM sessions WHERE openKind = :kind")
    suspend fun openSession(kind: SessionKind): SessionEntity?

    @Query("UPDATE sessions SET openKind = NULL, endedAt = :now WHERE id = :id AND openKind IS NOT NULL")
    suspend fun closeSession(id: String, now: Long): Int

    @Query("UPDATE sessions SET answerMethod = :method WHERE id = :id")
    suspend fun setSessionMethod(id: String, method: AnswerMethod)

    @Query(
        """
        UPDATE session_occurrences SET answerMethod = :method
        WHERE sessionId = :sessionId AND position >= :from AND phase = 'QUESTION'
        """,
    )
    suspend fun setQuestionMethods(sessionId: String, from: Int, method: AnswerMethod)

    @Query("UPDATE session_occurrences SET answerMethod = :method WHERE sessionId = :sessionId AND position = :position")
    suspend fun setQuestionMethod(sessionId: String, position: Int, method: AnswerMethod)

    @Query("SELECT * FROM session_occurrences WHERE sessionId = :sessionId ORDER BY position")
    suspend fun occurrences(sessionId: String): List<OccurrenceEntity>

    /** Every known state with the cue shown at the attempt that produced it. */
    @Query(
        """
        SELECT s.itemId, s.step, s.dueDay, s.lastSeq, o.pronoun, s.stability, s.difficulty, s.lastDay
        FROM review_states s JOIN attempts a ON a.seq = s.lastSeq
            JOIN session_occurrences o ON o.sessionId = a.sessionId AND o.position = a.position
        WHERE s.kind = :kind
        """,
    )
    suspend fun statesForPlanning(kind: ItemKind): List<PlanningStateRow>

    /**
     * All valid grades of the rounds with the latest [limit] forms answered with [method], in the order they were given.
     * The time between two of them is counted in Kotlin, because the SQLite of Android 8–10 has no window functions.
     */
    @Query(
        """
        SELECT a.sessionId, s.startedAt, a.gradedAt, a.kind, a.answerMethod
        FROM attempts a JOIN sessions s ON s.id = a.sessionId
        WHERE a.voidedAt IS NULL AND a.sessionId IN (
            SELECT sessionId FROM (
                SELECT p.sessionId FROM attempts p JOIN sessions r ON r.id = p.sessionId
                WHERE p.kind = 'FORM' AND p.answerMethod = :method AND p.voidedAt IS NULL AND r.kind <> 'PLACEMENT_TEST'
                ORDER BY p.seq DESC LIMIT :limit
            )
        )
        ORDER BY a.seq
        """,
    )
    suspend fun gradeMoments(method: AnswerMethod, limit: Int): List<GradeMomentRow>

    /** The latest valid attempt at any sentence with the given target form, even a withdrawn sentence. */
    @Query(
        """
        SELECT ef.formId, MAX(s.lastSeq) AS lastSeq
        FROM review_states s JOIN exercise_forms ef ON ef.exerciseId = s.itemId AND ef.position = 0
        WHERE s.kind = 'EXERCISE'
        GROUP BY ef.formId
        """,
    )
    suspend fun latestByTarget(): List<TargetSeqRow>

    /** The target form of an exercise that can still be asked, or null when it is withdrawn. */
    @Query(
        """
        SELECT ef.formId FROM exercises e JOIN exercise_forms ef ON ef.exerciseId = e.id AND ef.position = 0
        WHERE e.active AND e.id = :exerciseId
        """,
    )
    suspend fun activeTargetForm(exerciseId: String): String?

    /** In display order; empty when the form or its verb is withdrawn. */
    @Query(
        """
        SELECT a.text FROM answers a JOIN forms f ON f.id = a.formId JOIN verbs v ON v.id = f.verbId
        WHERE f.active AND v.active AND f.id = :formId ORDER BY a.position
        """,
    )
    suspend fun activeAnswers(formId: String): List<String>

    /** The other accepted forms of an exercise that can still be asked, in the order of the pack. */
    @Query(
        """
        SELECT f.category, a.text FROM exercise_forms ef JOIN forms f ON f.id = ef.formId
            JOIN verbs v ON v.id = f.verbId JOIN answers a ON a.formId = f.id
        WHERE ef.exerciseId = :exerciseId AND ef.position > 0 AND f.active AND v.active
        ORDER BY ef.position, a.position
        """,
    )
    suspend fun activeAlternatives(exerciseId: String): List<AlternativeRow>

    @Query("SELECT category FROM forms WHERE id = :formId")
    suspend fun categoryOf(formId: String): String?

    /** The decision about the present content of the exercise; one about an earlier revision does not count. */
    @Query(
        """
        SELECT h.* FROM hint_permissions h JOIN exercises e ON e.id = h.exerciseId AND e.revision = h.exerciseRevision
        WHERE e.id = :exerciseId
        """,
    )
    suspend fun currentHintPermission(exerciseId: String): HintPermissionEntity?

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun session(id: String): SessionEntity?

    @Query("SELECT * FROM session_occurrences WHERE sessionId = :sessionId AND position = :position")
    suspend fun occurrence(sessionId: String, position: Int): OccurrenceEntity?

    /** The valid grade of a question. There is at most one, next to any number of voided ones. */
    @Query("SELECT * FROM attempts WHERE sessionId = :sessionId AND position = :position AND voidedAt IS NULL")
    suspend fun attempt(sessionId: String, position: Int): AttemptEntity?

    @Query("SELECT * FROM attempts WHERE seq = :seq")
    suspend fun attempt(seq: Long): AttemptEntity?

    @Insert
    suspend fun insertAttempt(row: AttemptEntity): Long

    @Query("UPDATE attempts SET voidedAt = :now WHERE seq = :seq AND voidedAt IS NULL")
    suspend fun voidAttempt(seq: Long, now: Long): Int

    /** Also clears the typed text: only an open question and a checked text, see [setChecked], still need it. */
    @Query(
        """
        UPDATE session_occurrences SET phase = :phase, draftText = '', draftCursor = 0
        WHERE sessionId = :sessionId AND position = :position
        """,
    )
    suspend fun setPhase(sessionId: String, position: Int, phase: OccurrencePhase)

    /** Goes back to an earlier phase after its grade was voided. Unlike [setPhase] it leaves the typed text alone. */
    @Query("UPDATE session_occurrences SET phase = :phase WHERE sessionId = :sessionId AND position = :position")
    suspend fun returnToPhase(sessionId: String, position: Int, phase: OccurrencePhase)

    @Query("UPDATE session_occurrences SET helped = 1 WHERE sessionId = :sessionId AND position = :position")
    suspend fun setHelped(sessionId: String, position: Int)

    /** Keeps the graded text for the feedback, which is shown until the user goes on. */
    @Query(
        """
        UPDATE session_occurrences
        SET phase = 'CHECKED', draftText = :text, draftCursor = :cursor, draftVersion = draftVersion + 1
        WHERE sessionId = :sessionId AND position = :position
        """,
    )
    suspend fun setChecked(sessionId: String, position: Int, text: String, cursor: Int)

    @Query("UPDATE session_occurrences SET draftText = '', draftCursor = 0 WHERE sessionId = :sessionId")
    suspend fun clearDrafts(sessionId: String)

    /** Changes nothing unless the version is newer and an open round is at this question, still unanswered. */
    @Query(
        """
        UPDATE session_occurrences SET draftText = :text, draftCursor = :cursor, draftVersion = :version
        WHERE sessionId = :sessionId AND position = :position AND phase = 'QUESTION' AND draftVersion < :version
            AND EXISTS (
                SELECT 1 FROM sessions
                WHERE id = :sessionId AND openKind IS NOT NULL AND currentPosition = :position
            )
        """,
    )
    suspend fun saveDraft(sessionId: String, position: Int, text: String, cursor: Int, version: Long): Int

    /** One statement, so the book can never be open before the help is recorded. */
    @Query(
        """
        UPDATE session_occurrences SET openBookForms = :forms, helped = (helped OR phase = 'QUESTION')
        WHERE sessionId = :sessionId AND position = :position
        """,
    )
    suspend fun openBook(sessionId: String, position: Int, forms: String)

    /** Whether both forms belong to the same verb and tense, which is what one page of the book shows. */
    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM forms a JOIN forms b ON b.verbId = a.verbId AND b.category = a.category
            WHERE a.id = :formId AND b.id = :otherId
        )
        """,
    )
    suspend fun areOnOnePage(formId: String, otherId: String): Boolean

    /** Changes nothing when the book is closed. A null [forms] closes it. */
    @Query(
        """
        UPDATE session_occurrences SET openBookForms = :forms
        WHERE sessionId = :sessionId AND position = :position AND openBookForms IS NOT NULL
        """,
    )
    suspend fun setBookForms(sessionId: String, position: Int, forms: String?): Int

    @Query("SELECT * FROM attempts WHERE sessionId = :sessionId AND voidedAt IS NULL ORDER BY seq")
    suspend fun validAttempts(sessionId: String): List<AttemptEntity>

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

    @Query("SELECT * FROM review_states")
    suspend fun allStates(): List<ReviewStateEntity>

    /** Whether some state still comes from the schedule with fixed intervals. */
    @Query("SELECT EXISTS(SELECT 1 FROM review_states WHERE stability IS NULL)")
    suspend fun hasOldStates(): Boolean

    @Upsert
    suspend fun putState(row: ReviewStateEntity)

    @Insert
    suspend fun insertStates(rows: List<ReviewStateEntity>)

    @Query("DELETE FROM review_states WHERE kind = :kind AND itemId = :itemId")
    suspend fun deleteState(kind: ItemKind, itemId: String)

    @Query("DELETE FROM review_states")
    suspend fun deleteStates()

    /** Forms whose first valid grade was given on [day], in any kind of round. */
    @Query(
        """
        SELECT COUNT(*) FROM (
            SELECT 1 FROM attempts a JOIN sessions s ON s.id = a.sessionId
            WHERE a.kind = 'FORM' AND a.voidedAt IS NULL AND s.kind <> 'PLACEMENT_TEST'
            GROUP BY a.itemId HAVING MIN(a.localDay) = :day
        )
        """,
    )
    suspend fun countFormsStartedOn(day: Long): Int

    /** Attempts that count for the schedule: not voided and not from a placement test. */
    @Query(
        """
        SELECT a.kind, a.itemId, a.seq, a.localDay, a.result, a.helped, a.answerMethod
        FROM attempts a JOIN sessions s ON s.id = a.sessionId
        WHERE a.kind = :kind AND a.itemId = :itemId AND a.voidedAt IS NULL AND s.kind <> 'PLACEMENT_TEST'
        ORDER BY a.seq
        """,
    )
    suspend fun events(kind: ItemKind, itemId: String): List<EventRow>

    @Query(
        """
        SELECT a.kind, a.itemId, a.seq, a.localDay, a.result, a.helped, a.answerMethod
        FROM attempts a JOIN sessions s ON s.id = a.sessionId
        WHERE a.voidedAt IS NULL AND s.kind <> 'PLACEMENT_TEST'
        ORDER BY a.kind, a.itemId, a.seq
        """,
    )
    suspend fun allEvents(): List<EventRow>

    /**
     * Answers that were another form of the same verb, oldest first. A sentence counts for its target form. Voided
     * grades and placement tests are left out, as in the statistics.
     */
    @Query(
        """
        SELECT f.verbId, f.category, f.person, a.matchedFormIds, a.localDay
        FROM attempts a JOIN sessions s ON s.id = a.sessionId
            LEFT JOIN exercise_forms ef ON a.kind = 'EXERCISE' AND ef.exerciseId = a.itemId AND ef.position = 0
            JOIN forms f ON f.id = CASE a.kind WHEN 'FORM' THEN a.itemId ELSE ef.formId END
        WHERE a.result = 'OTHER_FORM' AND a.voidedAt IS NULL AND s.kind <> 'PLACEMENT_TEST'
        ORDER BY a.seq
        """,
    )
    suspend fun formMistakes(): List<FormMistakeRow>

    /** Names and switches of forms by ID, also of withdrawn ones. */
    @Query(
        """
        SELECT f.id, v.lemma, f.active AND v.active AS isActive,
            f.verbId NOT IN (SELECT itemId FROM practice_exclusions WHERE kind = 'VERB')
                AND f.id NOT IN (SELECT itemId FROM practice_exclusions WHERE kind = 'FORM') AS isSwitchedOn
        FROM forms f JOIN verbs v ON v.id = f.verbId WHERE f.id IN (:ids)
        """,
    )
    suspend fun mistakenForms(ids: Collection<String>): List<MistakenFormRow>

    @Query("SELECT * FROM answers WHERE formId IN (:ids) ORDER BY formId, position")
    suspend fun answersOf(ids: Collection<String>): List<AnswerEntity>

    /** Of [ids] only the forms that can still be asked, whether switched off in practice or not. */
    @Query(
        """
        SELECT f.id, f.verbId, f.category, f.person, f.revision FROM forms f JOIN verbs v ON v.id = f.verbId
        WHERE f.active AND v.active AND f.id IN (:ids) ORDER BY f.id
        """,
    )
    suspend fun activeForms(ids: Collection<String>): List<CandidateRow>
}

data class PlanningStateRow(
    val itemId: String,
    val step: Int,
    val dueDay: Long,
    val lastSeq: Long,
    val pronoun: String?,
    /** Null in a row of an older schedule that has not been counted again yet, as are the next two. */
    val stability: Long? = null,
    val difficulty: Long? = null,
    val lastDay: Long? = null,
)

data class GradeMomentRow(
    val sessionId: String,
    val startedAt: Long,
    val gradedAt: Long,
    val kind: ItemKind,
    val answerMethod: AnswerMethod,
)

data class AlternativeRow(val category: String, val text: String)

data class TargetSeqRow(val formId: String, val lastSeq: Long)

data class FormMistakeRow(
    val verbId: String,
    val category: String,
    val person: String,
    val matchedFormIds: String?,
    val localDay: Long,
)

data class MistakenFormRow(val id: String, val lemma: String, val isActive: Boolean, val isSwitchedOn: Boolean)

data class EventRow(
    val kind: ItemKind,
    val itemId: String,
    val seq: Long,
    val localDay: Long,
    val result: AttemptResult,
    val helped: Boolean,
    val answerMethod: AnswerMethod,
)
