package io.github.maershal.spanigation

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.ui.pronounsLabel
import io.github.maershal.spanigation.ui.slotLabel
import org.junit.Assert.assertEquals
import org.junit.Test

class SlotLabelTest {
    private fun label(id: String, pronoun: String? = null) = slotLabel(checkNotNull(FormSlot.parse(id)), pronoun)

    @Test
    fun bothGendersOfOnePronounAreShortenedAsInListsOfPersons() {
        assertEquals("nosotros/as · Presente", label("hablar.pres.1pl"))
        assertEquals("vosotros/as · Presente", label("hablar.pres.2pl"))
        assertEquals("vosotros/as", pronounsLabel(listOf("vosotros", "vosotras")))
    }

    @Test
    fun otherPersonsAndTheShownPronounStayAsTheyAre() {
        assertEquals("él/ella/usted · Presente", label("hablar.pres.3sg"))
        assertEquals("vosotras · Presente", label("hablar.pres.2pl", pronoun = "vosotras"))
    }
}
