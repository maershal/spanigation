package io.github.maershal.spanigation.domain.grammar

/** What a [GrammarBlock.Picture] shows. The bold pieces of its Spanish texts are the ones to notice. */
sealed interface PictureContent {
    /** Small drawings with a sentence each. With an [axis] all of them are read from the past on the left. */
    data class Scenes(val scenes: List<PictureScene>, val axis: SceneAxis? = null) : PictureContent {
        init {
            require(scenes.isNotEmpty()) { "A picture without scenes" }
            require(axis == null || scenes.all { it.art?.isWide == true }) { "Only wide drawings lie along an axis" }
        }
    }

    /** Words cut into syllables, with the stressed one marked. */
    data class Syllables(val groups: List<SyllableGroup>) : PictureContent {
        init {
            require(groups.isNotEmpty()) { "No words" }
        }
    }

    /** One Polish word, a question and the Spanish words that its answers lead to. */
    data class Branches(val startPl: String, val questionPl: String, val branches: List<Branch>) : PictureContent {
        init {
            require(startPl.isNotBlank() && questionPl.isNotBlank() && branches.size == 2) { "Wrong branches" }
        }
    }

    /** Two Spanish words whose border runs elsewhere than between the Polish ones. */
    data class Border(val sides: List<BorderSide>) : PictureContent {
        init {
            require(sides.size == 2) { "A border has two sides" }
        }
    }
}

/** The names of the ends of the axis and of the present moment. Without [afterPl] the present is its end. */
data class SceneAxis(val beforePl: String, val nowPl: String, val afterPl: String? = null) {
    init {
        require(listOfNotNull(beforePl, nowPl, afterPl).all { it.isNotBlank() }) { "An axis without a name" }
    }
}

/** The sentence is given as [text], as coloured [tiles], or as both. [becomes] is what the tiles turn into. */
data class PictureScene(
    val pl: String,
    val art: SceneArt? = null,
    val labelPl: String? = null,
    val tiles: List<WordTile> = emptyList(),
    val becomes: List<WordTile> = emptyList(),
    val text: List<TextSpan> = emptyList(),
) {
    init {
        require(pl.isNotBlank() && labelPl?.isBlank() != true) { "A scene without a meaning" }
        require(tiles.isNotEmpty() || (text.isNotEmpty() && becomes.isEmpty())) { "A scene without a sentence: $pl" }
    }
}

/** A Spanish word or phrase. */
data class WordTile(val text: String, val tone: TileTone = TileTone.PLAIN) {
    init {
        require(text.isNotBlank()) { "An empty tile" }
    }
}

/** [PERSON] and [THING] have the colours of people and things in the drawings. */
enum class TileTone(val code: String) {
    PLAIN("plain"), PERSON("person"), THING("thing");

    companion object {
        fun fromCode(code: String): TileTone? = entries.find { it.code == code }
    }
}

/** What is drawn. A wide drawing takes the whole width of a card, and any other stands next to its texts or above them. */
enum class SceneArt(val code: String, val isWide: Boolean = false) {
    TOWARDS_PARK("towards-park", isWide = true),
    THROUGH_PARK("through-park", isWide = true),
    SINCE_MOMENT("since-moment", isWide = true),
    SINCE_LENGTH("since-length", isWide = true),
    AGO("ago", isWide = true),
    COFFEE_TO_ME("coffee-to-me", isWide = true),
    BOOK_TO_ANA("book-to-ana", isWide = true),
    RAIN_POSSIBLE("rain-possible", isWide = true),
    RAIN_IMAGINED("rain-imagined", isWide = true),
    RAIN_PAST("rain-past", isWide = true),
    HOUSE("house"),
    HOUSES("houses"),
    INTO_HOUSE("into-house"),
    IN_HOUSE("in-house"),
    OUT_OF_HOUSE("out-of-house"),
    TOGETHER("together"),
    BUILDING("building"),
    CONCERT("concert"),
    BREAD("bread"),
    CAN("can"),
    BEND("bend"),
    SIGNATURE("signature"),
    FOLDER("folder"),
    CLOTHES("clothes");

    companion object {
        fun fromCode(code: String): SceneArt? = entries.find { it.code == code }
    }
}

data class SyllableGroup(val titlePl: String, val words: List<SyllableWord>) {
    init {
        require(titlePl.isNotBlank() && words.isNotEmpty()) { "An empty group of words" }
    }
}

/** [labelPl] says how the word ends or why it is here. [stressed] is an index in [syllables]. */
data class SyllableWord(val labelPl: String, val syllables: List<String>, val stressed: Int) {
    init {
        require(labelPl.isNotBlank() && syllables.size >= 2 && syllables.all { it.isNotBlank() }) { "Wrong syllables: $syllables" }
        require(stressed in syllables.indices) { "No such syllable: $syllables" }
        require(syllables.indices.all { it == stressed || !hasMark(it) }) { "The mark is not on the stress: $syllables" }
    }

    val word: String get() = syllables.joinToString("")

    /** Whether the stress is also written. */
    val isMarked: Boolean get() = hasMark(stressed)

    private fun hasMark(index: Int) = syllables[index].any { it in "áéíóú" }
}

data class Branch(val answer: String, val cases: List<BranchCase>, val notePl: String) {
    init {
        require(answer.isNotBlank() && cases.isNotEmpty() && notePl.isNotBlank()) { "An empty branch" }
    }
}

data class BranchCase(val labelPl: String, val text: List<TextSpan>) {
    init {
        require(labelPl.isNotBlank() && text.isNotEmpty()) { "An empty case" }
    }
}

/** The Spanish [word] and the Polish words that it covers. Both sides may share a Polish word. */
data class BorderSide(val word: String, val notePl: String, val example: List<TextSpan>, val uses: List<BorderUse>) {
    init {
        require(word.isNotBlank() && notePl.isNotBlank() && example.isNotEmpty() && uses.isNotEmpty()) { "An empty side" }
    }
}

data class BorderUse(val wordPl: String, val itemsPl: List<String>) {
    init {
        require(wordPl.isNotBlank() && itemsPl.isNotEmpty() && itemsPl.all { it.isNotBlank() }) { "An empty use" }
    }
}
