package io.github.maershal.spanigation.gapquiz

import io.github.maershal.spanigation.data.gapquiz.AssetGapQuizRepository
import io.github.maershal.spanigation.data.gapquiz.parseGapQuiz
import io.github.maershal.spanigation.data.library.contentHash
import io.github.maershal.spanigation.domain.exercises.APPROVED_EXERCISES
import io.github.maershal.spanigation.domain.gapquiz.GAP_ROUND_SIZE
import io.github.maershal.spanigation.domain.gapquiz.GUIDES_WITH_GAPS
import io.github.maershal.spanigation.domain.grammar.GrammarBlock
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.grammar.Guides
import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The quizzes in content/exercises/, read as the app reads them. Their Spanish is checked by spanish-checker, not here. */
class GapQuizContentTest {
    private val folder = File(checkNotNull(System.getProperty("spanigation.repository")), "content/exercises")
    private val quizzes = runBlocking { AssetGapQuizRepository { folder.resolve(it).inputStream() }.quizzes() }
    private val questions = quizzes.flatMap { it.questions }

    @Test
    fun everyQuizBelongsToAGuideWithoutAnother() {
        val files = checkNotNull(folder.list()).filter { it.startsWith("guide-quiz-") }.toSet()
        assertEquals(files, GUIDES_WITH_GAPS.map(AssetGapQuizRepository::fileName).toSet())
        for (quiz in quizzes) {
            assertEquals(AssetGapQuizRepository.fileName(quiz.guideId), "${quiz.id}.json")
            assertNull(quiz.guideId, Guides.all.single { it.id == quiz.guideId }.quiz)
            assertTrue(quiz.id, quiz.questions.size >= GAP_ROUND_SIZE)
            for (question in quiz.questions) assertTrue(question.id, question.id.startsWith("${quiz.guideId}."))
        }
    }

    @Test
    fun noSentenceIsRepeatedOrGivenAwayByAGuide() {
        assertEquals(questions.size, questions.map { it.id }.toSet().size)
        assertEquals(questions.size, questions.map { it.sentence }.toSet().size)
        val examples = Guides.all.flatMap { it.blocks }.filterIsInstance<GrammarBlock.ExampleList>().flatMap { it.items }.map { it.es }
        assertEquals(emptySet<String>(), questions.map { it.sentence }.toSet() intersect examples.toSet())
    }

    @Test
    fun textsHaveNoMarkupAndNoStraySpaces() {
        for (question in questions) {
            for (text in question.alsoRight + listOf(question.sentence, question.pl, question.whyPl.joinToString("") { it.text })) {
                assertTrue("${question.id}: $text", text == text.trim() && text.none { it in "<>*_{}[]\\`" } && "  " !in text)
            }
        }
    }

    /** A capital letter in only one option would give it away or rule it out. */
    @Test
    fun optionsLookAlike() {
        for (question in questions) {
            assertEquals(question.id, 1, (question.distractors + question.answer + question.alsoRight).map { it.first().isUpperCase() }.toSet().size)
        }
    }

    @Test
    fun onlyTheApprovedTextIsNotADraft() {
        val text = folder.resolve("guide-quiz-muy-czy-mucho.json").readText()
        val id = "guide-quiz-muy-czy-mucho"
        assertEquals(ContentTrust.EXAMPLE, parseGapQuiz(text, emptyMap()).trust)
        assertEquals(ContentTrust.APPROVED, parseGapQuiz(text, mapOf(id to contentHash(text))).trust)
        for (quiz in quizzes) {
            assertEquals(quiz.id, if (quiz.id in APPROVED_EXERCISES) ContentTrust.APPROVED else ContentTrust.EXAMPLE, quiz.trust)
        }
    }

    @Test
    fun brokenFilesAreRefused() {
        val text = folder.resolve("guide-quiz-muy-czy-mucho.json").readText()
        val changes = listOf(
            "\"schemaVersion\": 1" to "\"schemaVersion\": 2",
            "es ___ difícil" to "es difícil",
            "es ___ difícil" to "es ___ ___ difícil",
            "\"distractors\": [\"mucho\", \"mucha\"]" to "\"distractors\": []",
            "\"distractors\": [\"mucho\", \"mucha\"]" to "\"distractors\": [\"muy\"]",
            "\"alsoRight\": [\"muchísima\"]" to "\"alsoRight\": [\"Mucha\"]",
            "\"alsoRight\": [\"muchísima\"]" to "\"alsoRight\": [\"muchas\"]",
            "\"alsoRight\": [\"muchísima\"]" to "\"alsoRight\": [\"muchísima\", \"muchísima\"]",
            "\"alsoRight\": [\"muchísima\"]" to "\"alsoRight\": [\" muchísima\"]",
            "muy-czy-mucho.hambre" to "muy-czy-mucho.ejercicio",
            "\"whyPl\"" to "\"why\"",
        )
        for ((old, new) in changes) {
            assertTrue(old, old in text)
            assertThrows(new, IllegalArgumentException::class.java) { parseGapQuiz(text.replaceFirst(old, new)) }
        }
    }

    @Test
    fun filesAreReadAgainOnlyAfterAFailure() {
        var opened = 0
        val repository = AssetGapQuizRepository {
            opened++
            if (opened == 1) throw IOException() else folder.resolve(it).inputStream()
        }
        assertThrows(IOException::class.java) { runBlocking { repository.quizzes() } }
        repeat(2) { runBlocking { repository.quizzes() } }
        assertEquals(1 + GUIDES_WITH_GAPS.size, opened)
    }
}
