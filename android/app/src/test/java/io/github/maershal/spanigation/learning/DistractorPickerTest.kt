package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.parsed
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.learning.DistractorPicker
import io.github.maershal.spanigation.domain.library.VerbLikeness
import io.github.maershal.spanigation.domain.library.infinitiveEnding
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DistractorPickerTest {
    /** The forms that come with the app, of every tense. */
    private val forms: Map<String, VerbForm> by lazy {
        val packs = Packs.verbTenses + Packs.everydayVerbTenses + Packs.commands
        packs.flatMap { parsed(it).content.forms }.associateBy { it.id }
    }

    private fun ofVerb(verbId: String) = forms.values.filter { it.slot.verbId == verbId }

    private fun options(
        target: VerbForm,
        sameVerb: List<VerbForm>,
        otherVerbs: List<VerbForm> = emptyList(),
        seed: Long = 7,
    ) = DistractorPicker.options(target.slot, target.answers, sameVerb, otherVerbs, Random(seed))

    private fun form(verb: String, category: VerbCategory, person: Person, vararg answers: String) =
        VerbForm("$verb.${category.idCode}.${person.code}", FormSlot(verb, category, person), answers.toList())

    @Test
    fun sameSeedGivesTheSameOptionsInTheSameOrder() {
        val target = forms.getValue("ir.pret.1sg")
        val expected = options(target, ofVerb("ir"))
        assertEquals(4, expected?.size)
        repeat(20) { round ->
            assertEquals("Whatever the order of the library", expected, options(target, ofVerb("ir").shuffled(Random(round.toLong()))))
        }
        val others = (0L until 50).map { options(target, ofVerb("ir"), seed = it) }.distinct()
        assertTrue("Other seeds give other options", others.size > 10)
        val places = (0L until 200).map { checkNotNull(options(target, ofVerb("ir"), seed = it)).indexOf("fui") }.toSet()
        assertEquals("The right one may stand anywhere", setOf(0, 1, 2, 3), places)
    }

    @Test
    fun everyFormHasOneRightOptionAndNoDuplicates() {
        val byVerb = forms.values.groupBy { it.slot.verbId }
        for (target in forms.values) {
            val options = options(target, byVerb.getValue(target.slot.verbId)) ?: continue
            val keys = options.map(::answerKey)
            assertEquals("${target.id}: $options", keys.size, keys.toSet().size)
            val right = target.answers.map(::answerKey)
            assertEquals("${target.id}: $options", listOf(right.first()), keys.filter { it in right })
        }
    }

    @Test
    fun noVariantOfTheRightAnswerIsAWrongOption() {
        val cases = mapOf(
            "imprimir.perf.1sg" to setOf("he impreso", "he imprimido"),
            "ir.imp.aff.1pl" to setOf("vamos", "vayamos"),
        )
        for ((id, right) in cases) {
            val target = forms.getValue(id)
            assertEquals(right, target.answers.toSet())
            // As if another form or another verb were spelled the same.
            val traps = right.mapIndexed { index, text -> form("trampa$index", target.slot.category, target.slot.person, text.uppercase()) }
            for (seed in 0L until 200) {
                val options = checkNotNull(options(target, ofVerb(target.slot.verbId) + traps, traps, seed))
                assertEquals(4, options.size)
                assertEquals("$id: $options", listOf(target.answers.first()), options.filter { answerKey(it) in right })
            }
        }
    }

    @Test
    fun personsComeBeforeTensesAndTensesBeforeOtherVerbs() {
        val target = form("hablar", VerbCategory.PRESENT, Person.FIRST_SINGULAR, "hablo")
        val persons = listOf(
            form("hablar", VerbCategory.PRESENT, Person.SECOND_SINGULAR, "hablas"),
            form("hablar", VerbCategory.PRESENT, Person.THIRD_SINGULAR, "habla"),
        )
        val tenses = listOf(
            form("hablar", VerbCategory.PRETERITE, Person.FIRST_SINGULAR, "hablé"),
            form("hablar", VerbCategory.FUTURE, Person.FIRST_SINGULAR, "hablaré"),
        )
        val verbs = listOf("tomo", "canto", "bailo").map { form(it, VerbCategory.PRESENT, Person.FIRST_SINGULAR, it) }
        for (seed in 0L until 50) {
            val withTenses = checkNotNull(options(target, tenses + persons + target, verbs, seed))
            assertTrue(withTenses.containsAll(listOf("hablo", "hablas", "habla")))
            assertEquals(1, withTenses.count { it in listOf("hablé", "hablaré") })
            assertEquals("In the given order", setOf("hablo", "hablas", "habla", "tomo"), options(target, persons, verbs, seed)?.toSet())
        }
    }

    @Test
    fun smallLibraryGivesFewerOptionsOrNone() {
        val target = form("ser", VerbCategory.IMPERFECT, Person.FIRST_SINGULAR, "era")
        val same = form("ser", VerbCategory.IMPERFECT, Person.THIRD_SINGULAR, "era")
        val eras = form("ser", VerbCategory.IMPERFECT, Person.SECOND_SINGULAR, "eras")
        val eran = form("ser", VerbCategory.IMPERFECT, Person.THIRD_PLURAL, "eran")
        assertNull(options(target, listOf(target)))
        assertNull("One wrong option is not enough", options(target, listOf(target, same, eras)))
        assertEquals(setOf("era", "eras", "eran"), options(target, listOf(target, same, eras, eran))?.toSet())
        assertEquals(3, options(target, listOf(target, eras, eran))?.size)
    }

    @Test
    fun similarVerbsShareTheEndingAndAreCloseInTheRanking() {
        fun verb(lemma: String, rank: Int?) = VerbLikeness("$lemma.pres.1sg", lemma, rank)
        val all = listOf(
            verb("hablar", 20), verb("comer", 21), verb("tomar", 25), verb("cantar", 300), verb("mirar", 18),
            verb("levantarse", 19), verb("bailar", null), verb("oír", 40), verb("abrir", 60), verb("reírse", 41),
        )
        fun nearest(lemma: String, limit: Int = 9): List<String> {
            val target = all.single { it.lemma == lemma }
            return VerbLikeness.nearest(target, (all - target).shuffled(Random(1)), limit).map { it.lemma }
        }
        assertEquals(listOf("mirar", "tomar", "cantar", "bailar", "levantarse"), nearest("hablar"))
        assertEquals(listOf("mirar", "tomar"), nearest("hablar", limit = 2))
        assertEquals(listOf("abrir", "reírse"), nearest("oír"))
        assertEquals(emptyList<String>(), nearest("comer"))
        assertEquals(listOf("ir", "ar", null), listOf("reírse", "levantarse", "sol").map(::infinitiveEnding))
    }

    @Test
    fun neighbouringQuestionsHaveTheirOwnOrder() {
        val target = forms.getValue("ser.pres.2sg")
        val orders = (0L until 10).map { position -> options(target, ofVerb("ser"), seed = 7L xor position) }
        assertNotEquals(1, orders.distinct().size)
    }
}
