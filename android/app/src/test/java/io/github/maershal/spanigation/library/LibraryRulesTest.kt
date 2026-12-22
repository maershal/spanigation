package io.github.maershal.spanigation.library

import io.github.maershal.spanigation.data.library.StarterDeckLoader
import io.github.maershal.spanigation.data.library.contentHash
import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.valid
import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.content.searchKey
import io.github.maershal.spanigation.domain.library.APPROVED_STARTER_DECK
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.library.PackRelease
import io.github.maershal.spanigation.domain.library.starterDeckTrust
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryRulesTest {
    @Test
    fun approvalBelongsToOneReleaseAndIsNotInherited() {
        assertEquals(ContentTrust.APPROVED, starterDeckTrust(APPROVED_STARTER_DECK, isTrialBuild = false))
        assertEquals(ContentTrust.APPROVED, starterDeckTrust(APPROVED_STARTER_DECK, isTrialBuild = true))

        val sameId = release(Packs.starter.replaceFirst("\"pl\":\"mieć\"", "\"pl\":\"mieć, posiadać\""))
        assertEquals(APPROVED_STARTER_DECK.packId, sameId.packId)
        val sameText = APPROVED_STARTER_DECK.copy(packId = "talia-startowa-02")
        val noProof = APPROVED_STARTER_DECK.copy(contentHash = "")
        for (other in listOf(sameId, sameText, noProof)) {
            assertNull("$other", starterDeckTrust(other, isTrialBuild = false))
            assertEquals("$other", ContentTrust.EXAMPLE, starterDeckTrust(other, isTrialBuild = true))
        }
    }

    /**
     * When this fails, the deck is not the approved one any more. Do not copy the new hash: run spanish-checker on the
     * deck and ask the owner to approve that release first.
     */
    @Test
    fun bundledDeckIsTheApprovedReleaseWithAnyLineEndings() {
        val lf = Packs.starter.replace("\r\n", "\n")
        assertEquals(APPROVED_STARTER_DECK, release(lf))
        assertEquals(APPROVED_STARTER_DECK, release(lf.replace("\n", "\r\n")))
    }

    private fun release(text: String) = PackRelease(valid(text).id, contentHash(text))

    @Test
    fun searchIgnoresMarksButGradingDoesNot() {
        assertEquals("os levantais", searchKey("  OS   levantáis "))
        assertEquals(searchKey("ano"), searchKey("año"))
        assertEquals(searchKey("averigue"), searchKey("averigüe"))
        assertNotEquals(answerKey("ano"), answerKey("año"))
        assertNotEquals(answerKey("hablo"), answerKey("habló"))
    }

    @Test
    fun deckHashIgnoresLineEndingsOnly() {
        assertEquals(contentHash("a\nb"), contentHash("a\r\nb"))
        assertNotEquals(contentHash("a\nb"), contentHash("a b"))
        assertEquals(64, contentHash("").length)
    }

    @Test
    fun loaderLooksForTheIdOfTheBundledDeck() {
        assertEquals(StarterDeckLoader.PACK_ID, valid(Packs.starter).id)
    }
}
