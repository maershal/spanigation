package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.valid
import io.github.maershal.spanigation.domain.content.ContentPack
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.learning.AccentReason
import io.github.maershal.spanigation.domain.learning.AccentRule
import io.github.maershal.spanigation.domain.learning.AnswerCheck
import io.github.maershal.spanigation.domain.learning.AnswerDiagnosis
import io.github.maershal.spanigation.domain.learning.AnswerGrader
import io.github.maershal.spanigation.domain.learning.DiffSpan
import io.github.maershal.spanigation.domain.learning.Grade
import io.github.maershal.spanigation.domain.learning.Mistake
import io.github.maershal.spanigation.domain.learning.VerticalDiff
import io.github.maershal.spanigation.domain.library.APPROVED_LIBRARY
import io.github.maershal.spanigation.domain.library.FormTitle
import io.github.maershal.spanigation.domain.library.PackJoiner
import io.github.maershal.spanigation.domain.library.explains
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnswerDiagnosisTest {
    // Letters

    @Test
    fun lettersAreComparedOneAboveTheOther() {
        val other = VerticalDiff.between("estabas", "eras")!!
        assertEquals("e[stab]as", marked(other.typed))
        assertEquals("e[r]as", marked(other.expected))
        val accent = VerticalDiff.between("consiguio", "consiguió")!!
        assertEquals(listOf(DiffSpan("consigui", false), DiffSpan("ó", true)), accent.expected)
        assertEquals(listOf(DiffSpan("consigui", false), DiffSpan("o", true)), accent.typed)
        val stem = VerticalDiff.between("ConseGuió", "consiguió")!!
        assertEquals("Case is kept and is no change", "Cons[e]Guió", marked(stem.typed))
        assertEquals("cons[i]guió", marked(stem.expected))
    }

    @Test
    fun equalOrEmptyTextsHaveNoDifference() {
        for (typed in listOf("hablo", " hablo ", "HABLO", "", " ")) assertNull(typed, VerticalDiff.between(typed, "hablo"))
        assertNull(VerticalDiff.between("habéis   vuelto", "habéis vuelto"))
        assertNull(VerticalDiff.between("hablo", ""))
        assertEquals("No torn character", "habl[😀]", marked(VerticalDiff.between("habl😀", "hablo")!!.typed))
    }

    @Test
    fun nearestAnswerIsCompared() {
        val answers = listOf("freído", "frito")
        assertEquals("frito", VerticalDiff.closest("frita", answers).first)
        assertEquals("freído", VerticalDiff.closest("freido", answers).first)
        assertEquals("The first of equals", "freído", VerticalDiff.closest("xyz", listOf("freído", "fríeto")).first)
        assertEquals("frito" to null, VerticalDiff.closest("frito", answers))
    }

    private fun marked(spans: List<DiffSpan>) = spans.joinToString("") { if (it.isChanged) "[${it.text}]" else it.text }

    // Accents

    @Test
    fun accentRulesFollowSpelling() {
        val expected = mapOf(
            AccentRule.DIACRITIC_MONO to "dé sé",
            AccentRule.HIATUS to "comía había actúo prohíbe reúne vestíos oís leí",
            AccentRule.AGUDA to "hablaré habláis consiguió habéis averiguáis actuáis construí está",
            AccentRule.LLANA to "cárcel fácil",
            AccentRule.ESDRUJULA to "hablábamos levántate cuídate",
            AccentRule.NO_ACCENT_NEEDED to "hablo comen estoy traen",
            AccentRule.NO_ACCENT_MONO to "vio dio fue rio guie soy",
        )
        for ((rule, words) in expected) for (word in words.split(' ')) assertEquals(word, rule, AccentRule.of(word))
    }

    /** Every accented word of the approved library, so that no rule claims anything false about it. */
    @Test
    fun everyAccentOfTheLibraryHasItsRule() {
        val rules = forms.values.flatMap { it.answers }.flatMap { answerKey(it).split(' ') }.filter(AccentRule::hasMark)
            .groupBy(AccentRule::of)
        assertEquals(
            mapOf(AccentRule.DIACRITIC_MONO to 6, AccentRule.HIATUS to 8106, AccentRule.AGUDA to 8682, AccentRule.ESDRUJULA to 1994),
            rules.mapValues { it.value.size }.toSortedMap(),
        )
        assertEquals(setOf("dé", "sé"), rules.getValue(AccentRule.DIACRITIC_MONO).toSet())
        assertTrue(rules.getValue(AccentRule.HIATUS).all { word -> word.any { it in "íú" } })
        assertTrue(rules.getValue(AccentRule.AGUDA).all { it.last() in "aeiouáéíóúns" })
    }

    // Causes, in the order in which they are looked for

    @Test
    fun otherFormOfTheVerbIsCompared() {
        assertEquals(
            AnswerDiagnosis.AccentDistinguishesForm("hablo", AccentReason("habló", AccentRule.AGUDA, wrongPlace = false)),
            diagnose("hablo", "hablar.pret.3sg"),
        )
        assertEquals(
            AnswerDiagnosis.AccentDistinguishesForm("habló", AccentReason("hablo", AccentRule.NO_ACCENT_NEEDED, wrongPlace = false)),
            diagnose("habló", "hablar.pres.1sg"),
        )
        assertEquals(AnswerDiagnosis.OtherFormKind(sameTense = true, samePerson = false), diagnose("hablas", "hablar.pres.1sg"))
        assertEquals(AnswerDiagnosis.OtherFormKind(sameTense = false, samePerson = true), diagnose("hablaba", "hablar.pres.1sg", "hablar.impf.1sg"))
        assertEquals(AnswerDiagnosis.OtherFormKind(sameTense = false, samePerson = false), diagnose("hablaron", "hablar.pres.1sg"))
        assertNull("Two forms are spelled alike", diagnose("hablaba", "hablar.pres.1sg"))
        assertEquals(
            "A form of this verb, not a wrong haber",
            AnswerDiagnosis.OtherFormKind(sameTense = true, samePerson = false), diagnose("hemos vuelto", "volver.perf.2pl"),
        )
    }

    @Test
    fun formOfAnotherVerbIsNamed() {
        val estar = diagnose("estabas", "ser.impf.2sg") as AnswerDiagnosis.OtherVerb
        assertEquals(listOf("estar.impf.2sg"), estar.matches.map { it.slot.formId })
        assertTrue(estar.contrastsSerAndEstar)
        val hablar = diagnose("hablabas", "ser.impf.2sg") as AnswerDiagnosis.OtherVerb
        assertEquals("hablar", hablar.matches.first().verb.lemma)
        assertEquals(false, hablar.contrastsSerAndEstar)
    }

    @Test
    fun wrongAccentIsExplained() {
        fun why(typed: String, formId: String) = (diagnose(typed, formId) as AnswerDiagnosis.WhyAccent).accent
        assertEquals(AccentReason("consiguió", AccentRule.AGUDA, wrongPlace = false), why("consiguio", "conseguir.pret.3sg"))
        assertEquals(AccentReason("consiguió", AccentRule.AGUDA, wrongPlace = true), why("consíguio", "conseguir.pret.3sg"))
        assertEquals(AccentReason("comía", AccentRule.HIATUS, wrongPlace = false), why("comia", "comer.impf.1sg"))
        assertEquals(AccentReason("habéis", AccentRule.AGUDA, wrongPlace = false), why("habeis vuelto", "volver.perf.2pl"))
        assertEquals(AccentReason("vio", AccentRule.NO_ACCENT_MONO, wrongPlace = false), why("vió", "ver.pret.3sg"))
    }

    @Test
    fun reflexivePronounIsChecked() {
        assertEquals(AnswerDiagnosis.MissingReflexive("me"), diagnose("levanto", "levantarse.pres.1sg", others = false))
        assertEquals(AnswerDiagnosis.WrongReflexive("se", "me"), diagnose("se levanto", "levantarse.pres.1sg"))
        assertEquals(AnswerDiagnosis.MissingReflexive("te"), diagnose("levanta", "levantarse.imp.aff.2sg", others = false))
        assertEquals(AnswerDiagnosis.MissingReflexive("os"), diagnose("levantad", "levantarse.imp.aff.2pl", others = false))
        assertEquals(AnswerDiagnosis.MissingReflexive("nos"), diagnose("levantemos", "levantarse.imp.aff.1pl", others = false))
        assertEquals(AnswerDiagnosis.WrongReflexive("nos", "os"), diagnose("levantanos", "levantarse.imp.aff.2pl"))
        assertEquals(AnswerDiagnosis.MissingReflexive("te"), diagnose("no levantes", "levantarse.imp.neg.2sg", others = false))
        assertEquals(AnswerDiagnosis.WrongReflexive("se", "te"), diagnose("no se levantes", "levantarse.imp.neg.2sg"))
        assertEquals(AnswerDiagnosis.ExtraReflexive("me"), diagnose("me hablo", "hablar.pres.1sg"))
    }

    @Test
    fun missingChangeOfTheStemIsNamedOnlyWithAnExplanation() {
        assertEquals(AnswerDiagnosis.MissingStemChange("o", "ue"), diagnose("podo", "poder.pres.1sg"))
        assertEquals(AnswerDiagnosis.MissingStemChange("e", "i"), diagnose("conseguió", "conseguir.pret.3sg"))
        assertEquals(AnswerDiagnosis.MissingStemAddition("g"), diagnose("teno", "tener.pres.1sg"))
        assertNull(diagnose("podo", "poder.pres.1sg", build = false))
        for ((formId, typed) in listOf("ser.subj.pres.1sg" to "sera", "dar.subj.pres.1sg" to "daa")) {
            assertNull(formId, buildOf(formId))
            assertNull(formId, diagnose(typed, formId, others = false))
        }
    }

    @Test
    fun missingChangeOfSpellingIsNamed() {
        assertEquals(AnswerDiagnosis.MissingSpellingChange("c", "qu"), diagnose("buscé", "buscar.pret.1sg"))
        assertEquals(AnswerDiagnosis.MissingSpellingChange("i", "y"), diagnose("oió", "oír.pret.3sg"))
        assertEquals(AnswerDiagnosis.MissingSpellingChange("i", "y"), diagnose("leieron", "leer.pret.3pl"))
    }

    @Test
    fun endingOfAnotherGroupIsNamed() {
        assertEquals(AnswerDiagnosis.WrongEndingGroup("ar", "comer", "er"), diagnose("comaste", "comer.pret.2sg"))
        assertEquals(AnswerDiagnosis.WrongEndingGroup("er", "vivir", "ir"), diagnose("vivemos", "vivir.pres.1pl"))
        assertEquals(AnswerDiagnosis.WrongEndingGroup("er", "levantarse", "ar"), diagnose("levantete", "levantarse.imp.aff.2sg"))
    }

    @Test
    fun missingLetterIsNamed() {
        assertEquals(AnswerDiagnosis.MissingEnye, diagnose("acompano", "acompañar.pres.1sg"))
        assertNull("One too many is another mistake", diagnose("hañlo", "hablar.pres.1sg"))
        // No verb of the library has it yet.
        val slot = FormSlot("averiguar", VerbCategory.PRETERITE, Person.FIRST_SINGULAR)
        val title = FormTitle(slot, Verb("averiguar", "averiguar", "sprawdzić"))
        assertEquals(AnswerDiagnosis.MissingUmlaut, AnswerDiagnosis.diagnose(Mistake.OTHER, "averigué", "averigüé", title))
    }

    @Test
    fun partsOfACompoundTenseAreToldApart() {
        assertEquals(AnswerDiagnosis.WrongParticiple("habéis"), diagnose("habéis volvido", "volver.perf.2pl"))
        assertEquals(AnswerDiagnosis.WrongAuxiliary("estáis", "habéis"), diagnose("estáis vuelto", "volver.perf.2pl"))
        assertEquals(AnswerDiagnosis.WrongAuxiliary("estoy", "he"), diagnose("me estoy levantado", "levantarse.perf.1sg"))
        assertNull(diagnose("vuelto", "volver.perf.2pl", others = false))
    }

    @Test
    fun nothingIsGuessed() {
        assertNull(diagnose("xyz", "hablar.pres.1sg"))
        val title = titleOf("hablar.pres.1sg")
        assertNull(AnswerDiagnosis.diagnose(Mistake.DONT_KNOW, "", "hablo", title))
    }

    /** Every form of the library with its explanation: strange texts neither break anything nor get a made up cause. */
    @Test
    fun strangeTextHasNoCauseInAnyForm() {
        for (form in forms.values) for (typed in listOf("xyz", "x y z", "no", "-")) {
            val expected = VerticalDiff.closest(typed, form.answers).first
            assertNull(form.id, AnswerDiagnosis.diagnose(Mistake.OTHER, typed, expected, titleOf(form.id), build = buildOf(form.id)))
        }
    }

    /**
     * Graded as in the app. [only] picks one of several matching forms, [others] = false takes the other verbs away,
     * and [build] = false the explanation.
     */
    private fun diagnose(
        typed: String,
        lemmaFormId: String,
        only: String? = null,
        others: Boolean = true,
        build: Boolean = true,
    ): AnswerDiagnosis? {
        val form = checkNotNull(forms[lemmaFormId] ?: forms[lemmaFormId.replaceBefore('.', verbId(lemmaFormId.substringBefore('.')))]) { lemmaFormId }
        val title = titleOf(form.id)
        val check = AnswerGrader.check(typed, form.answers, forms.values.filter { it.slot.verbId == title.verb.id && it.id != form.id })
        val grade = (check as AnswerCheck.Graded).grade as Grade.Miss
        val key = answerKey(typed)
        return AnswerDiagnosis.diagnose(
            mistake = grade.mistake,
            typed = typed,
            expected = VerticalDiff.closest(typed, form.answers).first,
            target = title,
            matches = check.matchedForms.filter { only == null || it.id == only }.map { it.slot },
            otherVerbs = if (others) {
                byKey[key].orEmpty().filter { it.slot.verbId != title.verb.id }.map { titleOf(it.id) }.sortedBy { it.verb.rank ?: Int.MAX_VALUE }
            } else {
                emptyList()
            },
            build = if (build) buildOf(form.id) else null,
        )
    }

    private fun buildOf(formId: String) = builds[formId]?.find { it.explains(forms.getValue(formId).answers.first(), titleOf(formId).verb) }

    private fun titleOf(formId: String): FormTitle = forms.getValue(formId).slot.let { FormTitle(it, checkNotNull(verbs[it.verbId])) }

    private fun verbId(lemma: String) = verbs.values.first { it.lemma == lemma || it.id == lemma }.id

    /** The whole approved library, read once. */
    private companion object {
        val packs: List<ContentPack> by lazy {
            val joiner = PackJoiner()
            val starter = valid(Packs.starter).also { joiner.add(it) }
            listOf(starter) + APPROVED_LIBRARY.map { joiner.add(valid(Packs.bundled(it.packId), joiner.known)).content }
        }
        val verbs by lazy { packs.flatMap { it.verbs }.associateBy { it.id } }
        val forms by lazy { packs.flatMap { it.forms }.associateBy { it.id } }
        val builds by lazy { packs.flatMap { it.builds }.groupBy { it.formId } }
        val byKey by lazy { forms.values.flatMap { form -> form.answers.map { answerKey(it) to form } }.groupBy({ it.first }, { it.second }) }
    }
}
