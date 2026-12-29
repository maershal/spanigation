package io.github.maershal.spanigation.data.db

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.maershal.spanigation.domain.library.PoolSize
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.library.VerbName
import io.github.maershal.spanigation.domain.library.VerbSearchEntry
import kotlinx.coroutines.flow.Flow

/** Read-only queries over active content, and the owner's decisions: exclusions from practice, favourites and hidden hints. */
@Dao
interface LibraryDao {
    @Query(
        """
        SELECT
            (SELECT COUNT(*) FROM verbs WHERE active) AS verbs,
            (SELECT COUNT(*) FROM forms WHERE active) AS forms,
            (SELECT COUNT(*) FROM builds WHERE active) AS builds,
            (SELECT COUNT(*) FROM notes WHERE active) AS notes,
            (SELECT COUNT(*) FROM exercises WHERE active) AS exercises,
            (SELECT COUNT(*) FROM verb_examples WHERE active) AS examples,
            EXISTS(
                SELECT 1 FROM import_batches b WHERE b.trust = 'EXAMPLE' AND (
                    EXISTS(SELECT 1 FROM verbs WHERE batchId = b.id AND active) OR
                    EXISTS(SELECT 1 FROM forms WHERE batchId = b.id AND active) OR
                    EXISTS(SELECT 1 FROM builds WHERE batchId = b.id AND active) OR
                    EXISTS(SELECT 1 FROM notes WHERE batchId = b.id AND active) OR
                    EXISTS(SELECT 1 FROM exercises WHERE batchId = b.id AND active) OR
                    EXISTS(SELECT 1 FROM verb_examples WHERE batchId = b.id AND active)
                )
            ) AS hasExamples,
            EXISTS(
                SELECT 1 FROM changes c JOIN import_batches b ON b.id = c.batchId
                WHERE b.revertedAt IS NULL AND c.recordType <> '${ChangeEntity.DECISION}'
            ) AS canUndo
        """,
    )
    fun summary(): Flow<SummaryRow>

    // The range works like a prefix match, but unlike LIKE it uses the index and needs no escaping. Neither does INSTR.
    /**
     * Every active verb. An empty [from] matches no form, so that the whole list does not read all answers.
     * Only [looksInside] reads all their keys, once: the CASE keeps the subquery from running without it.
     */
    @Query(
        """
        SELECT v.id, v.lemma, v.searchKey, v.pl, v.rank, (:from <> '' AND v.id IN (
            SELECT f.verbId FROM answers a JOIN forms f ON f.id = a.formId
            WHERE f.active AND a.searchKey BETWEEN :from AND :to
        )) AS hasMatchingForm,
            (:from <> '' AND v.id IN (
                SELECT f.verbId FROM answers a JOIN forms f ON f.id = a.formId WHERE f.active AND a.searchKey = :from
            )) AS hasExactForm,
            CASE WHEN :looksInside THEN v.id IN (
                SELECT f.verbId FROM answers a JOIN forms f ON f.id = a.formId
                WHERE f.active AND INSTR(a.searchKey, :from) > 0
            ) ELSE 0 END AS hasFormWithin,
            v.id NOT IN (SELECT itemId FROM practice_exclusions WHERE kind = 'VERB') AS isOn,
            COALESCE(c.formsOn, 0) AS formsOn, COALESCE(c.forms, 0) AS forms,
            v.id IN (SELECT verbId FROM favorites) AS isFavorite
        FROM verbs v LEFT JOIN (
            SELECT verbId, COUNT(*) AS forms,
                SUM(id NOT IN (SELECT itemId FROM practice_exclusions WHERE kind = 'FORM')) AS formsOn
            FROM forms WHERE active GROUP BY verbId
        ) c ON c.verbId = v.id
        WHERE v.active
        """,
    )
    suspend fun searchEntries(from: String, to: String, looksInside: Boolean): List<VerbSearchEntry>

