package io.github.maershal.spanigation.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Library content. Rows are never deleted once learning history may point at them; they become inactive.
// No foreign key cascades, so a careless delete fails instead of removing dependent data.

/** [revision] grows with every change of the record; [batchId] is the batch that last changed it. */
data class ContentMeta(
    val revision: Int,
    val active: Boolean,
    val batchId: Long,
)

@Entity(
    tableName = "verbs",
    foreignKeys = [ForeignKey(ImportBatchEntity::class, ["id"], ["batchId"])],
    indices = [Index("lemma"), Index("rank"), Index("active", "searchKey"), Index("batchId")],
)
data class VerbEntity(
    @PrimaryKey val id: String,
    val lemma: String,
    /** Accent-free key for searching only. */
    val searchKey: String,
    val pl: String,
    val rank: Int?,
    val regularity: String?,
    val pronominal: Boolean?,
    @Embedded val meta: ContentMeta,
)

/** Copy of the registry in `VerbCategory`, refreshed with every batch, so that SQL can refer to it. */
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val code: String,
    val nameEs: String,
    val groupName: String,
    val position: Int,
    val usesHaber: Boolean,
)

@Entity(
    tableName = "forms",
    foreignKeys = [
        ForeignKey(VerbEntity::class, ["id"], ["verbId"]),
        ForeignKey(CategoryEntity::class, ["code"], ["category"]),
        ForeignKey(ImportBatchEntity::class, ["id"], ["batchId"]),
    ],
    indices = [
        Index("verbId", "category", "person", unique = true),
        Index("category", "person", "active"),
        Index("batchId"),
    ],
)
data class FormEntity(
    @PrimaryKey val id: String,
    val verbId: String,
    val category: String,
    val person: String,
    @Embedded val meta: ContentMeta,
)

/** Position 0 is the answer that gets displayed; all of them are correct. */
@Entity(
    tableName = "answers",
    primaryKeys = ["formId", "position"],
    foreignKeys = [ForeignKey(FormEntity::class, ["id"], ["formId"])],
    indices = [Index("formId", "answerKey", unique = true), Index("answerKey"), Index("searchKey")],
)
data class AnswerEntity(
    val formId: String,
    val position: Int,
    val text: String,
    /** Normalized for grading; accents are kept. */
    val answerKey: String,
    /** Accent-free key for searching only. */
    val searchKey: String,
)

@Entity(
    tableName = "not_applicable",
    primaryKeys = ["verbId", "category", "person"],
    foreignKeys = [
        ForeignKey(VerbEntity::class, ["id"], ["verbId"]),
        ForeignKey(CategoryEntity::class, ["code"], ["category"]),
        ForeignKey(ImportBatchEntity::class, ["id"], ["batchId"]),
    ],
    indices = [Index("category"), Index("batchId")],
)
data class NotApplicableEntity(
    val verbId: String,
    val category: String,
    val person: String,
    val reasonPl: String,
    @Embedded val meta: ContentMeta,
)

@Entity(
    tableName = "exercises",
    foreignKeys = [ForeignKey(ImportBatchEntity::class, ["id"], ["batchId"])],
    indices = [Index("active", "level", "topic"), Index("batchId")],
)
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val level: String,
    val topic: String,
    val sentenceEs: String,
    val pl: String,
    val whyPl: String,
    @Embedded val meta: ContentMeta,
)

/** Position 0 is the target form, the rest are accepted alternatives. */
@Entity(
    tableName = "exercise_forms",
    primaryKeys = ["exerciseId", "position"],
    foreignKeys = [
        ForeignKey(ExerciseEntity::class, ["id"], ["exerciseId"]),
        ForeignKey(FormEntity::class, ["id"], ["formId"]),
    ],
    indices = [Index("exerciseId", "formId", unique = true), Index("formId")],
)
data class ExerciseFormEntity(
    val exerciseId: String,
    val position: Int,
    val formId: String,
)

/** Local permission to hide cues. It covers one [exerciseRevision], so changed content needs a new decision. */
@Entity(
    tableName = "hint_permissions",
    primaryKeys = ["exerciseId", "exerciseRevision"],
    foreignKeys = [ForeignKey(ExerciseEntity::class, ["id"], ["exerciseId"])],
)
data class HintPermissionEntity(
    val exerciseId: String,
    val exerciseRevision: Int,
    val canHideCategory: Boolean,
    val canHidePerson: Boolean,
    val decidedAt: Long,
)

/** The form stands in [es] from [targetStart] up to [targetEnd], counted in code points. */
@Entity(
    tableName = "verb_examples",
    foreignKeys = [
        ForeignKey(VerbEntity::class, ["id"], ["verbId"]),
        ForeignKey(FormEntity::class, ["id"], ["formId"]),
        ForeignKey(ImportBatchEntity::class, ["id"], ["batchId"]),
    ],
    indices = [Index("verbId", "active"), Index("formId", "active"), Index("batchId")],
)
data class VerbExampleEntity(
    @PrimaryKey val id: String,
    val verbId: String,
    val formId: String,
    val answer: String,
    val es: String,
    val pl: String,
    val targetStart: Int,
    val targetEnd: Int,
    val register: String?,
    val whyPl: String?,
    @Embedded val meta: ContentMeta,
)

@Entity(
    tableName = "notes",
    foreignKeys = [
        ForeignKey(CategoryEntity::class, ["code"], ["category"]),
        ForeignKey(ImportBatchEntity::class, ["id"], ["batchId"]),
    ],
    indices = [Index("batchId")],
)
data class NoteEntity(
    @PrimaryKey val category: String,
    val meaningPl: String,
    val cuesPl: String,
    val pitfallPl: String,
    val contrastPl: String,
    @Embedded val meta: ContentMeta,
)

@Entity(
    tableName = "note_examples",
    primaryKeys = ["category", "position"],
    foreignKeys = [ForeignKey(NoteEntity::class, ["category"], ["category"])],
)
data class NoteExampleEntity(
    val category: String,
    val position: Int,
    val es: String,
    val pl: String,
    val whyPl: String,
)

@Entity(
    tableName = "builds",
    primaryKeys = ["formId", "answer"],
    foreignKeys = [
        ForeignKey(FormEntity::class, ["id"], ["formId"]),
        ForeignKey(ImportBatchEntity::class, ["id"], ["batchId"]),
    ],
    indices = [Index("batchId")],
)
data class BuildEntity(
    val formId: String,
    val answer: String,
    val rulePl: String,
    @Embedded val meta: ContentMeta,
)

/** `keep`, `remove` and `add` use [text]; `replace` turns [text] into [replacement]. */
@Entity(
    tableName = "build_blocks",
    primaryKeys = ["formId", "answer", "position"],
    foreignKeys = [ForeignKey(BuildEntity::class, ["formId", "answer"], ["formId", "answer"])],
)
data class BuildBlockEntity(
    val formId: String,
    val answer: String,
    val position: Int,
    val op: String,
    val text: String,
    val replacement: String?,
)
