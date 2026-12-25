package io.github.maershal.spanigation.domain.grammar

import io.github.maershal.spanigation.domain.content.Level

/** Groups of guides in display order. */
enum class GuideTopic(val code: String, val isFeatured: Boolean = false) {
    VERBS("verbs", isFeatured = true),
    NOUNS("nouns"),
    PRONOUNS("pronouns"),
    ADJECTIVES("adjectives"),
    PREPOSITIONS("prepositions"),
    SENTENCE("sentence");

    companion object {
        fun fromCode(code: String): GuideTopic? = entries.find { it.code == code }
    }
}

/** What the sign of a guide stands for. The screen decides how it is drawn. */
enum class GuideIcon(val code: String) {
    BALANCE("balance"),
    TIMELINE("timeline"),
    MOOD("mood"),
    COMMAND("command"),
    ARROW("arrow"),
    TAG("tag"),
    PERSON("person"),
    SCALE("scale"),
    QUESTION("question"),
    SOUND("sound"),
    QUOTE("quote"),
    BOOK("book");

    companion object {
        fun fromCode(code: String): GuideIcon? = entries.find { it.code == code }
    }
}

/** The place of a guide on the shelf. Within a group a lower [order] comes first. */
data class GuideMeta(
    val topic: GuideTopic,
    val icon: GuideIcon,
    val keywords: List<String> = emptyList(),
    val order: Int = Int.MAX_VALUE,
)

enum class GuideGrouping { BY_TOPIC, BY_LEVEL }

enum class GuideLevelBand {
    ALL, A1_A2, B1, B2;

    /** The last band takes everything above it too, so that no guide is out of reach. */
    fun matches(level: Level): Boolean = when (this) {
        ALL -> true
        A1_A2 -> level <= Level.A2
        B1 -> level == Level.B1
        B2 -> level >= Level.B2
    }
}

/** Where each guide belongs. Groups without any guide are never returned. */
object GuideCatalog {
    /**
     * For guides whose files do not say it themselves. Kept here, as the cues of quizzes are, because any change of an
     * approved file would need a new approval of the owner. An entry without a file shows nothing.
     */
    val DEFAULTS: Map<String, GuideMeta> = mapOf(
        "ser-vs-estar" to GuideMeta(
            GuideTopic.VERBS, GuideIcon.BALANCE, listOf("być", "cecha", "stan", "miejsce", "zawód"), order = 10,
        ),
        "indefinido-vs-imperfecto" to GuideMeta(
            GuideTopic.VERBS, GuideIcon.TIMELINE, listOf("przeszły", "czas przeszły", "aspekt", "tło", "wydarzenie"), order = 20,
        ),
        "subjuntivo" to GuideMeta(
            GuideTopic.VERBS, GuideIcon.MOOD,
            listOf("tryb łączący", "indicativo", "que", "wątpliwość", "życzenie", "emocje"), order = 30,
        ),
        "imperativo-zaimki" to GuideMeta(
            GuideTopic.VERBS, GuideIcon.COMMAND,
            listOf("rozkaz", "zakaz", "tryb rozkazujący", "zaimek", "me", "te", "lo", "se", "os"), order = 40,
        ),
        "mowa-zalezna" to GuideMeta(
            GuideTopic.VERBS, GuideIcon.QUOTE,
            listOf("dijo que", "następstwo czasów", "cofanie czasu", "cytat", "relacja"), order = 50,
        ),
        "rodzajniki" to GuideMeta(
            GuideTopic.NOUNS, GuideIcon.TAG,
            listOf("rodzajnik", "un", "una", "el", "la", "los", "las", "określony", "nieokreślony", "brak rodzajnika"), order = 20,
        ),
        "por-vs-para" to GuideMeta(
            GuideTopic.PREPOSITIONS, GuideIcon.ARROW,
            listOf("przyimek", "przyimki", "dla", "na", "przez", "cel", "powód"), order = 20,
        ),
    )

    private val UNKNOWN = GuideMeta(GuideTopic.SENTENCE, GuideIcon.BOOK)

    fun hasExplicitTopic(guide: GrammarGuide): Boolean = guide.topic != null || guide.id in DEFAULTS

    /** What the file of the guide says comes before [DEFAULTS]. */
    fun metaOf(guide: GrammarGuide): GuideMeta {
        val default = DEFAULTS[guide.id] ?: UNKNOWN
        return GuideMeta(
            topic = guide.topic ?: default.topic,
            icon = guide.icon ?: default.icon,
            keywords = guide.keywords.ifEmpty { default.keywords },
            order = guide.order ?: default.order,
        )
    }

    fun sectionCount(guide: GrammarGuide): Int = guide.sections.size

    fun groupByTopic(guides: List<GrammarGuide>): Map<GuideTopic, List<GrammarGuide>> =
        guides.sortedWith(compareBy({ metaOf(it).topic }, { metaOf(it).order }, { it.level }, { it.titlePl }))
            .groupBy { metaOf(it).topic }

    fun groupByLevel(guides: List<GrammarGuide>): Map<Level, List<GrammarGuide>> =
        guides.sortedWith(compareBy<GrammarGuide> { it.level }.then(NATURAL_ORDER)).groupBy { it.level }

    /**
     * The next guide to read in the topic of the one with [currentId]: the first unread one after it, or else the first one
     * before it. Null when everything else in the topic has been read.
     */
    fun nextUnreadInTopic(guides: List<GrammarGuide>, currentId: String, readIds: Set<String>): GrammarGuide? {
        val current = guides.find { it.id == currentId } ?: return null
        val group = groupByTopic(guides).getValue(metaOf(current).topic)
        val place = group.indexOfFirst { it.id == currentId }
        return (group.drop(place + 1) + group.take(place)).firstOrNull { it.id !in readIds }
    }

    /** [GuideLevelBand.ALL] and the bands with at least one guide. */
    fun availableBands(guides: List<GrammarGuide>): List<GuideLevelBand> =
        GuideLevelBand.entries.filter { band -> band == GuideLevelBand.ALL || guides.any { band.matches(it.level) } }

    /** The order of guides that are not divided by topic. */
    internal val NATURAL_ORDER: Comparator<GrammarGuide> =
        compareBy({ metaOf(it).topic }, { metaOf(it).order }, { it.titlePl })
}
