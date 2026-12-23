package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.data.learning.FilterSnapshot
import io.github.maershal.spanigation.domain.learning.SessionFilter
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
    fun unreadableFiltersAreNull() {
        assertEquals(SessionFilter(), FilterSnapshot.decodeOrNull("{}"))
        val unreadable = listOf(
            "", "{", "[]", """{"categories":["ind.none"]}""", """{"levels":["Z9"]}""", """{"persons":["7sg"]}""", """{"unknown":1}""",
        )
        for (text in unreadable) assertNull(text, FilterSnapshot.decodeOrNull(text))
    }
}
