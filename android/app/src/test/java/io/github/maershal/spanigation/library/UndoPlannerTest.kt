package io.github.maershal.spanigation.library

import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.parsed
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.library.AffectedExercise
import io.github.maershal.spanigation.domain.library.BuildKey
import io.github.maershal.spanigation.domain.library.LibraryChange
import io.github.maershal.spanigation.domain.library.LibraryExcerpt
import io.github.maershal.spanigation.domain.library.LoggedRecord
import io.github.maershal.spanigation.domain.library.RecordSource
import io.github.maershal.spanigation.domain.library.RecordType
import io.github.maershal.spanigation.domain.library.StoredRecord
import io.github.maershal.spanigation.domain.library.UndoBlocker
import io.github.maershal.spanigation.domain.library.UndoCounts
import io.github.maershal.spanigation.domain.library.UndoEffect
import io.github.maershal.spanigation.domain.library.UndoPlanner
import io.github.maershal.spanigation.domain.library.UndoPreview
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What undoing does and what blocks it, without a database. */
class UndoPlannerTest {
    private val pack = parsed(Packs.complete).content
    private val base = RecordSource(1, "Pełna", "test", isManual = false)
    private val change = LibraryChange(2, "Poprawka", "test", isManual = false, Instant.EPOCH)
    private val changed = RecordSource(2, "Poprawka", "test", isManual = false)
    private val byHand = RecordSource(3, "Ręcznie", "", isManual = true)

    private fun <T> stored(value: T, revision: Int = 1, source: RecordSource = base, isActive: Boolean = true) =
        StoredRecord(value, isActive, revision, source)

    private val library = LibraryExcerpt(
        baseBatchId = 2,
        verbs = pack.verbs.associate { it.id to stored(it) },
        forms = pack.forms.associate { it.id to stored(it) },
        exercises = pack.exercises.associate { it.id to stored(it) },
        notes = pack.notes.associate { it.category to stored(it) },
        builds = pack.builds.associate { BuildKey(it.formId, it.answer) to stored(it) },
        notApplicable = pack.notApplicable.associate { it.slot.formId to stored(it) },
        examples = pack.examples.associate { it.id to stored(it) },
    )
    private val verb = pack.verbs.single()
    private val perfect = pack.forms[0]
    private val participle = pack.forms[2]
    private val exercise = pack.exercises.single()

    private fun preview(library: LibraryExcerpt, vararg log: LoggedRecord, undoFirst: List<LibraryChange> = emptyList()) =
        UndoPlanner.preview(change, log.toList(), library, undoFirst)

    private fun LibraryExcerpt.withVerb(verb: StoredRecord<Verb>) = copy(verbs = verbs + (verb.value.id to verb))

    private fun LibraryExcerpt.withForm(form: StoredRecord<VerbForm>) = copy(forms = forms + (form.value.id to form))

    @Test
    fun previousVersionReturnsWithItsBatch() {
        val new = stored(verb.copy(pl = "powracać"), revision = 2, changed)
        val preview = preview(library.withVerb(new), LoggedRecord(RecordType.VERB, verb.id, stored(verb), new))
        assertTrue(preview.isAllowed)
        val undo = preview.plan.verbs.single()
        assertEquals(listOf(verb, true, 1L), listOf(undo.value, undo.isActive, undo.batchId))
        assertEquals("The writer counts revisions on from here", 2, undo.stored?.revision)
        assertEquals(UndoCounts(changed = 1), preview.counts)
    }

    @Test
    fun addedRecordIsOnlyWithdrawn() {
        val added = stored(participle, source = changed)
        val preview = preview(library.withForm(added), LoggedRecord(RecordType.FORM, participle.id, null, added))
        assertTrue(preview.isAllowed)
        assertEquals(participle to false, preview.plan.forms.single().let { it.value to it.isActive })
        assertEquals(UndoEffect.WITHDRAWN, preview.records.single().effect)
    }

    /** The same record as before a later change that has been undone since: only its revision is higher. */
    @Test
    fun higherRevisionOfTheSameVersionDoesNotBlock() {
        val logged = LoggedRecord(RecordType.FORM, participle.id, null, stored(participle, 1, changed))
        assertTrue(preview(library.withForm(stored(participle, 3, changed)), logged).isAllowed)
    }

    @Test
    fun laterCorrectionIsNamedAndNotDropped() {
        val logged = LoggedRecord(RecordType.VERB, verb.id, stored(verb), stored(verb.copy(pl = "powracać"), 2, changed))
        val present = library.withVerb(stored(verb.copy(pl = "wracać (skądś)"), 3, byHand))
        val preview = preview(present, logged)
        assertFalse(preview.isAllowed)
        assertEquals(listOf(UndoBlocker.ChangedLater(RecordType.VERB, "volver", byHand)), preview.blockers)
        // Even the same text, once somebody has decided about it again.
        assertFalse(preview(library.withVerb(stored(verb.copy(pl = "powracać"), 3, byHand)), logged).isAllowed)
    }

    @Test
    fun everythingThatStillNeedsAWithdrawnRecordIsNamed() {
        val form = stored(perfect, source = changed)
        val blockers = preview(library.withForm(form), LoggedRecord(RecordType.FORM, perfect.id, null, form)).blockers
        assertEquals(
            listOf(
                UndoBlocker.StillNeeds(RecordType.EXERCISE, "full-01.01", perfect.id, base),
                UndoBlocker.StillNeeds(RecordType.BUILD, "volver.perf.2pl · habéis vuelto", perfect.id, base),
                UndoBlocker.StillNeeds(RecordType.EXAMPLE, "full-01.ex1", perfect.id, base),
            ),
            blockers,
        )
        val added = stored(verb, source = changed)
        val withoutVerb = preview(library.withVerb(added), LoggedRecord(RecordType.VERB, verb.id, null, added)).blockers
        assertEquals(
            (pack.forms.map { it.id } + "volver.imp.aff.1pl" + "volver.perf.2pl · habéis vuelto").toSet(),
            withoutVerb.map { it.key }.toSet(),
        )
    }

