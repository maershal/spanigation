package io.github.maershal.spanigation.library

import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.valid
import io.github.maershal.spanigation.data.library.contentHash
import io.github.maershal.spanigation.domain.content.ContentPack
import io.github.maershal.spanigation.domain.library.APPROVED_LIBRARY
import io.github.maershal.spanigation.domain.library.PackJoiner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BundledLibraryTest {
    /** When this fails, a bundled pack is not the approved one any more. Do not copy the new hash: ask the owner first. */
    @Test
    fun bundledPacksAreTheApprovedReleases() {
        for (release in APPROVED_LIBRARY) {
            assertEquals(release.packId, release.contentHash, contentHash(Packs.bundled(release.packId)))
        }
        assertEquals(52, APPROVED_LIBRARY.map { it.packId }.distinct().size)
    }

    @Test
    fun joinedPacksGiveEveryRecordOnceAndEveryKnownPlace() {
        val joiner = PackJoiner()
        val starter = valid(Packs.starter)
        joiner.add(starter)
        val additions = APPROVED_LIBRARY.map { joiner.add(valid(Packs.bundled(it.packId), joiner.known)) }

        val all = listOf(starter) + additions.map { it.content }
        fun <T> total(records: (ContentPack) -> List<T>) = all.flatMap(records).also {
            assertEquals("Nothing twice", it.size, it.distinct().size)
        }.size
        assertEquals(
            listOf(550, 44725, 48874, 16, 495, 692, 6507),
            listOf(
                total { it.verbs }, total { it.forms }, total { it.builds }, total { it.notes }, total { it.exercises },
                total { it.notApplicable }, total { it.examples },
            ),
        )
        val placedLater = additions.flatMap { it.ranks.keys }.toSet()
        assertEquals("The deck gives its verbs without places", starter.verbs.map { it.id }.toSet(), placedLater)
        val everyVerb = valid(Packs.future).verbs + valid(Packs.moreEverydayVerbs).verbs + valid(Packs.bundled("czasowniki-431-550")).verbs
        assertEquals(everyVerb.associate { it.id to it.rank }, joiner.known.verbs.mapValues { it.value.rank })
    }

    @Test
    fun anotherVersionOfARecordIsAMistake() {
        val joiner = PackJoiner()
        joiner.add(valid(Packs.starter))
        val other = valid(Packs.starter.replaceFirst("\"pl\":\"mieć\"", "\"pl\":\"mieć, posiadać\""))
        assertThrows(IllegalStateException::class.java) { joiner.add(other) }
        assertTrue(joiner.add(valid(Packs.starter)).run { content.verbs.isEmpty() && content.forms.isEmpty() && ranks.isEmpty() })
    }
}
