package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.content.BuildBlock
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.library.FormChange
import io.github.maershal.spanigation.domain.library.FormTitle
import io.github.maershal.spanigation.domain.library.INFINITIVE_ENDINGS
import io.github.maershal.spanigation.domain.library.infinitiveEnding
import io.github.maershal.spanigation.domain.library.isSeparateWord

/**
 * The likely cause of a mistake that has been graded already. It explains the grade and never changes it. Worked out
 * from the typed text only while that text is still there, so it is neither stored nor logged.
 */
sealed interface AnswerDiagnosis {
    /** Two forms of one verb that differ by nothing but the accent, e.g. *hablo* and *habló*. */
    data class AccentDistinguishesForm(val typed: String, val accent: AccentReason) : AnswerDiagnosis

    /** At least one of the two is false. */
    data class OtherFormKind(val sameTense: Boolean, val samePerson: Boolean) : AnswerDiagnosis

    /** [contrastsSerAndEstar] when one of these two verbs stands for the other. */
    data class OtherVerb(val matches: List<FormTitle>, val contrastsSerAndEstar: Boolean = false) : AnswerDiagnosis

    data class WhyAccent(val accent: AccentReason) : AnswerDiagnosis

    data class MissingReflexive(val pronoun: String) : AnswerDiagnosis

    data class WrongReflexive(val found: String, val expected: String) : AnswerDiagnosis

    data class ExtraReflexive(val found: String) : AnswerDiagnosis

    data class MissingStemChange(val from: String, val to: String) : AnswerDiagnosis

    data class MissingStemAddition(val added: String) : AnswerDiagnosis

    data class MissingSpellingChange(val from: String, val to: String) : AnswerDiagnosis

    /** The ending belongs to verbs in [otherGroup], and [lemma] is one in [ownGroup]. */
    data class WrongEndingGroup(val otherGroup: String, val lemma: String, val ownGroup: String) : AnswerDiagnosis

    data object MissingEnye : AnswerDiagnosis

    data object MissingUmlaut : AnswerDiagnosis

    data class WrongAuxiliary(val typed: String, val expected: String) : AnswerDiagnosis

    /** The form of *haber* is right, the participle is not. */
    data class WrongParticiple(val auxiliary: String) : AnswerDiagnosis

    companion object {
        /**
         * The first cause that fits, or null when none does: nothing is guessed.
         * [expected] is the accepted answer nearest to [typed], and [build] explains that very answer, if anything does.
         * [matches] are forms of the same verb that were typed instead; [otherVerbs] are such forms of other verbs, the
         * most frequent first. [mistake] is the stored grade.
         */
        fun diagnose(
            mistake: Mistake,
            typed: String,
            expected: String,
            target: FormTitle,
            matches: List<FormSlot> = emptyList(),
            otherVerbs: List<FormTitle> = emptyList(),
            build: FormBuild? = null,
        ): AnswerDiagnosis? {
            val key = answerKey(typed)
            val expectedKey = answerKey(expected)
            if (key.isEmpty() || key == expectedKey) return null
            return when (mistake) {
                Mistake.DONT_KNOW -> null
                Mistake.ACCENT -> accentReason(key, expectedKey)?.let(::WhyAccent)
                Mistake.OTHER_FORM -> otherForm(key, expectedKey, target.slot, matches)
                Mistake.OTHER -> {
                    val answers = Answers(key, expectedKey, target)
                    otherVerb(target, otherVerbs)
                        ?: answers.reflexive()
                        ?: build?.let { answers.unchanged(it) }
                        ?: answers.endingGroup()
                        ?: answers.letters()
                        ?: answers.compound()
                }
            }
        }
    }
}

/** The [word] whose accent was wrong, as it should be written. [wrongPlace] when the typed one had a mark elsewhere. */
data class AccentReason(val word: String, val rule: AccentRule, val wrongPlace: Boolean)

