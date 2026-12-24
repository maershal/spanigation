package io.github.maershal.spanigation.domain.content

import io.github.maershal.spanigation.domain.content.IssueCode.BUILD_INPUT_MISMATCH
import io.github.maershal.spanigation.domain.content.IssueCode.BUILD_OUTPUT_MISMATCH
import io.github.maershal.spanigation.domain.content.IssueCode.DUPLICATE_ANSWER
import io.github.maershal.spanigation.domain.content.IssueCode.DUPLICATE_ID
import io.github.maershal.spanigation.domain.content.IssueCode.DUPLICATE_ITEM
import io.github.maershal.spanigation.domain.content.IssueCode.FORM_AND_EXCEPTION
import io.github.maershal.spanigation.domain.content.IssueCode.ID_MISMATCH
import io.github.maershal.spanigation.domain.content.IssueCode.INVALID_TARGET_SPAN
import io.github.maershal.spanigation.domain.content.IssueCode.MISSING_REFERENCE
import io.github.maershal.spanigation.domain.content.IssueCode.MIXED_TARGETS
import io.github.maershal.spanigation.domain.content.IssueCode.UNKNOWN_BUILD_ANSWER
import io.github.maershal.spanigation.domain.content.IssueCode.UNKNOWN_EXAMPLE_ANSWER

/** Verbs and forms already active in the library, by ID. Entries in the pack take precedence. */
data class KnownContent(
    val verbs: Map<String, Verb> = emptyMap(),
    val forms: Map<String, VerbForm> = emptyMap(),
) {
    companion object {
        val Empty = KnownContent()
    }
}

/** IDs that a pack mentions but does not define. Load just these from the library into [KnownContent]. */
data class PackReferences(val verbIds: Set<String>, val formIds: Set<String>)

/**
 * Checks IDs, references and builds, regardless of record order.
 *
 * Differences from existing library content are not errors here: they are decided in the import preview.
 */
object PackValidator {
    fun missingFrom(parsed: ParsedPack): PackReferences {
        val pack = parsed.content
        val formIds = (pack.exercises.flatMap { it.formIds } + pack.builds.map { it.formId } + pack.examples.map { it.formId })
            .toSet() - pack.forms.map { it.id }.toSet()
        val verbIds = pack.forms.map { it.slot.verbId } + pack.notApplicable.map { it.slot.verbId } +
            pack.builds.mapNotNull { FormSlot.parse(it.formId)?.verbId } + pack.examples.map { it.verbId }
        return PackReferences(verbIds.toSet() - pack.verbs.map { it.id }.toSet(), formIds)
    }

    fun validate(parsed: ParsedPack, known: KnownContent = KnownContent.Empty): PackResult<ValidPack> {
        val issues = IssueCollector()
        Check(parsed.content, known, issues).run()
        return issues.rejection(PackStage.CONSISTENCY) ?: PackResult.Accepted(ValidPack(parsed.content))
    }

