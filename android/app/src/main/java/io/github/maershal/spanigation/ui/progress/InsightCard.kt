package io.github.maershal.spanigation.ui.progress

import androidx.annotation.StringRes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.AccentChange
import io.github.maershal.spanigation.domain.learning.TenseLeap
import io.github.maershal.spanigation.domain.learning.WeeklyInsight
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.spanish

/** What the last 7 days gave, in one to three lines. The [insight] must not be empty. */
@Composable
internal fun InsightCard(insight: WeeklyInsight) {
    InfoCard(title = stringResource(R.string.insight_title)) {
        when {
            insight.newForMonth > 0 -> {
                val all = insight.forMonth.takeIf { it > insight.newForMonth }?.let { stringResource(R.string.insight_all, it) }
                Text(reachedText(insight.newForMonth) + AnnotatedString(all.orEmpty()))
            }
            insight.forMonth > 0 -> Text(formsText(insight.forMonth, R.string.insight_month_one, R.string.insight_month_few))
        }
        insight.leap?.let { Text(leapText(it)) }
        insight.accents?.let { Text(accentsText(it)) }
        if (insight.hasChange) {
            Secondary(stringResource(R.string.insight_note))
        } else {
            if (insight.forWeek > 0) Text(formsText(insight.forWeek, R.string.insight_week_one, R.string.insight_week_few))
            if (insight.activeDays > 0) Text(stringResource(R.string.insight_days, insight.activeDays))
        }
    }
}

/** The best news of the [insight] in one sentence, or null when there is none. */
@Composable
internal fun highlightOf(insight: WeeklyInsight): AnnotatedString? = when {
    insight.newForMonth > 0 -> reachedText(insight.newForMonth)
    insight.leap != null -> leapText(insight.leap)
    insight.accents?.isBetter == true -> accentsText(insight.accents)
    else -> null
}

@Composable
private fun reachedText(forms: Int) =
    formsText(forms, R.string.insight_reached_one, R.string.insight_reached_few, R.string.insight_reached_many)

@Composable
private fun formsText(count: Int, @StringRes one: Int, @StringRes few: Int, @StringRes many: Int = one): AnnotatedString {
    val forms = polishPlural(count, R.string.insight_forms_one, R.string.insight_forms_few, R.string.insight_forms_many)
    return bold(AnnotatedString(stringResource(forms, count)), stringResource(polishPlural(count, one, few, many)))
}

@Composable
private fun leapText(leap: TenseLeap): AnnotatedString {
    // The full name of this one tense would take a line of its own.
    val name = if (leap.tense == VerbCategory.PRETERITE) "Indefinido" else leap.tense.nameEs
    return bold(spanish(name), stringResource(R.string.insight_leap, checkNotNull(leap.now.percent), leap.points))
}

@Composable
private fun accentsText(accents: AccentChange): AnnotatedString {
    val change = if (accents.isBetter) R.string.insight_accents_down else R.string.insight_accents_up
    return bold(AnnotatedString(stringResource(R.string.insight_accents)), stringResource(change, accents.now, accents.before))
}

private fun bold(start: AnnotatedString, rest: String): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(start) }
    append(rest)
}