    @Query(
        """
        SELECT f.verbId, f.category, f.person, a.text AS answer, a.searchKey BETWEEN :from AND :to AS isStart
        FROM forms f JOIN answers a ON a.formId = f.id
        WHERE f.active AND f.verbId IN (:verbIds)
            AND (a.searchKey BETWEEN :from AND :to OR (:looksInside AND INSTR(a.searchKey, :from) > 0))
        ORDER BY f.id, a.position
        """,
    )
    suspend fun matchingAnswers(
        verbIds: Collection<String>,
        from: String,
        to: String,
        looksInside: Boolean,
    ): List<AnswerMatchRow>

    @Query("SELECT * FROM verbs WHERE active AND id IN (:ids)")
    suspend fun verbsById(ids: Collection<String>): List<VerbEntity>

    @Query("SELECT * FROM verbs WHERE id IN (:ids)")
    suspend fun verbsEvenWithdrawn(ids: Collection<String>): List<VerbEntity>

    @Query("SELECT * FROM forms WHERE id IN (:ids)")
    suspend fun formsEvenWithdrawn(ids: Collection<String>): List<FormEntity>

    @Transaction
    @Query("SELECT * FROM forms WHERE active AND id IN (:ids)")
    suspend fun formsById(ids: Collection<String>): List<FormWithAnswers>

    /** Forms of other verbs with this very answer, the most frequent verbs first. */
    @Query(
        """
        SELECT f.id FROM answers a
        JOIN forms f ON f.id = a.formId
        JOIN verbs v ON v.id = f.verbId
        WHERE a.answerKey = :key AND f.active AND v.active AND f.verbId <> :excludingVerbId
        ORDER BY v.rank IS NULL, v.rank, f.id
        LIMIT :limit
        """,
    )
    suspend fun activeFormIdsByAnswerKey(key: String, excludingVerbId: String, limit: Int): List<String>

    @Transaction
    @Query("SELECT * FROM forms WHERE active AND verbId = :verbId")
    suspend fun formsOfVerb(verbId: String): List<FormWithAnswers>

    @Query("SELECT * FROM not_applicable WHERE active AND verbId = :verbId")
    suspend fun notApplicable(verbId: String): List<NotApplicableEntity>

    /** Sentences that teach a form of [verbId], each with the first answer of that form. */
    @Query(
        """
        SELECT e.id, f.category, f.person, e.sentenceEs, a.text AS answer, e.pl, e.whyPl
        FROM forms f JOIN exercise_forms ef ON ef.formId = f.id AND ef.position = 0
            JOIN exercises e ON e.id = ef.exerciseId JOIN answers a ON a.formId = f.id AND a.position = 0
        WHERE f.verbId = :verbId AND f.active AND e.active
        """,
    )
    suspend fun exerciseSentences(verbId: String): List<ExampleRow>

    @Query(
        """
        SELECT e.* FROM verb_examples e JOIN forms f ON f.id = e.formId
        WHERE e.verbId = :verbId AND e.active AND f.active
        """,
    )
    suspend fun examplesOfVerb(verbId: String): List<VerbExampleEntity>

    @Query(
        """
        SELECT e.* FROM verb_examples e JOIN forms f ON f.id = e.formId
        WHERE e.formId = :formId AND e.active AND f.active
        ORDER BY e.id
        """,
    )
    suspend fun examplesOfForm(formId: String): List<VerbExampleEntity>

    @Transaction
    @Query("SELECT * FROM exercises WHERE active AND id = :id")
    suspend fun exercise(id: String): ExerciseWithForms?

    @Transaction
    @Query("SELECT * FROM exercises WHERE id IN (:ids)")
    suspend fun exercisesEvenWithdrawn(ids: Collection<String>): List<ExerciseWithForms>

