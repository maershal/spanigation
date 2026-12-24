package io.github.maershal.spanigation.domain.content

/** Teaching content of one pack. All text is in Unicode NFC; record order is kept. */
data class ContentPack(
    val id: String,
    val titlePl: String,
    val source: String,
    val verbs: List<Verb> = emptyList(),
    val forms: List<VerbForm> = emptyList(),
    val exercises: List<Exercise> = emptyList(),
    val notes: List<CategoryNote> = emptyList(),
    val builds: List<FormBuild> = emptyList(),
    val notApplicable: List<NotApplicable> = emptyList(),
    val examples: List<VerbExample> = emptyList(),
)

/** A null [rank], [regularity] or [pronominal] means "not stated", never a default value. */
data class Verb(
    val id: String,
    val lemma: String,
    val pl: String,
    val rank: Int? = null,
    val regularity: Regularity? = null,
    val pronominal: Boolean? = null,
)

enum class Regularity(val code: String) {
    REGULAR("regular"),
    IRREGULAR("irregular");

    companion object {
        fun fromCode(code: String): Regularity? = entries.find { it.code == code }
    }
}

/** [answers] is never empty; the first one is shown, all of them are correct. */
data class VerbForm(val id: String, val slot: FormSlot, val answers: List<String>)

enum class Level { A1, A2, B1, B2, C1, C2 }

/** [sentenceEs] has exactly one [GAP]. The first of [formIds] is the target, the rest are accepted alternatives. */
data class Exercise(
    val id: String,
    val level: Level,
    val topic: String,
    val formIds: List<String>,
    val sentenceEs: String,
    val pl: String,
    val whyPl: String,
) {
    companion object {
        const val GAP = "___"
    }
}

/** A complete sentence. The [answer] stays apart from the rest, so that a screen can mark it. */
data class FilledSentence(val before: String, val answer: String, val after: String) {
    val text: String get() = before + answer + after

    companion object {
        /** Answers are stored in small letters, so one that opens a sentence gets a capital here. */
        fun of(sentence: String, answer: String): FilledSentence {
            val (before, after) = sentence.split(Exercise.GAP, limit = 2)
            val previous = before.trimEnd { it.isWhitespace() || it in OPENING_MARKS }.lastOrNull()
            val opens = previous == null || previous in SENTENCE_ENDS
            return FilledSentence(before, if (opens) answer.replaceFirstChar { it.titlecase() } else answer, after)
        }

        private const val OPENING_MARKS = "¿¡«\"“—–"
        private const val SENTENCE_ENDS = ".!?"
    }
}

data class CategoryNote(
    val category: VerbCategory,
    val meaningPl: String,
    val cuesPl: String,
    val pitfallPl: String,
    val contrastPl: String,
    val examples: List<NoteExample>,
)

data class NoteExample(val es: String, val pl: String, val whyPl: String)

/** Explains how one [answer] of a form is made from the infinitive. */
data class FormBuild(val formId: String, val answer: String, val rulePl: String, val blocks: List<BuildBlock>) {
    /** What the blocks take in; must equal the lemma. */
    val input: String get() = normalizeNfc(blocks.joinToString("") { it.input })

    /** What the blocks produce; must equal [answer]. */
    val output: String get() = normalizeNfc(blocks.joinToString("") { it.output })
}

sealed interface BuildBlock {
    val input: String
    val output: String

    data class Keep(val text: String) : BuildBlock {
        override val input get() = text
        override val output get() = text
    }

    data class Remove(val text: String) : BuildBlock {
        override val input get() = text
        override val output get() = ""
    }

    data class Add(val text: String) : BuildBlock {
        override val input get() = ""
        override val output get() = text
    }

    data class Replace(val from: String, val to: String) : BuildBlock {
        override val input get() = from
        override val output get() = to
    }
}

enum class ExampleRegister(val code: String) {
    NEUTRAL("neutral"),
    COLLOQUIAL("colloquial"),
    FORMAL("formal");

    companion object {
        fun fromCode(code: String): ExampleRegister? = entries.find { it.code == code }
    }
}

/**
 * A complete sentence with one [answer] of a form. It is shown and read aloud, but never asked about or graded.
 * The form stands in [es] from [targetStart] up to [targetEnd], counted in code points and not in UTF-16 units.
 */
data class VerbExample(
    val id: String,
    val verbId: String,
    val formId: String,
    val answer: String,
    val es: String,
    val pl: String,
    val targetStart: Int,
    val targetEnd: Int,
    val register: ExampleRegister? = null,
    val whyPl: String? = null,
) {
    /** The place of the form in UTF-16 units, or null when it is not there. Only case and spaces may differ. */
    val target: IntRange?
        get() {
            if (targetStart < 0 || targetStart >= targetEnd || targetEnd > es.codePointCount(0, es.length)) return null
            val range = es.offsetByCodePoints(0, targetStart) until es.offsetByCodePoints(0, targetEnd)
            return range.takeIf { answerKey(es.substring(it)) == answerKey(answer) }
        }
}

/** A confirmed gap in the conjugation table, not merely a missing answer. */
data class NotApplicable(val slot: FormSlot, val reasonPl: String)
