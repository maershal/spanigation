package io.github.maershal.spanigation.domain.exercises

/**
 * Which guide explains which card or sentence of the additional exercises, in both directions. Kept here, as the cues
 * of quizzes are, because any change of an approved file would need a new approval of the owner. A guide may still be
 * missing from the app: whoever shows a link has to leave it out then.
 */
object ExerciseGuideLinks {
    private const val PERSONAL_PRONOUNS = "zaimki-osobowe-i-ty"
    private const val OBJECT_PRONOUNS = "zaimki-lo-la-le"

    val KNOWN_GUIDE_IDS: Set<String> = setOf(
        "ser-vs-estar",
        "por-vs-para",
        "subjuntivo",
        "indefinido-vs-imperfecto",
        "imperativo-zaimki",
        "alfabet-sylaby-akcent",
        "falszywi-przyjaciele",
        "gustar-i-podobne",
        "od-kiedy-hace-desde",
        "przyimki-podstawowe",
        "przymiotniki-i-stopniowanie",
        "pytania-i-przeczenia",
        "rzeczowniki-rodzaj-liczba",
        OBJECT_PRONOUNS,
        PERSONAL_PRONOUNS,
        "zdania-z-si",
    )

    /** By the hint of a card. No guide is about `jest-odczucie`, `miec`, `prosic` and `ze-czas`, so they are left out. */
    val ALLY_CUES_TO_GUIDES: Map<String, List<String>> = mapOf(
        "aspekt" to listOf("indefinido-vs-imperfecto"),
        "cuando" to listOf("subjuntivo"),
        "desde" to listOf("od-kiedy-hace-desde"),
        "dla" to listOf("por-vs-para"),
        "jesli" to listOf("zdania-z-si", "subjuntivo"),
        "jest-gdzie" to listOf("ser-vs-estar"),
        "jest-przymiotnik" to listOf("ser-vs-estar"),
        "na" to listOf("przyimki-podstawowe"),
        "o" to listOf("przyimki-podstawowe"),
        "que-tryb" to listOf("subjuntivo"),
        // The guide `rodzajniki` belongs here once it exists.
        "rodzajnik" to listOf("rzeczowniki-rodzaj-liczba"),
        "w" to listOf("przyimki-podstawowe"),
        "za" to listOf("por-vs-para"),
        "zeby" to listOf("subjuntivo"),
    )

    /**
     * By the sentence: those that change to or from *usted* or *ustedes*, and those where the pronoun of an object is a
     * trap. The traps of `acordarse-cumple` and `visitar-hermana` are possessives, so they are left out.
     */
    val DOMINO_TEMPLATES_TO_GUIDES: Map<String, List<String>> = mapOf(
        "decir-nombre" to listOf(PERSONAL_PRONOUNS, OBJECT_PRONOUNS),
        "prestar-coche" to listOf(PERSONAL_PRONOUNS, OBJECT_PRONOUNS),
        "ensennar-casa" to listOf(PERSONAL_PRONOUNS, OBJECT_PRONOUNS),
        "buscar-pasaporte" to listOf(PERSONAL_PRONOUNS, OBJECT_PRONOUNS),
        "cenar-compis" to listOf(PERSONAL_PRONOUNS),
        "perder-cartera" to listOf(PERSONAL_PRONOUNS),
        "sentarse-mesa" to listOf(PERSONAL_PRONOUNS),
        "llamar-contar" to listOf(OBJECT_PRONOUNS),
        "escribir-profesor" to listOf(OBJECT_PRONOUNS),
        "traer-fotos" to listOf(OBJECT_PRONOUNS),
    )

    init {
        val unknown = (ALLY_CUES_TO_GUIDES.values + DOMINO_TEMPLATES_TO_GUIDES.values).flatten() - KNOWN_GUIDE_IDS
        require(unknown.isEmpty()) { "Unknown guides: $unknown" }
    }

    fun guidesForAllyCue(cueId: String): List<String> = ALLY_CUES_TO_GUIDES[cueId].orEmpty()

    fun guidesForDominoTemplate(templateId: String): List<String> = DOMINO_TEMPLATES_TO_GUIDES[templateId].orEmpty()

    fun allyCuesForGuide(guideId: String): Set<String> = ALLY_CUES_TO_GUIDES.filterValues { guideId in it }.keys

    fun dominoTemplatesForGuide(guideId: String): Set<String> = DOMINO_TEMPLATES_TO_GUIDES.filterValues { guideId in it }.keys

    /** The guide is about *usted*, so a sentence is best asked with it. */
    fun prefersUsted(guideId: String): Boolean = guideId == PERSONAL_PRONOUNS
}