    /** Active sentences with an active target form, counted by level and topic. */
    @Query(
        """
        SELECT e.level, e.topic, COUNT(*) AS sentences,
            COALESCE(MAX(h.canHideCategory), 0) AS canHideCategory, COALESCE(MAX(h.canHidePerson), 0) AS canHidePerson
        FROM exercises e JOIN exercise_forms ef ON ef.exerciseId = e.id AND ef.position = 0
            JOIN forms f ON f.id = ef.formId JOIN verbs v ON v.id = f.verbId
            LEFT JOIN hint_permissions h ON h.exerciseId = e.id AND h.exerciseRevision = e.revision
        WHERE e.active AND f.active AND v.active
        GROUP BY e.level, e.topic
        """,
    )
    suspend fun exerciseGroups(): List<ExerciseGroupRow>

    @Query("SELECT * FROM hint_permissions WHERE exerciseId = :exerciseId AND exerciseRevision = :revision")
    suspend fun hintPermission(exerciseId: String, revision: Int): HintPermissionEntity?

    @Upsert
    suspend fun putHintPermission(row: HintPermissionEntity)

    @Transaction
    @Query("SELECT * FROM notes WHERE active AND category = :category")
    suspend fun note(category: String): NoteWithExamples?

    @Query("SELECT * FROM builds WHERE active AND formId IN (:formIds) ORDER BY formId, answer")
    suspend fun buildsForForms(formIds: Collection<String>): List<BuildEntity>

    @Query("SELECT * FROM build_blocks WHERE formId IN (:formIds) ORDER BY formId, answer, position")
    suspend fun buildBlocksForForms(formIds: Collection<String>): List<BuildBlockEntity>

    @Query(
        """
        SELECT b.* FROM builds b JOIN forms f ON f.id = b.formId
        WHERE b.active AND f.active AND f.category = :category ORDER BY b.formId, b.answer
        """,
    )
    suspend fun buildsForCategory(category: String): List<BuildEntity>

    @Query(
        """
        SELECT k.* FROM build_blocks k JOIN forms f ON f.id = k.formId
        WHERE f.active AND f.category = :category ORDER BY k.formId, k.answer, k.position
        """,
    )
    suspend fun buildBlocksForCategory(category: String): List<BuildBlockEntity>

    /** Every form of one tense with its first answer and what the path needs to know about its verb. */
    @Query(
        """
        SELECT f.id, f.verbId, f.person, a.text AS answer, v.lemma, v.pronominal, v.rank
        FROM forms f JOIN verbs v ON v.id = f.verbId JOIN answers a ON a.formId = f.id AND a.position = 0
        WHERE f.active AND v.active AND f.category = :category
        """,
    )
    suspend fun courseForms(category: String): List<CourseFormRow>

    /** Every answer in these tenses and persons, without explanations. The verbs may be narrowed to a place in the ranking. */
    @Query(
        """
        SELECT f.id AS formId, f.verbId, v.lemma, v.rank, v.pronominal, f.category, f.person, a.text AS answer
        FROM forms f JOIN verbs v ON v.id = f.verbId JOIN answers a ON a.formId = f.id
        WHERE f.active AND v.active AND f.category IN (:categories) AND f.person IN (:persons)
            AND (:maxRank IS NULL OR v.rank <= :maxRank)
        ORDER BY f.id, a.position
        """,
    )
    suspend fun sudokuForms(categories: Collection<String>, persons: Collection<String>, maxRank: Int?): List<SudokuFormRow>

    /** Forms in these tenses with exactly one answer, without explanations. Those switched off in practice are marked. */
    @Query(
        """
        SELECT f.id AS formId, f.verbId, v.lemma, v.pl, v.rank, f.category, f.person, a.text AS answer,
            f.verbId NOT IN (SELECT itemId FROM practice_exclusions WHERE kind = 'VERB')
                AND f.id NOT IN (SELECT itemId FROM practice_exclusions WHERE kind = 'FORM') AS isInPractice
        FROM forms f JOIN verbs v ON v.id = f.verbId JOIN answers a ON a.formId = f.id
        WHERE f.active AND v.active AND f.category IN (:categories)
            AND NOT EXISTS (SELECT 1 FROM answers b WHERE b.formId = f.id AND b.position <> a.position)
        """,
    )
    suspend fun crosswordForms(categories: Collection<String>): List<CrosswordFormRow>

