package io.github.maershal.spanigation.library

import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.accepted
import io.github.maershal.spanigation.content.edit
import io.github.maershal.spanigation.content.parsed
import io.github.maershal.spanigation.domain.content.ContentPack
import io.github.maershal.spanigation.domain.content.IssueCode
import io.github.maershal.spanigation.domain.content.KnownContent
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.content.ParsedPack
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.library.AffectedExercise
import io.github.maershal.spanigation.domain.library.BuildKey
import io.github.maershal.spanigation.domain.library.Conflict
import io.github.maershal.spanigation.domain.library.Decision
import io.github.maershal.spanigation.domain.library.LibraryExcerpt
import io.github.maershal.spanigation.domain.library.PackComparer
import io.github.maershal.spanigation.domain.library.PackComparison
import io.github.maershal.spanigation.domain.library.RecordCounts
import io.github.maershal.spanigation.domain.library.RecordStatus
import io.github.maershal.spanigation.domain.library.RecordType
import io.github.maershal.spanigation.domain.library.StoredRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules alone, on a library made of whole packs. Reading it from the database is tested on a device. */
class PackComparerTest {
    private val stored = parsed(Packs.complete).content
    private val library = libraryOf(stored)

    private fun libraryOf(vararg packs: ContentPack) = LibraryExcerpt(
        baseBatchId = packs.size.toLong(),
        known = KnownContent(
            packs.flatMap { it.verbs }.associateBy { it.id }, packs.flatMap { it.forms }.associateBy { it.id },
        ),
        verbs = packs.flatMap { it.verbs }.associate { it.id to StoredRecord(it) },
        forms = packs.flatMap { it.forms }.associate { it.id to StoredRecord(it) },
        exercises = packs.flatMap { it.exercises }.associate { it.id to StoredRecord(it) },
        notes = packs.flatMap { it.notes }.associate { it.category to StoredRecord(it) },
        builds = packs.flatMap { it.builds }.associate { BuildKey(it.formId, it.answer) to StoredRecord(it) },
        notApplicable = packs.flatMap { it.notApplicable }.associate { it.slot.formId to StoredRecord(it) },
        examples = packs.flatMap { it.examples }.associate { it.id to StoredRecord(it) },
    )

    private fun compare(pack: ContentPack, library: LibraryExcerpt = this.library): PackComparison =
        accepted(PackComparer.compare(ParsedPack(pack), library))

    /** A pack with nothing but what a test puts into it. */
    private val nothing = ContentPack("fix-01", "Poprawka", "test")

    private fun PackComparison.statuses() =
        RecordType.entries.flatMap { records(it) }.groupingBy { it.status }.eachCount()

    @Test
    fun madridOnTopOfTheStarterDeck() {
        val result = compare(parsed(Packs.madrid).content, libraryOf(parsed(Packs.starter).content))
        assertEquals(RecordCounts(added = 3, identical = 3), result.counts(RecordType.VERB))
        assertEquals(RecordCounts(added = 7, identical = 1), result.counts(RecordType.FORM))
        assertEquals(RecordCounts(added = 10), result.counts(RecordType.EXERCISE))
        assertEquals("AI: przykład do sprawdzenia", result.source)
        assertEquals(1L, result.baseBatchId)
        assertEquals("The pack does not state it", Regularity.IRREGULAR, result.verbs.single { it.key == "hacer" }.after.regularity)
        assertEquals("hacer.pret.2pl", result.forms.single { it.status == RecordStatus.IDENTICAL }.key)
        assertEquals(
            listOf("¿Vosotros ya habéis vuelto de la excursión a Toledo?"),
            result.exercises.single { it.key == "madryt-demo-01.08" }.after.sentences,
        )
    }

