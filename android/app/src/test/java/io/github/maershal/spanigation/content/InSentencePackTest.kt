package io.github.maershal.spanigation.content

import io.github.maershal.spanigation.domain.content.Exercise
import io.github.maershal.spanigation.domain.exercises.InSentence
import io.github.maershal.spanigation.domain.library.APPROVED_LIBRARY
import io.github.maershal.spanigation.domain.library.PackJoiner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Questions made from the approved example sentences. */
class InSentencePackTest {
    private val joiner = PackJoiner().apply {
        add(valid(Packs.starter))
        for (release in APPROVED_LIBRARY) if (release.packId != PACK) add(valid(Packs.bundled(release.packId), known))
    }
    private val exercises = valid(Packs.bundled(PACK), joiner.known).exercises

    @Test
    fun everyQuestionHidesItsTenseAndBelongsToTheRound() {
        assertTrue(exercises.isNotEmpty())
        for (exercise in exercises) {
            assertEquals(exercise.id, InSentence.TOPIC, exercise.topic)
            assertTrue(exercise.id, InSentence.hidesTense(exercise.id))
            assertEquals(exercise.id, 1, exercise.formIds.size)
        }
        assertFalse(InSentence.hidesTense("zdania-01.01"))
    }

    /** The sentence was approved as an example, so nothing but the gap may differ. */
    @Test
    fun everySentenceIsAnApprovedExample() {
        val examples = APPROVED_LIBRARY.filter { it.packId.startsWith("przyklady-") }
            .flatMap { valid(Packs.bundled(it.packId), joiner.known).examples }.associateBy { it.formId }
        for (exercise in exercises) {
            val example = examples.getValue(exercise.formIds.single())
            val (before, after) = exercise.sentenceEs.split(Exercise.GAP, limit = 2)
            assertEquals(exercise.id, example.pl, exercise.pl)
            assertTrue(exercise.id, example.es.startsWith(before) && example.es.endsWith(after))
            assertEquals(exercise.id, example.answer.lowercase(), example.es.removePrefix(before).removeSuffix(after).lowercase())
        }
    }

    private companion object {
        const val PACK = "w-zdaniu-01"
    }
}
