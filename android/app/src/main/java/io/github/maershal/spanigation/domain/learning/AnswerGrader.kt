package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.settings.AccentPolicy
import java.text.Normalizer

/** Whether the answer was right. Help and the way of answering are separate facts, see [Attempt]. */
sealed interface Grade {
    data object Hit : Grade

    data class Miss(val mistake: Mistake) : Grade
}

enum class Mistake {
    /** A different text, or 👎 in self-assessment, where the mistake is not known. */
    OTHER,
    ACCENT,
    OTHER_FORM,
    DONT_KNOW,
}

sealed interface AnswerCheck {
    /** Nothing was typed. This is neither a mistake nor "I don't know". */
    data object Blank : AnswerCheck

    /** Only an accent is wrong and it may still be corrected, so there is no grade yet. */
    data object AccentRetry : AnswerCheck

    /** [matchedForms] are forms of the same verb that were typed instead, for showing the contrast. */
    data class Graded(val grade: Grade, val matchedForms: List<VerbForm> = emptyList()) : AnswerCheck
}

/** Compares whole answers. Pronouns, punctuation and words are never added or dropped. */
object AnswerGrader {
    /**
     * Stored with every attempt. Raise it when the same text could get a different grade.
     * Since version 2 a hit may lack an accent, if [AccentPolicy.LENIENT] was chosen.
     */
    const val VERSION = 2

    /** [otherForms] are the known forms of the same verb except the one asked for. [accents] decides only the last step. */
    fun check(
        typed: String,
        accepted: List<String>,
        otherForms: List<VerbForm>,
        accents: AccentPolicy = AccentPolicy.STRICT,
    ): AnswerCheck {
        val key = answerKey(typed)
        if (key.isEmpty()) return AnswerCheck.Blank
        if (accepted.any { answerKey(it) == key }) return AnswerCheck.Graded(Grade.Hit)

        val matched = otherForms.filter { form -> form.answers.any { answerKey(it) == key } }
        if (matched.isNotEmpty()) return AnswerCheck.Graded(Grade.Miss(Mistake.OTHER_FORM), matched)

        val bare = withoutAcute(key)
        val onlyAccentDiffers = accepted.any { withoutAcute(answerKey(it)) == bare }
        if (!onlyAccentDiffers) return AnswerCheck.Graded(Grade.Miss(Mistake.OTHER))
        return when (accents) {
            AccentPolicy.STRICT -> AnswerCheck.Graded(Grade.Miss(Mistake.ACCENT))
            AccentPolicy.RETRY_ONCE -> AnswerCheck.AccentRetry
            AccentPolicy.LENIENT -> AnswerCheck.Graded(Grade.Hit)
        }
    }

    /** Drops the acute accent over vowels only: `ñ` and `ü` are different letters, not accents. */
    internal fun withoutAcute(key: String): String {
        val result = StringBuilder(key.length)
        var base = ' '
        for (char in Normalizer.normalize(key, Normalizer.Form.NFD)) {
            val isMark = Character.getType(char) == Character.NON_SPACING_MARK.toInt()
            if (!isMark) base = char
            if (char != ACUTE || base !in VOWELS) result.append(char)
        }
        return Normalizer.normalize(result, Normalizer.Form.NFC)
    }

    private const val ACUTE = '\u0301'
    private const val VOWELS = "aeiou"
}
