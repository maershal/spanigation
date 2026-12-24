package io.github.maershal.spanigation.data.db

import androidx.room.Dao
import androidx.room.Query
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.settings.AnswerMethod

/**
 * Sums for the statistics of G01a. SQL does the counting, so the history is never read into memory. A row of `attempts`
 * exists only for a graded question; voided grades and placement tests are left out by [COUNTED].
 */
@Dao
interface StatsDao {
    /** One row for every day with an answer, over the whole history. */
    @Query(
        """
        SELECT a.localDay, COUNT(*) AS answers FROM attempts a JOIN sessions s ON s.id = a.sessionId
        WHERE $COUNTED GROUP BY a.localDay
        """,
    )
    suspend fun answersByDay(): List<DayRow>

    @Query("SELECT COUNT(*) FROM attempts a JOIN sessions s ON s.id = a.sessionId WHERE $COUNTED AND a.localDay = :day")
    suspend fun answersOn(day: Long): Int

    /** Days are counted from 1970-01-01, both ends included. */
    @Query(
        """
        SELECT a.kind, a.answerMethod, COUNT(*) AS total, SUM($INDEPENDENT) AS independent,
            SUM(a.helped) AS helped, SUM(a.result = 'ACCENT') AS accents
        FROM attempts a JOIN sessions s ON s.id = a.sessionId
        WHERE $COUNTED AND a.localDay BETWEEN :from AND :to
        GROUP BY a.kind, a.answerMethod
        """,
    )
    suspend fun resultsByMethod(from: Long, to: Long): List<MethodResultRow>

    /** An exercise counts for the tense of its target form. Withdrawn content keeps its results. */
    @Query(
        """
        SELECT f.category, COUNT(*) AS total, SUM($INDEPENDENT) AS independent
        FROM attempts a JOIN sessions s ON s.id = a.sessionId
            LEFT JOIN exercise_forms ef ON a.kind = 'EXERCISE' AND ef.exerciseId = a.itemId AND ef.position = 0
            JOIN forms f ON f.id = CASE a.kind WHEN 'FORM' THEN a.itemId ELSE ef.formId END
        WHERE $COUNTED AND a.localDay BETWEEN :from AND :to
        GROUP BY f.category
        """,
    )
    suspend fun resultsByTense(from: Long, to: Long): List<TenseResultRow>

    /** Tenses of the answers of one day, from the first one. An exercise counts as in [resultsByTense]. */
    @Query(
        """
        SELECT f.category
        FROM attempts a JOIN sessions s ON s.id = a.sessionId
            LEFT JOIN exercise_forms ef ON a.kind = 'EXERCISE' AND ef.exerciseId = a.itemId AND ef.position = 0
            JOIN forms f ON f.id = CASE a.kind WHEN 'FORM' THEN a.itemId ELSE ef.formId END
        WHERE $COUNTED AND a.localDay = :day
        ORDER BY a.seq
        """,
    )
    suspend fun tensesOn(day: Long): List<String>

    /**
     * Forms with the most answers that were wrong or given with help, then with the lowest share of the others. A form
     * answered only once is not called hard unless it still waits for correction.
     */
    @Query(
        """
        SELECT f.verbId, v.lemma, f.category, f.person, COUNT(*) AS total, SUM($INDEPENDENT) AS independent
        FROM attempts a JOIN sessions s ON s.id = a.sessionId
            JOIN forms f ON f.id = a.itemId JOIN verbs v ON v.id = f.verbId
            LEFT JOIN review_states r ON r.kind = 'FORM' AND r.itemId = f.id
        WHERE a.kind = 'FORM' AND $COUNTED AND a.localDay BETWEEN :from AND :to AND $PRACTISED
        GROUP BY f.id
        HAVING SUM($INDEPENDENT) < COUNT(*) AND (r.step = 0 OR COUNT(*) >= 2)
        ORDER BY COUNT(*) - SUM($INDEPENDENT) DESC, 1.0 * SUM($INDEPENDENT) / COUNT(*), MAX(a.seq) DESC
        LIMIT :limit
        """,
    )
    suspend fun hardForms(from: Long, to: Long, limit: Int): List<HardFormRow>

    /** Forms that can be practised, counted by their step. The step is null for new ones. */
    @Query(
        """
        SELECT r.step, COUNT(*) AS forms
        FROM forms f JOIN verbs v ON v.id = f.verbId LEFT JOIN review_states r ON r.kind = 'FORM' AND r.itemId = f.id
        WHERE $PRACTISED GROUP BY r.step
        """,
    )
    suspend fun formsByStep(): List<StepRow>

    /** Only forms that have been answered. */
    @Query("SELECT f.id, r.step FROM review_states r JOIN forms f ON f.id = r.itemId WHERE r.kind = 'FORM' AND f.verbId = :verbId")
    suspend fun stepsOf(verbId: String): List<FormStepRow>

    @Query(
        """
        SELECT COUNT(*) FROM review_states r JOIN exercises e ON e.id = r.itemId
            JOIN exercise_forms ef ON ef.exerciseId = e.id AND ef.position = 0
            JOIN forms f ON f.id = ef.formId JOIN verbs v ON v.id = f.verbId
        WHERE r.kind = 'EXERCISE' AND r.step = 0 AND e.active AND $PRACTISED
        """,
    )
    suspend fun sentencesToFix(): Int
}

private const val COUNTED = "a.voidedAt IS NULL AND s.kind <> 'PLACEMENT_TEST'"

private const val INDEPENDENT = "a.result = 'CORRECT' AND a.helped = 0"

/** What a new round could ask: active and not switched off in practice. */
private const val PRACTISED = """
            f.active AND v.active
            AND f.verbId NOT IN (SELECT itemId FROM practice_exclusions WHERE kind = 'VERB')
            AND f.id NOT IN (SELECT itemId FROM practice_exclusions WHERE kind = 'FORM')
"""

data class DayRow(val localDay: Long, val answers: Int)

data class MethodResultRow(
    val kind: ItemKind,
    val answerMethod: AnswerMethod,
    val total: Int,
    val independent: Int,
    val helped: Int,
    val accents: Int,
)

data class TenseResultRow(val category: String, val total: Int, val independent: Int)

data class HardFormRow(
    val verbId: String,
    val lemma: String,
    val category: String,
    val person: String,
    val total: Int,
    val independent: Int,
)

data class StepRow(val step: Int?, val forms: Int)

data class FormStepRow(val id: String, val step: Int)
