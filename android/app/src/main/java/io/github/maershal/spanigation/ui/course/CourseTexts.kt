package io.github.maershal.spanigation.ui.course

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.mixedParts
import io.github.maershal.spanigation.domain.course.CourseStep
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.spanish

/** E.g. *Perfecto: regularne (-ado, -ido)*, or *Kamień 1: Presente w zdaniach*, whose number is a part of the title. */
internal fun titleOf(step: CourseStep): AnnotatedString = buildAnnotatedString {
    for (part in mixedParts(step.titlePl)) if (part.isSpanish) append(spanish(part.text)) else append(part.text)
}

/** E.g. *Poziom 8 · Presente: oboczność o → ue*. */
@Composable
internal fun fullTitleOf(step: CourseStep): AnnotatedString {
    val title = titleOf(step)
    if (step is CourseStep.Milestone) return title
    val number = shortTitleOf(step)
    return buildAnnotatedString {
        append(number)
        append(" · ")
        append(title)
    }
}

/** E.g. *Poziom 8* or *Kamień 1*. */
@Composable
internal fun shortTitleOf(step: CourseStep): String = when (step) {
    is CourseStep.Level -> stringResource(R.string.course_level, step.number)
    is CourseStep.Milestone -> stringResource(R.string.course_milestone, step.number)
}

/** What a milestone asks for. */
@Composable
internal fun captionOf(milestone: CourseStep.Milestone): String =
    stringResource(if (milestone.itemKind == ItemKind.EXERCISE) R.string.course_in_sentences else R.string.course_mixed_forms)

/** E.g. *5 pytań*. */
@Composable
internal fun questionsText(count: Int): String =
    stringResource(polishPlural(count, R.string.course_questions_one, R.string.course_questions_few, R.string.course_questions_many), count)
