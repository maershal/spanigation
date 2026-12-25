package io.github.maershal.spanigation.domain.grammar

import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.ContentTrust

/**
 * One topic of grammar in Polish, e.g. *ser* and *estar*. It comes with the app and never changes on the phone.
 * [relatedVerbs] are IDs, of which the library may lack some.
 */
data class GrammarGuide(
    val id: String,
    val titlePl: String,
    val summaryPl: String,
    val level: Level,
    val relatedVerbs: List<String>,
    val relatedCategories: List<VerbCategory>,
    val sections: List<GrammarSection>,
    val trust: ContentTrust,
    /** The group, sign and place of the guide on the shelf, if its file names them. See [GuideCatalog.metaOf]. */
    val topic: GuideTopic? = null,
    val icon: GuideIcon? = null,
    /** Words that lead to the guide besides its own texts. */
    val keywords: List<String> = emptyList(),
    val order: Int? = null,
) {
    init {
        require(titlePl.isNotBlank() && summaryPl.isNotBlank()) { "$id has no title or summary" }
        require(sections.isNotEmpty() && sections.map { it.id }.toSet().size == sections.size) { "$id has wrong sections" }
        require(blocks.count { it is GrammarBlock.InlineQuizRef } <= 1) { "$id has more than one quiz" }
        require(keywords.all { it.isNotBlank() }) { "$id has a blank keyword" }
    }

    val blocks: List<GrammarBlock> get() = sections.flatMap { it.blocks }

    val quiz: GrammarBlock.InlineQuizRef? get() = blocks.filterIsInstance<GrammarBlock.InlineQuizRef>().singleOrNull()

    /** The only texts that may be read aloud. */
    val audible: Set<String>
        get() = blocks.flatMapTo(mutableSetOf()) { block ->
            when (block) {
                is GrammarBlock.ExampleList -> block.items.map { it.es }
                is GrammarBlock.TimeSlider -> block.scenes.flatMap { scene -> scene.variants.map { it.example.es } }
                else -> emptyList()
            }
        }
}

data class GrammarSection(val id: String, val titlePl: String, val blocks: List<GrammarBlock>) {
    init {
        require(titlePl.isNotBlank() && blocks.isNotEmpty()) { "Section $id is empty" }
    }
}

/** A piece of a Polish text. Spanish pieces are marked, so that a screen reader changes its voice. */
data class TextSpan(val text: String, val isSpanish: Boolean = false, val isBold: Boolean = false) {
    init {
        require(text.isNotEmpty()) { "An empty piece of text" }
    }
}

sealed interface GrammarBlock {
    data class Prose(val text: List<TextSpan>) : GrammarBlock {
        init {
            require(text.isNotEmpty()) { "An empty paragraph" }
        }
    }

    /** Every row has a cell for each of the [headers]. */
    data class ComparisonTable(val headers: List<List<TextSpan>>, val rows: List<List<List<TextSpan>>>) : GrammarBlock {
        init {
            require(headers.size >= 2 && rows.isNotEmpty()) { "A table with nothing to compare" }
            require(rows.all { it.size == headers.size } && (rows + listOf(headers)).flatten().all { it.isNotEmpty() }) { "A table with a hole" }
        }
    }

    data class Callout(val kind: CalloutKind, val titlePl: String, val body: List<TextSpan>) : GrammarBlock {
        init {
            require(titlePl.isNotBlank() && body.isNotEmpty()) { "An empty callout" }
        }
    }

    data class ExampleList(val items: List<GrammarExample>) : GrammarBlock {
        init {
            require(items.isNotEmpty()) { "No examples" }
        }
    }

    /**
     * Sentences about the topic for a short quiz. The library has them only once their pack is imported.
     * [verbChoice] are the infinitives shown together instead of the right one, when choosing the verb is the point.
     */
    data class InlineQuizRef(
        val titlePl: String,
        val topic: String,
        val exerciseIds: List<String>,
        val verbChoice: List<String> = emptyList(),
    ) : GrammarBlock {
        init {
            require(titlePl.isNotBlank() && topic.isNotBlank() && exerciseIds.isNotEmpty()) { "An empty quiz" }
        }
    }

    /** Scenes in which moving an event along a time axis changes the tense of the sentence. */
    data class TimeSlider(val scenes: List<TimelineScene>) : GrammarBlock {
        init {
            require(scenes.isNotEmpty() && scenes.map { it.id }.toSet().size == scenes.size) { "Wrong scenes" }
        }
    }

    /** The way to another guide, after a sentence saying why. */
    data class CrossLink(val guideId: String, val text: List<TextSpan>) : GrammarBlock
}

enum class CalloutKind { TRAP, TIP, CONTRAST }

/** The phrase to notice in [es] stands at [highlightStart] until [highlightEnd], exclusive. */
data class GrammarExample(val es: String, val highlightStart: Int, val highlightEnd: Int, val pl: String, val whyPl: String) {
    init {
        require(highlightStart in 0..<highlightEnd && highlightEnd <= es.length) { "Wrong highlight: $es" }
        require(pl.isNotBlank() && whyPl.isNotBlank()) { "No meaning or reason: $es" }
    }