    @Query(
        """
        SELECT f.category, COUNT(*) AS count FROM forms f JOIN verbs v ON v.id = f.verbId
        WHERE f.active AND v.active GROUP BY f.category
        """,
    )
    suspend fun countFormsByCategory(): List<CategoryCountRow>

    /** By the tense of the target form, without sentences of [otherTopics]. */
    @Query(
        """
        SELECT f.category, COUNT(*) AS count
        FROM exercises e JOIN exercise_forms ef ON ef.exerciseId = e.id AND ef.position = 0
            JOIN forms f ON f.id = ef.formId JOIN verbs v ON v.id = f.verbId
        WHERE e.active AND f.active AND v.active AND e.topic NOT IN (:otherTopics) GROUP BY f.category
        """,
    )
    suspend fun countSentencesByCategory(otherTopics: Collection<String>): List<CategoryCountRow>

    /**
     * Blocks of all forms of one tense, except of [verbId], that change something besides the ending. The most frequent
     * verbs come first. Words before a form, such as *he* or *me*, end with a space and are no change.
     */
    @Query(
        """
        SELECT f.verbId, f.person, k.*
        FROM forms f JOIN verbs v ON v.id = f.verbId
            JOIN builds b ON b.formId = f.id JOIN build_blocks k ON k.formId = b.formId AND k.answer = b.answer
        WHERE f.active AND v.active AND b.active AND f.category = :category AND f.verbId <> :verbId
            AND f.person IN (:persons) AND (
                SELECT SUM(CASE c.op WHEN 'replace' THEN 2 WHEN 'add' THEN c.text NOT LIKE '% ' ELSE 0 END)
                FROM build_blocks c WHERE c.formId = b.formId AND c.answer = b.answer
            ) > 1
        ORDER BY v.rank IS NULL, v.rank, f.id, k.answer, k.position
        """,
    )
    suspend fun changedForms(category: String, persons: Collection<String>, verbId: String): List<ChangedFormRow>

    /**
     * Blocks of every explained form of one tense, also of a regular one and of one that differs only in its ending. The
     * rules are left out, because they take most of the memory.
     */
    @Query(
        """
        SELECT f.verbId, f.person, k.*
        FROM forms f JOIN builds b ON b.formId = f.id JOIN build_blocks k ON k.formId = b.formId AND k.answer = b.answer
        WHERE f.active AND b.active AND f.category = :category
        ORDER BY f.id, k.answer, k.position
        """,
    )
    suspend fun buildBlocksOf(category: String): List<ChangedFormRow>

    /**
     * Changes whenever explanations do: a pack, an edit and an undo all leave a trace in the batches, and a restored
     * backup brings batches of its own.
     */
    @Query(
        """
        SELECT COUNT(*) || '/' || COALESCE(MAX(id), 0) || '/' || COUNT(revertedAt) || '/' || COALESCE(SUM(createdAt), 0)
            || '/' || COALESCE(SUM(revertedAt), 0)
        FROM import_batches
        """,
    )
    suspend fun contentStamp(): String

    @Query("SELECT id, lemma, searchKey, pl FROM verbs WHERE active ORDER BY searchKey, id")
    suspend fun verbNames(): List<VerbName>

    /** What the choice of new forms needs to know about every active verb. */
    @Query("SELECT id, lemma, pronominal, rank FROM verbs WHERE active")
    suspend fun verbTraits(): List<VerbTraitsRow>

    /** One row for every verb that has a form in this tense and person. */
    @Query(
        """
        SELECT f.id, f.verbId, v.lemma, v.rank FROM forms f JOIN verbs v ON v.id = f.verbId
        WHERE f.active AND v.active AND f.category = :category AND f.person = :person
        """,
    )
    suspend fun formsAt(category: String, person: String): List<VerbFormRow>

