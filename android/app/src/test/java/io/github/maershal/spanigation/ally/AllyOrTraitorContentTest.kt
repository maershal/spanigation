package io.github.maershal.spanigation.ally

import io.github.maershal.spanigation.data.ally.AssetAllyRepository
import io.github.maershal.spanigation.data.exercises.exerciseTrust
import io.github.maershal.spanigation.data.library.contentHash
import io.github.maershal.spanigation.domain.ally.AllyDeck
import io.github.maershal.spanigation.domain.ally.AllyVerdict
import io.github.maershal.spanigation.domain.exercises.APPROVED_EXERCISES
import io.github.maershal.spanigation.domain.library.ContentTrust
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The cards in content/exercises/, read as the app reads them. Their Spanish is checked by spanish-checker, not here. */
class AllyOrTraitorContentTest {
    private val deck = AllyFile.deck
    private val cards = deck.cards

    @Test
    fun fortyCardsShareAboutTwentyHints() {
        assertEquals(AllyFile.file.nameWithoutExtension, deck.id)
        assertEquals(40, cards.size)
        assertEquals(40, cards.map { it.id }.toSet().size)
        assertEquals("No sentence twice", 40, cards.map { it.answerEs }.toSet().size)
        assertTrue(cards.map { it.cueId }.toSet().size in 18..20)
        for ((cue, same) in cards.groupBy { it.cueId }) assertEquals(cue, 1, same.map { it.cuePl }.toSet().size)
    }

    @Test
    fun highlightsAreWholeWords() {
        for (card in cards) {
            val highlight = card.answerEs.substring(card.highlightStart, card.highlightEnd)
            assertEquals(card.id, highlight.trim(), highlight)
            assertTrue(card.id, highlight.first().isLetter() && highlight.last().isLetter())
            assertTrue(card.id, card.answerEs.getOrNull(card.highlightStart - 1)?.isLetter() != true)
            assertTrue(card.id, card.answerEs.getOrNull(card.highlightEnd)?.isLetter() != true)
        }
    }

    @Test
    fun textsHaveNoMarkupAndNoStraySpaces() {
        for (card in cards) {
            val texts = listOf(card.cuePl, card.promptPl, card.whyPl).map { spans -> spans.joinToString("") { it.text } } + card.answerEs
            for (text in texts) {
                assertTrue("${card.id}: $text", text == text.trim() && text.none { it in "<>*_{}[]\\`" } && "  " !in text)
            }
        }
    }

    /** Otherwise the first card with a hint would give away the next one. */
    @Test
    fun secondCardWithAHintCannotBeGuessedFromTheFirst() {
        val groups = cards.groupBy { it.cueId }.values
        assertTrue(groups.any { it.size != 2 })
        for (verdict in AllyVerdict.entries) assertTrue(groups.any { same -> same.size == 2 && same.all { it.verdict == verdict } })
        assertTrue(groups.any { same -> same.map { it.verdict }.toSet().size == 2 })
    }

    /** *No vino nadie* follows the Polish double negation and is right, so such a card must not call it a traitor. */
    @Test
    fun doubleNegationIsNoTraitor() {
        val nobody = cards.filter { card -> card.promptPl.joinToString("") { it.text }.contains("Nikt nie przyszedł", ignoreCase = true) }
        assertTrue(nobody.none { it.verdict == AllyVerdict.TRAITOR })
    }

    @Test
    fun onlyTheApprovedTextIsNotADraft() {
        val text = AllyFile.file.readText()
        assertEquals(ContentTrust.EXAMPLE, exerciseTrust(deck.id, text, emptyMap()))
        assertEquals(ContentTrust.APPROVED, exerciseTrust(deck.id, text, mapOf(deck.id to contentHash(text))))
        assertEquals(ContentTrust.EXAMPLE, exerciseTrust(deck.id, text, mapOf(deck.id to contentHash("$text\n"))))
        assertEquals(if (deck.id in APPROVED_EXERCISES) ContentTrust.APPROVED else ContentTrust.EXAMPLE, deck.trust)
    }
}

object AllyFile {
    val file = File(checkNotNull(System.getProperty("spanigation.repository")), "content/exercises/ally-or-traitor.json")

    /** Lazy, because the file is read on another thread, which would wait for this object to be ready. */
    val deck: AllyDeck by lazy { runBlocking { AssetAllyRepository { file.inputStream() }.deck() } }
}
