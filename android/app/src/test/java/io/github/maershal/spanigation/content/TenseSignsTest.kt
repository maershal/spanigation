package io.github.maershal.spanigation.content

import io.github.maershal.spanigation.domain.content.CategoryGroup
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.formation
import io.github.maershal.spanigation.domain.library.APPROVED_LIBRARY
import io.github.maershal.spanigation.ui.PERSON_COLUMNS
import io.github.maershal.spanigation.ui.tenses.TenseMapPlaces
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TenseSignsTest {
    private val VerbCategory.mapPerson: Person
        get() = when (group) {
            CategoryGroup.IMPERATIVO -> Person.SECOND_SINGULAR
            CategoryGroup.NON_FINITE -> Person.NONE
            else -> Person.FIRST_SINGULAR
        }

    @Test
    fun everyTenseHasOnePlaceOnTheMap() {
        val tenses = TenseMapPlaces.all.map { it.tense }
        assertEquals("None twice", tenses.distinct(), tenses)
        assertEquals("None left out", VerbCategory.entries.toSet(), tenses.toSet())
    }

    /** The guide to the tense and the map have to teach the same form. */
    @Test
    fun examplesFollowTheTableOfTheirTense() {
        for ((tense, example) in TenseMapPlaces.all) {
            val cell = tense.formation.rows.single { it.person == tense.mapPerson }.cells.first().substringBefore(" / ")
            val form = when (tense) {
                VerbCategory.GOING_TO -> "$cell a hablar"
                VerbCategory.JUST_DONE -> "$cell de hablar"
                VerbCategory.PROGRESSIVE -> "$cell hablando"
                VerbCategory.FUTURE, VerbCategory.CONDITIONAL -> "hablar" + cell.drop(1)
                VerbCategory.PROHIBITION -> "no habl" + cell.drop(1)
                else -> if (tense.usesHaber) "$cell hablado" else "habl" + cell.drop(1)
            }
            assertEquals("$tense", form, example)
        }
    }

    @Test
    fun examplesAgreeWithTheBundledLibrary() {
        val answers = APPROVED_LIBRARY.flatMap { parsed(Packs.bundled(it.packId)).content.forms }.associate { it.id to it.answers }
        var compared = 0
        for ((tense, example) in TenseMapPlaces.all) {
            val known = answers[FormSlot("hablar", tense, tense.mapPerson).formId] ?: continue
            assertEquals("$tense", known.first(), example)
            compared++
        }
        assertTrue("$compared", compared >= 10)
    }

    @Test
    fun gridHasAPlaceForEveryPerson() {
        assertEquals(Person.entries - Person.NONE, PERSON_COLUMNS.flatten())
    }
}
