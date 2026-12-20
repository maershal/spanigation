package io.github.maershal.spanigation.library

import io.github.maershal.spanigation.data.library.StarterDeckLoader
import io.github.maershal.spanigation.data.library.contentHash
import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.valid
import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.content.searchKey
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.library.starterDeckTrust
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryRulesTest {
    @Test
    fun everydayBuildWaitsForLanguageApproval() {
        assertNull(starterDeckTrust(languageApproved = false, isTrialBuild = false))
        assertEquals(ContentTrust.EXAMPLE, starterDeckTrust(languageApproved = false, isTrialBuild = true))
        assertEquals(ContentTrust.APPROVED, starterDeckTrust(languageApproved = true, isTrialBuild = false))
    }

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
