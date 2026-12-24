package io.github.maershal.spanigation.library

import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.accepted
import io.github.maershal.spanigation.content.parsed
import io.github.maershal.spanigation.domain.content.BuildBlock
import io.github.maershal.spanigation.domain.content.ContentPack
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.IssueCode
import io.github.maershal.spanigation.domain.content.KnownContent
import io.github.maershal.spanigation.domain.content.ParsedPack
import io.github.maershal.spanigation.domain.library.BuildKey
import io.github.maershal.spanigation.domain.library.Conflict
import io.github.maershal.spanigation.domain.library.ConflictId
import io.github.maershal.spanigation.domain.library.Decision
import io.github.maershal.spanigation.domain.library.ImportPlan
import io.github.maershal.spanigation.domain.library.LibraryExcerpt
import io.github.maershal.spanigation.domain.library.PackComparer
import io.github.maershal.spanigation.domain.library.PackResolver
import io.github.maershal.spanigation.domain.library.RecordSource
import io.github.maershal.spanigation.domain.library.RecordStatus
import io.github.maershal.spanigation.domain.library.Resolution
import io.github.maershal.spanigation.domain.library.StoredRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What decisions lead to, without a database. */
class PackResolverTest {
    private val stored = parsed(Packs.complete).content
    private val library = LibraryExcerpt(
        baseBatchId = 1,
        known = KnownContent(stored.verbs.associateBy { it.id }, stored.forms.associateBy { it.id }),
        verbs = stored.verbs.associate { it.id to StoredRecord(it) },
        forms = stored.forms.associate { it.id to StoredRecord(it) },
        exercises = stored.exercises.associate { it.id to StoredRecord(it) },
        notes = stored.notes.associate { it.category to StoredRecord(it) },
        builds = stored.builds.associate { BuildKey(it.formId, it.answer) to StoredRecord(it) },
        notApplicable = stored.notApplicable.associate { it.slot.formId to StoredRecord(it) },
        examples = stored.examples.associate { it.id to StoredRecord(it) },
    )
    private val nothing = ContentPack("fix-01", "Poprawka", "test")
    private val perfect = stored.forms.first()
    private val exercise = stored.exercises.single()
    private val exception = stored.notApplicable.single()

    /** [decide] answers every conflict; null leaves it open. */
    private fun resolve(
        pack: ContentPack,
        library: LibraryExcerpt = this.library,
        decide: (ConflictId) -> Decision? = { null },
    ): Resolution {
        val comparison = accepted(PackComparer.compare(ParsedPack(pack), library))
        val decisions = comparison.conflicts.mapNotNull { id -> decide(id)?.let { id to it } }.toMap()
        return PackResolver.resolve(comparison, library, decisions)
    }

    private fun plan(resolution: Resolution): ImportPlan = (resolution as Resolution.Ready).plan

    private fun codes(resolution: Resolution) = (resolution as Resolution.Inconsistent).issues.map { it.code }

    @Test
    fun identicalPackChangesNothing() {
        val plan = plan(resolve(stored))
        assertEquals(0 to 0, plan.added to plan.changed)
    }

    @Test
    fun everyConflictNeedsItsOwnAllowedDecision() {
        val pack = nothing.copy(
            forms = listOf(perfect.copy(answers = listOf("habéis vuelto", "volvisteis"))),
            exercises = listOf(exercise.copy(id = "fix-01.01")),
        )
        assertEquals(Resolution.Undecided(2), resolve(pack))
        assertEquals(Resolution.Undecided(1), resolve(pack) { if (it.conflict is Conflict.PossibleCopy) Decision.ADD else null })
        assertEquals("A copy cannot be replaced", Resolution.Undecided(1), resolve(pack) { Decision.REPLACE })
        val plan = plan(resolve(pack) { if (it.conflict is Conflict.PossibleCopy) Decision.ADD else Decision.REPLACE })
        assertEquals(listOf("volver.perf.2pl"), plan.forms.map { it.key })
        assertEquals(1 to 1, plan.added to plan.changed)
        assertEquals(0, plan(resolve(pack) { Decision.KEEP }).run { added + changed })
    }

    @Test
    fun anotherTargetCanOnlyBeLeftOut() {
        val pack = nothing.copy(exercises = listOf(exercise.copy(formIds = exercise.formIds.reversed())))
        assertEquals(Resolution.Undecided(1), resolve(pack) { Decision.REPLACE })
        assertEquals(0, plan(resolve(pack) { Decision.KEEP }).changed)
    }

    @Test
    fun replacedAnswerWithdrawsItsExplanationUnlessThePackBringsANewOne() {
        val form = perfect.copy(answers = listOf("vuelto habéis"))
        val old = plan(resolve(nothing.copy(forms = listOf(form))) { Decision.REPLACE })
        assertEquals(listOf("volver.perf.2pl · habéis vuelto" to false), old.builds.map { it.key to it.isActive })
        assertEquals(listOf("full-01.ex1" to false), old.examples.map { it.key to it.isActive })

        val build = FormBuild(form.id, "vuelto habéis", "Nowa", listOf(BuildBlock.Replace("volver", "vuelto habéis")))
        val pack = nothing.copy(forms = listOf(form), builds = listOf(build))
        val both = plan(resolve(pack) { Decision.REPLACE })
        assertEquals(mapOf("vuelto habéis" to true, "habéis vuelto" to false), both.builds.associate { it.value.answer to it.isActive })
        assertEquals("The explanation and the example of the old answer", 2, both.withdrawn)
        // The answer stays local, so the new explanation explains nothing.
        assertEquals(listOf(IssueCode.UNKNOWN_BUILD_ANSWER), codes(resolve(pack) { Decision.KEEP }))
    }

