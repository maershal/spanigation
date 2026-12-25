package io.github.maershal.spanigation.ui.practice

import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.content.looksTheSame
import io.github.maershal.spanigation.domain.learning.AnswerCheck
import io.github.maershal.spanigation.domain.learning.AnswerDiagnosis
import io.github.maershal.spanigation.domain.learning.AnswerDifference
import io.github.maershal.spanigation.domain.learning.AnswerGrader
import io.github.maershal.spanigation.domain.learning.Attempt
import io.github.maershal.spanigation.domain.learning.Grade
import io.github.maershal.spanigation.domain.learning.Mistake
import io.github.maershal.spanigation.domain.learning.SessionQuestion
import io.github.maershal.spanigation.domain.learning.VerticalDiff
import io.github.maershal.spanigation.domain.library.FormTitle
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.explains
import io.github.maershal.spanigation.domain.settings.AnswerMethod

private val ACCENT_ONLY = AnswerCheck.Graded(Grade.Miss(Mistake.ACCENT))

/**
 * What to say about a checked answer to [question], which asked for the form [title].
 * Built from what is stored, so it looks the same after a restart. The grade itself is never recomputed.
 * The cause of a mistake is worked out here as well, and like the typed text it goes nowhere else.
 */
internal suspend fun LibraryRepository.feedback(question: SessionQuestion, attempt: Attempt, title: FormTitle): Feedback {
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
            diagnosis = if (isTyped) {
                AnswerDiagnosis.diagnose(grade.mistake, typed, question.withProperAccent(typed), title)
            } else {
                null
            },
        )
        Mistake.OTHER_FORM -> {
            val others = verbEntry(title.verb.id)?.forms.orEmpty().filter { it.id != title.slot.formId }
            val check = AnswerGrader.check(typed, question.answers, others) as? AnswerCheck.Graded
            val matches = check?.matchedForms.orEmpty().map { it.slot }
            val (expected) = VerticalDiff.closest(typed, question.answers)
            Feedback.OtherForm(
                typed = typed,
                matches = matches,
                expected = expected.takeIf { isTyped },
                diagnosis = AnswerDiagnosis.diagnose(grade.mistake, typed, expected, title, matches),
            )
        }
        // Comparing letters explains a misspelled word, not a wrong choice.
        Mistake.OTHER -> if (!isTyped) Feedback.Wrong(typed, difference = null) else {
            val (expected) = VerticalDiff.closest(typed, question.answers)
            Feedback.Wrong(
                typed = typed,
                difference = question.answers.firstNotNullOfOrNull { AnswerDifference.between(typed, it) },
                expected = expected,
                diagnosis = AnswerDiagnosis.diagnose(
                    mistake = grade.mistake,
                    typed = typed,
                    expected = expected,
                    target = title,
                    otherVerbs = formsByAnswerKey(answerKey(typed), title.verb.id),
                    build = builds(title.slot.formId).find { it.explains(expected, title.verb) },
                ),
            )
        }
    }
}

/** The answer from which [typed] differs only by an accent. */
private fun SessionQuestion.withProperAccent(typed: String): String =
    answers.find { AnswerGrader.check(typed, listOf(it), emptyList()) == ACCENT_ONLY } ?: answers.first()
