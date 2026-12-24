package io.github.maershal.spanigation.ui.importing

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.BuildBlock
import io.github.maershal.spanigation.domain.content.CategoryNote
import io.github.maershal.spanigation.domain.content.ExampleRegister
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.NotApplicable
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbExample
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.library.Conflict
import io.github.maershal.spanigation.domain.library.Decision
import io.github.maershal.spanigation.domain.library.ExampleHighlight
import io.github.maershal.spanigation.domain.library.FilledExercise
import io.github.maershal.spanigation.domain.library.RecordStatus
import io.github.maershal.spanigation.domain.library.RecordType
import io.github.maershal.spanigation.ui.practice.markedSentence
import io.github.maershal.spanigation.ui.slotLabel
import io.github.maershal.spanigation.ui.spanish

/** One named value of a record. Everything that comes from a pack is plain text, also when it looks like a link. */
data class RecordField(@StringRes val label: Int, val value: AnnotatedString)

private fun polish(text: String) = AnnotatedString(text)

fun spanishLines(lines: List<String>): AnnotatedString = spanish(lines.joinToString("\n"))

/** The same fields in the same order for every record of one type, so two versions can be compared one by one. */
@Composable
fun fieldsOf(record: Any): List<RecordField> = when (record) {
    is Verb -> listOf(
        RecordField(R.string.field_infinitive, spanish(record.lemma)),
        RecordField(R.string.field_meaning, polish(record.pl)),
        RecordField(R.string.field_rank, polish(record.rank?.toString() ?: stringResource(R.string.field_no_data))),
        RecordField(
            R.string.field_regularity,
            polish(
                stringResource(
                    when (record.regularity) {
                        Regularity.REGULAR -> R.string.field_regular
                        Regularity.IRREGULAR -> R.string.field_irregular
                        null -> R.string.field_no_data
                    },
                ),
            ),
        ),
        RecordField(
            R.string.field_pronominal,
            polish(
                stringResource(
                    when (record.pronominal) {
                        true -> R.string.field_yes
                        false -> R.string.field_no
                        null -> R.string.field_no_data
                    },
                ),
            ),
        ),
    )
    is VerbForm -> listOf(
        RecordField(R.string.field_slot, spanish(slotLabel(record.slot))),
        RecordField(R.string.field_answers, spanishLines(record.answers)),
    )
    is FilledExercise -> listOf(
        RecordField(R.string.field_sentence, spanishLines(record.sentences)),
        RecordField(R.string.field_translation, polish(record.exercise.pl)),
        RecordField(R.string.field_why, polish(record.exercise.whyPl)),
        RecordField(R.string.field_level, polish("${record.exercise.level.name} · ${record.exercise.topic}")),
        RecordField(R.string.field_forms, polish(record.exercise.formIds.joinToString("\n"))),
    )
    is CategoryNote -> listOf(
        RecordField(R.string.note_meaning, polish(record.meaningPl)),
        RecordField(R.string.note_cues, polish(record.cuesPl)),
        RecordField(R.string.note_contrast, polish(record.contrastPl)),
        RecordField(R.string.note_pitfall, polish(record.pitfallPl)),
        RecordField(
            R.string.note_examples,
            buildAnnotatedString {
                record.examples.forEachIndexed { index, example ->
                    if (index > 0) append("\n")
                    append(spanish(example.es))
                    append("\n${example.pl}\n${example.whyPl}")
                }
            },
        ),
    )
    is FormBuild -> listOf(
        RecordField(R.string.field_rule, polish(record.rulePl)),
        RecordField(R.string.field_blocks, blocks(record.blocks)),
    )
    is NotApplicable -> listOf(
        RecordField(R.string.field_slot, spanish(slotLabel(record.slot))),
        RecordField(R.string.field_reason, polish(record.reasonPl)),
    )
    is VerbExample -> listOf(
        RecordField(R.string.field_sentence, markedSentence(record.es, ExampleHighlight.of(record))),
        RecordField(R.string.field_translation, polish(record.pl)),
        RecordField(R.string.field_answer, spanish(record.answer)),
        RecordField(R.string.field_example_form, polish(record.formId)),
        RecordField(
            R.string.field_register,
            polish(
                stringResource(
                    when (record.register) {
                        ExampleRegister.NEUTRAL -> R.string.register_neutral
                        ExampleRegister.COLLOQUIAL -> R.string.register_colloquial
                        ExampleRegister.FORMAL -> R.string.register_formal
                        null -> R.string.field_no_data
                    },
                ),
            ),
        ),
        RecordField(R.string.field_why, polish(record.whyPl ?: stringResource(R.string.field_no_data))),
    )
    else -> error("Unknown record")
}