    @Test
    fun recordsWithdrawnTogetherDoNotBlockEachOther() {
        val all = library.copy(
            verbs = library.verbs.mapValues { it.value.copy(source = changed) },
            forms = library.forms.mapValues { it.value.copy(source = changed) },
            exercises = library.exercises.mapValues { it.value.copy(source = changed) },
            builds = library.builds.mapValues { it.value.copy(source = changed) },
            notApplicable = library.notApplicable.mapValues { it.value.copy(source = changed) },
            examples = library.examples.mapValues { it.value.copy(source = changed) },
        )
        val log = all.verbs.map { LoggedRecord(RecordType.VERB, it.key, null, it.value) } +
            all.forms.map { LoggedRecord(RecordType.FORM, it.key, null, it.value) } +
            all.exercises.map { LoggedRecord(RecordType.EXERCISE, it.key, null, it.value) } +
            all.builds.map { LoggedRecord(RecordType.BUILD, it.key.text, null, it.value) } +
            all.notApplicable.map { LoggedRecord(RecordType.NOT_APPLICABLE, it.key, null, it.value) } +
            all.examples.map { LoggedRecord(RecordType.EXAMPLE, it.key, null, it.value) }
        val preview = preview(all, *log.toTypedArray())
        assertTrue(preview.blockers.toString(), preview.isAllowed)
        assertEquals(UndoCounts(withdrawn = 9), preview.counts)
    }

    @Test
    fun returningAnswerShowsItsSentencesAndBringsBackTheExplanation() {
        val key = BuildKey(perfect.id, perfect.answers.single())
        val build = pack.builds.single()
        val new = stored(perfect.copy(answers = listOf("vuelto habéis")), 2, changed)
        val withdrawn = stored(build, 2, changed, isActive = false)
        val example = pack.examples.first()
        val hidden = stored(example, 2, changed, isActive = false)
        val present = library.withForm(new).copy(builds = mapOf(key to withdrawn), examples = mapOf(example.id to hidden))
        val form = LoggedRecord(RecordType.FORM, perfect.id, stored(perfect), new)
        val preview = preview(
            present, form, LoggedRecord(RecordType.BUILD, key.text, stored(build), withdrawn),
            LoggedRecord(RecordType.EXAMPLE, example.id, stored(example), hidden),
        )
        assertTrue(preview.isAllowed)
        assertEquals(UndoCounts(restored = 2, changed = 1), preview.counts)
        assertEquals(
            listOf(
                AffectedExercise(
                    exercise.id,
                    before = listOf("¿Vosotros ya vuelto habéis?", "¿Vosotros ya volvisteis?"),
                    after = listOf("¿Vosotros ya habéis vuelto?", "¿Vosotros ya volvisteis?"),
                ),
            ),
            preview.records.first().affected.exercises,
        )
        // An explanation of the new answer, added by something else, would be left without it.
        val other = build.copy(answer = "vuelto habéis")
        val blocked = preview(present.copy(builds = mapOf(key to withdrawn, BuildKey(perfect.id, other.answer) to stored(other, source = byHand))), form)
        assertEquals(listOf("volver.perf.2pl · vuelto habéis" to byHand), blocked.blockers.map { it.key to it.source })
    }

    @Test
    fun addedExamplesAreWithdrawnAlone() {
        val example = stored(pack.examples.last().copy(id = "fix-01.ex1"), source = changed)
        val present = library.copy(examples = library.examples + (example.value.id to example))
        val preview = preview(present, LoggedRecord(RecordType.EXAMPLE, example.value.id, null, example))
        assertTrue(preview.isAllowed)
        assertEquals(UndoCounts(withdrawn = 1), preview.counts)
        assertEquals(listOf(example.value to false), preview.plan.examples.map { it.value to it.isActive })
        assertEquals(emptyList<Any>(), preview.plan.verbs + preview.plan.forms)
    }

    @Test
    fun returningFormClashesWithAnExceptionMadeSince() {
        val withdrawn = stored(participle, 2, changed, isActive = false)
        val exception = pack.notApplicable.single().copy(slot = participle.slot)
        val present = library.withForm(withdrawn).copy(notApplicable = mapOf(participle.id to stored(exception, source = byHand)))
        val preview = preview(present, LoggedRecord(RecordType.FORM, participle.id, stored(participle), withdrawn))
        assertEquals(
            listOf(UndoBlocker.StillNeeds(RecordType.NOT_APPLICABLE, participle.id, participle.id, byHand)), preview.blockers,
        )
    }

    @Test
    fun contradictionThatIsThereAlreadyDoesNotBlock() {
        val broken = library.copy(exercises = mapOf("x" to stored(exercise.copy(id = "x", formIds = listOf("volver.fut.2pl")))))
        val note = pack.notes.single()
        val present = broken.copy(notes = mapOf(note.category to stored(note, source = changed)))
        assertTrue(preview(present, LoggedRecord(RecordType.NOTE, note.category.code, null, stored(note, source = changed))).isAllowed)
    }

    @Test
    fun newerChangeAlwaysGoesFirst() {
        val added = stored(participle, source = changed)
        val newer = change.copy(batchId = 3)
        val preview: UndoPreview = preview(
            library.withForm(added), LoggedRecord(RecordType.FORM, participle.id, null, added), undoFirst = listOf(newer),
        )
        assertEquals(emptyList<UndoBlocker>(), preview.blockers)
        assertFalse(preview.isAllowed)
    }
}
