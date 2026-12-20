package io.github.maershal.spanigation.content

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VerbCategoryTest {
    @Test
    fun registryMatchesSchemaCodesAndOrder() {
        val codes = Json.parseToJsonElement(Packs.schema).jsonObject.getValue("\$defs").jsonObject
            .getValue("category").jsonObject.getValue("enum").jsonArray.map { it.jsonPrimitive.content }
        assertEquals(20, codes.size)
        assertEquals(codes, VerbCategory.entries.map { it.code })
    }

    @Test
    fun fullVerbHas108DistinctPositions() {
        val slots = VerbCategory.entries.flatMap { c -> c.persons.map { FormSlot("tener", c, it) } }
        assertEquals(108, slots.size)
        assertEquals(108, VerbCategory.positionsPerVerb)
        assertEquals(108, slots.map { it.formId }.toSet().size)
        for (slot in slots) assertEquals(slot, FormSlot.parse(slot.formId))
        assertEquals(mapOf(6 to 16, 5 to 2, 1 to 2), VerbCategory.entries.groupingBy { it.persons.size }.eachCount())
    }

    @Test
    fun formIdsMatchExamplesFromSpecification() {
        fun id(verb: String, category: String, person: String) = FormSlot(
            verb, checkNotNull(VerbCategory.fromCode(category)), checkNotNull(Person.fromCode(person)),
        ).formId
        assertEquals("tener.pres.2pl", id("tener", "ind.pres", "2pl"))
        assertEquals("conseguir.pret.3sg", id("conseguir", "ind.pret", "3sg"))
        assertEquals("hablar.subj.impf.1sg", id("hablar", "subj.impf", "1sg"))
        assertEquals("hablar.nf.ger.none", id("hablar", "nf.ger", "none"))
    }

    @Test
    fun malformedFormIdsAreNotParsed() {
        val malformed = listOf(
            "", "tener", "tener.", "tener.pres", ".pres.2pl", "tener.ind.pres.2pl", "tener.pres.none",
            "tener.imp.aff.1sg", "tener.nf.ger.3sg", "Tener.pres.2pl", "tener.pres.2pl\n", "oír.pres.2pl",
        )
        for (id in malformed) assertNull(id, FormSlot.parse(id))
    }

    @Test
    fun pronounsFollowSpainUsage() {
        val present = VerbCategory.PRESENT
        assertEquals(listOf("él", "ella", "usted"), present.pronouns(Person.THIRD_SINGULAR))
        assertEquals(listOf("vosotros", "vosotras"), present.pronouns(Person.SECOND_PLURAL))
        assertEquals(listOf("ellos", "ellas", "ustedes"), present.pronouns(Person.THIRD_PLURAL))
        for (category in listOf(VerbCategory.COMMAND, VerbCategory.PROHIBITION)) {
            assertEquals(emptyList<String>(), category.pronouns(Person.FIRST_SINGULAR))
            assertEquals(listOf("usted"), category.pronouns(Person.THIRD_SINGULAR))
            assertEquals(listOf("ustedes"), category.pronouns(Person.THIRD_PLURAL))
        }
        assertEquals(emptyList<String>(), VerbCategory.GERUND.pronouns(Person.NONE))
    }
}
