package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.data.learning.FilterSnapshot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.library.ChangeKind
import io.github.maershal.spanigation.domain.library.FormFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FilterSnapshotTest {
    @Test
    fun verbsWithoutDataStayApartFromFalse() {
        for (pronominal in listOf(setOf(false), setOf(null), FormFilter.NON_PRONOMINAL_OR_UNKNOWN)) {
            val filter = SessionFilter(FormFilter(pronominal = pronominal))
            assertEquals(filter, FilterSnapshot.decodeOrNull(FilterSnapshot.encode(filter)))
        }
    }

    @Test
    fun hiddenHintsAreKeptApart() {
        for (filter in listOf(SessionFilter(hideCategory = true), SessionFilter(hidePerson = true))) {
            assertEquals(filter, FilterSnapshot.decodeOrNull(FilterSnapshot.encode(filter)))
        }
    }

    @Test
    fun endingsAndFavouritesAreKeptAndMayBeAbsent() {
        val filter = SessionFilter(FormFilter(endings = setOf("ar", "ir"), favoritesOnly = true))
        assertEquals(filter, FilterSnapshot.decodeOrNull(FilterSnapshot.encode(filter)))
        val old = """{"persons":["2sg"],"maxRank":50}"""
        assertEquals(SessionFilter(FormFilter(persons = setOf(Person.SECOND_SINGULAR), maxRank = 50)), FilterSnapshot.decodeOrNull(old))
    }

    @Test
    fun advancedTensesAreKeptAndAnOldFilterLeavesThemOut() {
        val filter = SessionFilter(FormFilter(withAdvanced = true))
        assertEquals(filter, FilterSnapshot.decodeOrNull(FilterSnapshot.encode(filter)))
        assertEquals(false, FilterSnapshot.decodeOrNull("""{"favoritesOnly":true}""")?.forms?.withAdvanced)
    }

    @Test
    fun singleVerbIsKeptAndAnOldFilterHasNone() {
        val filter = SessionFilter(FormFilter(verbId = "hacer"))
        assertEquals(filter, FilterSnapshot.decodeOrNull(FilterSnapshot.encode(filter)))
        assertEquals(null, FilterSnapshot.decodeOrNull("""{"favoritesOnly":true}""")?.forms?.verbId)
    }

    @Test
    fun namedSentencesAndTheChoiceOfVerbsAreKept() {
        val filter = SessionFilter(exerciseIds = setOf("grammar-quiz-01.01"), verbChoice = setOf("ser", "estar"))
        assertEquals(filter, FilterSnapshot.decodeOrNull(FilterSnapshot.encode(filter)))
    }

    @Test
    fun formsOfASniperRoundAreKeptAndAnOldFilterHasNone() {
        val filter = SessionFilter(FormFilter(withAdvanced = true), formIds = setOf("ser.impf.1sg", "ser.pret.1sg"))
        val decoded = FilterSnapshot.decodeOrNull(FilterSnapshot.encode(filter))
        assertEquals(filter, decoded)
        assertEquals(true, decoded?.isSniper)
        assertEquals(false, FilterSnapshot.decodeOrNull("""{"verbId":"hacer"}""")?.isSniper)
    }

    @Test
    fun chosenVerbsAndKindsOfChangesAreKeptAndMayBeAbsent() {
        val filter = SessionFilter(FormFilter(verbIds = setOf("tener", "hacer"), changeKinds = setOf(ChangeKind.STEM, ChangeKind.ACCENT)))
        val text = FilterSnapshot.encode(filter)
        assertEquals(filter, FilterSnapshot.decodeOrNull(text))
        assertEquals("""{"verbIds":["hacer","tener"],"changeKinds":["ACCENT","STEM"]}""", text)
        val old = FilterSnapshot.decodeOrNull("""{"maxRank":100}""")?.forms
        assertEquals(emptySet<String>() to emptySet<ChangeKind>(), old?.verbIds to old?.changeKinds)
        assertEquals("Nothing is added to a filter without them", "{}", FilterSnapshot.encode(SessionFilter()))
    }

    @Test
    fun roundOfThePathIsNotASniperRoundAndAnOldFilterNamesNoStep() {
        val filter = SessionFilter(FormFilter(withAdvanced = true), formIds = setOf("hablar.pres.1sg"), courseStepId = "L01", isCourseCheck = true)
        val decoded = FilterSnapshot.decodeOrNull(FilterSnapshot.encode(filter))
        assertEquals(filter, decoded)
        assertEquals(false, decoded?.isSniper)
        val old = FilterSnapshot.decodeOrNull("""{"withAdvanced":true,"formIds":["ser.impf.1sg"]}""")
        assertNull(old?.courseStepId)
        assertEquals(false, old?.isCourseCheck)
        assertEquals(true, old?.isSniper)
    }

    @Test
    fun unreadableFiltersAreNull() {
        assertEquals(SessionFilter(), FilterSnapshot.decodeOrNull("{}"))
        val unreadable = listOf(
            "", "{", "[]", """{"categories":["ind.none"]}""", """{"levels":["Z9"]}""", """{"persons":["7sg"]}""", """{"unknown":1}""",
            """{"endings":["or"]}""", """{"changeKinds":["stem"]}""",
        )
        for (text in unreadable) assertNull(text, FilterSnapshot.decodeOrNull(text))
    }
}
