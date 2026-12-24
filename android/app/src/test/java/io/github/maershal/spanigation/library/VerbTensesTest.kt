package io.github.maershal.spanigation.library

import io.github.maershal.spanigation.domain.content.CategoryGroup
import io.github.maershal.spanigation.domain.content.CategoryNote
import io.github.maershal.spanigation.domain.content.FilledSentence
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.NotApplicable
import io.github.maershal.spanigation.domain.content.NoteExample
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.library.BookPage
import io.github.maershal.spanigation.domain.library.ShownExample
import io.github.maershal.spanigation.domain.library.VerbEntry
import io.github.maershal.spanigation.ui.library.TenseCoverage
import io.github.maershal.spanigation.ui.library.TenseTab
import io.github.maershal.spanigation.ui.library.VerbContent
import io.github.maershal.spanigation.ui.library.VerbPlace
import io.github.maershal.spanigation.ui.library.VerbState
import io.github.maershal.spanigation.ui.library.coverage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rules of the table of all tenses without a database or a screen. */
class VerbTensesTest {
    private val verb = Verb("salir", "salir", "wychodzić")

    private fun form(tense: VerbCategory, person: Person, vararg answers: String) =
        FormSlot("salir", tense, person).let { VerbForm(it.formId, it, answers.toList()) }

    private val entry = VerbEntry(
        verb = verb,
        forms = listOf(
            form(VerbCategory.GERUND, Person.NONE, "saliendo"),
            form(VerbCategory.PRETERITE, Person.FIRST_SINGULAR, "salí"),
            form(VerbCategory.PRETERITE, Person.FIRST_PLURAL, "salimos"),
            form(VerbCategory.PRESENT, Person.FIRST_PLURAL, "salimos"),
            form(VerbCategory.COMMAND, Person.SECOND_SINGULAR, "sal"),
        ),
        notApplicable = listOf(
            NotApplicable(FormSlot("salir", VerbCategory.COMMAND, Person.FIRST_PLURAL), "Przykład"),
            NotApplicable(FormSlot("salir", VerbCategory.PROHIBITION, Person.FIRST_PLURAL), "Przykład"),
        ),
    )

    @Test
    fun tabsHoldEveryTenseOnceInTheOrderOfTheRegistry() {
        assertEquals(VerbCategory.entries, TenseTab.entries.flatMap { it.tenses })
        assertEquals(listOf(9, 4, 7), TenseTab.entries.map { it.tenses.size })
        assertTrue(TenseTab.SUBJUNCTIVE.tenses.all { it.group == CategoryGroup.SUBJUNTIVO })
        for (tab in TenseTab.entries) assertTrue(tab.tenses.all { TenseTab.of(it) == tab })
    }

    @Test
    fun onlyKnownTensesAreListedAndGapsAreNotMissingForms() {
        assertEquals(
            listOf(TenseCoverage(VerbCategory.PRESENT, 1, 6), TenseCoverage(VerbCategory.PRETERITE, 2, 6)),
            entry.coverage(TenseTab.INDICATIVE),
        )
        assertEquals(emptyList<TenseCoverage>(), entry.coverage(TenseTab.SUBJUNCTIVE))
        // A command has five persons, one of them confirmed not to exist. A gap alone is worth showing with its reason.
        assertEquals(
            listOf(
                TenseCoverage(VerbCategory.COMMAND, 1, 4),
                TenseCoverage(VerbCategory.PROHIBITION, 0, 4),
                TenseCoverage(VerbCategory.GERUND, 1, 1),
            ),
            entry.coverage(TenseTab.OTHER),
        )
    }

    @Test
    fun gapsAloneDoNotMakeAnotherTense() {
        assertEquals(
            listOf(VerbCategory.PRESENT, VerbCategory.PRETERITE, VerbCategory.COMMAND, VerbCategory.GERUND),
            entry.tensesWithForms,
        )
        val one = entry.copy(forms = entry.forms.filter { it.slot.category == VerbCategory.PRETERITE })
        assertEquals(listOf(VerbCategory.PRETERITE), one.tensesWithForms)
    }

