package io.github.maershal.spanigation.grammar

import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.parsed
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.grammar.QuizCue
import io.github.maershal.spanigation.domain.grammar.quizCues
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GrammarQuizCuesTest {
    private val cues = quizCues(Guides.all)
    private val content = parsed(Packs.bundled("grammar-quiz-01")).content

    private fun sentences(guideId: String): List<String> =
        checkNotNull(Guides.all.single { it.id == guideId }.quiz).exerciseIds.also { assertEquals(5, it.size) }

    @Test
    fun serAndEstarStandTogetherInOneOrder() {
        for (id in sentences("ser-vs-estar")) assertEquals(id, QuizCue(verbChoice = listOf("ser", "estar"), guideId = "ser-vs-estar"), cues[id])
    }

    @Test
    fun contrastOfTensesOrMoodsHidesTheRightOne() {
        for (id in sentences("indefinido-vs-imperfecto")) {
            assertEquals(id, QuizCue(tenseChoice = "Indefinido / Imperfecto", guideId = "indefinido-vs-imperfecto"), cues[id])
        }
        for (id in sentences("subjuntivo")) assertEquals(id, QuizCue(tenseChoice = "Indicativo / Subjuntivo", guideId = "subjuntivo"), cues[id])
    }

    @Test
    fun otherSentencesKeepTheirHints() {
        for (id in sentences("por-vs-para") + sentences("imperativo-zaimki") + "zdania-01.01") assertNull(id, cues[id])
        assertEquals(15, cues.size)
        assertTrue(quizCues(emptyList()).isEmpty())
    }

    /** Otherwise the names shown would not include the answer, or a right answer in another tense would be refused. */
    @Test
    fun everySentenceHasOneFormAmongItsChoices() {
        val tenses = mapOf(
            "indefinido-vs-imperfecto" to setOf(VerbCategory.PRETERITE, VerbCategory.IMPERFECT),
            "subjuntivo" to setOf(VerbCategory.PRESENT, VerbCategory.SUBJUNCTIVE_PRESENT),
        )
        val exercises = content.exercises.associateBy { it.id }
        for ((guideId, choices) in tenses) {
            val used = sentences(guideId).map { id -> category(exercises.getValue(id).formIds.single()) }
            assertEquals("$guideId uses both", choices, used.toSet())
        }
        for (id in sentences("ser-vs-estar")) {
            assertTrue(id, exercises.getValue(id).formIds.single().substringBefore('.') in cues.getValue(id).verbChoice)
        }
    }

    /** Most forms of these sentences are in other packs, but the ID of a form always names its tense. */
    private fun category(formId: String): VerbCategory {
        val code = formId.substringAfter('.').substringBeforeLast('.')
        return checkNotNull(VerbCategory.fromCode(code) ?: VerbCategory.fromCode("ind.$code")) { formId }
    }
}
