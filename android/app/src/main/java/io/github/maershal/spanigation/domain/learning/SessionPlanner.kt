package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.library.isMixed
import java.time.LocalDate
import java.util.Collections
import java.util.Random
import kotlin.math.roundToInt

/** An active, approved item that passed the filters of the round. */
data class PlanCandidate(
    val item: ItemKey,
    /** The practised form, or the target form of an exercise. */
    val slot: FormSlot,
    val revision: Int,
    /** Cues to draw from, already narrowed by the filters. Empty when no pronoun is shown. */
    val pronouns: List<String>,
    /** Null for a new item. */
    val state: ReviewState? = null,
    /** The cue shown at the latest valid attempt. */
    val lastPronoun: String? = null,
    /** Exercises only: the latest valid attempt at any sentence with the same target form, inside the filters or not. */
    val targetLastSeq: Long? = null,
    /** Forms only. When every candidate has it, [NewCardChoice] chooses the new ones. */
    val verb: VerbTraits? = null,
    /** The chance of a right answer today, see [ReviewSchedule.chance]. It decides only about the order. */
    val chance: Double = ReviewSchedule.NEW_CHANCE,
)

/** Everything the plan depends on. Equal requests give equal plans, whatever the order of [candidates]. */
data class PlanRequest(
    val kind: ItemKind,
    val candidates: List<PlanCandidate>,
    val correctionsOnly: Boolean,
    val today: LocalDate,
    val seed: Long,
    val version: Int = SessionPlanner.VERSION,
    val maxQuestions: Int = SessionPlanner.MAX_QUESTIONS,
    /** How many of the questions may be new. Null means that only [maxQuestions] matters. */
    val maxNew: Int? = null,
)

data class PlannedQuestion(
    val item: ItemKey,
    val slot: FormSlot,
    val revision: Int,
    val pronoun: String?,
    /** The sentence awaiting correction that this one stands in for. It keeps its own state. */
    val substituteFor: String? = null,
)

/** Chooses and orders the questions of one round, as described in chapter D. */
object SessionPlanner {
    /**
     * Stored with every round. Raise it when the same request could give a different plan. A stored round is never
     * planned again, so rounds of older versions can still be resumed.
     *
     * Version 2 plans rounds of any length. Up to [EXACT_ORDER] questions it gives the same plans as version 1.
     * Version 3 chooses new forms with [NewCardChoice]. Quizzes are planned as in version 2.
     * Version 4 also looks at the chance of a right answer: it starts and ends with easy cards and keeps hard ones apart.
     */
    const val VERSION = 4

    /** The length of a round unless another one is asked for. */
    const val MAX_QUESTIONS = 10

    /** The best order is found by checking every subset, which doubles the work with every question. */
    private const val EXACT_ORDER = 12

    /** More than any possible number of neighbouring pairs of the same verb. */
    private const val SAME_PERSON_PAIR = 100

    /** More than all costs of rhythm in the longest round together, so persons and verbs always come first. */
    private const val BEFORE_RHYTHM = 10_000
    private const val HARD_PAIR = 15
    private const val HARD_BELOW = 0.6

    /** The cost of a hopeless card at either end of the round. */
    private const val HARD_END = 20

    private val queueOrder = compareBy<PlanCandidate>(
        { it.state?.dueDay },
        { it.state?.step != 0 },
        { it.state?.lastSeq },
        { it.item.id },
    )

    /** At most [PlanRequest.maxQuestions] different items; fewer, or none, when the filters leave no more. */
    fun plan(request: PlanRequest): List<PlannedQuestion> {
        require(request.version == VERSION) { "Unsupported planner version ${request.version}" }
        require(request.maxQuestions > 0) { "A round needs a question" }
        require(request.candidates.all { it.item.kind == request.kind }) { "Candidates of another kind" }

        // The algorithms of Random and shuffled are documented, so a seed means the same on every device.
        val random = Random(request.seed)
        val pool = request.candidates.sortedBy { it.item.id }.shuffled(random)
        val byStatus = pool.groupBy { ReviewSchedule.status(it.state, request.today) }
        fun having(status: ReviewStatus) = byStatus[status].orEmpty()

        val waiting = having(ReviewStatus.TO_FIX) + if (request.correctionsOnly) emptyList() else having(ReviewStatus.DUE)
        var chosen = firstInQueue(waiting, request.maxQuestions).map { Choice(it) }
        if (request.kind == ItemKind.EXERCISE) chosen = withOtherSentences(chosen, pool, request.today)
        if (!request.correctionsOnly) {
            // A new sentence may already be in the plan as a substitute.
            val taken = chosen.mapTo(mutableSetOf()) { it.candidate.item }
            val fresh = having(ReviewStatus.NEW).filter { it.item !in taken }
            val fixed = chosen.map { it.candidate }
            val free = freePlaces(fixed.size, request.maxQuestions, request.maxNew)
            val picked = if (request.candidates.haveVerbs()) {
                NewCardChoice.inOrder(request.candidates, reviews = fixed).take(free).toList()
            } else {
                pickNew(fixed.map { it.slot }, fresh, free, request.maxQuestions)
            }
            chosen = chosen + picked.map { Choice(it) }
        }
        return questions(chosen, random, withRhythm = true)
    }