/** Null when the two differ by more than accents. */
private fun accentReason(key: String, expectedKey: String): AccentReason? {
    if (bare(key) != bare(expectedKey)) return null
    val (typedWord, word) = key.split(' ').zip(expectedKey.split(' ')).firstOrNull { (a, b) -> a != b } ?: return null
    return AccentReason(word, AccentRule.of(word), AccentRule.hasMark(typedWord) && AccentRule.hasMark(word))
}

private fun otherForm(key: String, expectedKey: String, target: FormSlot, matches: List<FormSlot>): AnswerDiagnosis? {
    accentReason(key, expectedKey)?.let { return AnswerDiagnosis.AccentDistinguishesForm(key, it) }
    val match = matches.singleOrNull() ?: return null
    // Impersonal forms have no person to compare.
    if (match.person == Person.NONE || target.person == Person.NONE) return null
    return AnswerDiagnosis.OtherFormKind(match.category == target.category, match.person == target.person)
}

private fun otherVerb(target: FormTitle, others: List<FormTitle>): AnswerDiagnosis? {
    val first = others.firstOrNull() ?: return null
    return AnswerDiagnosis.OtherVerb(
        matches = others.take(MAX_OTHER_VERBS),
        contrastsSerAndEstar = setOf(target.verb.lemma, first.verb.lemma) == setOf("ser", "estar"),
    )
}

/** Keys of a wrong answer and of the right one. A missing accent on top of another mistake does not hide that mistake. */
private class Answers(private val key: String, private val expectedKey: String, private val target: FormTitle) {
    private val slot get() = target.slot
    private val lemma get() = target.verb.lemma

    private fun isTyped(text: String) = bare(answerKey(text)) == bare(key)

    fun reflexive(): AnswerDiagnosis? {
        val prefix = if (slot.category == VerbCategory.PROHIBITION) "no " else ""
        if (!key.startsWith(prefix) || !expectedKey.startsWith(prefix)) return null
        val typed = bare(key.removePrefix(prefix))
        val right = bare(expectedKey.removePrefix(prefix))
        val first = typed.substringBefore(' ').takeIf { it in REFLEXIVE && ' ' in typed }
        if (target.verb.pronominal != true) {
            return first?.takeIf { typed.removePrefix("$it ") == right }?.let(AnswerDiagnosis::ExtraReflexive)
        }
        val pronoun = if (slot.person == Person.FIRST_SINGULAR) "me" else FormChange.enclitic(slot.person)
        if (right.startsWith("$pronoun ")) {
            return when {
                "$pronoun $typed" == right -> AnswerDiagnosis.MissingReflexive(pronoun)
                first != null && first != pronoun && pronoun + typed.removePrefix(first) == right ->
                    AnswerDiagnosis.WrongReflexive(first, pronoun)
                else -> null
            }
        }
        // Joined to the end: *levántate*. There *levantemos* loses its s and *levantad* its d.
        fun joins(form: String) = form + pronoun == right ||
            slot.person in FormChange.SHORTENED && form.takeLast(1) in setOf("s", "d") && form.dropLast(1) + pronoun == right
        if (joins(typed)) return AnswerDiagnosis.MissingReflexive(pronoun)
        return REFLEXIVE.find { it != pronoun && typed.endsWith(it) && joins(typed.removeSuffix(it)) }
            ?.let { AnswerDiagnosis.WrongReflexive(it, pronoun) }
    }

