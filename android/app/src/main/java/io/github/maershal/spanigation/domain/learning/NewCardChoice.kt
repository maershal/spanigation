package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.content.searchKey
import kotlin.math.sqrt

/** What the choice of new forms needs to know about their verb. */
data class VerbTraits(
    /** *ir* for *ir* and *irse*, which are one verb here. Accents stay, because *sonar* is not *soñar*. */
    val root: String,
    /** *ar*, *er* or *ir*, also for *oír*. */
    val ending: String,
    val isPronominal: Boolean,
    /** The place in the ranking, or null. */
    val rank: Int?,
) {
    companion object {
        fun of(lemma: String, isPronominal: Boolean?, rank: Int?) =
            VerbTraits(
                root = answerKey(lemma).removeSuffix("se"),
                ending = searchKey(lemma).removeSuffix("se").takeLast(2),
                isPronominal = isPronominal == true,
                rank = rank,
            )
    }
}

/**
 * Chooses new forms for "Ćwicz": those of frequent verbs, in useful tenses and persons, that follow patterns the user has
 * hardly practised. A pattern met `n` times is worth `1 / (1 + n)` of a new one. The verb itself is a pattern too, because
 * otherwise *ser* and *ir* would keep coming back.
 *
 * The weights are a product decision made by eye, not a measured frequency of tenses and persons.
 */
internal object NewCardChoice {
    private const val PLACE_OF_UNRANKED = 1000

    /** Weakens the lead of the first few verbs, together with the square root. */
    private const val RANK_OFFSET = 10

    private val tenses = VerbCategory.entries.size
    private val persons = Person.entries.size

    /**
     * New cards of [pool] from the best one on, each chosen with the earlier ones already in the round. Neither the order of
     * [pool] nor a seed matters. A verb comes back only when no other is left. All cards need [PlanCandidate.verb].
     *
     * [pool] holds everything that passed the filters, also the [reviews] that open the round.
     */
    fun inOrder(pool: List<PlanCandidate>, reviews: List<PlanCandidate>): Sequence<PlanCandidate> = sequence {
        val (fresh, known) = pool.partition { it.state == null }
        if (fresh.isEmpty()) return@sequence

        val roots = numbered(pool) { it.root }
        val endings = numbered(pool) { it.ending }
        fun rootOf(card: PlanCandidate) = roots.getValue(card.traits.root)

        // Patterns are numbered block by block, so that all counts fit into one array.
        val byPerson = tenses
        val pronominal = byPerson + tenses * persons
        val byEnding = pronominal + tenses
        val byRoot = byEnding + tenses * endings.size
        fun patternsOf(card: PlanCandidate): IntArray {
            val tense = card.slot.category.ordinal
            val person = card.slot.person
            val verb = card.traits
            val ending = byEnding + tenses * endings.getValue(verb.ending) + tense
            val root = byRoot + roots.getValue(verb.root)
            return when {
                person == Person.NONE && verb.isPronominal -> intArrayOf(tense, ending, pronominal + tense, root)
                person == Person.NONE -> intArrayOf(tense, ending, root)
                else -> {
                    val withPerson = byPerson + tense * persons + person.ordinal
                    if (verb.isPronominal) intArrayOf(tense, ending, withPerson, pronominal + tense, root)
                    else intArrayOf(tense, ending, withPerson, root)
                }
            }
        }

        val met = IntArray(byRoot + roots.size)
        // The reviews of this round have a state, so they are counted here and nowhere else.
        for (card in known) for (pattern in patternsOf(card)) met[pattern]++
        val inRound = IntArray(persons)
        val isRootTaken = BooleanArray(roots.size)
        for (card in reviews) {
            inRound[card.slot.person.ordinal]++
            isRootTaken[rootOf(card)] = true
        }

        val patterns = Array(fresh.size) { patternsOf(fresh[it]) }
        val rootOfFresh = IntArray(fresh.size) { rootOf(fresh[it]) }
        val usefulness = DoubleArray(fresh.size) { usefulness(fresh[it]) }
        val isTaken = BooleanArray(fresh.size)

        fun best(withTakenRoots: Boolean): Int? {
            val variety = DoubleArray(persons) { 1.0 / (1L shl inRound[it]) }
            var best = -1
            var bestScore = 0.0
            for (index in fresh.indices) {
                if (isTaken[index] || (!withTakenRoots && isRootTaken[rootOfFresh[index]])) continue
                var novelty = 0.0
                for (pattern in patterns[index]) novelty += 1.0 / (1 + met[pattern])
                novelty /= patterns[index].size
                val score = usefulness[index] * novelty * variety[fresh[index].slot.person.ordinal]
                if (best < 0 || score > bestScore || (score == bestScore && fresh[index].item.id < fresh[best].item.id)) {
                    best = index
                    bestScore = score
                }
            }
            return best.takeIf { it >= 0 }
        }

        repeat(fresh.size) {
            val next = checkNotNull(best(withTakenRoots = false) ?: best(withTakenRoots = true))
            isTaken[next] = true
            isRootTaken[rootOfFresh[next]] = true
            inRound[fresh[next].slot.person.ordinal]++
            for (pattern in patterns[next]) met[pattern]++
            yield(fresh[next])
        }
    }

    private val PlanCandidate.traits get() = checkNotNull(verb) { "A new form is chosen by its verb" }

    private fun numbered(pool: List<PlanCandidate>, key: (VerbTraits) -> String): Map<String, Int> {
        val numbers = HashMap<String, Int>()
        for (card in pool) numbers.getOrPut(key(card.traits)) { numbers.size }
        return numbers
    }

    private fun usefulness(card: PlanCandidate): Double {
        val place = card.traits.rank ?: PLACE_OF_UNRANKED
        return sqrt(weight(card.slot.category) * weight(card.slot.person) / (place + RANK_OFFSET))
    }

    private fun weight(tense: VerbCategory): Double = when (tense) {
        VerbCategory.PRESENT -> 1.0
        VerbCategory.PRETERITE -> 0.7
        VerbCategory.PERFECT, VerbCategory.IMPERFECT -> 0.6
        VerbCategory.COMMAND -> 0.45
        VerbCategory.FUTURE, VerbCategory.GOING_TO -> 0.4
        VerbCategory.SUBJUNCTIVE_PRESENT -> 0.35
        VerbCategory.PROHIBITION, VerbCategory.CONDITIONAL, VerbCategory.PROGRESSIVE, VerbCategory.GERUND,
        VerbCategory.PARTICIPLE,
        -> 0.3
        else -> 0.2
    }

    private fun weight(person: Person): Double = when (person) {
        Person.FIRST_SINGULAR, Person.THIRD_SINGULAR, Person.NONE -> 1.0
        Person.SECOND_SINGULAR -> 0.9
        Person.THIRD_PLURAL -> 0.8
        Person.FIRST_PLURAL -> 0.7
        Person.SECOND_PLURAL -> 0.5
    }
}