    @Test
    fun onlyVisibleTextsMayBeReadAloud() {
        fun page(tense: VerbCategory) =
            tense to BookPage.of(verb, tense, entry.forms, entry.notApplicable, builds = emptyList(), note = null)
        val examples = listOf(NoteExample("Ayer salí.", "Wczoraj wyszedłem.", "Test"))
        val note = CategoryNote(VerbCategory.PRETERITE, "Sens", "Wskazówki", "Pułapka", "Kontrast", examples)
        val tenses = setOf(VerbCategory.PRETERITE, VerbCategory.GERUND)
        val state = VerbState(
            place = VerbPlace(TenseTab.INDICATIVE, tenses, setOf("salir.pret.1sg", "salir.nf.ger.none", "salir.pres.1pl")),
            content = VerbContent.Ready(entry, tenses.associate(::page), mapOf(VerbCategory.PRETERITE to note)),
        )
        assertEquals("Folded forms have a button too, forms of folded tenses do not", setOf("salir", "salí", "salimos"), state.audible)
        assertEquals(setOf("salir", "saliendo"), state.copy(place = state.place.copy(tab = TenseTab.OTHER)).audible)
        assertEquals(
            setOf("Ayer hablé con mi hermana.", "Ayer salí."),
            state.copy(place = state.place.copy(note = VerbCategory.PRETERITE)).audible,
        )
        val withoutNote = state.copy(place = state.place.copy(note = VerbCategory.GERUND))
        assertEquals("The table of endings needs no note", VerbCategory.GERUND, withoutNote.openNote)
        assertEquals(setOf("Sigue hablando, te escucho."), withoutNote.audible)
        assertNull("The verb has no such tense", state.copy(place = state.place.copy(note = VerbCategory.FUTURE)).openNote)
        assertEquals(emptySet<String>(), state.copy(content = VerbContent.Loading).audible)
    }

    @Test
    fun advancedTensesAreListedOnlyWhenAskedFor() {
        val tense = VerbCategory.FUTURE_PERFECT
        val more = entry.copy(forms = entry.forms + form(tense, Person.FIRST_SINGULAR, "habré salido"))
        val page = BookPage.of(verb, tense, more.forms, more.notApplicable, builds = emptyList(), note = null)
        val hidden = VerbState(VerbPlace(openTenses = setOf(tense)), VerbContent.Ready(more, mapOf(tense to page), emptyMap()))
        val coverage = more.coverage(TenseTab.INDICATIVE)
        assertEquals(listOf(VerbCategory.PRESENT, VerbCategory.PRETERITE), hidden.listed(coverage).map { it.tense })
        assertEquals(setOf("salir"), hidden.audible)
        val shown = hidden.copy(place = hidden.place.copy(showsAdvanced = true))
        assertEquals(coverage, shown.listed(coverage))
        assertEquals(setOf("salir", "habré salido"), shown.audible)
    }

    @Test
    fun examplesOfAllTensesAreFilteredAndReadOnlyWhenOnTheScreen() {
        fun example(tense: VerbCategory, person: Person, sentence: String, answer: String) =
            ShownExample.of(sentence, FormSlot("salir", tense, person), FilledSentence.of(sentence, answer), "Test", "Test")
        val content = VerbContent.Ready(
            entry, emptyMap(), emptyMap(),
            listOf(
                example(VerbCategory.PRETERITE, Person.FIRST_SINGULAR, "Ayer ___ tarde.", "salí"),
                example(VerbCategory.COMMAND, Person.SECOND_SINGULAR, "___ de ahí.", "sal"),
            ),
        )
        assertEquals(listOf(VerbCategory.PRETERITE, VerbCategory.COMMAND), content.exampleTenses)
        val folded = VerbState(content = content)
        assertEquals(setOf("salir"), folded.audible)
        val unfolded = folded.copy(place = VerbPlace(areExamplesOpen = true))
        assertEquals(setOf("salir", "Ayer salí tarde.", "Sal de ahí."), unfolded.audible)
        val other = unfolded.copy(place = unfolded.place.copy(exampleTense = VerbCategory.COMMAND))
        assertEquals(setOf("salir", "Sal de ahí."), other.audible)
        val gone = unfolded.copy(place = unfolded.place.copy(exampleTense = VerbCategory.FUTURE))
        assertNull("The last sentence of the tense has left", gone.exampleTense)
        assertEquals(2, gone.chosenExamples.size)
        val short = unfolded.copy(place = unfolded.place.copy(exampleLimit = 1))
        assertEquals("The rest waits for its button", setOf("salir", "Ayer salí tarde."), short.audible)
    }
}