    /** Asks about all [candidates], whether due or not. Only their order and the cues are drawn, whatever the chances. */
    fun planAll(candidates: List<PlanCandidate>, seed: Long): List<PlannedQuestion> =
        questions(candidates.sortedBy { it.item.id }.map { Choice(it) }, Random(seed), withRhythm = false)

    private fun questions(chosen: List<Choice>, random: Random, withRhythm: Boolean): List<PlannedQuestion> {
        val cards = chosen.shuffled(random)
        return arrange(cards.map { it.candidate }, withRhythm).map { index ->
            val (candidate, substituteFor) = cards[index]
            PlannedQuestion(candidate.item, candidate.slot, candidate.revision, pronounFor(candidate, random), substituteFor)
        }
    }

    /**
     * Whether an ordinary round planned now can hold several verbs and several persons, found without planning it.
     * [plan] puts the number of verbs first, so another person counts only if it costs no verb. The one case in which
     * the seed decides is a tie between an impersonal form and another person; the answer is then true.
     * With [NewCardChoice] the seed decides nothing, and the same choice is made here.
     */
    fun willNextRoundBeMixed(
        candidates: List<PlanCandidate>,
        today: LocalDate,
        maxQuestions: Int = MAX_QUESTIONS,
        maxNew: Int? = null,
    ): Boolean {
        val byStatus = candidates.groupBy { ReviewSchedule.status(it.state, today) }
        val waiting = byStatus[ReviewStatus.TO_FIX].orEmpty() + byStatus[ReviewStatus.DUE].orEmpty()
        val reviews = firstInQueue(waiting, maxQuestions)
        val fixed = reviews.map { it.slot }
        // A sentence that stands in for a failed one has the same target, so it changes neither verbs nor persons.
        val fresh = byStatus[ReviewStatus.NEW].orEmpty().map { it.slot }
        val free = freePlaces(fixed.size, maxQuestions, maxNew)
        if (free == 0 || fresh.isEmpty()) return isMixed(fixed)
        if (candidates.haveVerbs()) {
            // A round that is mixed stays so whatever is added, so the choice stops as soon as that is known.
            return isMixed(fixed) || NewCardChoice.inOrder(candidates, reviews).take(free)
                .runningFold(fixed) { round, card -> round + card.slot }.any(::isMixed)
        }

        val fixedVerbs = fixed.mapTo(mutableSetOf()) { it.verbId }
        val newVerbs = fresh.mapTo(mutableSetOf()) { it.verbId } - fixedVerbs
        if (fixedVerbs.size + newVerbs.size < 2) return false

        // Every new verb takes one place first. Only the places left may repeat a verb.
        val spare = free - newVerbs.size
        val (ofNewVerbs, ofFixedVerbs) = fresh.filter { it.person != Person.NONE }.partition { it.verbId in newVerbs }
        val fixedPersons = fixed.persons()
        val newPersons = ofNewVerbs.persons()
        val reachable = fixedPersons + newPersons + if (spare > 0) ofFixedVerbs.persons() else emptySet()
        return when {
            fixedPersons.size > 1 -> true
            reachable.size < 2 -> false
            fixedPersons.size == 1 || spare > 1 -> true
            // Two persons have to come from two new cards, and at most one of these may repeat a verb.
            spare == 1 -> newPersons.isNotEmpty()
            else -> free > 1 && ofNewVerbs.distinctBy { it.verbId }.size > 1
        }
    }

    private fun freePlaces(fixed: Int, maxQuestions: Int, maxNew: Int?): Int {
        val free = maxQuestions - fixed
        return if (maxNew == null) free else minOf(free, maxNew.coerceAtLeast(0))
    }

    private fun List<PlanCandidate>.haveVerbs() = all { it.verb != null }

    private fun List<FormSlot>.persons(): Set<Person> = mapTo(mutableSetOf()) { it.person } - Person.NONE

    private fun firstInQueue(waiting: List<PlanCandidate>, maxQuestions: Int) =
        waiting.sortedWith(queueOrder).take(maxQuestions)

    private data class Choice(val candidate: PlanCandidate, val substituteFor: String? = null)

