package io.github.maershal.spanigation.library

import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.valid
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.ItemKey
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.PlanCandidate
import io.github.maershal.spanigation.domain.learning.PlanRequest
import io.github.maershal.spanigation.domain.learning.ReviewState
import io.github.maershal.spanigation.domain.learning.SessionPlanner
import io.github.maershal.spanigation.domain.library.PracticeExclusions
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeExclusionsTest {
    private val today = LocalDate.parse("2026-12-20")
    private val starter = valid(Packs.starter).forms.map { it.slot }
    private val hacer = starter.filter { it.verbId == "hacer" }
    private val tu = FormSlot("hacer", VerbCategory.PRETERITE, Person.SECOND_SINGULAR)

    @Test
    fun verbAndFormAreSwitchedIndependently() {
        assertEquals("Nothing is off by default", starter, starter.filter(PracticeExclusions()::allows))

        val oneForm = PracticeExclusions(formIds = setOf(tu.formId))
        assertEquals(hacer - tu, hacer.filter(oneForm::allows))
        val both = oneForm.copy(verbIds = setOf("hacer"))
        assertEquals(emptyList<FormSlot>(), hacer.filter(both::allows))
        assertEquals("Other verbs stay", 66, starter.count(both::allows))
        assertEquals("5 of 6 once the verb is back", hacer - tu, hacer.filter(both.copy(verbIds = emptySet())::allows))
    }

    @Test
    fun verbSwitchedOffCoversFormsAddedLater() {
        val added = tu.copy(category = VerbCategory.IMPERFECT)
        assertFalse(PracticeExclusions(verbIds = setOf("hacer")).allows(added))
        assertTrue("The switch of one form says nothing about others", PracticeExclusions(formIds = setOf(tu.formId)).allows(added))
        assertTrue("A longer ID is another verb", PracticeExclusions(verbIds = setOf("hac")).allows(tu))
    }

    /** A failed sentence and its possible substitute share the target, so neither may be asked. */
    @Test
    fun noSentenceStandsInForAnExcludedTarget() {
        val failed = sentence("a", tu, ReviewState(0, today, 10))
        val pool = listOf(failed, sentence("b", tu), sentence("c", hacer.first { it != tu }))
        assertEquals(setOf("b" to "a", "c" to null), quiz(pool))
        assertEquals(setOf("c" to null), quiz(pool.filter { PracticeExclusions(formIds = setOf(tu.formId)).allows(it.slot) }))
        assertEquals(emptySet<Any>(), quiz(pool.filter { PracticeExclusions(verbIds = setOf("hacer")).allows(it.slot) }))
    }

    private fun sentence(id: String, target: FormSlot, state: ReviewState? = null) =
        PlanCandidate(ItemKey(ItemKind.EXERCISE, id), target, 1, emptyList(), state, targetLastSeq = state?.lastSeq)

    private fun quiz(pool: List<PlanCandidate>) =
        SessionPlanner.plan(PlanRequest(ItemKind.EXERCISE, pool, correctionsOnly = false, today, seed = 1))
            .map { it.item.id to it.substituteFor }.toSet()
}
