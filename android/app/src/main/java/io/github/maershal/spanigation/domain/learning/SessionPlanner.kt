package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.library.isMixed
import java.time.LocalDate
import java.util.Random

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
)

/** Everything the plan depends on. Equal requests give equal plans, whatever the order of [candidates]. */
data class PlanRequest(
    val kind: ItemKind,
    val candidates: List<PlanCandidate>,
    val correctionsOnly: Boolean,
    val today: LocalDate,
    val seed: Long,
    val version: Int = SessionPlanner.VERSION,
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
    /** Stored with every round. Raise it when the same request could give a different plan. */
    const val VERSION = 1

    /** Ordering checks every subset and [REPEATED_VERB] relies on this limit, so do not simply raise it. */
    const val MAX_QUESTIONS = 10

    /** More than any possible gain in balance of persons: the sum of squares is at most 10² = 100. */
    private const val REPEATED_VERB = 101

    /** More than any possible number of neighbouring pairs of the same verb. */
    private const val SAME_PERSON_PAIR = 100

    private val queueOrder = compareBy<PlanCandidate>(
        { it.state?.dueDay },
        { it.state?.step != 0 },
        { it.state?.lastSeq },
        { it.item.id },
    )

    /** At most [MAX_QUESTIONS] different items; fewer, or none, when the filters leave no more. */
    fun plan(request: PlanRequest): List<PlannedQuestion> {
        require(request.version == VERSION) { "Unsupported planner version ${request.version}" }
        require(request.candidates.all { it.item.kind == request.kind }) { "Candidates of another kind" }

        // The algorithms of Random and shuffled are documented, so a seed means the same on every device.
        val random = Random(request.seed)
        val pool = request.candidates.sortedBy { it.item.id }.shuffled(random)
        val byStatus = pool.groupBy { ReviewSchedule.status(it.state, request.today) }
        fun having(status: ReviewStatus) = byStatus[status].orEmpty()

        val waiting = having(ReviewStatus.TO_FIX) + if (request.correctionsOnly) emptyList() else having(ReviewStatus.DUE)
        var chosen = firstInQueue(waiting).map { Choice(it) }
        if (request.kind == ItemKind.EXERCISE) chosen = withOtherSentences(chosen, pool, request.today)
        if (!request.correctionsOnly) {
            // A new sentence may already be in the plan as a substitute.
            val taken = chosen.mapTo(mutableSetOf()) { it.candidate.item }
            val fresh = having(ReviewStatus.NEW).filter { it.item !in taken }
            chosen = chosen + pickNew(chosen.map { it.candidate.slot }, fresh).map { Choice(it) }
        }
        return arrange(chosen.shuffled(random)).map { (candidate, substituteFor) ->
            PlannedQuestion(candidate.item, candidate.slot, candidate.revision, pronounFor(candidate, random), substituteFor)
        }
    }

    /**
     * Whether an ordinary round planned now can hold several verbs and several persons, found without planning it.
     * [plan] puts the number of verbs first, so another person counts only if it costs no verb. The one case in which
     * the seed decides is a tie between an impersonal form and another person; the answer is then true.
     */
    fun willNextRoundBeMixed(candidates: List<PlanCandidate>, today: LocalDate): Boolean {
        val byStatus = candidates.groupBy { ReviewSchedule.status(it.state, today) }
        val fixed = firstInQueue(byStatus[ReviewStatus.TO_FIX].orEmpty() + byStatus[ReviewStatus.DUE].orEmpty()).map { it.slot }
        // A sentence that stands in for a failed one has the same target, so it changes neither verbs nor persons.
        val fresh = byStatus[ReviewStatus.NEW].orEmpty().map { it.slot }
        val free = MAX_QUESTIONS - fixed.size
        if (free == 0 || fresh.isEmpty()) return isMixed(fixed)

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

    private fun List<FormSlot>.persons(): Set<Person> = mapTo(mutableSetOf()) { it.person } - Person.NONE

    private fun firstInQueue(waiting: List<PlanCandidate>) = waiting.sortedWith(queueOrder).take(MAX_QUESTIONS)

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
     * Fills the free places: first as many different verbs in the whole round as possible, then persons as
     * even as possible. Solved as a flow source → verb → person → sink, because picking cards one by one
     * can waste the only verb that has some person. [fresh] is in seed order, which settles ties.
     */
    private fun pickNew(fixed: List<FormSlot>, fresh: List<PlanCandidate>): List<PlanCandidate> {
        val free = MAX_QUESTIONS - fixed.size
        if (free == 0 || fresh.isEmpty()) return emptyList()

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
            flow.addEdge(source, node, capacity = free, cost = REPEATED_VERB)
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
     * Fewest neighbours with the same person, then fewest with the same verb. Remembers the best result for
     * every set of remaining cards and previous card; ties go to the card that comes first in [cards].
     */
    private fun arrange(cards: List<Choice>): List<Choice> {
        if (cards.isEmpty()) return cards
        val size = cards.size
        val all = (1 shl size) - 1
        val pairCost = List(size) { a -> IntArray(size) { b -> pairCost(cards[a].candidate.slot, cards[b].candidate.slot) } }
        // Indexed by the remaining cards and the previous one. Smaller sets have smaller numbers.
        val best = Array(all + 1) { IntArray(size) }
        fun costAfter(previous: Int?, next: Int, remaining: Int) =
            (if (previous == null) 0 else pairCost[previous][next]) + best[remaining and (1 shl next).inv()][next]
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
                add(cards[next])
                remaining = remaining and (1 shl next).inv()
                previous = next
            }
        }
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