    /** After a mistake asks for the same form in another sentence, once, before the failed sentence returns. */
    private fun withOtherSentences(chosen: List<Choice>, pool: List<PlanCandidate>, today: LocalDate): List<Choice> {
        val preference = listOf(ReviewStatus.NEW, ReviewStatus.DUE, ReviewStatus.SCHEDULED)
        val taken = chosen.mapTo(mutableSetOf()) { it.candidate.item }
        val byTarget = pool.groupBy { it.slot }
        return chosen.map { choice ->
            val failed = choice.candidate
            val state = failed.state
            if (ReviewSchedule.status(state, today) != ReviewStatus.TO_FIX || state == null) return@map choice
            val otherGradedSince = (failed.targetLastSeq ?: state.lastSeq) > state.lastSeq
            if (otherGradedSince) return@map choice
            val other = byTarget.getValue(failed.slot)
                .filter { it.item !in taken && ReviewSchedule.status(it.state, today) in preference }
                .minWithOrNull(
                    compareBy(
                        { preference.indexOf(ReviewSchedule.status(it.state, today)) },
                        { it.state?.lastSeq },
                        { it.item.id },
                    ),
                ) ?: return@map choice
            taken += other.item
            Choice(other, substituteFor = failed.item.id)
        }
    }

    /**
     * Fills [free] places of a quiz, or of forms without [PlanCandidate.verb]: first as many different verbs in the whole round as possible, then persons as
     * even as possible. Solved as a flow source → verb → person → sink, because picking cards one by one
     * can waste the only verb that has some person. [fresh] is in seed order, which settles ties.
     */
    private fun pickNew(
        fixed: List<FormSlot>,
        fresh: List<PlanCandidate>,
        free: Int,
        maxQuestions: Int,
    ): List<PlanCandidate> {
        if (free == 0 || fresh.isEmpty()) return emptyList()
        // More than any possible gain in balance of persons. The sum of squares covers the fixed cards too, so the
        // number of free places alone would not be enough.
        val repeatedVerb = maxQuestions * maxQuestions + 1

        val groups = fresh.groupBy { it.slot.verbId to it.slot.person }
        val verbs = groups.keys.map { it.first }.distinct()
        val persons = groups.keys.map { it.second }.distinct()
        val verbNodes = verbs.withIndex().associate { (index, verb) -> verb to index }
        val personNodes = persons.withIndex().associate { (index, person) -> person to verbs.size + index }
        val source = verbs.size + persons.size
        val sink = source + 1
        val flow = MinCostFlow(nodes = sink + 1)

        val fixedVerbs = fixed.mapTo(mutableSetOf()) { it.verbId }
        for ((verb, node) in verbNodes) {
            if (verb !in fixedVerbs) flow.addEdge(source, node, capacity = 1, cost = 0)
            flow.addEdge(source, node, capacity = free, cost = repeatedVerb)
        }
        // Forms of the same verb and person differ only by tense, so one edge stands for all of them.
        val groupEdges = groups.map { (key, forms) ->
            val (verb, person) = key
            forms to flow.addEdge(verbNodes.getValue(verb), personNodes.getValue(person), minOf(forms.size, free), cost = 0)
        }
        for ((person, node) in personNodes) {
            val already = fixed.count { it.person == person }
            // Raising a count from n to n + 1 adds 2n + 1 to the sum of squares.
            for (count in already until already + free) flow.addEdge(node, sink, capacity = 1, cost = 2 * count + 1)
        }

        var sent = 0
        while (sent < free && flow.sendOne(source, sink)) sent++
        return groupEdges.flatMap { (forms, edge) -> forms.take(edge.flow) }
    }

    /**
     * Fewest neighbours with the same person, then fewest with the same verb. [withRhythm] then asks for easy cards at
     * both ends and hard ones apart. Ties go to the card that comes first. Returns the places of [cards] in the new order.
     */
    internal fun arrange(cards: List<PlanCandidate>, withRhythm: Boolean): List<Int> {
        if (cards.isEmpty()) return emptyList()
        val slots = cards.map { it.slot }
        val pairCost = slots.map { a -> IntArray(slots.size) { b -> pairCost(a, slots[b]) } }
        val cost = if (withRhythm) rhythmCost(pairCost, cards.map { it.chance }) else OrderCost(pairCost, IntArray(cards.size))
        return when {
            cards.size <= EXACT_ORDER -> bestOrder(cost)
            // The first order looks at persons and verbs alone: with the whole cost it repeats verbs more often.
            withRhythm -> goodOrder(pairCost, slots.map { it.person }).toMutableList().also { while (swapTwo(it, cost)) Unit }
            else -> goodOrder(pairCost, slots.map { it.person })
        }
    }

    /** What it costs to put two cards next to each other, and one card first or last. */
    private class OrderCost(val pair: List<IntArray>, val end: IntArray) {
        fun of(order: List<Int>): Int {
            var sum = end[order.first()] + end[order.last()]
            for (index in 1..order.lastIndex) sum += pair[order[index - 1]][order[index]]
            return sum
        }
    }