    /** One change of the stem or of its spelling was left out. */
    fun unchanged(build: FormBuild): AnswerDiagnosis? {
        val change = FormChange.of(slot, build)
        val endingStart = change.parts.indexOfLast { it !is BuildBlock.Add } + 1
        fun isTypedWith(index: Int, text: String) =
            isTyped(change.parts.mapIndexed { i, part -> if (i == index) text else part.output }.joinToString(""))
        val candidates = change.changed.sorted().map { it to change.parts[it] }
        for ((index, part) in candidates) {
            when (part) {
                is BuildBlock.Replace -> {
                    val isStem = FormChange.plain(part.from) to FormChange.plain(part.to) in FormChange.STEM_CHANGES
                    if (isStem && isTypedWith(index, part.from)) return AnswerDiagnosis.MissingStemChange(part.from, part.to)
                }
                is BuildBlock.Add -> {
                    val isStem = index < endingStart && !part.isSeparateWord && part.text in FormChange.STEM_ADDITIONS
                    if (isStem && isTypedWith(index, "")) return AnswerDiagnosis.MissingStemAddition(part.text)
                }
                is BuildBlock.Keep, is BuildBlock.Remove -> Unit
            }
        }
        for ((index, part) in candidates) {
            if (part is BuildBlock.Replace && part.from to part.to in FormChange.SPELLINGS && isTypedWith(index, part.from)) {
                return AnswerDiagnosis.MissingSpellingChange(part.from, part.to)
            }
            // *Oyó* has the y of *-ió* between vowels.
            if (part is BuildBlock.Add && index >= endingStart && part.text.startsWith("y") && isTypedWith(index, "i" + part.text.drop(1))) {
                return AnswerDiagnosis.MissingSpellingChange("i", "y")
            }
        }
        return null
    }

    fun endingGroup(): AnswerDiagnosis? {
        if (slot.category.usesHaber) return null
        val ownGroup = infinitiveEnding(lemma) ?: return null
        val right = bare(expectedKey)
        val pronoun = FormChange.enclitic(slot.person)
            .takeIf { slot.category == VerbCategory.COMMAND && target.verb.pronominal == true && right.endsWith(it) }.orEmpty()
        val isShortened = pronoun.isNotEmpty() && slot.person in FormChange.SHORTENED
        fun endings(group: String) =
            FormChange.regularEndings(slot, group).map { bare(if (isShortened) it.dropLast(1) else it) + pronoun }
        val own = endings(ownGroup)
        val otherGroup = (INFINITIVE_ENDINGS - ownGroup).find { group ->
            own.zip(endings(group)).any { (ending, other) -> right.endsWith(ending) && isTyped(right.removeSuffix(ending) + other) }
        }
        return otherGroup?.let { AnswerDiagnosis.WrongEndingGroup(it, lemma, ownGroup) }
    }

    fun letters(): AnswerDiagnosis? {
        fun simplified(text: String) = bare(text).replace('ñ', 'n').replace('ü', 'u')
        if (simplified(key) != simplified(expectedKey)) return null
        fun lacks(letter: Char) = key.count { it == letter } < expectedKey.count { it == letter }
        return when {
            lacks('ñ') -> AnswerDiagnosis.MissingEnye
            lacks('ü') -> AnswerDiagnosis.MissingUmlaut
            else -> null
        }
    }

    fun compound(): AnswerDiagnosis? {
        if (!slot.category.usesHaber) return null
        val pronoun = expectedKey.substringBefore(' ').takeIf { it in REFLEXIVE }?.let { "$it " }.orEmpty()
        if (!key.startsWith(pronoun)) return null
        val (typedAux, typedRest) = key.removePrefix(pronoun).splitAtSpace() ?: return null
        val (rightAux, rightRest) = expectedKey.removePrefix(pronoun).splitAtSpace() ?: return null
        val isSameRest = bare(typedRest) == bare(rightRest)
        return when {
            isSameRest && bare(typedAux) != bare(rightAux) -> AnswerDiagnosis.WrongAuxiliary(typedAux, rightAux)
            !isSameRest && typedAux == rightAux -> AnswerDiagnosis.WrongParticiple(rightAux)
            else -> null
        }
    }

    private fun String.splitAtSpace(): Pair<String, String>? =
        if (' ' in this) substringBefore(' ') to substringAfter(' ') else null
}

private fun bare(text: String): String = AnswerGrader.withoutAcute(text)

/** *Nos* before *os*, which is its ending. */
private val REFLEXIVE = listOf("me", "te", "se", "nos", "os")

private const val MAX_OTHER_VERBS = 3
