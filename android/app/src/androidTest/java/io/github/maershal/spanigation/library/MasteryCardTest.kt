package io.github.maershal.spanigation.library

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.learning.Mastery
import io.github.maershal.spanigation.domain.library.VerbEntry
import io.github.maershal.spanigation.ui.library.MasteryCard
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MasteryCardTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun everyTenseIsReadAsItsNameAndCounts() {
        val tenses = listOf(VerbCategory.PRESENT, VerbCategory.COMMAND, VerbCategory.GERUND)
        val forms = tenses.flatMap { tense ->
            tense.persons.map { person -> FormSlot("hablar", tense, person).let { VerbForm(it.formId, it, listOf("x")) } }
        }
        val mastery = mapOf(
            "hablar.pres.1sg" to Mastery.SURE, "hablar.pres.2pl" to Mastery.LEARNING, "hablar.imp.aff.2sg" to Mastery.SURE,
        )
        compose.setContent {
            SpanigationTheme(darkTheme = false) { MasteryCard(VerbEntry(Verb("hablar", "hablar", "mówić"), forms, emptyList()), tenses, mastery) }
        }
        val expected = mapOf(
            VerbCategory.PRESENT to "Pewne: 1, w nauce: 1, nowe: 4",
            // Five forms: the empty place of yo is not one of them.
            VerbCategory.COMMAND to "Pewne: 1, w nauce: 0, nowe: 4",
            VerbCategory.GERUND to "Pewne: 0, w nauce: 0, nowe: 1",
        )
        for ((tense, counts) in expected) {
            val row = compose.onNodeWithText(tense.nameEs)
            row.assert(hasText(tense.nameEs)).assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(counts)))
            // Three persons one below another.
            if (tense != VerbCategory.GERUND) row.assertHeightIsAtLeast(56.dp)
        }
    }
}
