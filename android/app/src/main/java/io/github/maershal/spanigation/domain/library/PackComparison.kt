package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.content.CategoryNote
import io.github.maershal.spanigation.domain.content.Exercise
import io.github.maershal.spanigation.domain.content.FilledSentence
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.KnownContent
import io.github.maershal.spanigation.domain.content.NotApplicable
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.VerbExample
import io.github.maershal.spanigation.domain.content.VerbForm

/** A withdrawn record is hidden from learning, but its ID and history are still taken. */
data class StoredRecord<out T>(
    val value: T,
    val isActive: Boolean = true,
    val revision: Int = 1,
    val source: RecordSource? = null,
    /** Last changed by hand, or after the compared draft was saved. A pack may replace it only with a clear consent. */
    val isCorrection: Boolean = false,
)

/** The batch that last changed a record. [source] is what its sender declared. */
data class RecordSource(val batchId: Long, val titlePl: String, val source: String, val isManual: Boolean)

/** Whether accepting [proposed] would change nothing. */
fun <T> StoredRecord<T>.holds(proposed: T): Boolean = isActive && value == proposed

/** Only the content in use. */
internal fun <K, T> Map<K, StoredRecord<T>>.active(): Map<K, T> =
    filterValues { it.isActive }.mapValues { it.value.value }

data class BuildKey(val formId: String, val answer: String) {
    val text get() = "$formId$SEPARATOR$answer"

    companion object {
        /** The change log keeps keys written this way, so it must never change. No form ID contains a space. */
        private const val SEPARATOR = " · "

        fun parse(text: String) = BuildKey(text.substringBefore(SEPARATOR), text.substringAfter(SEPARATOR))
    }
}

/**
 * The part of the library that one pack touches, read at one moment. It may hold more than needed, never less:
 * see [LibraryRepository.excerptFor].
 */
data class LibraryExcerpt(
    /** The newest batch at that moment, or null in a library without any. */
    val baseBatchId: Long? = null,
    /** Undoing a batch adds no new one, so both numbers together tell one state of the library from another. */
    val revertedBatches: Int = 0,
    /** Active content that the pack refers to without defining it. */
    val known: KnownContent = KnownContent.Empty,
    val verbs: Map<String, StoredRecord<Verb>> = emptyMap(),
    val forms: Map<String, StoredRecord<VerbForm>> = emptyMap(),
    val exercises: Map<String, StoredRecord<Exercise>> = emptyMap(),
    val notes: Map<VerbCategory, StoredRecord<CategoryNote>> = emptyMap(),
    val builds: Map<BuildKey, StoredRecord<FormBuild>> = emptyMap(),
    /** By the form ID of the excluded slot. */
    val notApplicable: Map<String, StoredRecord<NotApplicable>> = emptyMap(),
    val examples: Map<String, StoredRecord<VerbExample>> = emptyMap(),
)

/**
 * What a pack would do to the library. Nothing here is a consent, and nothing has been stored.
 * Every list is ordered by key, so the order of records in the pack does not matter.
 */
data class PackComparison(
    val packId: String,
    val titlePl: String,
    /** What the sender declares. Plain text, never a proof of approval. */
    val source: String,
    /** See [LibraryExcerpt.baseBatchId]. A newer batch makes this comparison out of date. */
    val baseBatchId: Long?,
    /** See [LibraryExcerpt.revertedBatches]. */
    val revertedBatches: Int,
    val verbs: List<ComparedRecord<Verb>>,
    val forms: List<ComparedRecord<VerbForm>>,
    val exercises: List<ComparedRecord<FilledExercise>>,
    val notes: List<ComparedRecord<CategoryNote>>,
    val builds: List<ComparedRecord<FormBuild>>,
    val notApplicable: List<ComparedRecord<NotApplicable>>,
    val examples: List<ComparedRecord<VerbExample>>,
) {
    /** Everything that needs a decision of its own. */
    val conflicts: List<ConflictId>
        get() = RecordType.entries.flatMap { type ->
            records(type).flatMap { record -> record.conflicts.map { ConflictId(type, record.key, it) } }
        }

    fun records(type: RecordType): List<ComparedRecord<*>> = when (type) {
        RecordType.VERB -> verbs
        RecordType.FORM -> forms
        RecordType.EXERCISE -> exercises
        RecordType.NOTE -> notes
        RecordType.BUILD -> builds
        RecordType.NOT_APPLICABLE -> notApplicable
        RecordType.EXAMPLE -> examples
    }

    /** Every record of the pack is counted exactly once. */
    fun counts(type: RecordType): RecordCounts {
        val byStatus = records(type).groupingBy { it.status }.eachCount()
        fun of(status: RecordStatus) = byStatus[status] ?: 0
        return RecordCounts(
            added = of(RecordStatus.NEW),
            changed = of(RecordStatus.CHANGED),
            identical = of(RecordStatus.IDENTICAL),
            conflicting = of(RecordStatus.CONFLICT),
        )
    }
}