    @Test
    fun valenciaNeedsMadrid() {
        val valencia = parsed(Packs.valencia)
        val refused = PackComparer.compare(valencia, LibraryExcerpt()) as PackResult.Rejected
        assertEquals(setOf(IssueCode.MISSING_REFERENCE), refused.issues.map { it.code }.toSet())
        val result = compare(valencia.content, libraryOf(parsed(Packs.madrid).content))
        assertEquals(RecordCounts(added = 8), result.counts(RecordType.EXERCISE))
        assertEquals(mapOf(RecordStatus.NEW to 8), result.statuses())
    }

    @Test
    fun oneWrongRecordRefusesEverything() {
        val pack = parsed(Packs.madrid.edit("\"formIds\": [\"ir.impf.2sg\"]", "\"formIds\": [\"ir.impf.3sg\"]"))
        val issue = (PackComparer.compare(pack, LibraryExcerpt()) as PackResult.Rejected).issues.single()
        assertEquals("exercises[5].formIds[0]" to "madryt-demo-01.06", issue.path to issue.recordId)
    }

    @Test
    fun orderOfRecordsDoesNotMatterButOrderInsideThemDoes() {
        assertEquals(mapOf(RecordStatus.IDENTICAL to 10), compare(stored).statuses())
        val madrid = parsed(Packs.madrid).content
        val turned = madrid.copy(
            verbs = madrid.verbs.reversed(), forms = madrid.forms.reversed(), exercises = madrid.exercises.reversed(),
        )
        assertEquals(compare(madrid), compare(turned))

        val note = stored.notes.single()
        val build = stored.builds.single()
        val split = build.copy(blocks = build.blocks.reversed())
        val result = compare(nothing.copy(notes = listOf(note.copy(examples = note.examples.reversed()))))
        assertEquals(RecordStatus.CHANGED, result.notes.single().status)
        // The blocks would build something else, which is a mistake and not a difference.
        assertTrue(PackComparer.compare(ParsedPack(nothing.copy(builds = listOf(split))), library) is PackResult.Rejected)

        val exercise = stored.exercises.single()
        val alternatives = compare(nothing.copy(exercises = listOf(exercise.copy(formIds = exercise.formIds.take(1)))))
        assertEquals(
            listOf(Conflict.AcceptedFormsChanged(exercise.formIds, exercise.formIds.take(1))),
            alternatives.exercises.single().conflicts,
        )
    }

    @Test
    fun optionalFieldsLeftOutKeepLocalValues() {
        val verb = stored.verbs.single()
        val bare = verb.copy(rank = null, regularity = null, pronominal = null)
        assertEquals(RecordStatus.IDENTICAL, compare(nothing.copy(verbs = listOf(bare))).verbs.single().status)
        val corrected = compare(nothing.copy(verbs = listOf(bare.copy(pl = "powracać", rank = 8)))).verbs.single()
        assertEquals(RecordStatus.CHANGED, corrected.status)
        assertEquals(verb to verb.copy(pl = "powracać", rank = 8), corrected.before to corrected.after)
    }

    @Test
    fun changedAnswersNeedADecisionAndNameWhatDependsOnThem() {
        val form = stored.forms.first()
        val answers = listOf("volvisteis ya", "habéis vuelto ya")
        val compared = compare(nothing.copy(forms = listOf(form.copy(answers = answers)))).forms.single()
        assertEquals(RecordStatus.CONFLICT, compared.status)
        val conflict = compared.conflicts.single()
        assertEquals(Conflict.AnswersChanged(listOf("habéis vuelto"), answers), conflict)
        assertEquals(setOf(Decision.KEEP, Decision.REPLACE), conflict.decisions)
        // Every accepted variant, the target first.
        assertEquals(
            listOf(
                AffectedExercise(
                    id = "full-01.01",
                    before = listOf("¿Vosotros ya habéis vuelto?", "¿Vosotros ya volvisteis?"),
                    after = listOf("¿Vosotros ya volvisteis ya?", "¿Vosotros ya habéis vuelto ya?", "¿Vosotros ya volvisteis?"),
                ),
            ),
            compared.affected.exercises,
        )
        assertEquals(stored.builds, compared.affected.builds)
        assertEquals(listOf("full-01.ex1"), compared.affected.examples.map { it.id })

        // An added variant leaves the explanation in place. The order alone is a difference as well.
        val two = form.copy(answers = listOf("habéis vuelto", "volvisteis"))
        val added = compare(nothing.copy(forms = listOf(two))).forms.single()
        assertEquals(RecordStatus.CONFLICT to emptyList<Any>(), added.status to added.affected.run { builds + examples })
        val turned = nothing.copy(forms = listOf(two.copy(answers = two.answers.reversed())))
        val withTwo = library.copy(forms = library.forms + (two.id to StoredRecord(two)))
        assertEquals(RecordStatus.CONFLICT, compare(turned, withTwo).forms.single().status)
    }

