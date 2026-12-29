package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.valid
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.ItemKey
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.NewCardChoice
import io.github.maershal.spanigation.domain.learning.PlanCandidate
import io.github.maershal.spanigation.domain.learning.PlanRequest
import io.github.maershal.spanigation.domain.learning.ReviewState
import io.github.maershal.spanigation.domain.learning.SessionPlanner
import io.github.maershal.spanigation.domain.learning.VerbTraits
import io.github.maershal.spanigation.domain.library.APPROVED_LIBRARY
import io.github.maershal.spanigation.domain.library.PackJoiner
import io.github.maershal.spanigation.domain.library.isMixed
import java.time.LocalDate
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NewCardChoiceTest {
    private val today = LocalDate.parse("2026-12-20")
    private val persons = Person.entries - Person.NONE
    private val starter = valid(Packs.starter).let { pack ->
        val verbs = pack.verbs.associate { it.id to VerbTraits.of(it.lemma, it.pronominal, rank = null) }
        pack.forms.map { card(it.slot, verbs.getValue(it.slot.verbId)) }
    }

    // Vectors

    @Test
    fun firstThreeRoundsOfTheDeck() {
        assertEquals(72, starter.size)
        val first = choose(starter, 10)
        val second = choose(starter.graded(first), 10)
        val third = choose(starter.graded(first + second), 10)
        assertEquals(
            preterites(
                "aprender 1sg, comprar 3sg, conseguir 2sg, beber 3pl, escribir 1pl, " +
                    "hablar 2pl, comer 1sg, salir 3sg, trabajar 2sg, hacer 3pl",
            ),
            first,
        )
        assertEquals(
            preterites(
                "vivir 1sg, tener 3sg, comprar 1pl, escribir 2sg, hablar 3pl, " +
                    "aprender 2pl, conseguir 1sg, trabajar 3sg, beber 2sg, salir 1pl",
            ),
            second,
        )
        assertEquals(
            preterites(
                "comer 3sg, hacer 1sg, vivir 2sg, tener 3pl, hablar 1pl, " +
                    "comprar 2pl, conseguir 3sg, trabajar 1sg, salir 2sg, aprender 3pl",
            ),
            third,
        )
    }

    /** The same list is checked on Android in `SessionRepositoryTest`. Another order or cue needs a new version number. */
    @Test
    fun orderAndCuesStillComeFromTheSeed() {
        assertEquals(
            listOf(
                "hacer.pret.3pl/ellas", "escribir.pret.1pl/nosotros", "trabajar.pret.2sg/tú", "comprar.pret.3sg/ella",
                "hablar.pret.2pl/vosotros", "comer.pret.1sg/yo", "salir.pret.3sg/ella", "aprender.pret.1sg/yo",
                "beber.pret.3pl/ustedes", "conseguir.pret.2sg/tú",
            ),
            SessionPlanner.plan(request(starter, seed = 7)).map { "${it.item.id}/${it.pronoun}" },
        )
    }

    @Test
    fun eightRoundsGiveTheWholeDeckOnce() {
        val asked = mutableListOf<String>()
        for (round in 1..8) {
            val plan = SessionPlanner.plan(request(starter.graded(asked), seed = round.toLong()))
            assertEquals("round $round", if (round < 8) 10 else 2, plan.size)
            if (round < 8) assertEquals("round $round", 10, plan.map { it.slot.verbId }.distinct().size)
            asked += plan.map { it.item.id }
        }
        assertEquals(starter.map { it.item.id }.toSet(), asked.toSet())
        assertEquals(72, asked.size)
    }

    @Test
    fun longRoundTakesEveryVerbAndEveryPersonEvenly() {
        val slots = SessionPlanner.plan(request(starter, size = 30)).map { it.slot }
        assertEquals(12, slots.map { it.verbId }.distinct().size)
        assertEquals(persons.associateWith { 5 }, slots.groupingBy { it.person }.eachCount())
    }

    /** The forms are those of the ranking as it is now. When verbs change their places, this list changes too. */
    @Test
    fun beginnerGetsTheMostFrequentVerbsOfThePresent() {
        val joiner = PackJoiner()
        val first = valid(Packs.starter)
        joiner.add(first)
        val forms = first.forms + APPROVED_LIBRARY.flatMap { joiner.add(valid(Packs.bundled(it.packId), joiner.known)).content.forms }
        val verbs = joiner.known.verbs.mapValues { (_, verb) -> VerbTraits.of(verb.lemma, verb.pronominal, verb.rank) }
        val answers = forms.associate { it.slot.formId to it.answers.first() }
        val present = forms.filter { it.slot.category == VerbCategory.PRESENT }.map { card(it.slot, verbs.getValue(it.slot.verbId)) }
        assertEquals(
            listOf("soy", "está", "te vas", "han", "tenemos", "decís", "doy", "hace", "puedes", "ven"),
            choose(present, 10).map(answers::getValue),
        )
    }

    /** They have a state already, so counting them once more as cards of the round would change the choice. */
    @Test
    fun reviewsOfTheRoundAreCountedOnce() {
        val reviews = preterites("aprender 1sg, beber 3pl, comer 1sg")
        val pool = starter.graded(choose(starter, 10)).map {
            if (it.item.id in reviews) it.copy(state = ReviewState(1, today, 1)) else it
        }
        assertEquals(
            preterites("vivir 3sg, tener 2sg, comprar 1pl, conseguir 2pl, hablar 3sg, escribir 3pl, hacer 2sg"),
            choose(pool, 7, pool.filter { it.item.id in reviews }),
        )
        val plan = SessionPlanner.plan(request(pool)).map { it.item.id }
        assertEquals(10, plan.size)
        assertTrue(plan.containsAll(reviews))
    }

    /** The best new forms stay, and reviews are never held back. */
    @Test
    fun dailyLimitHoldsBackNewFormsOnly() {
        fun plan(pool: List<PlanCandidate>, maxNew: Int?) =
            SessionPlanner.plan(request(pool).copy(maxNew = maxNew)).map { it.item.id }.toSet()
        val reviews = preterites("aprender 1sg, beber 3pl, comer 1sg")
        val pool = starter.map { if (it.item.id in reviews) it.copy(state = ReviewState(1, today, 1)) else it }
        assertEquals(10, plan(pool, null).size)
        assertEquals(10, plan(pool, 30).size)
        assertEquals((reviews + choose(pool, 4, pool.filter { it.state != null })).toSet(), plan(pool, 4))
        assertEquals(reviews.toSet(), plan(pool, 0))
        assertEquals(emptySet<String>(), plan(starter, 0))
        assertEquals(false, SessionPlanner.willNextRoundBeMixed(starter, today, maxNew = 0))
        assertEquals(false, SessionPlanner.willNextRoundBeMixed(starter, today, maxNew = 1))
        assertEquals(true, SessionPlanner.willNextRoundBeMixed(starter, today, maxNew = 2))
        assertEquals(true, SessionPlanner.willNextRoundBeMixed(pool, today, maxNew = 0))
    }

    // Properties

    @Test
    fun choiceFromRandomPoolsKeepsItsPromises() {
        val random = Random(20261228)
        repeat(2000) { round ->
            val pool = randomPool(random)
            val size = 1 + random.nextInt(12)
            val request = request(pool, size = size, seed = round.toLong())
            val plan = SessionPlanner.plan(request)
            val waiting = pool.filter { it.state != null }
            val fresh = pool.size - waiting.size
            assertEquals("pool $round", minOf(size, waiting.size + fresh), plan.size)
            assertEquals("pool $round", plan.size, plan.map { it.item }.distinct().size)
            assertEquals("pool $round", minOf(size, waiting.size), plan.count { asked -> waiting.any { it.item == asked.item } })
            assertEquals("pool $round", plan, SessionPlanner.plan(request.copy(candidates = pool.shuffled(random))))
            assertEquals(
                "pool $round does not depend on the seed",
                plan.map { it.item }.toSet(),
                SessionPlanner.plan(request.copy(seed = round + 1L)).map { it.item }.toSet(),
            )

            val rootOf = pool.associate { it.item to checkNotNull(it.verb).root }
            val reviews = plan.map { it.item }.filter { item -> waiting.any { it.item == item } }
            val new = plan.map { it.item } - reviews.toSet()
            val reviewed = reviews.map(rootOf::getValue).toSet()
            val offered = pool.filter { it.state == null }.map { rootOf.getValue(it.item) }.toSet() - reviewed
            assertEquals("pool $round", minOf(new.size, offered.size), (new.map(rootOf::getValue).toSet() - reviewed).size)
        }
    }

    /** Small pools, one free place and long rounds included. */
    @Test
    fun forecastAgreesWithThePlan() {
        val random = Random(7)
        val answers = List(3000) { round ->
            val pool = randomPool(random)
            val size = listOf(1, 2, 5, 10, pool.count { it.state != null } + 1)[round % 5]
            val isMixed = isMixed(SessionPlanner.plan(request(pool, size = size)).map { it.slot })
            assertEquals("pool $round", isMixed, SessionPlanner.willNextRoundBeMixed(pool, today, size))
            isMixed
        }
        assertTrue("Both answers are common", answers.count { it } in 500..2500)
    }

    @Test
    fun irAndIrseComeTogetherOnlyWhenNothingElseIsLeft() {
        fun cards(id: String, lemma: String, rank: Int) =
            persons.map { card(FormSlot(id, VerbCategory.PRESENT, it), VerbTraits.of(lemma, lemma.endsWith("se"), rank)) }
        val going = cards("ir", "ir", 1) + cards("irse", "irse", 2)
        val others = cards("vivir", "vivir", 900) + cards("leer", "leer", 901)
        val three = choose(going + others, 3)
        assertEquals(1, three.count { it.startsWith("ir.") || it.startsWith("irse.") })
        assertTrue(choose(going + others, 6).count { it.startsWith("ir.") || it.startsWith("irse.") } > 1)
        assertEquals(12, choose(going, 12).distinct().size)

        val review = going.first().copy(state = ReviewState(1, today, 1))
        val pool = listOf(review) + going.drop(1) + others
        assertTrue(choose(pool, 2, listOf(review)).none { it.startsWith("ir.") || it.startsWith("irse.") })
    }

    @Test
    fun traitsComeFromTheInfinitive() {
        assertEquals(VerbTraits("ir", "ir", true, 3), VerbTraits.of("irse", true, 3))
        assertEquals(VerbTraits("oír", "ir", false, null), VerbTraits.of("oír", null, null))
        assertTrue(VerbTraits.of("sonar", false, 1).root != VerbTraits.of("soñar", false, 1).root)
    }

    // Helpers

    private fun choose(pool: List<PlanCandidate>, places: Int, reviews: List<PlanCandidate> = emptyList()) =
        NewCardChoice.inOrder(pool, reviews).take(places).map { it.item.id }.toList()

    /** *aprender 1sg* stands for *aprender.pret.1sg*. */
    private fun preterites(cards: String) = cards.split(", ").map { it.replace(" ", ".pret.") }

    /** Answered well, so not due today. */
    private fun List<PlanCandidate>.graded(ids: List<String>) =
        map { if (it.item.id in ids) it.copy(state = ReviewState(1, today.plusDays(1), 1)) else it }

    private fun request(pool: List<PlanCandidate>, size: Int = 10, seed: Long = 7) =
        PlanRequest(ItemKind.FORM, pool, correctionsOnly = false, today, seed, maxQuestions = size)

    private fun card(slot: FormSlot, verb: VerbTraits) =
        PlanCandidate(ItemKey(ItemKind.FORM, slot.formId), slot, 1, slot.category.pronouns(slot.person), verb = verb)

    /** Up to 20 forms, some of them due, of up to 8 verbs, some of which are pronominal twins. */
    private fun randomPool(random: Random): List<PlanCandidate> {
        val lemmas = listOf("ir", "irse", "hablar", "comer", "vivir", "quedar", "quedarse", "oír").shuffled(random).take(1 + random.nextInt(8))
        val people = persons.shuffled(random).take(1 + random.nextInt(4)) + Person.NONE
        val waits = random.nextInt(8)
        val tenses = listOf(VerbCategory.PRESENT, VerbCategory.PRETERITE, VerbCategory.COMMAND, VerbCategory.GERUND)
        return lemmas.flatMap { lemma ->
            val verb = VerbTraits.of(lemma, lemma.endsWith("se"), if (random.nextBoolean()) 1 + random.nextInt(500) else null)
            tenses.flatMap { tense -> tense.persons.filter { it in people }.map { card(FormSlot(lemma, tense, it), verb) } }
        }.shuffled(random).take(random.nextInt(21)).map {
            if (random.nextInt(10) < waits) it.copy(state = ReviewState(random.nextInt(2), today, 1)) else it
        }
    }
}