    private fun rhythmCost(pairCost: List<IntArray>, chances: List<Double>) = OrderCost(
        pair = pairCost.mapIndexed { a, row ->
            IntArray(row.size) { b ->
                BEFORE_RHYTHM * row[b] + if (chances[a] < HARD_BELOW && chances[b] < HARD_BELOW) HARD_PAIR else 0
            }
        },
        end = IntArray(chances.size) { (HARD_END * (1 - chances[it])).roundToInt() },
    )

    /** Remembers the best result for every set of remaining cards and previous card. */
    private fun bestOrder(cost: OrderCost): List<Int> {
        val size = cost.pair.size
        val all = (1 shl size) - 1
        // Indexed by the remaining cards and the previous one. Smaller sets have smaller numbers.
        val best = Array(all + 1) { IntArray(size) }
        fun costAfter(previous: Int?, next: Int, remaining: Int): Int {
            // The number of remaining cards tells the place of the next one.
            val isAtEnd = remaining == all || remaining.countOneBits() == 1
            return (if (previous == null) 0 else cost.pair[previous][next]) + (if (isAtEnd) cost.end[next] else 0) +
                best[remaining and (1 shl next).inv()][next]
        }
        fun nextOptions(remaining: Int) = (0 until size).filter { remaining and (1 shl it) != 0 }

        for (remaining in 1..all) {
            val options = nextOptions(remaining)
            for (previous in 0 until size) best[remaining][previous] = options.minOf { costAfter(previous, it, remaining) }
        }
        return buildList {
            var remaining = all
            var previous: Int? = null
            while (remaining != 0) {
                val next = nextOptions(remaining).minBy { costAfter(previous, it, remaining) }
                add(next)
                remaining = remaining and (1 shl next).inv()
                previous = next
            }
        }
    }

    /** Swaps the first two cards that make the whole row cheaper so. Costs are whole numbers, so this comes to an end. */
    private fun swapTwo(order: MutableList<Int>, cost: OrderCost): Boolean {
        val now = cost.of(order)
        for (first in order.indices) {
            for (second in first + 1..order.lastIndex) {
                Collections.swap(order, first, second)
                if (cost.of(order) < now) return true
                Collections.swap(order, first, second)
            }
        }
        return false
    }

    /**
     * For rounds too long for [bestOrder]. Takes the cheapest next card, preferring the person with the most cards left,
     * because those are the hardest to keep apart later. Then turns round every part of the row that gets cheaper so.
     */
    private fun goodOrder(pairCost: List<IntArray>, persons: List<Person>): List<Int> {
        val left = pairCost.indices.toMutableList()
        val order = mutableListOf<Int>()
        while (left.isNotEmpty()) {
            val waiting = left.groupingBy { persons[it] }.eachCount()
            val next = left.minWith(
                compareBy(
                    { card -> order.lastOrNull()?.let { pairCost[it][card] } ?: 0 },
                    { card -> if (persons[card] == Person.NONE) 0 else -waiting.getValue(persons[card]) },
                    { card -> card },
                ),
            )
            left -= next
            order += next
        }
        // Every turn makes the whole row cheaper, so this comes to an end.
        while (turnOnePart(order, pairCost)) Unit
        return order
    }

    /** Only the two joints at the ends of the turned part change, because the cost of a pair has no direction. */
    private fun turnOnePart(order: MutableList<Int>, pairCost: List<IntArray>): Boolean {
        fun joint(before: Int?, after: Int?) = if (before == null || after == null) 0 else pairCost[before][after]
        for (start in order.indices) {
            for (end in start + 1..order.lastIndex) {
                val before = order.getOrNull(start - 1)
                val after = order.getOrNull(end + 1)
                val now = joint(before, order[start]) + joint(order[end], after)
                val turned = joint(before, order[end]) + joint(order[start], after)
                if (turned < now) {
                    order.subList(start, end + 1).reverse()
                    return true
                }
            }
        }
        return false
    }

    private fun pairCost(a: FormSlot, b: FormSlot): Int {
        val samePerson = a.person == b.person && a.person != Person.NONE
        return (if (samePerson) SAME_PERSON_PAIR else 0) + (if (a.verbId == b.verbId) 1 else 0)
    }

    /** A correction shows the cue that went wrong, unless the filters no longer allow it. */
    private fun pronounFor(candidate: PlanCandidate, random: Random): String? {
        val options = candidate.pronouns
        if (options.isEmpty()) return null
        val repeated = candidate.lastPronoun.takeIf { candidate.state?.step == 0 && it in options }
        return repeated ?: options[random.nextInt(options.size)]
    }
}
