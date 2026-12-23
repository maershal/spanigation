package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.learning.AnswerCheck
import io.github.maershal.spanigation.domain.learning.AnswerGrader
import io.github.maershal.spanigation.domain.learning.Grade
import io.github.maershal.spanigation.domain.learning.Mistake
import io.github.maershal.spanigation.domain.settings.AccentPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

/** Explicit data: most of these forms are not in the starter deck. */
class AnswerGraderTest {
    private val hablar = listOf(
        form("hablar.pres.1sg", "hablo"),
        form("hablar.pres.3sg", "habla"),
        form("hablar.pret.3sg", "habló"),
        form("hablar.subj.impf.1sg", "hablara", "hablase"),
    )

    private data class Case(
        val typed: String,
        val accepted: List<String>,
        val expected: Grade,
        val others: List<VerbForm> = emptyList(),
    )

    @Test
    fun typedAnswersAreClassified() {
        val accent = Grade.Miss(Mistake.ACCENT)
        val other = Grade.Miss(Mistake.OTHER)
        val otherForm = Grade.Miss(Mistake.OTHER_FORM)
        val cases = listOf(
            Case("tenéis", listOf("tenéis"), Grade.Hit),
            Case("teneis", listOf("tenéis"), accent),
            Case("consiguio", listOf("consiguió"), accent),
            Case("conseguió", listOf("consiguió"), other),
            // An accent in the wrong place or one too many is an accent mistake as well.
            Case("ténéis", listOf("tenéis"), accent),
            Case("fuí", listOf("fui"), accent),

            // Normalization: case, spaces and decomposed Unicode.
            Case(" HABÉIS   vuelto ", listOf("habéis vuelto"), Grade.Hit),
            Case("tene\u0301is", listOf("tenéis"), Grade.Hit),
            Case("habéis\u00A0vuelto", listOf("habéis vuelto"), Grade.Hit),
            Case("habeis vuelto", listOf("habéis vuelto"), accent),

            // Words, pronouns and punctuation are never dropped.
            Case("os levantáis", listOf("os levantáis"), Grade.Hit),
            Case("os levantais", listOf("os levantáis"), accent),
            Case("levantáis", listOf("os levantáis"), other),
            Case("vosotros tenéis", listOf("tenéis"), other),
            Case("tenéis.", listOf("tenéis"), other),

            // Only the acute accent counts as an accent.
            Case("ano", listOf("año"), other),
            Case("año", listOf("ano"), other),
            Case("averigue", listOf("averigüe"), other),
            Case("averigüé", listOf("averigüe"), accent),

            // Every accepted variant comes before any diagnosis.
            Case("hablara", listOf("hablara", "hablase"), Grade.Hit, hablar),
            Case("hablase", listOf("hablara", "hablase"), Grade.Hit, hablar),
            Case("hablo", listOf("habló", "hablo"), Grade.Hit, hablar),
            Case("hablasé", listOf("hablara", "hablase"), accent, hablar),

            // Another known form comes before an accent mistake; without that knowledge it is an accent.
            Case("hablo", listOf("habló"), otherForm, hablar),
            Case("HABLÓ", listOf("hablo"), otherForm, hablar),
            Case("hablo", listOf("habló"), accent),
            Case("hablase", listOf("habla"), otherForm, hablar),
        )
        for (case in cases) {
            val check = AnswerGrader.check(case.typed, case.accepted, case.others)
            assertEquals(case.toString(), case.expected, (check as AnswerCheck.Graded).grade)
        }
    }

    /** Only a missing or misplaced accent is treated differently. Everything else is as strict as before. */
    @Test
    fun accentPolicyDecidesOnlyAboutAccents() {
        val comer = listOf(form("comer.pres.1sg", "como"), form("comer.pret.1sg", "comí"), form("comer.pret.3sg", "comió"))
        fun check(typed: String, accepted: String, others: List<VerbForm>, policy: AccentPolicy) =
            AnswerGrader.check(typed, listOf(accepted), others, policy)

        assertEquals(AnswerCheck.Graded(Grade.Miss(Mistake.ACCENT)), check("comi", "comí", comer, AccentPolicy.STRICT))
        assertEquals(AnswerCheck.AccentRetry, check("comi", "comí", comer, AccentPolicy.RETRY_ONCE))
        assertEquals(AnswerCheck.Graded(Grade.Hit), check("comi", "comí", comer, AccentPolicy.LENIENT))
        assertEquals("Strict unless asked otherwise", AnswerGrader.check("comi", listOf("comí"), comer), check("comi", "comí", comer, AccentPolicy.STRICT))

        for (policy in AccentPolicy.entries) {
            fun mistake(typed: String, accepted: String, others: List<VerbForm> = emptyList()) =
                ((check(typed, accepted, others, policy) as AnswerCheck.Graded).grade as Grade.Miss).mistake
            assertEquals("$policy", Mistake.OTHER_FORM, mistake("hablo", "habló", hablar))
            assertEquals("$policy", Mistake.OTHER_FORM, mistake("habló", "hablo", hablar))
            assertEquals("$policy", Mistake.OTHER, mistake("ano", "año"))
            assertEquals("$policy", Mistake.OTHER, mistake("averigue", "averigüe"))
            assertEquals("$policy", Mistake.OTHER, mistake("comio", "comí", listOf(form("comer.pret.1sg", "comí"))))
            assertEquals("$policy", AnswerCheck.Graded(Grade.Hit), check("comí", "comí", comer, policy))
            assertEquals("$policy", AnswerCheck.Blank, check(" ", "comí", comer, policy))
        }
    }

    @Test
    fun blankTextIsNotGraded() {
        for (text in listOf("", "   ", "\n\t", "\u00A0")) {
            assertEquals(AnswerCheck.Blank, AnswerGrader.check(text, listOf("fui"), emptyList()))
        }
    }

    @Test
    fun everyMatchingFormIsReportedForContrast() {
        val ir = listOf(form("ir.pret.1sg", "fui"), form("ir.pret.3sg", "fue"), form("ir.subj.impf.1sg", "fuera"), form("ir.subj.impf.3sg", "fuera"))
        val check = AnswerGrader.check("fuera", listOf("iba"), ir) as AnswerCheck.Graded
        assertEquals(listOf("ir.subj.impf.1sg", "ir.subj.impf.3sg"), check.matchedForms.map { it.id })
        assertEquals(emptyList<VerbForm>(), (AnswerGrader.check("xyz", listOf("iba"), ir) as AnswerCheck.Graded).matchedForms)
    }

    private fun form(id: String, vararg answers: String) =
        VerbForm(id, checkNotNull(FormSlot.parse(id)), answers.toList())
}