    @Test
    fun exampleOfTheNewAnswerReplacesTheOldOne() {
        val form = perfect.copy(answers = listOf("vuelto habéis"))
        val example = stored.examples.first().copy(answer = "vuelto habéis", es = "Ya vuelto habéis.", targetStart = 3, targetEnd = 16)
        val pack = nothing.copy(forms = listOf(form), examples = listOf(example))
        val plan = plan(resolve(pack) { Decision.REPLACE })
        assertEquals(listOf(example to true), plan.examples.map { it.value to it.isActive })
        assertEquals(listOf(IssueCode.UNKNOWN_EXAMPLE_ANSWER), codes(resolve(pack) { Decision.KEEP }))
    }

    @Test
    fun packOfExamplesPlansNothingElse() {
        val example = stored.examples.last()
        val plan = plan(resolve(nothing.copy(examples = listOf(example, example.copy(id = "fix-01.ex1")))))
        assertEquals(listOf("fix-01.ex1"), plan.examples.map { it.key })
        assertEquals(1 to 0, plan.added to plan.changed)
    }

    /** Unlike a sentence of a quiz, an example does not stop its form from leaving. */
    @Test
    fun exceptionWithdrawsTheExamplesOfItsForm() {
        val unused = library.copy(exercises = emptyMap())
        val pack = nothing.copy(notApplicable = listOf(exception.copy(slot = stored.forms[1].slot)))
        val plan = plan(resolve(pack, unused) { Decision.REPLACE })
        assertEquals(listOf("volver.pret.2pl" to false), plan.forms.map { it.key to it.isActive })
        assertEquals(listOf("full-01.ex2" to false), plan.examples.map { it.key to it.isActive })
    }

    @Test
    fun correctedInfinitiveWithdrawsExplanationsMadeFromTheOldOne() {
        val pack = nothing.copy(verbs = listOf(stored.verbs.single().copy(lemma = "volverse")))
        assertEquals(1, plan(resolve(pack) { Decision.REPLACE }).builds.count { !it.isActive })
        assertEquals(0, plan(resolve(pack) { Decision.KEEP }).changed)
    }

    @Test
    fun formAndExceptionNeverStayTogether() {
        val command = perfect.copy(id = exception.slot.formId, slot = exception.slot, answers = listOf("volvamos"))
        val sentence = exercise.copy(id = "fix-01.01", formIds = listOf(command.id), sentenceEs = "¡___!")
        val pack = nothing.copy(forms = listOf(command), exercises = listOf(sentence))
        val replaced = plan(resolve(pack) { Decision.REPLACE })
        assertEquals(listOf(false), replaced.notApplicable.map { it.isActive })
        assertEquals(2, replaced.added)
        // Keeping the exception takes the form away from the new sentence.
        val kept = resolve(pack) { Decision.KEEP } as Resolution.Inconsistent
        assertEquals(IssueCode.MISSING_REFERENCE to "fix-01.01", kept.issues.single().let { it.code to it.recordId })
        assertEquals("", kept.issues.single().path)
    }

    @Test
    fun exceptionCannotTakeAFormAwayFromASentence() {
        val participle = stored.forms.last()
        val pack = nothing.copy(notApplicable = listOf(exception.copy(slot = perfect.slot)))
        assertEquals(listOf(IssueCode.MISSING_REFERENCE), codes(resolve(pack) { Decision.REPLACE }))
        assertEquals(0, plan(resolve(pack) { Decision.KEEP }).run { added + changed })
        val unused = nothing.copy(notApplicable = listOf(exception.copy(slot = participle.slot)))
        val plan = plan(resolve(unused) { Decision.REPLACE })
        assertEquals(listOf(participle.id to false), plan.forms.map { it.key to it.isActive })
    }

    @Test
    fun laterCorrectionIsNeverReplacedByTheWay() {
        val source = RecordSource(2, "Ręcznie", "", isManual = true)
        val corrected = library.copy(
            verbs = library.verbs.mapValues { StoredRecord(it.value.value, source = source, isCorrection = true) },
        )
        val pack = nothing.copy(verbs = listOf(stored.verbs.single().copy(pl = "powracać")))
        assertEquals(1, plan(resolve(pack)).changed)
        assertEquals(Resolution.Undecided(1), resolve(pack, corrected))
        assertEquals(0, plan(resolve(pack, corrected) { Decision.KEEP }).changed)
        assertEquals(1, plan(resolve(pack, corrected) { Decision.REPLACE }).changed)
        val record = accepted(PackComparer.compare(ParsedPack(pack), corrected)).verbs.single()
        assertEquals(RecordStatus.CONFLICT to source, record.status to record.beforeSource)
        // The same content has nothing to lose.
        assertTrue(accepted(PackComparer.compare(ParsedPack(stored), corrected)).conflicts.isEmpty())
    }
}
