package io.github.maershal.spanigation.domain.exercises

import io.github.maershal.spanigation.ally.AllyFile
import io.github.maershal.spanigation.data.domino.DominoFile
import io.github.maershal.spanigation.domain.domino.DominoToken
import io.github.maershal.spanigation.domain.exercises.ExerciseGuideLinks.ALLY_CUES_TO_GUIDES
import io.github.maershal.spanigation.domain.exercises.ExerciseGuideLinks.DOMINO_TEMPLATES_TO_GUIDES
import io.github.maershal.spanigation.domain.exercises.ExerciseGuideLinks.KNOWN_GUIDE_IDS
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The links against the real files. */
class ExerciseGuideLinksTest {
    private val cues = AllyFile.deck.cards.map { it.cueId }.toSet()
    private val templates = DominoFile.set.templates

    @Test
    fun everyCueAndSentenceIsInItsFile() {
        assertEquals(emptySet<String>(), ALLY_CUES_TO_GUIDES.keys - cues)
        assertEquals(setOf("jest-odczucie", "miec", "prosic", "ze-czas"), cues - ALLY_CUES_TO_GUIDES.keys)
        assertEquals(emptySet<String>(), DOMINO_TEMPLATES_TO_GUIDES.keys - templates.map { it.id }.toSet())
    }

    @Test
    fun everyGuideIsKnownAndNamedOnce() {
        assertEquals(16, KNOWN_GUIDE_IDS.size)
        for ((key, guides) in ALLY_CUES_TO_GUIDES + DOMINO_TEMPLATES_TO_GUIDES) {
            assertTrue(key, guides.isNotEmpty())
            assertEquals(key, guides.distinct(), guides)
            assertTrue(key, KNOWN_GUIDE_IDS.containsAll(guides))
        }
    }

    @Test
    fun everyGuideIsInTheApp() {
        val files = checkNotNull(File(checkNotNull(System.getProperty("spanigation.repository")), "content/grammar").list())
        assertEquals(emptySet<String>(), KNOWN_GUIDE_IDS - files.map { it.removeSuffix(".json") }.toSet())
    }

    @Test
    fun sentencesAboutPersonsAreExactlyThoseWithUsted() {
        val withUsted = templates.filter { template ->
            template.pairs.any { it.fromLabel in USTED || it.toLabel in USTED }
        }
        assertEquals(7, withUsted.size)
        assertEquals(withUsted.map { it.id }.toSet(), ExerciseGuideLinks.dominoTemplatesForGuide("zaimki-osobowe-i-ty"))
    }

    @Test
    fun sentencesAboutObjectsAreExactlyThoseWithTheirPronounAsATrap() {
        val trapped = templates.filter { template ->
            template.tokens.any { it is DominoToken.Fixed && it.choices.isNotEmpty() && it.text in OBJECT_PRONOUNS }
        }
        assertEquals(7, trapped.size)
        assertEquals(trapped.map { it.id }.toSet(), ExerciseGuideLinks.dominoTemplatesForGuide("zaimki-lo-la-le"))
    }

    @Test
    fun linksWorkInBothDirections() {
        for (cue in cues) {
            for (guide in KNOWN_GUIDE_IDS) {
                assertEquals(guide in ExerciseGuideLinks.guidesForAllyCue(cue), cue in ExerciseGuideLinks.allyCuesForGuide(guide))
            }
        }
        for (template in templates.map { it.id }) {
            for (guide in KNOWN_GUIDE_IDS) {
                val isLinked = guide in ExerciseGuideLinks.guidesForDominoTemplate(template)
                assertEquals(isLinked, template in ExerciseGuideLinks.dominoTemplatesForGuide(guide))
            }
        }
        assertEquals(setOf("jest-gdzie", "jest-przymiotnik"), ExerciseGuideLinks.allyCuesForGuide("ser-vs-estar"))
        assertEquals(emptySet<String>(), ExerciseGuideLinks.dominoTemplatesForGuide("ser-vs-estar"))
        assertEquals(setOf("jesli"), ExerciseGuideLinks.allyCuesForGuide("zdania-z-si"))
        assertEquals(emptySet<String>(), ExerciseGuideLinks.allyCuesForGuide("imperativo-zaimki"))
        assertEquals(emptyList<String>(), ExerciseGuideLinks.guidesForAllyCue("miec"))
        assertEquals(emptyList<String>(), ExerciseGuideLinks.guidesForDominoTemplate("acordarse-cumple"))
        assertEquals(listOf("zaimki-osobowe-i-ty"), KNOWN_GUIDE_IDS.filter(ExerciseGuideLinks::prefersUsted))
    }

    private companion object {
        val USTED = setOf("usted", "ustedes")
        val OBJECT_PRONOUNS = setOf("me", "te", "lo", "la", "le", "nos", "os", "los", "las", "les")
    }
}
