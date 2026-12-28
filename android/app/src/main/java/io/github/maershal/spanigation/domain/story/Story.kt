package io.github.maershal.spanigation.domain.story

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.library.ContentTrust

/** The form that belongs in the gap of a line. [answer] is spelled as in the sentence, so it may start with a capital. */
data class StoryGap(val slot: FormSlot, val answer: String, val whyPl: String)

/** One line of a scene. [speaker] is null for the narrator. A line with a [gap] has [MARK] in its place. */
data class StoryLine(val id: String, val speaker: String?, val textEs: String, val pl: String, val gap: StoryGap?) {
    init {
        require(textEs.isNotBlank() && pl.isNotBlank() && speaker?.isBlank() != true) { "Line $id has an empty field" }
        require(textEs.split(MARK).size == if (gap == null) 1 else 2) { "Line $id does not match its gap" }
    }

    val before: String get() = textEs.substringBefore(MARK)
    val after: String get() = textEs.substringAfter(MARK, missingDelimiterValue = "")

    /** The line without any gap. */
    val wholeEs: String get() = if (gap == null) textEs else before + gap.answer + after

    companion object {
        const val MARK = "___"
    }
}

data class StoryScene(val id: String, val placePl: String, val lines: List<StoryLine>)

/** About what happens in the story. The answer follows from the line [lineId]. */
data class StoryQuestion(
    val id: String,
    val textEs: String,
    val pl: String,
    val options: List<String>,
    val correctIndex: Int,
    val lineId: String,
    val whyPl: String,
) {
    init {
        require(correctIndex in options.indices && options.toSet().size == options.size) { "Wrong options in $id" }
    }
}

/** An episode that belongs to the milestone with the number [milestone]. It comes with the app and never changes on the phone. */
data class Story(
    val id: String,
    val milestone: Int,
    val titleEs: String,
    val titlePl: String,
    val scenes: List<StoryScene>,
    val questions: List<StoryQuestion>,
    val trust: ContentTrust,
) {
    init {
        val lines = scenes.flatMap { it.lines }.map { it.id }
        require(scenes.isNotEmpty() && scenes.all { it.lines.isNotEmpty() }) { "$id has an empty scene" }
        for (ids in listOf(scenes.map { it.id }, lines, questions.map { it.id })) {
            require(ids.toSet().size == ids.size) { "$id repeats an ID" }
        }
        require(questions.all { it.lineId in lines }) { "$id asks about a line that it does not have" }
    }
}

interface StoryRepository {
    /** In the order of milestones. Fails when a file cannot be read or breaks the format. */
    suspend fun stories(): List<Story>

    /** The encoded picture of a scene. */
    suspend fun picture(storyId: String, sceneId: String): ByteArray
}
