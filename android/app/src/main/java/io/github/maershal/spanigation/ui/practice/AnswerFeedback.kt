package io.github.maershal.spanigation.ui.practice

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.looksTheSame
import io.github.maershal.spanigation.domain.learning.AnswerCheck
import io.github.maershal.spanigation.domain.learning.AnswerDifference
import io.github.maershal.spanigation.domain.learning.AnswerGrader
import io.github.maershal.spanigation.domain.learning.Attempt
import io.github.maershal.spanigation.domain.learning.Grade
import io.github.maershal.spanigation.domain.learning.Mistake
import io.github.maershal.spanigation.domain.learning.SessionQuestion
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.settings.AnswerMethod

private val ACCENT_ONLY = AnswerCheck.Graded(Grade.Miss(Mistake.ACCENT))

/**
 * What to say about a checked answer to [question], which asked for the form [target].
 * Built from what is stored, so it looks the same after a restart. The grade itself is never recomputed.
 */
internal suspend fun LibraryRepository.feedback(question: SessionQuestion, attempt: Attempt, target: FormSlot): Feedback {
    val typed = question.draft.text.trim()
    // Nothing that was heard is kept, and only a right answer gets here.
    if (question.answerMethod == AnswerMethod.SPOKEN) return Feedback.Right(attempt.helped, typedVariant = null)
    val grade = attempt.grade as? Grade.Miss ?: return Feedback.Right(
        helped = attempt.helped,
        typedVariant = typed.takeIf { !looksTheSame(it, question.answers.first()) },
        // The option may have changed since, but a hit that a strict comparison refuses can only come from it.
        spelling = if (AnswerGrader.check(typed, question.answers, emptyList()) == ACCENT_ONLY) {
            question.withProperAccent(typed)
        } else {
            null
        },
    )
    val isTyped = question.answerMethod == AnswerMethod.TYPED
    return when (grade.mistake) {
        Mistake.DONT_KNOW -> Feedback.DontKnow
        Mistake.ACCENT -> Feedback.Accent(
            typed = typed,
            expected = question.withProperAccent(typed),
        )
        Mistake.OTHER_FORM -> {
            val others = verbEntry(target.verbId)?.forms.orEmpty().filter { it.id != target.formId }
            val check = AnswerGrader.check(typed, question.answers, others) as? AnswerCheck.Graded
            Feedback.OtherForm(typed, check?.matchedForms.orEmpty().map { it.slot })
        }
        Mistake.OTHER -> Feedback.Wrong(
            typed = typed,
            // Comparing letters explains a misspelled word, not a wrong choice.
            difference = if (isTyped) question.answers.firstNotNullOfOrNull { AnswerDifference.between(typed, it) } else null,
        )
    }
}

/** The answer from which [typed] differs only by an accent. */
private fun SessionQuestion.withProperAccent(typed: String): String =
    answers.find { AnswerGrader.check(typed, listOf(it), emptyList()) == ACCENT_ONLY } ?: answers.first()
