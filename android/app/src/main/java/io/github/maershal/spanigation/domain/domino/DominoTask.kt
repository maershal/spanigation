package io.github.maershal.spanigation.domain.domino

import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.learning.AnswerCheck
import io.github.maershal.spanigation.domain.learning.AnswerGrader
import io.github.maershal.spanigation.domain.learning.Grade
import io.github.maershal.spanigation.domain.learning.Mistake
import io.github.maershal.spanigation.domain.library.VerbEntry
import java.util.Random

/**
 * A word of the sentence, from [from] to [to], which are often the same. [options] are always three different words with
 * [from] among them, or none for a word that nobody could take for a personal one. So a trap looks like any other tile.
 */
data class DominoTile(
    val token: DominoToken,
    val from: String,
    val to: String,
    val options: List<String>,
    /** All right answers for a verb, and its other forms for a more exact verdict. */
    private val accepted: List<String> = listOf(to),
    private val otherForms: List<VerbForm> = emptyList(),
) {
    val mustChange: Boolean get() = answerKey(from) != answerKey(to)

    val canBeTyped: Boolean get() = token is DominoToken.Verb

    /** [word] as it stands in the sentence. The capital comes before the punctuation, because `¿me` has to become `¿Me`. */
    fun shown(word: String): String = token.prefix + capitalized(word) + token.suffix

    fun capitalized(word: String): String = if (token.isCapitalized) word.replaceFirstChar { it.titlecase() } else word

    internal fun check(word: String): Grade {
        if (token !is DominoToken.Verb) {
            return if (answerKey(word) == answerKey(to)) Grade.Hit else Grade.Miss(Mistake.OTHER)
        }
        return (AnswerGrader.check(word, accepted, otherForms) as? AnswerCheck.Graded)?.grade ?: Grade.Miss(Mistake.OTHER)
    }
}

/** What is still wrong is given by the places of tiles, never by the right words. */
sealed interface DominoCheck {
    data object AllCorrect : DominoCheck

    data class NeedsWork(
        /** Not changed yet, but they have to be. */
        val missingIndexes: List<Int>,
        /** Changed into a wrong word, or changed although they had to stay. */
        val wrongIndexes: List<Int>,
        /** Those of [wrongIndexes] where only an accent is wrong. */
        val accentIndexes: List<Int> = emptyList(),
    ) : DominoCheck
}

/** One sentence and one change of its subject. */
data class DominoTask(val templateId: String, val pair: DominoPair, val tiles: List<DominoTile>) {
    val id: String get() = "$templateId ${pair.fromLabel} ${pair.toLabel}"

    /** The whole sentence after the change. */
    val targetEs: String get() = tiles.joinToString(" ") { it.shown(it.to) }

    /** [changes] are the new words by the place of a tile. */
    fun check(changes: Map<Int, String>): DominoCheck {
        val missing = mutableListOf<Int>()
        val wrong = mutableListOf<Int>()
        val accents = mutableListOf<Int>()
        tiles.forEachIndexed { index, tile ->
            val change = changes[index]
            val grade = tile.check(change ?: tile.from)
            if (grade !is Grade.Miss) return@forEachIndexed
            if (change == null) missing += index else wrong += index
            if (change != null && grade.mistake == Mistake.ACCENT) accents += index
        }
        return if (missing.isEmpty() && wrong.isEmpty()) DominoCheck.AllCorrect else DominoCheck.NeedsWork(missing, wrong, accents)
    }

    /** One tile worth another look, a new one as long as there is any besides [marked]. Null when nothing is wrong. */
    fun hint(changes: Map<Int, String>, marked: Set<Int> = emptySet()): Int? {
        val check = check(changes) as? DominoCheck.NeedsWork ?: return null
        val places = check.missingIndexes + check.wrongIndexes
        return places.find { it !in marked } ?: places.first()
    }
}

/**
 * Puts the words of [pair] into [template]. Null when the library lacks one of its verbs, or a form of it for either
 * person: such a sentence is left out. [random] decides about the other options and their order.
 */
fun buildDominoTask(template: DominoTemplate, pair: DominoPair, verbs: Map<String, VerbEntry>, random: Random): DominoTask? {
    val tiles = template.tokens.map { token ->
        when (token) {
            is DominoToken.Fixed -> DominoTile(token, token.text, token.text, token.choices.shuffled(random))
            is DominoToken.Reflexive -> pronounTile(token, pair, random, ::reflexivePronoun)
            is DominoToken.Possessive -> pronounTile(token, pair, random) { possessivePronoun(it, token.gender, token.number) }
            is DominoToken.Verb -> verbs[token.verbId]?.let { verbTile(token, pair, it, random) } ?: return null
        }
    }
    return DominoTask(template.id, pair, tiles).takeIf { task -> task.tiles.any { it.mustChange } }
}

private val SUBJECTS = Person.entries - Person.NONE

private fun pronounTile(token: DominoToken, pair: DominoPair, random: Random, word: (Person) -> String): DominoTile {
    val from = word(pair.from)
    val to = word(pair.to)
    return DominoTile(token, from, to, checkNotNull(options(from, to, SUBJECTS.map(word), random)))
}

private fun verbTile(token: DominoToken.Verb, pair: DominoPair, entry: VerbEntry, random: Random): DominoTile? {
    val inTense = entry.forms.filter { it.slot.category == token.category }
    // Without the pronoun in front the sentence would have it twice, or lack it.
    fun lacksPronoun(person: Person) = inTense.find { it.slot.person == person }
        ?.answers?.any { !it.startsWith("${reflexivePronoun(person)} ") } != false
    if (token.stripsReflexive && (lacksPronoun(pair.from) || lacksPronoun(pair.to))) return null

    val forms = if (token.stripsReflexive) entry.forms.map { it.withoutReflexive() } else entry.forms
    val byPerson = forms.filter { it.slot.category == token.category }.associateBy { it.slot.person }
    val from = byPerson[pair.from]?.answers?.first() ?: return null
    val target = byPerson[pair.to] ?: return null
    val accepted = target.answers.map(::answerKey)
    val others = byPerson.values.map { it.answers.first() }.filter { answerKey(it) !in accepted }
    val to = target.answers.first()
    val options = options(from, to, others, random) ?: return null
    return DominoTile(token, from, to, options, target.answers, forms.filter { it.id != target.id })
}

/** [from], [to] and as many of [others] as make three different words. Null when there are too few of them. */
private fun options(from: String, to: String, others: List<String>, random: Random): List<String>? =
    (listOf(from, to) + others.shuffled(random)).distinctBy(::answerKey).take(DominoToken.OPTIONS)
        .takeIf { it.size == DominoToken.OPTIONS }?.shuffled(random)