@Composable
private fun blocks(blocks: List<BuildBlock>): AnnotatedString {
    val keep = stringResource(R.string.block_keep)
    val remove = stringResource(R.string.block_remove)
    val add = stringResource(R.string.block_add)
    val replace = stringResource(R.string.block_replace)
    return buildAnnotatedString {
        blocks.forEachIndexed { index, block ->
            if (index > 0) append("\n")
            when (block) {
                is BuildBlock.Keep -> append("$keep: ", spanish(block.text))
                is BuildBlock.Remove -> append("$remove: ", spanish(block.text))
                is BuildBlock.Add -> append("$add: ", spanish(block.text))
                is BuildBlock.Replace -> append("$replace: ", spanish(block.from), polish(" → "), spanish(block.to))
            }
        }
    }
}

private fun AnnotatedString.Builder.append(label: String, vararg parts: AnnotatedString) {
    append(label)
    parts.forEach { append(it) }
}

@Composable
fun conflictText(conflict: Conflict): String = when (conflict) {
    is Conflict.InfinitiveChanged -> stringResource(R.string.conflict_infinitive)
    is Conflict.AnswersChanged -> stringResource(R.string.conflict_answers)
    is Conflict.TargetChanged -> stringResource(R.string.conflict_target, conflict.before, conflict.after)
    is Conflict.AcceptedFormsChanged -> stringResource(R.string.conflict_accepted_forms)
    is Conflict.PossibleCopy -> stringResource(R.string.conflict_copy, conflict.exerciseIds.joinToString(", "))
    is Conflict.LaterCorrection ->
        if (conflict.source.isManual) {
            stringResource(R.string.conflict_manual_correction)
        } else {
            stringResource(R.string.conflict_later_correction, conflict.source.titlePl)
        }
    is Conflict.FormMeetsException -> stringResource(R.string.conflict_form_exception, conflict.exception.reasonPl)
    is Conflict.ExceptionMeetsForm ->
        stringResource(R.string.conflict_exception_form, conflict.form.answers.joinToString(", "))
}

/** What choosing [decision] does. [isNew] means that the library has no such record yet. */
@StringRes
fun decisionLabel(conflict: Conflict, decision: Decision, isNew: Boolean): Int = when (decision) {
    Decision.KEEP -> if (isNew) R.string.decision_skip else R.string.decision_keep
    Decision.REPLACE ->
        if (conflict is Conflict.InfinitiveChanged) R.string.decision_replace_spelling else R.string.decision_replace
    Decision.ADD -> R.string.decision_add
}

@get:StringRes
val RecordType.plural: Int
    get() = when (this) {
        RecordType.VERB -> R.string.records_verbs
        RecordType.FORM -> R.string.records_forms
        RecordType.EXERCISE -> R.string.records_exercises
        RecordType.NOTE -> R.string.records_notes
        RecordType.BUILD -> R.string.records_builds
        RecordType.NOT_APPLICABLE -> R.string.records_not_applicable
        RecordType.EXAMPLE -> R.string.records_examples
    }

@get:StringRes
val RecordType.singular: Int
    get() = when (this) {
        RecordType.VERB -> R.string.record_verb
        RecordType.FORM -> R.string.record_form
        RecordType.EXERCISE -> R.string.record_exercise
        RecordType.NOTE -> R.string.record_note
        RecordType.BUILD -> R.string.record_build
        RecordType.NOT_APPLICABLE -> R.string.record_not_applicable
        RecordType.EXAMPLE -> R.string.record_example
    }

@get:StringRes
val RecordStatus.section: Int
    get() = when (this) {
        RecordStatus.CONFLICT -> R.string.import_section_conflicts
        RecordStatus.CHANGED -> R.string.import_section_changed
        RecordStatus.NEW -> R.string.import_section_new
        RecordStatus.IDENTICAL -> R.string.import_section_identical
    }
