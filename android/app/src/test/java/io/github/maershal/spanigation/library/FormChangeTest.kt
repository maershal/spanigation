package io.github.maershal.spanigation.library

import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.parsed
import io.github.maershal.spanigation.domain.content.BuildBlock
import io.github.maershal.spanigation.domain.content.BuildBlock.Add
import io.github.maershal.spanigation.domain.content.BuildBlock.Keep
import io.github.maershal.spanigation.domain.content.BuildBlock.Remove
import io.github.maershal.spanigation.domain.content.BuildBlock.Replace
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.BookPage
import io.github.maershal.spanigation.domain.library.BookRow
import io.github.maershal.spanigation.domain.library.ChangeKind
import io.github.maershal.spanigation.domain.library.FormChange
import io.github.maershal.spanigation.domain.library.OtherBuild
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormChangeTest {
    private data class Explained(val slot: FormSlot, val build: FormBuild) {
        val change = FormChange.of(slot, build)
    }

    /** All explanations of the 430 verbs. */
    private val library: List<Explained> by lazy {
        val packs = with(Packs) { verbTenses + moreVerbTenses + rankedVerbTenses + everydayVerbTenses + future + commands + moreEverydayVerbs + irregularForms }
        packs.map { parsed(it).content }.flatMap { pack ->
            val slots = pack.forms.associate { it.id to it.slot }
            pack.builds.map { Explained(slots.getValue(it.formId), it) }
        }
    }

    private fun kinds(vararg answers: String): Map<String, Set<ChangeKind>> =
        answers.associateWith { answer -> library.filter { it.build.answer == answer }.map { it.change.kind }.toSet() }

    private fun assertKind(kind: ChangeKind, vararg answers: String) =
        assertEquals(answers.associateWith { setOf(kind) }, kinds(*answers))

    private fun change(category: VerbCategory, person: Person, answer: String, vararg blocks: BuildBlock) =
        FormChange.of(FormSlot("x", category, person), FormBuild("x", answer, "x", blocks.toList()))

    @Test
    fun everyKindIsRecognised() {
        assertKind(
            ChangeKind.REGULAR,
            "hablé", "conseguisteis", "he hablado", "me he ido", "hablad", "levantaos", "levántate", "levantémonos",
            "dúchate", "fíjate", "preocúpate", "vestíos", "dormíos", "reuníos", "comeré", "me levantaré",
        )
        assertKind(ChangeKind.ACCENT, "confío", "leíste", "vio", "oiré", "he traído", "reúnete", "reúnanse")
        assertKind(ChangeKind.SPELLING, "busqué", "cojo", "leyó", "empecé", "acérquese")
        assertKind(ChangeKind.STEM, "puedo", "tengo", "conozco", "consiguió", "huele", "hago", "caigo", "construyo", "duerme", "empiece")
        assertKind(ChangeKind.IRREGULAR, "tuve", "haré", "anduve", "traje", "he hecho", "di", "haz", "ten", "quepo")
    }

    /** Levels of the path are divided by these codes. */
    @Test
    fun changesOfTheStemAreNamed() {
        val expected = mapOf(
            "pienso" to setOf("e->ie"), "puedo" to setOf("o->ue"), "pidió" to setOf("e->i"), "tengo" to setOf("+g"),
            "conozco" to setOf("c->zc"), "consigo" to setOf("e->i"), "durmió" to setOf("o->u"), "huele" to setOf("o->hue"),
            // Neither an ending, a spelling nor a whole new form changes the stem.
            "hablo" to emptySet(), "busqué" to emptySet(), "tuve" to emptySet(), "confío" to emptySet(),
        )
        val found = expected.mapValues { (answer, _) -> library.filter { it.build.answer == answer }.map { it.change.stemTags }.distinct() }
        assertEquals(expected.mapValues { listOf(it.value) }, found)
        assertTrue(library.all { it.change.stemTags.isEmpty() || it.change.kind >= ChangeKind.STEM })
    }

    /** The rules were written with the blocks, so both have to say the same. */
    @Test
    fun kindAgreesWithTheRuleOfEveryForm() {
        assertTrue(library.size > 13_000)
        val saysRegular = Regex("(?<![Nn]ie)regularna")
        val wrong = library.filter { (slot, build) ->
            val kind = FormChange.of(slot, build).kind
            (saysRegular in build.rulePl && kind != ChangeKind.REGULAR) ||
                (build.rulePl.contains("nieregularn", ignoreCase = true) && kind < ChangeKind.STEM)
        }
        assertEquals(emptyList<String>(), wrong.map { "${it.build.answer}: ${it.change.kind}, ${it.build.rulePl}" })
    }

    @Test
    fun partsStillLeadFromTheInfinitiveToTheAnswer() {
        for ((_, build, parts) in library.map { Triple(it.slot, it.build, it.change.parts) }) {
            assertEquals(build.input, parts.joinToString("") { it.input })
            assertEquals(build.answer, parts.joinToString("") { it.output })
        }
    }

    @Test
    fun replacementsAreCutDownToTheLettersThatDiffer() {
        fun parts(answer: String) = library.first { it.build.answer == answer }.change
        with(parts("tuve")) {
            assertEquals(listOf(Keep("t"), Replace("en", "uv"), Remove("er"), Add("e")), parts)
            assertEquals("The ending belongs to the stem", setOf(1), changed)
        }
        with(parts("traje")) {
            assertEquals(listOf(Keep("tra"), Add("j"), Remove("er"), Add("e")), parts)
            assertEquals(setOf(1), changed)
        }
        assertEquals(listOf(Keep("ten"), Replace("er", "dr"), Add("é")), parts("tendré").parts)
        assertEquals("Not an added i", Replace("e", "ie"), parts("empieza").parts[1])
        assertEquals("One change of spelling", Replace("g", "gu"), parts("llegué").parts[1])
        assertEquals("Only the added letter", setOf(1), parts("tengo").changed)
        assertEquals("An ending of its own", listOf(Add("i")), parts("di").run { changed.map { parts[it] } })
        assertEquals(emptySet<Int>(), parts("hablé").changed)
    }

    @Test
    fun tensesWithoutPacksAreKnownToo() {
        val past = VerbCategory.SUBJUNCTIVE_IMPERFECT
        val pudiese = change(past, Person.FIRST_SINGULAR, "pudiese", Replace("pod", "pud"), Remove("er"), Add("iese"))
        assertEquals(ChangeKind.IRREGULAR, pudiese.kind)
        assertEquals(listOf(Keep("p"), Replace("od", "ud"), Remove("er"), Add("iese")), pudiese.parts)
        for (ending in listOf("ara", "ase")) {
            assertEquals(ChangeKind.REGULAR, change(past, Person.FIRST_SINGULAR, "habl$ending", Keep("habl"), Remove("ar"), Add(ending)).kind)
        }
        val regular = listOf(
            change(VerbCategory.PROHIBITION, Person.SECOND_SINGULAR, "no hables", Add("no "), Keep("habl"), Remove("ar"), Add("es")),
            change(VerbCategory.CONDITIONAL, Person.FIRST_SINGULAR, "hablaría", Keep("hablar"), Add("ía")),
            change(VerbCategory.GERUND, Person.NONE, "hablando", Keep("habl"), Remove("ar"), Add("ando")),
            change(VerbCategory.GOING_TO, Person.FIRST_SINGULAR, "voy a hablar", Add("voy a "), Keep("hablar")),
            change(VerbCategory.PLUPERFECT, Person.FIRST_SINGULAR, "había hablado", Add("había "), Keep("habl"), Remove("ar"), Add("ado")),
        )
        assertEquals(List(regular.size) { ChangeKind.REGULAR }, regular.map { it.kind })
    }

    /** Letters that *ser* and *soy* share by chance say nothing about the form. */
    @Test
    fun anotherWordStaysWhole() {
        val present = VerbCategory.PRESENT
        val past = VerbCategory.PRETERITE
        val command = VerbCategory.COMMAND
        val whole = listOf(
            change(present, Person.FIRST_SINGULAR, "soy", Replace("ser", "soy")),
            change(present, Person.SECOND_PLURAL, "sois", Replace("ser", "sois")),
            change(past, Person.THIRD_SINGULAR, "fue", Replace("ir", "fue")),
            change(present, Person.FIRST_SINGULAR, "sé", Replace("saber", "sé")),
            change(present, Person.FIRST_SINGULAR, "me voy", Add("me "), Replace("ir", "voy"), Remove("se")),
            change(command, Person.THIRD_SINGULAR, "váyase", Replace("ir", "váya"), Remove("se"), Add("se")),
        )
        for (change in whole) {
            val replaced = change.parts.indexOfFirst { it is Replace }
            assertEquals(change.toString(), ChangeKind.IRREGULAR, change.kind)
            assertEquals(change.toString(), setOf(replaced), change.changed)
        }
        assertEquals(listOf(Replace("ser", "soy")), whole.first().parts)
    }

    @Test
    fun explanationsWrittenByHandAreAllReadCorrectly() {
        val byHand = parsed(Packs.irregularForms).content
        assertEquals(88, byHand.builds.size)
        assertKind(ChangeKind.REGULAR, "estamos", "estáis", "habéis", "demos", "den")
        assertKind(ChangeKind.ACCENT, "estás", "está", "están", "dé")
        assertKind(ChangeKind.IRREGULAR, "soy", "voy", "me voy", "fui", "era", "iba", "he", "ha", "estoy", "doy", "váyase", "vámonos")
    }

    @Test
    fun estarKeepsItsStem() {
        fun estar(person: Person, ending: String) =
            change(VerbCategory.PRESENT, person, "est$ending", Keep("est"), Remove("ar"), Add(ending))
        val expected = mapOf(
            Person.FIRST_SINGULAR to ("oy" to ChangeKind.IRREGULAR),
            Person.SECOND_SINGULAR to ("ás" to ChangeKind.ACCENT),
            Person.THIRD_SINGULAR to ("á" to ChangeKind.ACCENT),
            Person.FIRST_PLURAL to ("amos" to ChangeKind.REGULAR),
            Person.SECOND_PLURAL to ("áis" to ChangeKind.REGULAR),
            Person.THIRD_PLURAL to ("án" to ChangeKind.ACCENT),
        )
        assertEquals(expected.mapValues { it.value.second }, expected.mapValues { (person, form) -> estar(person, form.first).kind })
    }

    @Test
    fun similarFormsAreBuiltInTheSameWay() {
        val others = library.map { OtherBuild(it.slot, it.build) }
        fun similar(verbId: String, category: VerbCategory, answer: String): List<String> {
            val pack = (Packs.verbTenses + Packs.moreVerbTenses + Packs.rankedVerbTenses).map { parsed(it).content }
            val verb = pack.flatMap { it.verbs }.first { it.id == verbId }
            val page = BookPage.of(
                verb, category, pack.flatMap { it.forms }.filter { it.slot.verbId == verbId && it.slot.category == category },
                emptyList(), pack.flatMap { it.builds }.filter { it.formId.startsWith("$verbId.") }, null, others,
            )
            return page.rows.filterIsInstance<BookRow.Form>().flatMap { it.answers }.single { it.answer == answer }.similar
        }
        assertEquals(
            setOf(
                "mantengo", "obtengo", "contengo", "detengo", "sostengo", "propongo", "supongo", "dispongo", "impongo",
                "me pongo", "valgo", "salgo", "vengo",
            ),
            similar("tener", VerbCategory.PRESENT, "tengo").toSet(),
        )
        assertEquals(
            setOf("mantuve", "obtuve", "contuve", "detuve", "sostuve"),
            similar("tener", VerbCategory.PRETERITE, "tuve").toSet(),
        )
        assertEquals("Nothing to compare", emptyList<String>(), similar("hablar", VerbCategory.PRETERITE, "hablé"))
    }
}
