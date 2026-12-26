package io.github.maershal.spanigation.domain.exercises

/**
 * The round "W zdaniu": the learner works out the tense from the sentence and its meaning. Its pack has only sentences
 * that decide the tense, so the tense is hidden in every quiz, without a permission of the user.
 */
object InSentence {
    /** The topic of its sentences in the pack. */
    const val TOPIC = "W zdaniu"

    private const val PACK = "w-zdaniu-01."

    fun hidesTense(exerciseId: String): Boolean = exerciseId.startsWith(PACK)
}
