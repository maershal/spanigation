package io.github.maershal.spanigation.data.content

import io.github.maershal.spanigation.domain.content.BuildBlock
import io.github.maershal.spanigation.domain.content.CategoryNote
import io.github.maershal.spanigation.domain.content.ContentPack
import io.github.maershal.spanigation.domain.content.ExampleRegister
import io.github.maershal.spanigation.domain.content.Exercise
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.NotApplicable
import io.github.maershal.spanigation.domain.content.NoteExample
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.VerbExample
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.content.normalizeNfc
import kotlinx.serialization.Serializable

// Exchange format v1. Field names are the contract from docs/paczka-v1.schema.json.
// Mapping to the domain assumes that PackStructureCheck found no problems.

/** Numbers are read as Double because JSON Schema also treats `1.0` as an integer. */
@Serializable
internal data class PackDto(
    val schemaVersion: Double,
    val packId: String,
    val titlePl: String,
    val locale: String,
    val source: String,
    val verbs: List<VerbDto>,
    val forms: List<FormDto>,
    val exercises: List<ExerciseDto>,
    val notes: List<NoteDto> = emptyList(),
    val builds: List<BuildDto> = emptyList(),
    val notApplicable: List<ExceptionDto> = emptyList(),
    val examples: List<VerbExampleDto> = emptyList(),
) {
    fun toDomain() = ContentPack(
        id = packId,
        titlePl = normalizeNfc(titlePl),
        source = normalizeNfc(source),
        verbs = verbs.map { it.toDomain() },
        forms = forms.map { it.toDomain() },
        exercises = exercises.map { it.toDomain() },
        notes = notes.map { it.toDomain() },
        builds = builds.map { it.toDomain() },
        notApplicable = notApplicable.map { it.toDomain() },
        examples = examples.map { it.toDomain() },
    )
}

@Serializable
internal data class VerbDto(
    val id: String,
    val lemma: String,
    val pl: String,
    val rank: Double? = null,
    val regularity: String? = null,
    val pronominal: Boolean? = null,
) {
    fun toDomain() = Verb(
        id = id,
        lemma = normalizeNfc(lemma),
        pl = normalizeNfc(pl),
        rank = rank?.toInt(),
        regularity = regularity?.let(Regularity::fromCode),
        pronominal = pronominal,
    )
}

@Serializable
internal data class FormDto(
    val id: String,
    val verbId: String,
    val category: String,
    val person: String,
    val answers: List<String>,
) {
    fun toDomain() = VerbForm(id, slotOf(verbId, category, person), answers.map(::normalizeNfc))
}

@Serializable
internal data class ExerciseDto(
    val id: String,
    val level: String,
    val topic: String,
    val formIds: List<String>,
    val es: String,
    val pl: String,
    val whyPl: String,
) {
    fun toDomain() = Exercise(
        id = id,
        level = Level.valueOf(level),
        topic = normalizeNfc(topic),
        formIds = formIds,
        sentenceEs = normalizeNfc(es),
        pl = normalizeNfc(pl),
        whyPl = normalizeNfc(whyPl),
    )
}

@Serializable
internal data class NoteDto(
    val category: String,
    val meaningPl: String,
    val cuesPl: String,
    val pitfallPl: String,
    val contrastPl: String,
    val examples: List<ExampleDto>,
) {
    fun toDomain() = CategoryNote(
        category = checkNotNull(VerbCategory.fromCode(category)),
        meaningPl = normalizeNfc(meaningPl),
        cuesPl = normalizeNfc(cuesPl),
        pitfallPl = normalizeNfc(pitfallPl),
        contrastPl = normalizeNfc(contrastPl),
        examples = examples.map { NoteExample(normalizeNfc(it.es), normalizeNfc(it.pl), normalizeNfc(it.whyPl)) },
    )
}

@Serializable
internal data class ExampleDto(val es: String, val pl: String, val whyPl: String)

@Serializable
internal data class BuildDto(
    val formId: String,
    val answer: String,
    val rulePl: String,
    val blocks: List<BlockDto>,
) {
    fun toDomain() = FormBuild(formId, normalizeNfc(answer), normalizeNfc(rulePl), blocks.map { it.toDomain() })
}

/** `replace` uses [from] and [to]; the other operations use [text]. */
@Serializable
internal data class BlockDto(
    val op: String,
    val text: String? = null,
    val from: String? = null,
    val to: String? = null,
) {
    fun toDomain(): BuildBlock = when (op) {
        "keep" -> BuildBlock.Keep(normalizeNfc(checkNotNull(text)))
        "remove" -> BuildBlock.Remove(normalizeNfc(checkNotNull(text)))
        "add" -> BuildBlock.Add(normalizeNfc(checkNotNull(text)))
        "replace" -> BuildBlock.Replace(normalizeNfc(checkNotNull(from)), normalizeNfc(checkNotNull(to)))
        else -> error("Unchecked block operation")
    }
}

@Serializable
internal data class ExceptionDto(
    val verbId: String,
    val category: String,
    val person: String,
    val reasonPl: String,
) {
    fun toDomain() = NotApplicable(slotOf(verbId, category, person), normalizeNfc(reasonPl))
}

@Serializable
internal data class VerbExampleDto(
    val id: String,
    val verbId: String,
    val formId: String,
    val answer: String,
    val es: String,
    val pl: String,
    val targetStart: Double,
    val targetEnd: Double,
    val register: String? = null,
    val whyPl: String? = null,
) {
    fun toDomain() = VerbExample(
        id = id,
        verbId = verbId,
        formId = formId,
        answer = normalizeNfc(answer),
        es = normalizeNfc(es),
        pl = normalizeNfc(pl),
        targetStart = targetStart.toInt(),
        targetEnd = targetEnd.toInt(),
        register = register?.let(ExampleRegister::fromCode),
        whyPl = whyPl?.let(::normalizeNfc),
    )
}

private fun slotOf(verbId: String, category: String, person: String) = FormSlot(
    verbId = verbId,
    category = checkNotNull(VerbCategory.fromCode(category)),
    person = checkNotNull(Person.fromCode(person)),
)
