package io.github.maershal.spanigation.data.db

import io.github.maershal.spanigation.domain.content.BuildBlock
import io.github.maershal.spanigation.domain.content.CategoryNote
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
import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.content.searchKey

// The only place that translates between stored rows and the domain model.

fun VerbCategory.toEntity() = CategoryEntity(code, nameEs, group.name, ordinal, usesHaber)

fun Verb.toEntity(meta: ContentMeta) =
    VerbEntity(id, lemma, searchKey(lemma), pl, rank, regularity?.code, pronominal, meta)

fun VerbEntity.toDomain() = Verb(id, lemma, pl, rank, regularity?.let(Regularity::fromCode), pronominal)

fun VerbForm.toEntity(meta: ContentMeta) =
    FormEntity(id, slot.verbId, slot.category.code, slot.person.code, meta)

fun VerbForm.toAnswerEntities() = answers.mapIndexed { position, text ->
    AnswerEntity(id, position, text, answerKey(text), searchKey(text))
}

fun FormWithAnswers.toDomain() = VerbForm(
    id = form.id,
    slot = slotOf(form.verbId, form.category, form.person),
    answers = answers.sortedBy { it.position }.map { it.text },
)

fun NotApplicable.toEntity(meta: ContentMeta) =
    NotApplicableEntity(slot.verbId, slot.category.code, slot.person.code, reasonPl, meta)

fun NotApplicableEntity.toDomain() = NotApplicable(slotOf(verbId, category, person), reasonPl)

fun Exercise.toEntity(meta: ContentMeta) = ExerciseEntity(id, level.name, topic, sentenceEs, pl, whyPl, meta)

fun Exercise.toFormEntities() = formIds.mapIndexed { position, formId -> ExerciseFormEntity(id, position, formId) }

fun ExerciseWithForms.toDomain() = Exercise(
    id = exercise.id,
    level = Level.valueOf(exercise.level),
    topic = exercise.topic,
    formIds = forms.sortedBy { it.position }.map { it.formId },
    sentenceEs = exercise.sentenceEs,
    pl = exercise.pl,
    whyPl = exercise.whyPl,
)

fun CategoryNote.toEntity(meta: ContentMeta) =
    NoteEntity(category.code, meaningPl, cuesPl, pitfallPl, contrastPl, meta)

fun CategoryNote.toExampleEntities() = examples.mapIndexed { position, example ->
    NoteExampleEntity(category.code, position, example.es, example.pl, example.whyPl)
}

fun NoteWithExamples.toDomain() = CategoryNote(
    category = categoryOf(note.category),
    meaningPl = note.meaningPl,
    cuesPl = note.cuesPl,
    pitfallPl = note.pitfallPl,
    contrastPl = note.contrastPl,
    examples = examples.sortedBy { it.position }.map { NoteExample(it.es, it.pl, it.whyPl) },
)

fun FormBuild.toEntity(meta: ContentMeta) = BuildEntity(formId, answer, rulePl, meta)

fun FormBuild.toBlockEntities() = blocks.mapIndexed { position, block ->
    when (block) {
        is BuildBlock.Keep -> BuildBlockEntity(formId, answer, position, OP_KEEP, block.text, null)
        is BuildBlock.Remove -> BuildBlockEntity(formId, answer, position, OP_REMOVE, block.text, null)
        is BuildBlock.Add -> BuildBlockEntity(formId, answer, position, OP_ADD, block.text, null)
        is BuildBlock.Replace -> BuildBlockEntity(formId, answer, position, OP_REPLACE, block.from, block.to)
    }
}

/** [blocks] must belong to this build and be in order. */
fun BuildEntity.toDomain(blocks: List<BuildBlockEntity>) =
    FormBuild(formId, answer, rulePl, blocks.map { it.toDomain() })

fun BuildBlockEntity.toDomain(): BuildBlock = when (op) {
    OP_KEEP -> BuildBlock.Keep(text)
    OP_REMOVE -> BuildBlock.Remove(text)
    OP_ADD -> BuildBlock.Add(text)
    OP_REPLACE -> BuildBlock.Replace(text, checkNotNull(replacement))
    else -> error("Unknown block operation in the database")
}

fun VerbExample.toEntity(meta: ContentMeta) =
    VerbExampleEntity(id, verbId, formId, answer, es, pl, targetStart, targetEnd, register?.code, whyPl, meta)

fun VerbExampleEntity.toDomain() =
    VerbExample(id, verbId, formId, answer, es, pl, targetStart, targetEnd, register?.let(ExampleRegister::fromCode), whyPl)

fun slotOf(verbId: String, category: String, person: String) = FormSlot(
    verbId = verbId,
    category = categoryOf(category),
    person = checkNotNull(Person.fromCode(person)) { "Unknown person in the database" },
)

private fun categoryOf(code: String) =
    checkNotNull(VerbCategory.fromCode(code)) { "Unknown category in the database" }

private const val OP_KEEP = "keep"
private const val OP_REMOVE = "remove"
private const val OP_ADD = "add"
private const val OP_REPLACE = "replace"

/** Everything that `build_blocks.op` may hold. */
internal val BLOCK_OPERATIONS = setOf(OP_KEEP, OP_REMOVE, OP_ADD, OP_REPLACE)
