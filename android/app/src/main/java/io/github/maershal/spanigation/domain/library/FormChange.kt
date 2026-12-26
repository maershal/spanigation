package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.content.BuildBlock
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import java.text.Normalizer

/**
 * How far a form is from the regular pattern of its tense, from the smallest difference to the largest. The names are stored
 * with filters, so they must never change.
 */
enum class ChangeKind {
    REGULAR,

    /** The same letters with another accent, e.g. *confío*. */
    ACCENT,

    /** Other letters for the same sound, e.g. *busqué*, *leyó*. */
    SPELLING,

    /** One of the frequent changes in the stem, e.g. *puedo*, *tengo*. */
    STEM,

    /** A stem or an ending of its own, e.g. *tuve*, *di*. */
    IRREGULAR,
}

/**
 * What an explanation shows, worked out from its blocks alone, so nothing is claimed that they do not say.
 * [parts] are the blocks with every replacement cut down to the letters that differ: *ten → tuv* is *t*, *en → uv*.
 * [changed] are the indexes of parts that depart from the regular pattern.
 * [stemTags] name the frequent changes of the stem without accents, e.g. *e->ie* in *pienso* and *+g* in *tengo*.
 */
data class FormChange(
    val kind: ChangeKind,
    val parts: List<BuildBlock>,
    val changed: Set<Int>,
    val stemTags: Set<String> = emptySet(),
) {
    /**
     * Equal for forms of one person and tense that are built in the same way, e.g. *tengo* and *salgo*. What is taken
     * off the infinitive does not count, because *-er* and *-ir* often lead to the same ending.
     */
    val pattern: List<BuildBlock>
        get() = parts.filterNot { it is BuildBlock.Keep || it is BuildBlock.Remove || it.isSeparateWord }

    /** The same way with one [HIDDEN] for every part that is not in the infinitive: *cons · e → ? · gu − ir + ?*. */
    fun withoutResult(): FormChange = copy(
        parts = parts.map { part ->
            when (part) {
                is BuildBlock.Add -> BuildBlock.Add(if (part.isSeparateWord) "$HIDDEN " else HIDDEN)
                is BuildBlock.Replace -> BuildBlock.Replace(part.from, HIDDEN)
                is BuildBlock.Keep, is BuildBlock.Remove -> part
            }
        },
    )

    companion object {
        const val HIDDEN = "?"

        internal val SPELLINGS =
            setOf("c" to "qu", "g" to "gu", "z" to "c", "g" to "j", "gu" to "g", "gu" to "gü", "c" to "z", "qu" to "c")
        internal val STEM_CHANGES =
            setOf("e" to "ie", "o" to "ue", "e" to "i", "u" to "ue", "o" to "u", "o" to "hue", "i" to "ie", "c" to "zc", "c" to "g")
        internal val STEM_ADDITIONS = setOf("g", "ig", "y", "e")

        fun of(slot: FormSlot, build: FormBuild): FormChange {
            val hasEnclitic = slot.category == VerbCategory.COMMAND && build.input.endsWith("se")
            // *Soy* is not *s* and *oy*: letters shared by chance say nothing about a form that is another word.
            val parts = if (isAnotherWord(slot, build, hasEnclitic)) build.blocks else build.blocks.flatMap(::narrowed)
            // Everything added after the last letter that comes from the infinitive.
            val endingStart = parts.indexOfLast { it !is BuildBlock.Add } + 1
            val changes = buildMap {
                parts.forEachIndexed { index, part ->
                    val kind = when {
                        part is BuildBlock.Replace -> {
                            val before = parts.take(index).joinToString("") { it.output }
                            // Without the pronoun, because the o of *vestíos* is not a part of the verb.
                            val after = parts.drop(index + 1).joinToString("") { it.output }
                                .removeSuffix(if (hasEnclitic) enclitic(slot.person) else "")
                            part.kind(isMovedByPronoun = hasEnclitic && !part.splitsDiphthong(before, after))
                        }
                        part is BuildBlock.Add && index < endingStart && !part.isSeparateWord ->
                            if (part.text in STEM_ADDITIONS) ChangeKind.STEM else ChangeKind.IRREGULAR
                        else -> null
                    }
                    if (kind != null) put(index, kind)
                }
            }
            val stemTags = changes.filterValues { it == ChangeKind.STEM }.keys.mapNotNullTo(mutableSetOf()) { index ->
                when (val part = parts[index]) {
                    is BuildBlock.Replace -> "${plain(part.from)}->${plain(part.to)}"
                    is BuildBlock.Add -> "+${part.text}"
                    is BuildBlock.Keep, is BuildBlock.Remove -> null
                }
            }
            // An unusual ending of an unusual stem, as in *tuve*, belongs to that stem and is not marked on its own.
            if (changes.values.any { it == ChangeKind.IRREGULAR }) {
                return FormChange(ChangeKind.IRREGULAR, parts, changes.keys, stemTags)
            }
            val ending = endingKind(slot, build.input, parts.take(endingStart), parts.drop(endingStart), hasEnclitic)
            val endingParts = if (ending == ChangeKind.REGULAR) emptySet() else (endingStart..<parts.size).toSet()
            return FormChange((changes.values + ending).max(), parts, changes.keys + endingParts, stemTags)
        }

        /** The whole infinitive is replaced and at most a pronoun is added: *ser → soy*, *me + ir → voy − se*. */
        private fun isAnotherWord(slot: FormSlot, build: FormBuild, hasEnclitic: Boolean): Boolean {
            // Participles keep showing what they share with the infinitive: *h · acer → echo*.
            if (slot.category.usesHaber || slot.category == VerbCategory.PARTICIPLE) return false
            val enclitic = if (hasEnclitic) enclitic(slot.person) else null
            val rest = build.blocks.filterNot { it is BuildBlock.Remove || it.isSeparateWord || (it is BuildBlock.Add && it.text == enclitic) }
            return (rest.singleOrNull() as? BuildBlock.Replace)?.from == build.input.removeSuffix("se")
        }

        /** Nothing is cut when one side would be left empty: *e → ie* says more than an added *i*. */
        internal fun narrowed(block: BuildBlock): List<BuildBlock> {
            if (block !is BuildBlock.Replace) return listOf(block)
            val common = block.from.commonPrefixWith(block.to)
            val from = block.from.removePrefix(common)
            val to = block.to.removePrefix(common)
            return when {
                common.isEmpty() || to.isEmpty() -> listOf(block)
                from.isNotEmpty() -> listOf(BuildBlock.Keep(common), BuildBlock.Replace(from, to))
                // *tra → traj*, but *g → gu* stays one change of spelling.
                common.length > 1 -> listOf(BuildBlock.Keep(common), BuildBlock.Add(to))
                else -> listOf(block)
            }
        }

        /** The accent of *reúnete* is there without the pronoun too: *reúne*. The one of *dúchate* is not. */
        private fun BuildBlock.Replace.splitsDiphthong(before: String, after: String) =
            to in setOf("í", "ú") && (plain(before.takeLast(1)) in STRONG_VOWELS || plain(after.take(1)) in STRONG_VOWELS)

        private val STRONG_VOWELS = setOf("a", "e", "o")

        private fun BuildBlock.Replace.kind(isMovedByPronoun: Boolean): ChangeKind {
            val change = plain(from) to plain(to)
            return when {
                // The pronoun in *levántate* moves the written accent of every verb.
                change.first == change.second -> if (isMovedByPronoun) ChangeKind.REGULAR else ChangeKind.ACCENT
                from to to in SPELLINGS -> ChangeKind.SPELLING
                change in STEM_CHANGES -> ChangeKind.STEM
                else -> ChangeKind.IRREGULAR
            }
        }

        private fun endingKind(
            slot: FormSlot,
            infinitive: String,
            before: List<BuildBlock>,
            added: List<BuildBlock>,
            hasEnclitic: Boolean,
        ): ChangeKind {
            val group = plain(infinitive.removeSuffix("se")).takeLast(2)
            // In *hablad* only the r goes away, so the vowel left in the stem belongs to the ending.
            val keepsVowel = before.filterIsInstance<BuildBlock.Remove>().firstOrNull()?.text == "r"
            val written = (if (keepsVowel) group.dropLast(1) else "") + added.joinToString("") { it.output }
            val regular = regularEndings(slot, group).ifEmpty { return ChangeKind.REGULAR }
            val ending = if (hasEnclitic) written.removeSuffix(enclitic(slot.person)) else written
            // Before a pronoun *levantemos* loses its last s and *levantad* its d.
            val expected = regular.map { if (hasEnclitic && slot.person in SHORTENED) it.dropLast(1) else it }
            // The i of *ri-* takes the place of the one in the ending: *rio*.
            val joined = if (plain(before.joinToString("") { it.output }).endsWith("i")) expected.map { it.removePrefix("i") } else emptyList()
            val all = expected + joined
            return when {
                ending in all -> ChangeKind.REGULAR
                all.any { plain(it) == plain(ending) } -> if (hasEnclitic) ChangeKind.REGULAR else ChangeKind.ACCENT
                ending.startsWith("y") && all.any { plain(it) == "i" + plain(ending).drop(1) } -> ChangeKind.SPELLING
                else -> ChangeKind.IRREGULAR
            }
        }

        internal val SHORTENED = setOf(Person.FIRST_PLURAL, Person.SECOND_PLURAL)

        internal fun enclitic(person: Person) = when (person) {
            Person.SECOND_SINGULAR -> "te"
            Person.FIRST_PLURAL -> "nos"
            Person.SECOND_PLURAL -> "os"
            else -> "se"
        }

        /** Empty for constructions that end with a whole infinitive. */
        internal fun regularEndings(slot: FormSlot, group: String): List<String> {
            fun six(ar: String, er: String, ir: String = er): List<String> {
                val endings = when (group) {
                    "ar" -> ar
                    "er" -> er
                    else -> ir
                }
                return listOf(endings.split(" ")[slot.person.ordinal])
            }
            val presentSubjunctive = { six("e es e emos éis en", "a as a amos áis an") }
            return when (slot.category) {
                VerbCategory.PRESENT -> six("o as a amos áis an", "o es e emos éis en", "o es e imos ís en")
                VerbCategory.PRETERITE -> six("é aste ó amos asteis aron", "í iste ió imos isteis ieron")
                VerbCategory.IMPERFECT -> six("aba abas aba ábamos abais aban", "ía ías ía íamos íais ían")
                VerbCategory.FUTURE -> six("é ás á emos éis án", "é ás á emos éis án")
                VerbCategory.CONDITIONAL -> six("ía ías ía íamos íais ían", "ía ías ía íamos íais ían")
                VerbCategory.SUBJUNCTIVE_PRESENT, VerbCategory.PROHIBITION -> presentSubjunctive()
                VerbCategory.SUBJUNCTIVE_IMPERFECT ->
                    six("ara aras ara áramos arais aran", "iera ieras iera iéramos ierais ieran") +
                        six("ase ases ase ásemos aseis asen", "iese ieses iese iésemos ieseis iesen")
                VerbCategory.COMMAND -> when (slot.person) {
                    Person.SECOND_SINGULAR -> listOf(if (group == "ar") "a" else "e")
                    Person.SECOND_PLURAL -> listOf(group.dropLast(1) + "d")
                    else -> presentSubjunctive()
                }
                VerbCategory.GERUND, VerbCategory.PROGRESSIVE -> listOf(if (group == "ar") "ando" else "iendo")
                VerbCategory.GOING_TO, VerbCategory.JUST_DONE -> emptyList()
                VerbCategory.PARTICIPLE -> listOf(if (group == "ar") "ado" else "ido")
                else -> {
                    check(slot.category.usesHaber)
                    listOf(if (group == "ar") "ado" else "ido")
                }
            }
        }

        /** Without accents, but *ñ* stays a letter of its own. */
        internal fun plain(text: String) =
            Normalizer.normalize(text.replace("ñ", "\u0000"), Normalizer.Form.NFD).replace(MARKS, "").replace("\u0000", "ñ")

        private val MARKS = Regex("\\p{Mn}+")
    }
}

/** A pronoun, a form of *haber* or *no* in front of the form: a word of its own rather than a change. */
val BuildBlock.isSeparateWord: Boolean get() = this is BuildBlock.Add && text.endsWith(' ')
