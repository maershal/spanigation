package io.github.maershal.spanigation.data.domino

import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.parsed
import io.github.maershal.spanigation.data.exercises.exerciseTrust
import io.github.maershal.spanigation.data.library.contentHash
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.domino.DominoSet
import io.github.maershal.spanigation.domain.domino.DominoToken
import io.github.maershal.spanigation.domain.domino.buildDominoTask
import io.github.maershal.spanigation.domain.domino.reflexivePronoun
import io.github.maershal.spanigation.domain.exercises.APPROVED_EXERCISES
import io.github.maershal.spanigation.domain.library.APPROVED_LIBRARY
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.library.VerbEntry
import java.io.File
import java.io.IOException
import java.util.Random
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sentences in content/exercises/, read as the app reads them. Their Spanish is checked by spanish-checker, not here. */
class DominoContentTest {
    private val set = DominoFile.set
    private val templates = set.templates

    @Test
    fun twentyFiveSentencesHaveFiveChangesEach() {
        assertEquals(DominoFile.file.nameWithoutExtension, set.id)
        assertEquals(25, templates.size)
        assertEquals(25, templates.map { it.id }.toSet().size)
        for (template in templates) assertEquals(template.id, 5, template.pairs.size)
    }

    @Test
    fun everyVerbAndPersonIsInTheApprovedLibrary() {
        for (template in templates) {
            for (token in template.tokens.filterIsInstance<DominoToken.Verb>()) {
                assertTrue("${template.id}: ${token.category}", token.category in TENSES)
                val entry = checkNotNull(verbs[token.verbId]) { "${template.id}: ${token.verbId}" }
                for (person in template.pairs.flatMap { listOf(it.from, it.to) }.distinct()) {
                    val form = entry.forms.find { it.slot.category == token.category && it.slot.person == person }
                    assertNotNull("${template.id}: ${token.verbId} $person", form)
                    val pronoun = "${reflexivePronoun(person)} "
                    assertTrue("${template.id}: ${form?.answers}", checkNotNull(form).answers.all { it.startsWith(pronoun) == token.stripsReflexive })
                }
            }
        }
    }

    @Test
    fun everyPairChangesSomethingAndIsPlayable() {
        for (template in templates) {
            for (pair in template.pairs) {
                val task = checkNotNull(buildDominoTask(template, pair, verbs, Random(1))) { "${template.id} ${pair.fromLabel}" }
                assertTrue(task.id, task.tiles.any { answerKey(it.from) != answerKey(it.to) })
                assertTrue(task.id, pair.fromLabel in pair.from.pronouns && pair.toLabel in pair.to.pronouns)
                assertTrue(task.id, task.targetEs.last() in ".?" && "  " !in task.targetEs)
                assertEquals(task.id, '¿' in task.targetEs, '?' in task.targetEs)
            }
        }
    }

    /** They must not belong to the subject of any pair, or they would not be traps. */
    @Test
    fun atLeastFiveSentencesHaveATrap() {
        val trapped = templates.filter { template -> template.tokens.any { it is DominoToken.Fixed && it.choices.isNotEmpty() } }
        assertTrue(trapped.size >= 5)
        for (template in trapped) {
            val traps = template.tokens.filterIsInstance<DominoToken.Fixed>().filter { it.choices.isNotEmpty() }.map { it.text }
            val subjects = template.pairs.flatMap { listOf(it.from, it.to) }.map(::reflexivePronoun).toSet()
            assertTrue(template.id, traps.none { it in subjects })
        }
    }

    @Test
    fun knownSentencesComeOutRight() {
        fun sentence(id: String, from: String, to: String): String {
            val template = templates.single { it.id == id }
            val pair = template.pairs.single { it.fromLabel == from && it.toLabel == to }
            return checkNotNull(buildDominoTask(template, pair, verbs, Random(1))).targetEs
        }
        assertEquals("Os despedís de vuestros amigos y volvéis a vuestro hotel.", sentence("despedirse-amigos", "yo", "vosotros"))
        assertEquals("¿Me dice su nombre?", sentence("decir-nombre", "tú", "usted"))
        assertEquals("Se ha duchado y ha desayunado con su familia.", sentence("ducharse-desayunar", "tú", "ella"))
    }

    @Test
    fun onlyTheApprovedTextIsNotADraft() {
        val text = DominoFile.file.readText()
        assertEquals(ContentTrust.EXAMPLE, exerciseTrust(set.id, text, emptyMap()))
        assertEquals(ContentTrust.APPROVED, exerciseTrust(set.id, text, mapOf(set.id to contentHash(text))))
        assertEquals(ContentTrust.EXAMPLE, exerciseTrust(set.id, text, mapOf(set.id to contentHash("$text\n"))))
        assertEquals(if (set.id in APPROVED_EXERCISES) ContentTrust.APPROVED else ContentTrust.EXAMPLE, set.trust)
    }

    @Test
    fun brokenFilesAreRefused() {
        val text = DominoFile.file.readText()
        val changes = listOf(
            "\"schemaVersion\": 1" to "\"schemaVersion\": 2",
            "\"type\": \"reflexive\"" to "\"type\": \"pronoun\"",
            "\"category\": \"ind.pres\"" to "\"category\": \"ind.now\"",
            "\"gender\": \"M\"" to "\"gender\": \"N\"",
            "\"from\": \"1sg\"" to "\"from\": \"4sg\"",
            "\"fromLabel\": \"yo\"" to "\"fromLabel\": \"tú\"",
            "\"id\": \"decir-nombre\"" to "\"id\": \"despedirse-amigos\"",
            "\"whyPl\"" to "\"why\"",
        )
        for ((old, new) in changes) {
            assertTrue(old, old in text)
            assertThrows(new, IllegalArgumentException::class.java) { parseDominoSet(text.replaceFirst(old, new)) }
        }
    }

    @Test
    fun fileIsReadOnceAndAgainOnlyAfterAFailure() {
        var opened = 0
        val repository = AssetDominoRepository {
            opened++
            if (opened == 1) throw IOException() else DominoFile.file.inputStream()
        }
        assertThrows(IOException::class.java) { runBlocking { repository.sentences() } }
        val read = runBlocking { repository.sentences() }
        assertSame(read, runBlocking { repository.sentences() })
        assertEquals(2, opened)
    }

    private companion object {
        val TENSES = setOf(
            VerbCategory.PRESENT, VerbCategory.PRETERITE, VerbCategory.IMPERFECT, VerbCategory.PERFECT, VerbCategory.FUTURE,
        )

        /** What the library of a new installation gives for a verb. */
        val verbs: Map<String, VerbEntry> by lazy {
            val packs = (listOf(Packs.starter) + APPROVED_LIBRARY.map { Packs.bundled(it.packId) }).map { parsed(it).content }
            val forms = packs.flatMap { it.forms }.distinctBy { it.id }.groupBy { it.slot.verbId }
            packs.flatMap { it.verbs }.distinctBy { it.id }.associate { it.id to VerbEntry(it, forms[it.id].orEmpty(), emptyList()) }
        }
    }
}

object DominoFile {
    val file = File(checkNotNull(System.getProperty("spanigation.repository")), "content/exercises/domino.json")

    /** Lazy, because the file is read on another thread, which would wait for this object to be ready. */
    val set: DominoSet by lazy { runBlocking { AssetDominoRepository { file.inputStream() }.sentences() } }
}