    private class Check(
        private val pack: ContentPack,
        private val known: KnownContent,
        private val issues: IssueCollector,
    ) {
        private val packVerbs = pack.verbs.associateBy { it.id }
        private val packForms = pack.forms.associateBy { it.id }

        fun run() {
            unique("verbs", pack.verbs, "id", DUPLICATE_ID) { it.id }
            unique("forms", pack.forms, "id", DUPLICATE_ID) { it.id }
            unique("exercises", pack.exercises, "id", DUPLICATE_ID) { it.id }
            unique("notes", pack.notes, "category", DUPLICATE_ID) { it.category.code }
            unique("notApplicable", pack.notApplicable, "", DUPLICATE_ID) { it.slot.formId }
            unique("builds", pack.builds, "answer", DUPLICATE_ID, recordId = { it.formId }) {
                "${it.formId} · ${answerKey(it.answer)}"
            }
            unique("examples", pack.examples, "id", DUPLICATE_ID) { it.id }
            pack.forms.forEachIndexed(::checkForm)
            pack.exercises.forEachIndexed(::checkExercise)
            pack.notes.forEachIndexed { i, note ->
                unique("notes[$i].examples", note.examples, "", DUPLICATE_ITEM, { note.category.code }) { it.es }
            }
            pack.builds.forEachIndexed(::checkBuild)
            pack.notApplicable.forEachIndexed(::checkException)
            pack.examples.forEachIndexed(::checkExample)
        }

        private fun checkForm(index: Int, form: VerbForm) {
            val path = "forms[$index]"
            if (form.id != form.slot.formId) {
                issues.add(
                    ID_MISMATCH, "$path.id", form.id,
                    "ID nie zgadza się z polami verbId, category i person. Oczekiwano ${form.slot.formId}.",
                )
            }
            requireVerb("$path.verbId", form.id, form.slot.verbId)
            unique("$path.answers", form.answers, "", DUPLICATE_ANSWER, { form.id }, ::answerKey)
        }

        private fun checkExercise(index: Int, exercise: Exercise) {
            val target = FormSlot.parse(exercise.formIds.first())
            exercise.formIds.forEachIndexed { i, formId ->
                val path = "exercises[$index].formIds[$i]"
                if (formOf(formId) == null) missing(path, exercise.id, formId)
                val slot = FormSlot.parse(formId)
                if (slot?.verbId != target?.verbId || slot?.person != target?.person) {
                    issues.add(
                        MIXED_TARGETS, path, exercise.id,
                        "$formId dotyczy innego hasła lub osoby niż forma docelowa ${exercise.formIds.first()}.",
                    )
                }
            }
        }

        private fun checkBuild(index: Int, build: FormBuild) {
            val path = "builds[$index]"
            val form = formOf(build.formId)
            if (form == null) {
                missing("$path.formId", build.formId, build.formId)
            } else if (form.answers.none { it == build.answer }) {
                issues.add(
                    UNKNOWN_BUILD_ANSWER, "$path.answer", build.formId,
                    "„${build.answer}” nie należy do odpowiedzi tej formy: ${form.answers.joinToString()}.",
                )
            }
            if (build.output != build.answer) {
                issues.add(
                    BUILD_OUTPUT_MISMATCH, "$path.blocks", build.formId,
                    "Bloki dają „${build.output}”, a odpowiedź to „${build.answer}”.",
                )
            }
            val verbId = FormSlot.parse(build.formId)?.verbId ?: return
            val verb = verbOf(verbId)
            if (verb == null) {
                // A missing form is already reported; naming its verb as well would only repeat it.
                if (form != null && build.formId !in packForms) missing("$path.formId", build.formId, verbId)
            } else if (build.input != verb.lemma) {
                issues.add(
                    BUILD_INPUT_MISMATCH, "$path.blocks", build.formId,
                    "Bloki zaczynają od „${build.input}”, a bezokolicznik to „${verb.lemma}”.",
                )
            }
        }

        private fun checkException(index: Int, exception: NotApplicable) {
            val path = "notApplicable[$index]"
            val formId = exception.slot.formId
            requireVerb("$path.verbId", formId, exception.slot.verbId)
            if (formId in packForms) {
                issues.add(
                    FORM_AND_EXCEPTION, path, formId,
                    "Ta sama pozycja ma w paczce formę i wyłączenie. Zostaw jedno z nich.",
                )
            }
        }

        private fun checkExample(index: Int, example: VerbExample) {
            val path = "examples[$index]"
            val form = formOf(example.formId)
            val verbId = FormSlot.parse(example.formId)?.verbId
            if (example.verbId != verbId) {
                issues.add(
                    ID_MISMATCH, "$path.verbId", example.id,
                    "${example.formId} nie jest formą hasła ${example.verbId}. Oczekiwano $verbId.",
                )
            } else if (form != null && example.formId !in packForms) {
                // A form of the pack without its verb is already reported, and so is a missing form below.
                requireVerb("$path.verbId", example.id, example.verbId)
            }
            if (form == null) {
                missing("$path.formId", example.id, example.formId)
            } else if (example.answer !in form.answers) {
                issues.add(
                    UNKNOWN_EXAMPLE_ANSWER, "$path.answer", example.id,
                    "„${example.answer}” nie należy do odpowiedzi formy ${example.formId}: ${form.answers.joinToString()}.",
                )
            }
            if (example.target == null) {
                issues.add(
                    INVALID_TARGET_SPAN, "$path.targetStart", example.id,
                    "Znaki od ${example.targetStart} do ${example.targetEnd} w zdaniu to nie „${example.answer}”. " +
                        "Licz znaki od zera, a koniec podaj tuż za formą.",
                )
            }
        }

        private fun verbOf(id: String) = packVerbs[id] ?: known.verbs[id]

        private fun formOf(id: String) = packForms[id] ?: known.forms[id]

        private fun requireVerb(path: String, recordId: String, verbId: String) {
            if (verbOf(verbId) == null) missing(path, recordId, verbId)
        }

        private fun missing(path: String, recordId: String, missingId: String) {
            issues.add(
                MISSING_REFERENCE, path, recordId,
                "Brak $missingId w tej paczce i w bibliotece.",
            )
        }

        private fun <T> unique(
            listPath: String,
            items: List<T>,
            field: String,
            code: IssueCode,
            recordId: ((T) -> String)? = null,
            key: (T) -> String,
        ) {
            val firstIndexes = HashMap<String, Int>()
            items.forEachIndexed { i, item ->
                val itemKey = key(item)
                val first = firstIndexes.putIfAbsent(itemKey, i) ?: return@forEachIndexed
                val path = if (field.isEmpty()) "$listPath[$i]" else "$listPath[$i].$field"
                issues.add(code, path, recordId?.invoke(item) ?: itemKey, "Powtórzenie wpisu $listPath[$first].")
            }
        }
    }
}
