package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.valid
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.ItemKey
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.PlanCandidate
import io.github.maershal.spanigation.domain.learning.PlanRequest
import io.github.maershal.spanigation.domain.learning.PlannedQuestion
import io.github.maershal.spanigation.domain.learning.ReviewState
import io.github.maershal.spanigation.domain.learning.SessionPlanner
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.isMixed
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionPlannerTest {
    private val today = LocalDate.parse("2026-12-20")
    private val persons = Person.entries - Person.NONE
    private val starter = valid(Packs.starter).forms.map { card(it.slot) }

    // Full tables

    @Test
    fun fullDeckGivesTenVerbsAndEvenPersonsForEverySeed() {
        assertEquals(72, starter.size)
        for (seed in 0L until SEEDS) {
            val plan = plan(starter, seed)
            assertEquals("seed $seed", 10, plan.map { it.slot.verbId }.distinct().size)
            assertEquals("seed $seed", listOf(2, 2, 2, 2, 1, 1), plan.personCounts())
            assertEquals("seed $seed", 0, plan.samePersonPairs())
            assertTrue("seed $seed", plan.all { it.pronoun in it.slot.category.pronouns(it.slot.person) })
        }
    }

    @Test
    fun equalRequestsGiveEqualPlans() {
        for (seed in 0L until SEEDS) {
            assertEquals("seed $seed", plan(starter, seed), plan(starter.shuffled(Random(seed)), seed))
        }
    }

    @Test
    fun differentSeedsReachEveryCardCueAndOrder() {
        val plans = (0L until SEEDS).map { plan(starter, it) }
        assertTrue("Plans hardly vary", plans.distinct().size > SEEDS * 0.99)
        assertEquals(starter.map { it.item }.toSet(), plans.flatten().map { it.item }.toSet())
        assertEquals(persons.flatMap { it.pronouns }.toSet(), plans.flatten().map { it.pronoun }.toSet())
        for (verb in starter.map { it.slot.verbId }.distinct()) {
            val share = plans.count { plan -> plan.any { it.slot.verbId == verb } } / SEEDS.toDouble()
            assertEquals("$verb should appear in about 10 of 12 plans", 10 / 12.0, share, 0.06)
        }
    }

    /** Fixed on purpose: if this fails, the algorithm has changed and needs a new version number. */
    @Test
    fun tenQuestionsArePlannedAsInVersionOne() {
        assertEquals(VERSION_ONE_SEED_7, plan(starter, seed = 7).map { "${it.item.id}/${it.pronoun}" })
        for (earlier in 1..3) {
            assertThrows(IllegalArgumentException::class.java) {
                SessionPlanner.plan(PlanRequest(ItemKind.FORM, starter, false, today, 7, version = earlier))
            }
        }
    }

    // Named forms

    /** Forms learned long ago and due next month are asked too, each once and always in the same order for a seed. */
    @Test
    fun namedFormsAreAllAskedWithPersonsApart() {
        val state = ReviewState(step = 5, today.plusDays(30), lastSeq = 1)
        val cards = List(5) { "verb$it" }.flatMap { verb ->
            listOf(Person.FIRST_SINGULAR, Person.THIRD_SINGULAR).map { card(verb, it).copy(state = state) }
        }
        for (seed in 0L until SEEDS) {
            val plan = SessionPlanner.planAll(cards, seed)
            assertEquals("seed $seed", cards.map { it.item }.toSet(), plan.map { it.item }.toSet())
            assertEquals("seed $seed", cards.size, plan.size)
            assertEquals("seed $seed", 0, plan.samePersonPairs())
            assertEquals("seed $seed", plan, SessionPlanner.planAll(cards.shuffled(Random(seed)), seed))
        }
        assertEquals(emptyList<PlannedQuestion>(), SessionPlanner.planAll(emptyList(), seed = 1))
    }

    // Other lengths

    /** Every length the options offer, and the longest one with an exact order. */
    @Test
    fun everyLengthIsPlannedQuicklyAndTheSameEachTime() {
        val pool = List(60) { "verb$it" }.flatMap { verb -> persons.map { card(verb, it) } }
        val started = System.nanoTime()
        for (size in listOf(5, 10, 12, 13, 15, 20, 30)) {
            for (seed in 0L until 50) {
                val plan = plan(pool, seed, size = size)
                assertEquals(size, plan.map { it.slot.verbId }.distinct().size)
                val counts = persons.map { person -> plan.count { it.slot.person == person } }
                assertTrue("$size, seed $seed: $counts", counts.max() - counts.min() <= 1)
                assertEquals("$size, seed $seed", 0, plan.samePersonPairs())
                assertEquals("$size, seed $seed", plan, plan(pool.shuffled(Random(seed)), seed, size = size))
            }
        }
        val millis = (System.nanoTime() - started) / 1_000_000
        assertTrue("700 plans took $millis ms", millis < 20_000)
    }

    @Test
    fun dueCardsFillALongRoundInTheOrderOfTheQueue() {
        val due = List(40) { card("due$it", persons[it % 6]).copy(state = state(1, "2026-12-01", it + 1L)) }
        assertEquals(due.take(30).map { it.item }.toSet(), plan(due.shuffled(Random(1)), seed = 1, size = 30).map { it.item }.toSet())
        assertEquals(due.take(5).map { it.item }.toSet(), plan(due, seed = 1, size = 5).map { it.item }.toSet())
    }

    /** Twelve verbs only, so a long round repeats them, but neither a card nor two neighbours. */
    @Test
    fun longRoundFromAFewVerbsKeepsThemApart() {
        for (seed in 0L until 100) {
            val plan = plan(starter, seed, size = 30)
            assertEquals(30, plan.map { it.item }.distinct().size)
            assertEquals(12, plan.map { it.slot.verbId }.distinct().size)
            assertEquals(listOf(5, 5, 5, 5, 5, 5), plan.personCounts())
            assertEquals("seed $seed", 0, plan.samePersonPairs())
        }
    }

    /** When one person outnumbers the others, some neighbours have to share it. The long order comes close to the best one. */
    @Test
    fun longOrderIsGoodEvenWhenOnePersonPrevails() {
        val pool = List(14) { card("a$it", Person.FIRST_SINGULAR) } + List(6) { card("b$it", Person.SECOND_SINGULAR) }
        for (seed in 0L until 50) assertEquals("seed $seed", 7, plan(pool, seed, size = 20).samePersonPairs())
    }

    /**
     * Eight due cards of one person leave two places. The only new verb has that person as well. It still comes before
     * another form of a verb that is already in the round, however much that would even out the persons.
     */
    @Test
    fun newVerbComesBeforeTheBalanceOfPersons() {
        val due = List(8) { card("due$it", Person.THIRD_PLURAL).copy(state = state(1, "2026-12-01", it + 1L)) }
        val pool = due + card("nuevo", Person.THIRD_PLURAL) + card("due0", Person.FIRST_SINGULAR) + card("due1", Person.SECOND_SINGULAR)
        for (seed in 0L until 50) assertTrue("seed $seed", plan(pool, seed).any { it.slot.verbId == "nuevo" })
    }

    // Rhythm

    /** One of these: waiting for correction, new, or known with some chance. */
    private fun chances(random: Random, size: Int) = List(size) {
        when (random.nextInt(4)) {
            0 -> 0.4
            1 -> 0.5
            else -> 0.6 + 0.4 * random.nextDouble()
        }
    }

    private fun rhythm(cards: List<PlanCandidate>) =
        cards.first().chance + cards.last().chance to cards.zipWithNext().count { (a, b) -> a.chance < 0.6 && b.chance < 0.6 }

    /** Compared with the order of the same cards by persons and verbs alone. */
    @Test
    fun rhythmSparesPersonsAndVerbsAndSetsHardCardsApart() {
        for (size in listOf(8, 20)) {
            val random = Random(size)
            val results = List(500) { round ->
                val chances = chances(random, size)
                val cards = irregularPool(random, size, verbs = size / 2).mapIndexed { index, card -> card.copy(chance = chances[index]) }
                val before = SessionPlanner.arrange(cards, withRhythm = false).map { cards[it] }
                val after = SessionPlanner.arrange(cards, withRhythm = true).map { cards[it] }
                assertEquals("$size, round $round", cards.toSet(), after.toSet())
                val costs = listOf(before, after).map { row -> orderCost(row.map { it.slot }) }
                assertTrue("$size, round $round: $costs", costs[1] == costs.asSequence().smallest())
                listOf(before, after).map(::rhythm)
            }
            fun ends(which: Int) = results.sumOf { it[which].first } / results.size / 2
            fun hardPairs(which: Int) = results.sumOf { it[which].second }.toDouble() / results.size
            println("$size cards: chance at the ends %.3f -> %.3f, hard pairs %.2f -> %.2f".format(ends(0), ends(1), hardPairs(0), hardPairs(1)))
            assertTrue("$size: ends", ends(1) > ends(0) + 0.05)
            assertTrue("$size: hard pairs", hardPairs(1) < hardPairs(0) * 0.8)
        }
    }

    /** Compares the whole cost with every possible order. */
    @Test
    fun shortRoundHasTheBestRhythm() {
        val random = Random(9)
        fun cost(cards: List<PlanCandidate>): Int {
            val (persons, verbs) = orderCost(cards.map { it.slot })
            val ends = listOf(cards.first(), cards.last()).sumOf { (20 * (1 - it.chance)).roundToInt() }
            return 10_000 * (100 * persons + verbs) + 15 * rhythm(cards).second + ends
        }
        repeat(200) { round ->
            val chances = chances(random, 7)
            val pool = irregularPool(random, size = 2 + random.nextInt(6), verbs = 1 + random.nextInt(4))
                .mapIndexed { index, card -> card.copy(chance = chances[index]) }
            val best = pool.permutations().minOf(::cost)
            val planned = plan(pool, seed = round.toLong()).map { question -> pool.first { it.item == question.item } }
            assertEquals("pool $round", best, cost(planned))
        }
    }

    @Test
    fun namedFormsIgnoreTheChances() {
        val random = Random(3)
        for (size in listOf(8, 20)) {
            val cards = irregularPool(random, size, verbs = 10)
            val chances = chances(random, size)
            val known = cards.mapIndexed { index, card -> card.copy(chance = chances[index]) }
            for (seed in 0L until 50) assertEquals(SessionPlanner.planAll(cards, seed), SessionPlanner.planAll(known, seed))
        }
    }

    @Test
    fun longestRoundIsArrangedQuickly() {
        val random = Random(4)
        val rounds = List(50) { irregularPool(random, size = 40, verbs = 12).zip(chances(random, 40)) { card, chance -> card.copy(chance = chance) } }
        val started = System.nanoTime()
        for (cards in rounds) assertEquals(40, SessionPlanner.arrange(cards, withRhythm = true).toSet().size)
        val millis = (System.nanoTime() - started) / 1_000_000
        println("50 rounds of 40 cards arranged in $millis ms")
        assertTrue("50 rounds took $millis ms", millis < 5_000)
    }

    // Priorities

    @Test
    fun queueOrderIsDateThenCorrectionThenOldestAttemptThenId() {
        val verbs = ('a'..'n').map { it.toString() }
        val expectedOrder = listOf(
            state(3, "2026-12-10", 50),
            state(0, "2026-12-19", 60),
            state(2, "2026-12-19", 5),
            state(0, "2026-12-20", 20),
            state(0, "2026-12-20", 30),
            state(0, "2026-12-20", 40),
            state(1, "2026-12-20", 1),
            state(1, "2026-12-20", 2),
            state(1, "2026-12-20", 3),
            state(1, "2026-12-20", 4),
            state(1, "2026-12-20", 6),
            state(1, "2026-12-20", 7),
        )
        // IDs run against the expected order, so they cannot produce it by accident.
        val queue = expectedOrder.mapIndexed { index, state ->
            card(FormSlot(verbs[expectedOrder.size - index], PRETERITE, Person.SECOND_SINGULAR), state)
        }
        val plan = plan(queue + starter, seed = 1)
        assertEquals(queue.take(10).map { it.item }.toSet(), plan.map { it.item }.toSet())

        val corrections = plan(queue + starter, seed = 1, correctionsOnly = true)
        assertEquals(queue.filter { it.state?.step == 0 }.map { it.item }.toSet(), corrections.map { it.item }.toSet())
    }

    @Test
    fun oneMistakeAmongNineHitsBringsBackOnlyThatPerson() {
        val graded = plan(starter, seed = 3)
        val failed = "hacer.pret.2sg"
        val others = graded.filter { it.slot.verbId != "hacer" }.take(9).map { it.item.id }
        val after = starter.map {
            when (it.item.id) {
                failed -> it.copy(state = state(0, "2026-12-20", 1), lastPronoun = "tú")
                in others -> it.copy(state = state(1, "2026-12-21", 2))
                else -> it
            }
        }
        val round = plan(after, seed = 4, correctionsOnly = true).single()
        assertEquals(failed, round.item.id)
        assertEquals("tú", round.pronoun)

        // An ordinary round has it once as well, and none of the nine that are not due yet.
        val ordinary = plan(after, seed = 5)
        assertEquals(1, ordinary.count { it.item.id == failed })
        assertTrue(ordinary.none { it.item.id in others })
    }

    @Test
    fun dueCardsStayEvenWhenTheySpoilVariety() {
        val due = persons.take(3).map { card(FormSlot("hacer", PRETERITE, it), state(1, "2026-12-18", 1)) }
        val fresh = starter.filter { candidate -> due.none { it.item == candidate.item } }
        for (seed in 0L until 100) {
            val plan = plan(due + fresh, seed)
            assertTrue(plan.map { it.item }.containsAll(due.map { it.item }))
            assertEquals("3 × hacer and 7 other verbs", 8, plan.map { it.slot.verbId }.distinct().size)
            assertEquals(listOf(2, 2, 2, 2, 1, 1), plan.personCounts())
            assertEquals(0, plan.samePersonPairs())
        }
    }

    @Test
    fun correctionKeepsItsCueOnlyWhenAllowed() {
        val slot = FormSlot("hacer", PRETERITE, Person.THIRD_SINGULAR)
        fun cues(state: ReviewState, allowed: List<String>) = (0L until 50).mapTo(mutableSetOf()) {
            plan(listOf(card(slot, state).copy(lastPronoun = "ella", pronouns = allowed)), it).single().pronoun
        }
        val all = slot.category.pronouns(slot.person)
        assertEquals(setOf("ella"), cues(state(0, "2026-12-20", 1), all))
        assertEquals(setOf("usted"), cues(state(0, "2026-12-20", 1), listOf("usted")))
        assertEquals("A card due after a success is drawn again", all.toSet(), cues(state(1, "2026-12-20", 1), all))
    }

    // Small and unusual pools

    @Test
    fun nothingToAskGivesAnEmptyPlan() {
        assertEquals(emptyList<PlannedQuestion>(), plan(emptyList(), seed = 1))
        assertEquals(emptyList<PlannedQuestion>(), plan(starter, seed = 1, correctionsOnly = true))
        val scheduled = starter.map { it.copy(state = state(1, "2026-12-21", 1)) }
        assertEquals(emptyList<PlannedQuestion>(), plan(scheduled, seed = 1))
    }

    @Test
    fun shortPoolGivesAShortPlanWithoutRepeats() {
        for (size in 1..9) {
            val pool = starter.shuffled(Random(size)).take(size)
            assertEquals(pool.map { it.item }.toSet(), plan(pool, seed = 2).map { it.item }.toSet())
            assertEquals(size, plan(pool, seed = 2).size)
        }
    }

    @Test
    fun onePersonIsEnough() {
        val vosotros = starter.filter { it.slot.person == Person.SECOND_PLURAL }
        for (seed in 0L until 100) {
            val plan = plan(vosotros, seed)
            assertEquals(10, plan.map { it.slot.verbId }.distinct().size)
            assertTrue(plan.all { it.slot.person == Person.SECOND_PLURAL })
        }
    }

    @Test
    fun incompleteTablesAreNotPickedGreedily() {
        // Only comer has yo and hablar has nothing but tú, so comer · tú would spoil the balance.
        val due = List(8) { card(FormSlot("due$it", PRETERITE, Person.THIRD_PLURAL), state(1, "2026-12-01", 1)) }
        val pool = due + card("comer", Person.FIRST_SINGULAR) + card("comer", Person.SECOND_SINGULAR) +
            card("hablar", Person.SECOND_SINGULAR)
        for (seed in 0L until 100) {
            val fresh = plan(pool, seed).map { it.item.id }.filterNot { it.startsWith("due") }.toSet()
            assertEquals(setOf("comer.pret.1sg", "hablar.pret.2sg"), fresh)
        }
    }

    @Test
    fun nonFiniteFormsHaveNoCueAndMayBeNeighbours() {
        val verbs = List(6) { "verb$it" }
        val pool = verbs.flatMap { verb -> listOf(VerbCategory.GERUND, VerbCategory.PARTICIPLE).map { card(FormSlot(verb, it, Person.NONE)) } }
        for (seed in 0L until 100) {
            val plan = plan(pool, seed)
            assertEquals(10, plan.size)
            assertEquals(6, plan.map { it.slot.verbId }.distinct().size)
            assertTrue(plan.all { it.pronoun == null })
            assertEquals(0, plan.zipWithNext().count { (a, b) -> a.slot.verbId == b.slot.verbId })
        }
    }

    @Test
    fun commandsUseOnlyRealAddressees() {
        val commands = List(12) { "verb$it" }.flatMap { verb ->
            listOf(VerbCategory.COMMAND, VerbCategory.PROHIBITION).flatMap { category ->
                category.persons.map { card(FormSlot(verb, category, it)) }
            }
        }
        val cues = mutableSetOf<String?>()
        for (seed in 0L until SEEDS) {
            val plan = plan(commands, seed)
            assertEquals(10, plan.map { it.slot.verbId }.distinct().size)
            assertEquals(listOf(2, 2, 2, 2, 2), plan.personCounts())
            assertEquals(0, plan.samePersonPairs())
            cues += plan.map { it.pronoun }
        }
        assertEquals(setOf("tú", "usted", "nosotros", "nosotras", "vosotros", "vosotras", "ustedes"), cues)
    }

    /** Compares the choice of cards with every possible choice. */
    @Test
    fun choiceIsOptimalOnIrregularPools() {
        val random = Random(20261220)
        repeat(400) { round ->
            val pool = irregularPool(random, size = 11 + random.nextInt(3), verbs = 3 + random.nextInt(8))
            val fixed = pool.filter { it.state != null }
            val fresh = pool - fixed.toSet()
            val free = minOf(10 - fixed.size, fresh.size)
            val best = fresh.subsets(free).map { choiceCost((fixed + it).map { card -> card.slot }) }.smallest()
            val plan = plan(pool, seed = round.toLong())
            assertEquals("pool $round", fixed.size + free, plan.map { it.item }.distinct().size)
            assertTrue("pool $round", plan.map { it.item }.containsAll(fixed.map { it.item }))
            assertEquals("pool $round", best, choiceCost(plan.map { it.slot }))
        }
    }

    /** Compares the order with every possible order. All cards of these pools are in the plan. */
    @Test
    fun orderIsOptimalOnIrregularPools() {
        val random = Random(5)
        repeat(300) { round ->
            val pool = irregularPool(random, size = 2 + random.nextInt(6), verbs = 1 + random.nextInt(4))
            val best = pool.map { it.slot }.permutations().map { orderCost(it) }.smallest()
            assertEquals("pool $round", best, orderCost(plan(pool, seed = round.toLong()).map { it.slot }))
        }
    }

    @Test
    fun libraryOfTwoThousandVerbsKeepsTheSameGuarantees() {
        val pool = List(2000) { "verb$it" }.flatMap { verb ->
            VerbCategory.entries.flatMap { category -> category.persons.map { card(FormSlot(verb, category, it)) } }
        }
        assertEquals(216_000, pool.size)
        val started = System.nanoTime()
        val plan = plan(pool, seed = 1)
        println("Planned a round from ${pool.size} cards in ${(System.nanoTime() - started) / 1_000_000} ms")
        assertEquals(10, plan.map { it.slot.verbId }.distinct().size)
        assertEquals(0, plan.samePersonPairs())
        // The impersonal bucket counts as the seventh one.
        assertEquals(listOf(2, 2, 2, 1, 1, 1, 1), plan.groupingBy { it.slot.person }.eachCount().values.sortedDescending())
    }

    // Whether the next round will be mixed

    /** Every seed must agree, except when an impersonal form ties with another person: then one mixed plan is enough. */
    private fun assertForecast(
        name: String,
        pool: List<PlanCandidate>,
        seeds: Long = 40,
        kind: ItemKind = ItemKind.FORM,
        size: Int = SessionPlanner.MAX_QUESTIONS,
    ): Boolean {
        val plans = (0L until seeds).map { seed -> isMixed(plan(pool, seed, kind = kind, size = size).map { it.slot }) }
        val forecast = SessionPlanner.willNextRoundBeMixed(pool, today, size)
        assertEquals("$name: ${pool.map { "${it.item.id} ${it.state?.step}" }}", plans.any { it }, forecast)
        if (pool.none { it.slot.person == Person.NONE }) assertEquals("$name depends on the seed", 1, plans.distinct().size)
        return forecast
    }

    private fun due(verb: String, person: Person, category: VerbCategory = PRETERITE) =
        card(FormSlot(verb, category, person), state(1, "2026-12-01", 1))

    @Test
    fun forecastOfSmallAndUniformPools() {
        val yo = Person.FIRST_SINGULAR
        val tu = Person.SECOND_SINGULAR
        val gerunds = List(12) { card(FormSlot("verb$it", VerbCategory.GERUND, Person.NONE)) }
        assertEquals(false, assertForecast("nothing", emptyList()))
        assertEquals(false, assertForecast("one card", listOf(card("ir", yo))))
        assertEquals(true, assertForecast("two cards", listOf(card("ir", yo), card("ser", tu))))
        assertEquals(false, assertForecast("one person", List(12) { card("verb$it", yo) }))
        assertEquals(false, assertForecast("one verb", persons.map { card("ir", it) }))
        assertEquals(false, assertForecast("no person", gerunds))
        assertEquals(false, assertForecast("one person and none", gerunds + card("verb0", yo)))
        assertEquals(false, assertForecast("scheduled", starter.map { it.copy(state = state(1, "2026-12-21", 1)) }))
        assertEquals(true, assertForecast("whole deck", starter))
        for (size in listOf(10, 11)) {
            val waiting = List(size) { due("verb$it", yo) }
            assertEquals("No place left", false, assertForecast("$size due", waiting + starter))
        }
    }

    @Test
    fun forecastForTheLastFreePlace() {
        val yo = Person.FIRST_SINGULAR
        val tu = Person.SECOND_SINGULAR
        val oneVerb = VerbCategory.entries.filter { yo in it.persons }.take(9).map { due("ir", yo, it) }
        assertEquals(9, oneVerb.size)
        assertEquals("One card brings both", true, assertForecast("both", oneVerb + card("ser", tu)))
        assertEquals(false, assertForecast("person only", oneVerb + card("ir", tu)))
        assertEquals(false, assertForecast("verb only", oneVerb + card("ser", yo)))
        assertEquals("Another verb goes first", false, assertForecast("one or the other", oneVerb + card("ser", yo) + card("ir", tu)))
        val impersonal = List(9) { due("verb$it", Person.NONE, VerbCategory.GERUND) }
        assertEquals("One place for two persons", false, assertForecast("impersonal", impersonal + card("ir", yo) + card("ser", tu)))
    }

    @Test
    fun forecastAgreesWithPlansOfRandomPools() {
        val random = Random(20261223)
        val categories = listOf(PRETERITE, VerbCategory.PRESENT, VerbCategory.GERUND, VerbCategory.PARTICIPLE)
        val answers = List(3000) { round ->
            val verbs = List(1 + random.nextInt(12)) { "verb$it" }
            val people = persons.shuffled(random).take(1 + random.nextInt(3)) + Person.NONE
            val waits = random.nextInt(10)
            val pool = verbs.flatMap { verb -> categories.flatMap { tense -> tense.persons.filter { it in people }.map { FormSlot(verb, tense, it) } } }
                .shuffled(random).take(random.nextInt(16))
                .map { card(it, if (random.nextInt(10) < waits) state(random.nextInt(2), "2026-12-01", 1) else null) }
            assertForecast(
                "pool $round",
                if (round % 2 == 0) pool else pool.filter { it.slot.person != Person.NONE },
                size = if (round % 3 == 0) 5 else 10,
            )
        }
        assertTrue("Both answers are common", answers.count { it } in 500..2500)
    }

    @Test
    fun forecastAgreesWithPlansOfLargePools() {
        val random = Random(7)
        repeat(60) { round ->
            val people = persons.shuffled(random).take(1 + round % 3)
            val pool = List(100) { "verb$it" }.flatMap { verb ->
                listOf(PRETERITE, VerbCategory.PRESENT, VerbCategory.IMPERFECT, VerbCategory.PERFECT, VerbCategory.FUTURE)
                    .flatMap { tense -> people.map { card(FormSlot(verb, tense, it)) } }
            }
            assertTrue(pool.size >= 500)
            val waiting = pool.shuffled(random).take(random.nextInt(12)).map { it.item }.toSet()
            assertForecast("pool $round", pool.map { if (it.item in waiting) it.copy(state = state(0, "2026-12-20", 1)) else it }, seeds = 3)
        }
    }

    @Test
    fun forecastIsNotChangedBySubstituteSentences() {
        val other = sentence("c").copy(slot = FormSlot("ir", VerbCategory.PRESENT, Person.FIRST_SINGULAR))
        assertEquals(false, assertForecast("substitute", listOf(failedA, sentence("b")), kind = ItemKind.EXERCISE))
        assertEquals(true, assertForecast("another target", listOf(failedA, sentence("b"), other), kind = ItemKind.EXERCISE))
    }

    // Another sentence after a mistake

    private val tener = FormSlot("tener", VerbCategory.PRESENT, Person.SECOND_PLURAL)
    private val failedA = sentence("a", state(0, "2026-12-20", 10), targetLastSeq = 10)

    private fun quiz(vararg sentences: PlanCandidate) =
        plan(sentences.toList(), seed = 1, correctionsOnly = true, kind = ItemKind.EXERCISE).map { it.item.id to it.substituteFor }

    @Test
    fun failedSentenceIsReplacedOnce() {
        assertEquals(listOf("b" to "a"), quiz(failedA, sentence("b")))
        assertEquals("Without another sentence A returns", listOf("a" to null), quiz(failedA))
        assertEquals(
            "B has been graded since, so it is A's turn",
            listOf("a" to null),
            quiz(failedA.copy(targetLastSeq = 11), sentence("b", state(1, "2026-12-21", 11), targetLastSeq = 11)),
        )
        val otherForm = sentence("b").copy(slot = tener.copy(person = Person.THIRD_PLURAL))
        assertEquals(listOf("a" to null), quiz(failedA, otherForm))
    }

    @Test
    fun substituteIsNewThenDueThenScheduledThenOldest() {
        val fresh = listOf(sentence("y"), sentence("z"))
        val due = listOf(sentence("c", state(2, "2026-12-20", 8)), sentence("x", state(1, "2026-12-19", 3)))
        val scheduled = listOf(sentence("b", state(1, "2026-12-21", 5)), sentence("w", state(3, "2026-12-30", 4)))
        assertEquals(listOf("y" to "a"), quiz(failedA, *(scheduled + due + fresh).toTypedArray()))
        assertEquals(listOf("x" to "a"), quiz(failedA, *(scheduled + due).toTypedArray()))
        assertEquals(listOf("w" to "a"), quiz(failedA, *scheduled.toTypedArray()))
    }

    @Test
    fun sentenceAwaitingItsOwnCorrectionIsNeverASubstitute() {
        val alsoFailed = sentence("b", state(0, "2026-12-20", 9), targetLastSeq = 10)
        // B failed before A, and A has been graded since, so B returns as itself. A finds nothing to replace it.
        assertEquals(setOf("a" to null, "b" to null), quiz(failedA, alsoFailed).toSet())
        // With one spare sentence only A gets it.
        assertEquals(setOf("c" to "a", "b" to null), quiz(failedA, alsoFailed, sentence("c")).toSet())
    }

    @Test
    fun sentenceAlreadyInThePlanIsNotDuplicated() {
        val dueB = sentence("b", state(1, "2026-12-19", 2), targetLastSeq = 10)
        val withDue = plan(listOf(failedA, dueB), seed = 1, kind = ItemKind.EXERCISE)
        assertEquals(setOf("a" to null, "b" to null), withDue.map { it.item.id to it.substituteFor }.toSet())

        // A new sentence used as a substitute must not be drawn a second time as a new card.
        val withNew = plan(listOf(failedA, sentence("b"), sentence("c")), seed = 1, kind = ItemKind.EXERCISE)
        assertEquals(setOf("b" to "a", "c" to null), withNew.map { it.item.id to it.substituteFor }.toSet())
        assertEquals(2, withNew.size)
    }

    // Filters by pronoun

    @Test
    fun pronounFilterSeparatesUstedFromEl() {
        val third = FormSlot("hacer", PRETERITE, Person.THIRD_SINGULAR)
        val gerund = FormSlot("hacer", VerbCategory.GERUND, Person.NONE)
        val usted = FormFilter(pronouns = setOf("usted"))
        assertEquals(listOf("usted"), usted.allowedPronouns(third))
        assertNull(usted.allowedPronouns(third.copy(person = Person.SECOND_SINGULAR)))
        assertNull("Impersonal forms are never added on their own", usted.allowedPronouns(gerund))
        assertEquals(emptyList<String>(), usted.copy(persons = setOf(Person.NONE)).allowedPronouns(gerund))
        assertNull(FormFilter(pronouns = setOf("él")).allowedPronouns(third.copy(category = VerbCategory.COMMAND)))
        assertEquals(listOf("él", "ella", "usted"), FormFilter().allowedPronouns(third))

        assertEquals(false, usted.allowsSentence(third))
        assertEquals(true, usted.allowsSentence(third.copy(category = VerbCategory.COMMAND)))
        assertEquals(true, FormFilter().allowsSentence(gerund))
    }

    // Helpers

    private fun plan(
        pool: List<PlanCandidate>,
        seed: Long,
        correctionsOnly: Boolean = false,
        kind: ItemKind = ItemKind.FORM,
        size: Int = SessionPlanner.MAX_QUESTIONS,
    ) = SessionPlanner.plan(PlanRequest(kind, pool, correctionsOnly, today, seed, maxQuestions = size))

    private fun state(step: Int, due: String, lastSeq: Long) = ReviewState(step, LocalDate.parse(due), lastSeq)

    private fun card(slot: FormSlot, state: ReviewState? = null) =
        PlanCandidate(ItemKey(ItemKind.FORM, slot.formId), slot, 1, slot.category.pronouns(slot.person), state)

    private fun card(verb: String, person: Person) = card(FormSlot(verb, PRETERITE, person))

    private fun sentence(id: String, state: ReviewState? = null, targetLastSeq: Long? = 10) =
        PlanCandidate(ItemKey(ItemKind.EXERCISE, id), tener, 1, emptyList(), state, targetLastSeq = targetLastSeq)

    /** Incomplete tables with some due cards, impersonal forms and two tenses. */
    private fun irregularPool(random: Random, size: Int, verbs: Int): List<PlanCandidate> {
        val slots = List(verbs) { "verb$it" }.flatMap { verb ->
            listOf(PRETERITE, VerbCategory.PRESENT, VerbCategory.GERUND).flatMap { category ->
                category.persons.map { FormSlot(verb, category, it) }
            }
        }
        val pool = slots.shuffled(random).take(size).map { slot ->
            card(slot, if (random.nextInt(4) == 0) state(1, "2026-12-01", 1) else null)
        }
        return if (pool.count { it.state != null } <= 10) pool else pool.map { it.copy(state = null) }
    }

    private fun choiceCost(slots: List<FormSlot>): Pair<Int, Int> {
        val squares = slots.groupingBy { it.person }.eachCount().values.sumOf { it * it }
        return -slots.map { it.verbId }.distinct().size to squares
    }

    private fun orderCost(slots: List<FormSlot>): Pair<Int, Int> {
        val pairs = slots.zipWithNext()
        return pairs.count { (a, b) -> a.person == b.person && a.person != Person.NONE } to
            pairs.count { (a, b) -> a.verbId == b.verbId }
    }

    /** Pairs are compared like numbers with two digits. */
    private fun Sequence<Pair<Int, Int>>.smallest() = minWith(compareBy({ it.first }, { it.second }))

    private fun List<PlannedQuestion>.personCounts() = groupingBy { it.slot.person }.eachCount().values.sortedDescending()

    private fun List<PlannedQuestion>.samePersonPairs() =
        zipWithNext().count { (a, b) -> a.slot.person == b.slot.person && a.slot.person != Person.NONE }

    private companion object {
        const val SEEDS = 1000L
        val PRETERITE = VerbCategory.PRETERITE

        val VERSION_ONE_SEED_7 = listOf(
            "conseguir.pret.1sg/yo", "aprender.pret.3sg/él", "hacer.pret.1sg/yo", "comprar.pret.1pl/nosotros",
            "beber.pret.2pl/vosotros", "vivir.pret.1pl/nosotros", "trabajar.pret.3sg/ella", "comer.pret.2sg/tú",
            "escribir.pret.3pl/ustedes", "hablar.pret.2pl/vosotras",
        )
    }
}

private fun <T> List<T>.subsets(size: Int): Sequence<List<T>> = when {
    size == 0 -> sequenceOf(emptyList())
    size > this.size -> emptySequence()
    else -> drop(1).subsets(size - 1).map { listOf(first()) + it } + drop(1).subsets(size)
}

private fun <T> List<T>.permutations(): Sequence<List<T>> =
    if (isEmpty()) sequenceOf(emptyList())
    else indices.asSequence().flatMap { i -> (take(i) + drop(i + 1)).permutations().map { listOf(this[i]) + it } }