    @Test
    fun changedInfinitiveNamesExplanationsThatNoLongerFit() {
        val verb = stored.verbs.single().copy(lemma = "volverse")
        val compared = compare(nothing.copy(verbs = listOf(verb))).verbs.single()
        assertEquals(listOf(Conflict.InfinitiveChanged("volver", "volverse")), compared.conflicts)
        assertEquals(stored.builds, compared.affected.builds)
    }

    @Test
    fun anotherTargetNeedsANewId() {
        val exercise = stored.exercises.single()
        val turned = exercise.copy(formIds = exercise.formIds.reversed())
        val conflict = compare(nothing.copy(exercises = listOf(turned))).exercises.single().conflicts.single()
        assertEquals(Conflict.TargetChanged("volver.perf.2pl", "volver.pret.2pl"), conflict)
        assertEquals(setOf(Decision.KEEP), conflict.decisions)

        val corrected = compare(nothing.copy(exercises = listOf(exercise.copy(pl = "Już wróciliście?")))).exercises.single()
        assertEquals(RecordStatus.CHANGED, corrected.status)
        assertEquals("Czy już wróciliście?" to "Już wróciliście?", corrected.before?.exercise?.pl to corrected.after.exercise.pl)
    }

    @Test
    fun theSameSentenceUnderAnotherIdIsAPossibleCopy() {
        val exercise = stored.exercises.single()
        val copy = exercise.copy(id = "fix-01.01", formIds = exercise.formIds.take(1), sentenceEs = "¿vosotros  ya ___?")
        val compared = compare(nothing.copy(exercises = listOf(copy))).exercises.single()
        assertEquals(RecordStatus.CONFLICT, compared.status)
        assertEquals(listOf(Conflict.PossibleCopy(listOf("full-01.01"))), compared.conflicts)

        // The stored one is not to blame when the pack brings both.
        val both = compare(nothing.copy(exercises = listOf(copy, exercise))).exercises.associate { it.key to it.status }
        assertEquals(mapOf("fix-01.01" to RecordStatus.CONFLICT, "full-01.01" to RecordStatus.IDENTICAL), both)

        // The same words asking for another form are another question.
        val other = copy.copy(formIds = listOf("volver.pret.2pl"))
        assertEquals(RecordStatus.NEW, compare(nothing.copy(exercises = listOf(other))).exercises.single().status)

        // Two copies inside one pack point at each other.
        val twins = listOf(copy.copy(sentenceEs = "Ya ___."), copy.copy(id = "fix-01.02", sentenceEs = "Ya ___."))
        assertEquals(
            listOf(listOf("fix-01.02"), listOf("fix-01.01")),
            compare(nothing.copy(exercises = twins)).exercises.map { (it.conflicts.single() as Conflict.PossibleCopy).exerciseIds },
        )
    }

