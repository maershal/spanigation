package io.github.maershal.spanigation.library

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.ChangeKind
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.INFINITIVE_ENDINGS
import io.github.maershal.spanigation.domain.library.MissingChoice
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
    fun everyRestrictionComesBackFromAStoredSet() {
        val narrow = FormFilter(
            persons = setOf(Person.THIRD_SINGULAR, Person.NONE),
            pronouns = setOf("usted"),
            regularities = setOf(Regularity.IRREGULAR, null),
            pronominal = FormFilter.NON_PRONOMINAL_OR_UNKNOWN,
            endings = setOf("ir"),
            favoritesOnly = true,
        )
        val stored = listOf(
            narrow,
            FormFilter(persons = setOf(Person.NONE)),
            FormFilter(regularities = setOf(null)),
            FormFilter(regularities = setOf(Regularity.REGULAR)),
            FormFilter(pronominal = setOf(true)),
            // The screen offers no such choice, but it must not drop it either.
            FormFilter(pronominal = setOf(false)),
            FormFilter(endings = setOf("ar", "er")),
            FormFilter(favoritesOnly = true),
        )
        for (filter in stored) {
            val draft = PracticeSetDraft.of(filter, choices)
            assertEquals(filter, draft.toFilter())
            assertFalse("$filter", draft.isUnrestricted)
            assertEquals(everything, draft.cleared())
        }
        val changed = PracticeSetDraft.of(narrow, choices).withPersons(listOf(Person.FIRST_SINGULAR), isSelected = true).copy(maxRank = 50)
        val expected = narrow.copy(
            persons = narrow.persons + Person.FIRST_SINGULAR, pronouns = setOf("yo", "usted"), maxRank = 50,
        )
        assertEquals("Other choices do not touch them", expected, changed.toFilter())
        assertFalse("Person.NONE is never shown as a choice", Person.NONE in changed.persons)
    }

    @Test
    fun oneOfThePronounsCanBeLeftOut() {
        val third = Person.THIRD_SINGULAR
        val withoutUsted = everything.withPronoun(third, "usted", isSelected = false)
        val pronouns = PracticeSetDraft.ALL_PERSONS.flatMap { it.pronouns }.toSet() - "usted"
        assertEquals("Gerunds stay", FormFilter(persons = Person.entries.toSet(), pronouns = pronouns), withoutUsted.toFilter())
        assertEquals(withoutUsted.toFilter(), PracticeSetDraft.of(checkNotNull(withoutUsted.toFilter()), choices).toFilter())
        assertTrue(withoutUsted.isSelected(third, "ella"))
        assertFalse(withoutUsted.isSelected(third, "usted"))
        assertEquals(FormFilter(), withoutUsted.withPronoun(third, "usted", isSelected = true).toFilter())
        assertEquals("The whole person again", FormFilter(), withoutUsted.withPersons(listOf(third), isSelected = true).toFilter())

        val nobody = everything.withPersons(PracticeSetDraft.ALL_PERSONS, isSelected = false)
        val onlyUsted = nobody.withPronoun(third, "usted", isSelected = true)
        assertEquals(FormFilter(persons = setOf(third), pronouns = setOf("usted")), onlyUsted.toFilter())
        assertEquals("The last one takes the person away", nobody, onlyUsted.withPronoun(third, "usted", isSelected = false))
        assertEquals(onlyUsted.toFilter(), PracticeSetDraft.of(FormFilter(pronouns = setOf("usted")), choices).toFilter())
    }

    @Test
    fun onlyPronounsWithAFormOfTheirOwnAreOffered() {
        assertEquals(listOf("él", "ella", "usted"), everything.offeredPronouns(Person.THIRD_SINGULAR))
        assertEquals(listOf("ellos", "ellas", "ustedes"), everything.offeredPronouns(Person.THIRD_PLURAL))
        assertEquals(emptyList<String>(), everything.offeredPronouns(Person.SECOND_PLURAL))
        val commands = everything.withCategories(tenses - VerbCategory.COMMAND, isSelected = false)
        assertEquals("Commands leave no choice", emptyList<String>(), commands.offeredPronouns(Person.THIRD_SINGULAR))
    }

    @Test
    fun leavingOutVosotrosIsOnePersonLess() {
        val filter = everything.withPersons(listOf(Person.SECOND_PLURAL), isSelected = false).toFilter()
        assertEquals(FormFilter(persons = PracticeSetDraft.ALL_PERSONS.toSet() - Person.SECOND_PLURAL), filter)
    }

    @Test
    fun verbsWithoutDataAreOfferedOnlyWhenThereAreAny() {
        assertEquals(listOf(Regularity.REGULAR, Regularity.IRREGULAR), everything.offeredRegularities)
        val unknown = PracticeSetDraft.of(FormFilter(), choices.copy(hasUnknownRegularity = true))
        assertEquals(listOf(Regularity.REGULAR, Regularity.IRREGULAR, null), unknown.offeredRegularities)
        assertEquals(FormFilter(), unknown.toFilter())
        val known = unknown.withRegularity(null, isSelected = false)
        assertEquals(setOf(Regularity.REGULAR, Regularity.IRREGULAR), known.toFilter()?.regularities)
        assertTrue("A stored choice stays visible", null in PracticeSetDraft.of(FormFilter(regularities = setOf(null)), choices).offeredRegularities)
    }

    @Test
    fun nothingSelectedIsNotTheSameAsEverything() {
        fun assertMissing(what: MissingChoice, draft: PracticeSetDraft) {
            assertEquals(what, draft.missing)
            assertNull(draft.toFilter())
        }
        assertNull(everything.missing)
        assertMissing(MissingChoice.TENSE_OR_PERSON, everything.withCategories(tenses, isSelected = false))
        assertMissing(MissingChoice.TENSE_OR_PERSON, everything.withPersons(PracticeSetDraft.ALL_PERSONS, isSelected = false))
        assertMissing(
            MissingChoice.REGULARITY,
            everything.withRegularity(Regularity.REGULAR, isSelected = false).withRegularity(Regularity.IRREGULAR, isSelected = false),
        )
        assertMissing(MissingChoice.ENDING, INFINITIVE_ENDINGS.fold(everything) { draft, it -> draft.withEnding(it, isSelected = false) })
    }

    @Test
    fun aTenseImportedLaterJoinsOnlyAnUnrestrictedSet() {
        val more = choices.copy(categories = tenses + VerbCategory.FUTURE)
        assertTrue(VerbCategory.FUTURE in PracticeSetDraft.of(checkNotNull(everything.toFilter()), more).categories)
        val narrow = everything.withCategories(listOf(VerbCategory.COMMAND), isSelected = false)
        assertFalse(VerbCategory.FUTURE in PracticeSetDraft.of(checkNotNull(narrow.toFilter()), more).categories)
    }

    @Test
    fun advancedTensesWaitUntilTheyAreChosen() {
        val advanced = VerbCategory.entries.filter { it.isAdvanced }
        val more = choices.copy(categories = tenses + advanced)
        val draft = PracticeSetDraft.of(FormFilter(), more)
        assertEquals(tenses.toSet(), draft.categories)
        assertTrue("Offered, though not selected", draft.offeredCategories.containsAll(advanced))
        assertTrue(draft.isUnrestricted)
        assertEquals(VerbCategory.entries.toSet() - advanced.toSet(), FormFilter().askedCategories)

        val all = draft.withCategories(advanced, isSelected = true)
        assertEquals(FormFilter(withAdvanced = true), all.toFilter())
        assertEquals(emptySet<VerbCategory>(), FormFilter(withAdvanced = true).askedCategories)
        assertEquals(all, PracticeSetDraft.of(FormFilter(withAdvanced = true), more))
        assertEquals(draft, all.cleared())

        val one = draft.withCategories(advanced.take(1), isSelected = true)
        assertEquals(FormFilter(categories = tenses.toSet() + advanced.first()), one.toFilter())
        assertEquals(one, PracticeSetDraft.of(checkNotNull(one.toFilter()), more))
        val onlyAdvanced = draft.withCategories(tenses, isSelected = false).withCategories(advanced, isSelected = true)
        assertEquals(FormFilter(categories = advanced.toSet()), onlyAdvanced.toFilter())
    }

    @Test
    fun formsWithoutAPersonAreLeftOutOrKeptOnPurpose() {
        val nonFinite = listOf(VerbCategory.GERUND, VerbCategory.PARTICIPLE)
        val draft = PracticeSetDraft.of(FormFilter(), choices.copy(categories = tenses + nonFinite))
        assertFalse("Every person gives every form", draft.canIncludeNoPerson)
        assertEquals(FormFilter(), draft.toFilter())

        val narrowed = draft.withPersons(listOf(Person.SECOND_PLURAL), isSelected = false)
        val persons = PracticeSetDraft.ALL_PERSONS.toSet() - Person.SECOND_PLURAL
        assertTrue(narrowed.canIncludeNoPerson)
        assertFalse(narrowed.includeNoPerson)
        assertEquals(FormFilter(persons = persons), narrowed.toFilter())

        val included = narrowed.copy(includeNoPerson = true)
        val filter = FormFilter(persons = persons + Person.NONE)
        assertEquals(filter, included.toFilter())
        assertTrue(PracticeSetDraft.of(filter, draft.choices).includeNoPerson)
        val fewer = included.withPersons(listOf(Person.FIRST_SINGULAR), isSelected = false)
        assertTrue("The next person left out does not undo the choice", fewer.includeNoPerson)
        assertEquals(FormFilter(), included.withPersons(listOf(Person.SECOND_PLURAL), isSelected = true).toFilter())

        val alone = included.withCategories(tenses, isSelected = false).withPersons(PracticeSetDraft.ALL_PERSONS, isSelected = false)
        assertEquals(FormFilter(categories = nonFinite.toSet(), persons = setOf(Person.NONE)), alone.toFilter())
        assertFalse("Nothing to include", narrowed.withCategories(nonFinite, isSelected = false).canIncludeNoPerson)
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

    @Test
    fun chosenVerbsAndKindsOfChangesNarrowOnlyWhenThereAreAny() {
        val filter = FormFilter(verbIds = setOf("ser", "gone"), changeKinds = setOf(ChangeKind.STEM), favoritesOnly = true)
        val draft = PracticeSetDraft.of(filter, choices)
        assertEquals(filter, draft.toFilter())
        assertEquals(FormFilter(), draft.cleared().toFilter())
        assertNull("No kind is missing", everything.missing)

        val chosen = everything.withVerbs(listOf("ser", "ir"), isSelected = true).withVerbs(listOf("ir"), isSelected = false)
        assertEquals(FormFilter(verbIds = setOf("ser")), chosen.toFilter())
        assertEquals(FormFilter(), everything.withChangeKind(ChangeKind.STEM, true).withChangeKind(ChangeKind.STEM, false).toFilter())
    }

    /** Forms without an explanation have no kind at all, so every kind is still a restriction. */
    @Test
    fun allKindsOfChangesAreNotTheSameAsNone() {
        val all = ChangeKind.entries.fold(everything) { draft, kind -> draft.withChangeKind(kind, isSelected = true) }
        assertEquals(FormFilter(changeKinds = ChangeKind.entries.toSet()), all.toFilter())
        assertEquals(false, all.isUnrestricted)
    }
}