/** The change log stores these names, so never rename one without a migration. */
enum class RecordType { VERB, FORM, EXERCISE, NOTE, BUILD, NOT_APPLICABLE, EXAMPLE }

/** A record with any conflict is a [CONFLICT], even if it is new. */
enum class RecordStatus { NEW, CHANGED, IDENTICAL, CONFLICT }

data class RecordCounts(val added: Int = 0, val changed: Int = 0, val identical: Int = 0, val conflicting: Int = 0)

data class ComparedRecord<out T>(
    val key: String,
    val status: RecordStatus,
    val before: T?,
    /** Where [before] comes from. */
    val beforeSource: RecordSource? = null,
    /** What the pack proposes. Optional fields that it leaves out keep their local values. */
    val after: T,
    /** [before] is withdrawn, so accepting the record also brings it back. */
    val restores: Boolean = false,
    /** Each one needs a decision of its own. */
    val conflicts: List<Conflict> = emptyList(),
    val affected: Affected = Affected(),
)

/** [sentences] are complete: the gap is filled with every accepted answer, starting with the target form. */
data class FilledExercise(val exercise: Exercise, val sentences: List<String>)

internal fun Exercise.sentences(formOf: (String) -> VerbForm?): List<String> =
    formIds.mapNotNull(formOf).flatMap { it.answers }.distinct().map { FilledSentence.of(sentenceEs, it).text }

/** Other records that the proposal would touch, whether they come from the library or from the pack itself. */
data class Affected(
    val exercises: List<AffectedExercise> = emptyList(),
    /** Explanations that would no longer fit the infinitive or any answer of their form. */
    val builds: List<FormBuild> = emptyList(),
    /** Example sentences whose answer their form would no longer have. */
    val examples: List<VerbExample> = emptyList(),
)

/** [before] is empty for a sentence that is not in the library; [after] is empty when no answer would be left. */
data class AffectedExercise(val id: String, val before: List<String>, val after: List<String>)

/** Holds the whole conflict, so a decision about a conflict that has changed since applies to nothing. */
data class ConflictId(val type: RecordType, val recordKey: String, val conflict: Conflict)

enum class Decision {
    /** Leave the library as it is and drop the proposal. */
    KEEP,

    /** Take the proposal instead of what is stored. */
    REPLACE,

    /** Add the proposal next to what is stored. */
    ADD,
}

sealed interface Conflict {
    val decisions: Set<Decision>

    /** Replacing is right only for a corrected spelling. Another verb needs a new ID. */
    data class InfinitiveChanged(val before: String, val after: String) : Conflict {
        override val decisions get() = setOf(Decision.KEEP, Decision.REPLACE)
    }

    /** The answers or their order: the first one is shown, so it matters too. */
    data class AnswersChanged(val before: List<String>, val after: List<String>) : Conflict {
        override val decisions get() = setOf(Decision.KEEP, Decision.REPLACE)
    }

    /** The question would ask for another form, which makes it a new question. The pack has to give it a new ID. */
    data class TargetChanged(val before: String, val after: String) : Conflict {
        override val decisions get() = setOf(Decision.KEEP)
    }

    /** The target is the same, but other forms would be accepted next to it. */
    data class AcceptedFormsChanged(val before: List<String>, val after: List<String>) : Conflict {
        override val decisions get() = setOf(Decision.KEEP, Decision.REPLACE)
    }

    /** The same sentence with the same target already exists under [exerciseIds], in the library or in the pack. */
    data class PossibleCopy(val exerciseIds: List<String>) : Conflict {
        override val decisions get() = setOf(Decision.KEEP, Decision.ADD)
    }

    /** The pack is older than what it would replace, or may be. */
    data class LaterCorrection(val source: RecordSource) : Conflict {
        override val decisions get() = setOf(Decision.KEEP, Decision.REPLACE)
    }

    /** The pack has a form where the library says there is none. */
    data class FormMeetsException(val exception: NotApplicable) : Conflict {
        override val decisions get() = setOf(Decision.KEEP, Decision.REPLACE)
    }

    /** The pack says there is no form where the library has one. */
    data class ExceptionMeetsForm(val form: VerbForm) : Conflict {
        override val decisions get() = setOf(Decision.KEEP, Decision.REPLACE)
    }
}
