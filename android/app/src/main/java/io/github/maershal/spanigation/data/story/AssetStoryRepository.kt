package io.github.maershal.spanigation.data.story

import io.github.maershal.spanigation.data.library.contentHash
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.story.APPROVED_STORIES
import io.github.maershal.spanigation.domain.story.Story
import io.github.maershal.spanigation.domain.story.StoryGap
import io.github.maershal.spanigation.domain.story.StoryLine
import io.github.maershal.spanigation.domain.story.StoryQuestion
import io.github.maershal.spanigation.domain.story.StoryRepository
import io.github.maershal.spanigation.domain.story.StoryScene
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Reads the stories that come with the app, once. [list] gives the names of their files and [open] one of them. */
class AssetStoryRepository(
    private val list: () -> List<String>,
    private val open: (String) -> InputStream,
) : StoryRepository {
    private val lock = Mutex()
    private var stories: List<Story>? = null

    override suspend fun stories(): List<Story> = lock.withLock {
        stories ?: withContext(Dispatchers.IO) {
            list().filter { it.endsWith(".json") }
                .map { name -> parseStory(open(name).use { it.readBytes() }.decodeToString(throwOnInvalidSequence = true)) }
                .sortedBy { it.milestone }
        }.also { stories = it }
    }

    override suspend fun picture(storyId: String, sceneId: String): ByteArray =
        withContext(Dispatchers.IO) { open("$storyId-$sceneId.webp").use { it.readBytes() } }

    companion object {
        const val FOLDER = "stories"
    }
}

/** Fails on anything that the format does not know, because the files are a part of the app. */
internal fun parseStory(text: String, approved: Map<String, String> = APPROVED_STORIES): Story {
    val story = Json.decodeFromString<StoryDto>(text)
    require(story.schemaVersion == 1) { "Unknown version of ${story.id}" }
    return story.toDomain(if (approved[story.id] == contentHash(text)) ContentTrust.APPROVED else ContentTrust.EXAMPLE)
}

@Serializable
private data class StoryDto(
    val schemaVersion: Int,
    val id: String,
    val milestone: Int,
    val titleEs: String,
    val titlePl: String,
    val scenes: List<SceneDto>,
    val questions: List<QuestionDto>,
) {
    fun toDomain(trust: ContentTrust) = Story(
        id, milestone, titleEs, titlePl,
        scenes.map { scene -> StoryScene(scene.id, scene.placePl, scene.lines.map { it.toDomain() }) },
        questions.map { StoryQuestion(it.id, it.es, it.pl, it.options, it.correctIndex, it.lineId, it.whyPl) },
        trust,
    )
}

@Serializable
private data class SceneDto(val id: String, val placePl: String, val lines: List<LineDto>)

@Serializable
private data class LineDto(val id: String, val speaker: String, val es: String, val pl: String, val gap: GapDto?) {
    fun toDomain() = StoryLine(
        id, speaker.takeIf { it != NARRATOR }, es, pl,
        gap?.let { StoryGap(requireNotNull(FormSlot.parse(it.formId)) { "Unknown form ${it.formId} in $id" }, it.answer, it.whyPl) },
    )

    private companion object {
        const val NARRATOR = "narrator"
    }
}

@Serializable
private data class GapDto(val formId: String, val answer: String, val whyPl: String)

@Serializable
private data class QuestionDto(
    val id: String,
    val es: String,
    val pl: String,
    val options: List<String>,
    val correctIndex: Int,
    val lineId: String,
    val whyPl: String,
)
