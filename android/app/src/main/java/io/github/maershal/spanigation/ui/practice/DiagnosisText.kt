package io.github.maershal.spanigation.ui.practice

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.learning.AccentReason
import io.github.maershal.spanigation.domain.learning.AccentRule
import io.github.maershal.spanigation.domain.learning.AnswerDiagnosis
import io.github.maershal.spanigation.ui.slotLabel

/** One or two short sentences about the cause of a mistake. */
@Composable
internal fun diagnosisText(diagnosis: AnswerDiagnosis): AnnotatedString = when (diagnosis) {
    is AnswerDiagnosis.AccentDistinguishesForm -> joined(
        " ", spanishInPolish(R.string.diagnosis_accent_forms, diagnosis.typed), accentText(diagnosis.accent),
    )
    is AnswerDiagnosis.OtherFormKind -> AnnotatedString(
        stringResource(
            when {
                diagnosis.sameTense -> R.string.diagnosis_other_person
                diagnosis.samePerson -> R.string.diagnosis_other_tense
                else -> R.string.diagnosis_other_both
            },
        ),
    )
    is AnswerDiagnosis.OtherVerb -> {
        val verbs = diagnosis.matches.map { (slot, verb) ->
            joined(
                " ",
                spanishInPolish(R.string.diagnosis_other_verb, verb.lemma, slotLabel(slot)),
                AnnotatedString(stringResource(R.string.diagnosis_verb_meaning, verb.pl)),
            )
        }
        val contrast = if (diagnosis.contrastsSerAndEstar) spanishInPolish(R.string.diagnosis_ser_estar, "ser", "estar") else null
        joined("\n", *listOfNotNull(*verbs.toTypedArray(), contrast).toTypedArray())
    }
    is AnswerDiagnosis.WhyAccent -> accentText(diagnosis.accent)
    is AnswerDiagnosis.MissingReflexive -> spanishInPolish(R.string.diagnosis_missing_pronoun, diagnosis.pronoun)
    is AnswerDiagnosis.WrongReflexive -> spanishInPolish(R.string.diagnosis_wrong_pronoun, diagnosis.found, diagnosis.expected)
    is AnswerDiagnosis.ExtraReflexive -> spanishInPolish(R.string.diagnosis_extra_pronoun, diagnosis.found)
    is AnswerDiagnosis.MissingStemChange -> spanishInPolish(R.string.diagnosis_stem_change, diagnosis.from, diagnosis.to)
    is AnswerDiagnosis.MissingStemAddition -> spanishInPolish(R.string.diagnosis_stem_addition, diagnosis.added)
    is AnswerDiagnosis.MissingSpellingChange -> spanishInPolish(R.string.diagnosis_spelling, diagnosis.from, diagnosis.to)
    is AnswerDiagnosis.WrongEndingGroup -> spanishInPolish(
        R.string.diagnosis_ending_group, "-${diagnosis.otherGroup}", diagnosis.lemma, "-${diagnosis.ownGroup}",
    )
    AnswerDiagnosis.MissingEnye -> spanishInPolish(R.string.diagnosis_letter, "n", "ñ")
    AnswerDiagnosis.MissingUmlaut -> spanishInPolish(R.string.diagnosis_letter, "u", "ü")
    is AnswerDiagnosis.WrongAuxiliary -> spanishInPolish(R.string.diagnosis_auxiliary, diagnosis.typed, diagnosis.expected)
    is AnswerDiagnosis.WrongParticiple -> spanishInPolish(R.string.diagnosis_participle, diagnosis.auxiliary)
}

@Composable
private fun accentText(accent: AccentReason): AnnotatedString {
    val rule = spanishInPolish(
        when (accent.rule) {
            AccentRule.DIACRITIC_MONO -> R.string.accent_rule_diacritic
            AccentRule.HIATUS -> R.string.accent_rule_hiatus
            AccentRule.AGUDA -> R.string.accent_rule_aguda
            AccentRule.LLANA -> R.string.accent_rule_llana
            AccentRule.ESDRUJULA -> R.string.accent_rule_esdrujula
            AccentRule.NO_ACCENT_NEEDED -> R.string.accent_rule_none
            AccentRule.NO_ACCENT_MONO -> R.string.accent_rule_none_mono
        },
        accent.word,
    )
    return if (accent.wrongPlace) joined(" ", AnnotatedString(stringResource(R.string.accent_wrong_place)), rule) else rule
}

private fun joined(separator: String, vararg texts: AnnotatedString): AnnotatedString = buildAnnotatedString {
    texts.forEachIndexed { index, text ->
        if (index > 0) append(separator)
        append(text)
    }
}
