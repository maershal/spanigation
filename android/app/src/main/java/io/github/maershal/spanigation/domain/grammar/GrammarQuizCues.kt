package io.github.maershal.spanigation.domain.grammar

/**
 * What a sentence shows until it is answered, because choosing is the point of its quiz. The order never depends on the
 * right answer.
 */
data class QuizCue(
    /** Infinitives shown together instead of the right one. */
    val verbChoice: List<String> = emptyList(),
    /** Stands in place of the tense, e.g. *Indefinido / Imperfecto*. */
    val tenseChoice: String? = null,
    /** The guide whose quiz it is. It explains the choice without saying which one is right. */
    val guideId: String? = null,
)

/**
 * Guides whose sentences ask for a tense or a mood. Kept here and not in the guides, because any change of their files
 * would need a new approval of the owner.
 */
private val TENSE_CHOICES = mapOf(
    "indefinido-vs-imperfecto" to "Indefinido / Imperfecto",
    "subjuntivo" to "Indicativo / Subjuntivo",
)

/** Cues by the ID of the sentence, whichever way its quiz was started. Sentences without any are left out. */
fun quizCues(guides: List<GrammarGuide>): Map<String, QuizCue> = buildMap {
    for (guide in guides) {
        val quiz = guide.quiz ?: continue
        val cue = QuizCue(quiz.verbChoice, TENSE_CHOICES[guide.id])
        if (cue != QuizCue()) quiz.exerciseIds.forEach { put(it, cue.copy(guideId = guide.id)) }
    }
}