    val highlight: String get() = es.substring(highlightStart, highlightEnd)
}

/** Where an event lies against the moment that a scene refers to. */
enum class TimePosition { BEFORE, DURING, AFTER }

/** The sentence for one position of the event. */
data class TimelineVariant(val labelPl: String, val example: GrammarExample) {
    init {
        require(labelPl.isNotBlank()) { "No name of a position: ${example.es}" }
    }
}

/** One event and one moment. The moment lies half way between the second and the third of the [axisLabels]. */
data class TimelineScene(
    val id: String,
    val titlePl: String,
    val anchorLabelPl: String,
    val eventLabelPl: String,
    val axisLabels: List<String>,
    val before: TimelineVariant,
    val during: TimelineVariant,
    val after: TimelineVariant,
) {
    init {
        require(listOf(id, titlePl, anchorLabelPl, eventLabelPl).all { it.isNotBlank() }) { "Scene $id lacks a text" }
        require(axisLabels.size == 4 && axisLabels.all { it.isNotBlank() }) { "Scene $id has a wrong axis" }
        require(variants.map { it.example.es }.toSet().size == variants.size) { "Scene $id repeats a sentence" }
    }

    /** From the earliest to the latest, as in [TimePosition]. */
    val variants: List<TimelineVariant> get() = listOf(before, during, after)

    fun variant(position: TimePosition): TimelineVariant = when (position) {
        TimePosition.BEFORE -> before
        TimePosition.DURING -> during
        TimePosition.AFTER -> after
    }
}

/**
 * Hashes of the exact texts of guides approved by the owner after a clean spanish-checker report, by guide ID. Any other
 * text is shown as a draft. As with APPROVED_LIBRARY, never copy a hash here without the owner's consent to that text.
 */
val APPROVED_GUIDES: Map<String, String> = mapOf(
    "ser-vs-estar" to "efa29607d0cdfe06800ced2f074e5ea28361066312397062ca7b02a0c281193f",
    "por-vs-para" to "b44193989ab7d397abb0588554c0dded35e3afaf7ff1e5405ea639a04eaf1e86",
    "subjuntivo" to "1395bc2e50c987f6a77d1c5c91b5682cac11933f1eefe804cdf32fdd27268905",
    "indefinido-vs-imperfecto" to "76a2c7eec74401c9148c1ccc1856b3923f4a65b1367f116e0ce78f29f6c5bc35",
    "imperativo-zaimki" to "debe3043e3b4b75480adf135942163bc866b6cec03978c53061d6d3aca664065",
    "rzeczowniki-rodzaj-liczba" to "3f60fa6fe8b5396e950a47d805401cf27c5b9924a7ecf5ab5d0d185ac4191322",
    "zaimki-osobowe-i-ty" to "b417e46641a4c0847fddc68f09530d28d9762f75070e83c32158db49c15c5925",
    "przymiotniki-i-stopniowanie" to "8d6775d692bf988632b05f3774a40dea5b8c0f589d86de2354df69b90cb636ac",
    "pytania-i-przeczenia" to "b87d04b64c79a6bef46a5a5669a6de8daa9a8f28f809e519587df56337af1872",
    "przyimki-podstawowe" to "fb38112ac74c30244ab71a4eac9cdf0691a75cae65c839a0873618b615f288aa",
    "alfabet-sylaby-akcent" to "a958fa44f34f739d334051d162f87eccd7a483592a52a7c75bdbf1a51135c848",
    "gustar-i-podobne" to "fe9f376ebffe2e15ce95454ef0e874451d6295aa3800cb19ee1cba88c595c369",
    "zaimki-lo-la-le" to "9694cf23c8a2aacc240ba73268bcf00df944298b80da426324e27ba3dbe0b76b",
    "od-kiedy-hace-desde" to "efc3932108b78e7dbcc914ee536fab42edaeeaf10ecd8433b18e5883fd49a647",
    "falszywi-przyjaciele" to "5380bbc0b9780b76908053e22df7ed8f0adf9cc7022483873be21551215a8238",
    "saber-vs-conocer" to "2ccf85f35ff401ac94ba0232fa3b34e51658901a1fa38acb9fac8221a2278879",
    "rozne-znaczenia-se" to "ff52e8124bde6b08d7688d05855bae8024ad5c6fea340c1f90857901ca08c439",
    "zdania-z-si" to "b20cfa7ec8b799182a51f5ed5eac0e073acdf160bcce20da4da511f803e4694e",
    "czasowniki-z-przyimkami" to "8cf1b296a854199137257910d0bf06be037586fef8b977ece2833a797f3ede27",
    "muy-czy-mucho" to "6e594aa88c0ebc68d5299b173391d2946edce3120e8407726c0961b38bd8217d",
)