    /** Lists are ignored when their `any` flag is set. Unknown regularity is `''`, unknown pronominal is -1. */
    @Query(
        """
        SELECT f.id, f.verbId, f.category, f.person, f.revision
        FROM forms f JOIN verbs v ON v.id = f.verbId
        WHERE $FORM_FILTER
        ORDER BY f.id
        """,
    )
    suspend fun formCandidates(
        anyCategory: Boolean,
        categories: List<String>,
        anyPerson: Boolean,
        persons: List<String>,
        anyRegularity: Boolean,
        regularities: List<String>,
        anyPronominal: Boolean,
        pronominal: List<Int>,
        maxRank: Int?,
        includeUnranked: Boolean,
        anyEnding: Boolean,
        endings: List<String>,
        favoritesOnly: Boolean,
        verbId: String?,
    ): List<CandidateRow>

    /** Counts what [formCandidates] would give, unless [ignoresExclusions] without everything switched off in practice. */
    @Query(
        """
        SELECT COUNT(*) AS cards, COUNT(DISTINCT f.verbId) AS verbs
        FROM forms f JOIN verbs v ON v.id = f.verbId
        WHERE $FORM_FILTER
            AND (:ignoresExclusions OR (
                f.verbId NOT IN (SELECT itemId FROM practice_exclusions WHERE kind = 'VERB')
                AND f.id NOT IN (SELECT itemId FROM practice_exclusions WHERE kind = 'FORM')
            ))
        """,
    )
    suspend fun countFormPool(
        anyCategory: Boolean,
        categories: List<String>,
        anyPerson: Boolean,
        persons: List<String>,
        anyRegularity: Boolean,
        regularities: List<String>,
        anyPronominal: Boolean,
        pronominal: List<Int>,
        maxRank: Int?,
        includeUnranked: Boolean,
        anyEnding: Boolean,
        endings: List<String>,
        favoritesOnly: Boolean,
        verbId: String?,
        ignoresExclusions: Boolean,
    ): PoolSize

    /** The form columns describe the target form of the exercise. */
    @Query(
        """
        SELECT e.id, f.verbId, f.category, f.person, e.revision
        FROM exercises e JOIN exercise_forms ef ON ef.exerciseId = e.id AND ef.position = 0
            JOIN forms f ON f.id = ef.formId JOIN verbs v ON v.id = f.verbId
        WHERE e.active AND $FORM_FILTER
            AND (:anyLevel OR e.level IN (:levels))
            AND (:anyTopic OR e.topic IN (:topics))
        ORDER BY e.id
        """,
    )
    suspend fun exerciseCandidates(
        anyCategory: Boolean,
        categories: List<String>,
        anyPerson: Boolean,
        persons: List<String>,
        anyRegularity: Boolean,
        regularities: List<String>,
        anyPronominal: Boolean,
        pronominal: List<Int>,
        maxRank: Int?,
        includeUnranked: Boolean,
        anyEnding: Boolean,
        endings: List<String>,
        favoritesOnly: Boolean,
        verbId: String?,
        anyLevel: Boolean,
        levels: List<String>,
        anyTopic: Boolean,
        topics: List<String>,
    ): List<CandidateRow>

    @Query("SELECT DISTINCT f.category FROM forms f JOIN verbs v ON v.id = f.verbId WHERE f.active AND v.active")
    suspend fun usedCategories(): List<String>

    /** One entry for every active verb, null without a place in the ranking. */
    @Query("SELECT rank FROM verbs WHERE active")
    suspend fun ranks(): List<Int?>

    @Query("SELECT EXISTS(SELECT 1 FROM verbs WHERE active AND regularity IS NULL)")
    suspend fun hasUnknownRegularity(): Boolean

    @Query("SELECT COUNT(*) FROM favorites s JOIN verbs v ON v.id = s.verbId WHERE v.active")
    suspend fun countFavorites(): Int

    @Query("SELECT * FROM practice_exclusions")
    suspend fun practiceExclusions(): List<PracticeExclusionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun excludeFromPractice(row: PracticeExclusionEntity)

    @Query("DELETE FROM practice_exclusions WHERE kind = :kind AND itemId = :itemId")
    suspend fun includeInPractice(kind: PracticeTarget, itemId: String)

