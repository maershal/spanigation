package io.github.maershal.spanigation.library

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.PracticeChoices
import io.github.maershal.spanigation.domain.library.PracticeSetDraft
import io.github.maershal.spanigation.domain.library.pronounsIn
import io.github.maershal.spanigation.ui.practice.Variety
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeSetTest {
    private val tenses = listOf(VerbCategory.PRESENT, VerbCategory.PRETERITE, VerbCategory.COMMAND)
    private val choices = PracticeChoices(tenses, lastRank = 250, unrankedVerbs = 3)
    private val everything = PracticeSetDraft.of(FormFilter(), choices)

    @Test
    fun noRestrictionShowsEverythingSelectedAndStaysNoRestriction() {
        assertEquals(tenses.toSet(), everything.categories)
        assertEquals(6, everything.persons.size)
        assertTrue(everything.isUnrestricted)
        assertEquals(FormFilter(), everything.toFilter())
    }

    @Test
    fun choicesBecomeAFilterAndComeBack() {
        val draft = everything
            .withCategories(tenses - VerbCategory.PRESENT, isSelected = false)
            .withPersons(PracticeSetDraft.ALL_PERSONS, isSelected = false)
            .withPersons(listOf(Person.SECOND_PLURAL), isSelected = true)
            .copy(maxRank = 100, includeUnranked = true)
        val filter = FormFilter(
            categories = setOf(VerbCategory.PRESENT), persons = setOf(Person.SECOND_PLURAL), maxRank = 100, includeUnranked = true,
        )
        assertEquals(filter, draft.toFilter())
        assertEquals(draft, PracticeSetDraft.of(filter, choices))
        assertFalse(draft.isUnrestricted)
        assertEquals(everything, draft.cleared())
    }

    @Test
    fun restrictionsThatTheScreenDoesNotShowAreKept() {
        val hidden = FormFilter(
            persons = setOf(Person.THIRD_SINGULAR, Person.NONE),
            pronouns = setOf("usted"),
            regularities = setOf(Regularity.IRREGULAR, null),
            pronominal = FormFilter.NON_PRONOMINAL_OR_UNKNOWN,
        )
        val stored = listOf(
            hidden,
            hidden.copy(persons = emptySet()),
            hidden.copy(persons = Person.entries.toSet()),
            FormFilter(persons = setOf(Person.NONE)),
            FormFilter(pronouns = setOf("vosotras")),
            FormFilter(regularities = setOf(null)),
            FormFilter(pronominal = setOf(true)),
        )
        for (filter in stored) {
            val draft = PracticeSetDraft.of(filter, choices)
            assertEquals(filter, draft.toFilter())
            assertFalse("$filter", draft.isUnrestricted)
            assertEquals(everything, draft.cleared())
        }
        val changed = PracticeSetDraft.of(hidden, choices).withPersons(listOf(Person.FIRST_SINGULAR), isSelected = true).copy(maxRank = 50)
        val expected = hidden.copy(persons = hidden.persons + Person.FIRST_SINGULAR, maxRank = 50)
        assertEquals("Other choices do not touch them", expected, changed.toFilter())
        assertFalse("Person.NONE is never shown as a choice", Person.NONE in changed.persons)
    }

    @Test
    fun nothingSelectedIsNotTheSameAsEverything() {
        assertNull(everything.withCategories(tenses, isSelected = false).toFilter())
        assertNull(everything.withPersons(PracticeSetDraft.ALL_PERSONS, isSelected = false).toFilter())
    }

    @Test
    fun aTenseImportedLaterJoinsOnlyAnUnrestrictedSet() {
        val more = choices.copy(categories = tenses + VerbCategory.FUTURE)
        assertTrue(VerbCategory.FUTURE in PracticeSetDraft.of(checkNotNull(everything.toFilter()), more).categories)
        val narrow = everything.withCategories(listOf(VerbCategory.COMMAND), isSelected = false)
        assertFalse(VerbCategory.FUTURE in PracticeSetDraft.of(checkNotNull(narrow.toFilter()), more).categories)
    }

    @Test
    fun aStoredTenseMissingFromTheLibraryCanBeSwitchedOff() {
        val draft = PracticeSetDraft.of(FormFilter(categories = setOf(VerbCategory.FUTURE)), choices)
        assertEquals(tenses.toSet() + VerbCategory.FUTURE, draft.offeredCategories.toSet())
        assertEquals(setOf(VerbCategory.FUTURE), draft.toFilter()?.categories)
    }

    @Test
    fun onlyUsefulPlacesAreOffered() {
        assertEquals(listOf(null, 50, 100, 200), everything.offeredRanks)
        assertEquals(listOf(null), PracticeSetDraft.of(FormFilter(), choices.copy(lastRank = null)).offeredRanks)
        val stored = PracticeSetDraft.of(FormFilter(maxRank = 300), choices)
        assertEquals("A stored place stays visible", listOf(null, 50, 100, 200, 300), stored.offeredRanks)
        assertEquals("Unranked verbs matter only with a limit", FormFilter(), everything.copy(includeUnranked = true).toFilter())
    }

    @Test
    fun commandsAloneDoNotAskForTheFirstPerson() {
        assertFalse(everything.isWithoutFirstPerson)
        val commands = everything.withCategories(tenses - VerbCategory.COMMAND, isSelected = false)
        assertTrue(commands.isWithoutFirstPerson)
        assertFalse("Not about commands", commands.copy(categories = setOf(VerbCategory.GERUND)).isWithoutFirstPerson)
        val third = Person.THIRD_SINGULAR
        assertEquals(listOf("usted"), pronounsIn(commands.categories, third))
        assertEquals(third.pronouns, pronounsIn(everything.categories, third))
        assertEquals("A person without forms keeps its name", listOf("yo"), pronounsIn(commands.categories, Person.FIRST_SINGULAR))
    }

    @Test
    fun captionNamesWhatTheQuestionsHaveInCommon() {
        fun slot(verb: String, person: Person, tense: VerbCategory = VerbCategory.PRESENT) = FormSlot(verb, tense, person)
        val tu = Person.SECOND_SINGULAR
        assertEquals(Variety.Mixed, Variety.of(listOf(slot("ir", tu), slot("ser", Person.FIRST_SINGULAR))))
        assertEquals(Variety.OnePerson(listOf("tú")), Variety.of(listOf(slot("ir", tu), slot("ser", tu))))
        assertEquals(Variety.Other, Variety.of(listOf(slot("ir", tu), slot("ir", Person.FIRST_SINGULAR))))
        val gerunds = listOf("ir", "ser").map { slot(it, Person.NONE, VerbCategory.GERUND) }
        assertEquals(Variety.Other, Variety.of(gerunds))
        val commands = listOf("ir", "ser").map { slot(it, Person.THIRD_SINGULAR, VerbCategory.COMMAND) }
        assertEquals(Variety.OnePerson(listOf("usted")), Variety.of(commands))
    }
}