    /** A pack with nothing but example sentences leaves verbs and forms alone. */
    @Test
    fun exampleSentencesAreComparedByTheirIds() {
        val (first, second) = stored.examples
        val added = second.copy(id = "fix-01.ex1")
        val corrected = first.copy(pl = "Już wróciliście do domu?")
        val result = compare(nothing.copy(examples = listOf(second, added, corrected)))
        assertEquals(
            mapOf("fix-01.ex1" to RecordStatus.NEW, first.id to RecordStatus.CHANGED, second.id to RecordStatus.IDENTICAL),
            result.examples.associate { it.key to it.status },
        )
        assertEquals("Nothing else is touched", 3, result.statuses().values.sum())
        assertEquals(first to corrected, result.examples.single { it.key == first.id }.run { before to after })
        val bare = nothing.copy(examples = listOf(first.copy(register = null, whyPl = null)))
        assertEquals("Fields left out keep local values", RecordStatus.IDENTICAL, compare(bare).examples.single().status)
        val withdrawn = library.copy(examples = mapOf(first.id to StoredRecord(first, isActive = false)))
        val back = compare(nothing.copy(examples = listOf(first)), withdrawn).examples.single()
        assertEquals(RecordStatus.CHANGED to true, back.status to back.restores)
        // Withdrawn ones are not affected by anything any more.
        val form = stored.forms.first().copy(answers = listOf("vuelto habéis"))
        assertEquals(emptyList<Any>(), compare(nothing.copy(forms = listOf(form)), withdrawn).forms.single().affected.examples)
    }

    @Test
    fun exceptionNamesTheExamplesOfItsForm() {
        val exception = stored.notApplicable.single().copy(slot = stored.forms[1].slot)
        val compared = compare(nothing.copy(notApplicable = listOf(exception))).notApplicable.single()
        assertEquals(listOf("full-01.ex2"), compared.affected.examples.map { it.id })
    }

    @Test
    fun formAndExceptionExcludeEachOtherBothWays() {
        val exception = stored.notApplicable.single()
        val form = stored.forms[1]
        val command = form.copy(id = exception.slot.formId, slot = exception.slot, answers = listOf("volvamos"))
        val newForm = compare(nothing.copy(forms = listOf(command))).forms.single()
        assertEquals(RecordStatus.CONFLICT to null, newForm.status to newForm.before)
        assertEquals(listOf(Conflict.FormMeetsException(exception)), newForm.conflicts)

        val pack = nothing.copy(
            notApplicable = listOf(exception.copy(slot = form.slot)),
            // The pack contradicts itself through a form of the library.
            exercises = listOf(stored.exercises.single().copy(id = "fix-01.01", formIds = listOf(form.id), sentenceEs = "Ya ___.")),
        )
        val newException = compare(pack).notApplicable.single()
        assertEquals(listOf(Conflict.ExceptionMeetsForm(form)), newException.conflicts)
        assertEquals(
            listOf(
                AffectedExercise("fix-01.01", emptyList(), emptyList()),
                AffectedExercise(
                    "full-01.01",
                    listOf("¿Vosotros ya habéis vuelto?", "¿Vosotros ya volvisteis?"), listOf("¿Vosotros ya habéis vuelto?"),
                ),
            ),
            newException.affected.exercises,
        )
    }

    @Test
    fun withdrawnRecordsComeBackAndDoNotCollide() {
        val exception = stored.notApplicable.single()
        val exercise = stored.exercises.single()
        val withdrawn = library.copy(
            exercises = mapOf(exercise.id to StoredRecord(exercise, isActive = false)),
            notApplicable = mapOf(exception.slot.formId to StoredRecord(exception, isActive = false)),
        )
        val same = compare(nothing.copy(exercises = listOf(exercise)), withdrawn).exercises.single()
        assertEquals(RecordStatus.CHANGED to true, same.status to same.restores)
        val copy = compare(nothing.copy(exercises = listOf(exercise.copy(id = "fix-01.01"))), withdrawn).exercises.single()
        assertEquals(RecordStatus.NEW, copy.status)
        val command = stored.forms[1].copy(id = exception.slot.formId, slot = exception.slot, answers = listOf("volvamos"))
        assertEquals(RecordStatus.NEW, compare(nothing.copy(forms = listOf(command)), withdrawn).forms.single().status)
    }
}