    @Query(
        """
        DELETE FROM practice_exclusions WHERE (kind = 'VERB' AND itemId = :verbId)
            OR (kind = 'FORM' AND itemId IN (SELECT id FROM forms WHERE verbId = :verbId))
        """,
    )
    suspend fun includeWholeVerb(verbId: String)

    @Query("DELETE FROM practice_exclusions")
    suspend fun clearExclusions()

    @Query("SELECT verbId FROM favorites")
    suspend fun favorites(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addFavorite(row: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE verbId = :verbId")
    suspend fun removeFavorite(verbId: String)
}

/**
 * Shared by candidates of both kinds, so that the same filter always means the same. The search key has no accents, so
 * its ending without *se* is the one given by the domain, e.g. *ir* for *reírse*.
 */
private const val FORM_FILTER = """
            f.active AND v.active
            AND (:anyCategory OR f.category IN (:categories))
            AND (:anyPerson OR f.person IN (:persons))
            AND (:anyRegularity OR COALESCE(v.regularity, '') IN (:regularities))
            AND (:anyPronominal OR COALESCE(v.pronominal, -1) IN (:pronominal))
            AND (:maxRank IS NULL OR v.rank <= :maxRank OR (:includeUnranked AND v.rank IS NULL))
            AND (:anyEnding OR substr(
                CASE WHEN v.searchKey LIKE '%se' THEN substr(v.searchKey, 1, length(v.searchKey) - 2) ELSE v.searchKey END, -2
            ) IN (:endings))
            AND (NOT :favoritesOnly OR v.id IN (SELECT verbId FROM favorites))
            AND (:verbId IS NULL OR v.id = :verbId)"""

data class SummaryRow(
    val verbs: Int,
    val forms: Int,
    val builds: Int,
    val notes: Int,
    val exercises: Int,
    val examples: Int,
    val hasExamples: Boolean,
    val canUndo: Boolean,
)

data class AnswerMatchRow(
    val verbId: String,
    val category: String,
    val person: String,
    val answer: String,
    /** The answer begins with the query. */
    val isStart: Boolean,
)

data class ExampleRow(
    val id: String,
    val category: String,
    val person: String,
    val sentenceEs: String,
    val answer: String,
    val pl: String,
    val whyPl: String,
)

data class ExerciseGroupRow(
    val level: String,
    val topic: String,
    val sentences: Int,
    val canHideCategory: Boolean,
    val canHidePerson: Boolean,
)

data class ChangedFormRow(val verbId: String, val person: String, @Embedded val block: BuildBlockEntity)

data class VerbFormRow(val id: String, val verbId: String, val lemma: String, val rank: Int?)

data class CourseFormRow(
    val id: String,
    val verbId: String,
    val person: String,
    val answer: String,
    val lemma: String,
    val pronominal: Boolean?,
    val rank: Int?,
)

data class SudokuFormRow(
    val formId: String,
    val verbId: String,
    val lemma: String,
    val rank: Int?,
    val pronominal: Boolean?,
    val category: String,
    val person: String,
    val answer: String,
)

data class CrosswordFormRow(
    val formId: String,
    val verbId: String,
    val lemma: String,
    val pl: String,
    val rank: Int?,
    val category: String,
    val person: String,
    val answer: String,
    val isInPractice: Boolean,
)

data class CategoryCountRow(val category: String, val count: Int)

data class VerbTraitsRow(val id: String, val lemma: String, val pronominal: Boolean?, val rank: Int?)

data class CandidateRow(
    val id: String,
    val verbId: String,
    val category: String,
    val person: String,
    val revision: Int,
)

/** Room does not promise any order of related rows; sort them by position. */
data class FormWithAnswers(
    @Embedded val form: FormEntity,
    @Relation(parentColumn = "id", entityColumn = "formId") val answers: List<AnswerEntity>,
)

data class NoteWithExamples(
    @Embedded val note: NoteEntity,
    @Relation(parentColumn = "category", entityColumn = "category") val examples: List<NoteExampleEntity>,
)
