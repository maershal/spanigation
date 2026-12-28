package io.github.maershal.spanigation.story

import io.github.maershal.spanigation.data.library.contentHash
import io.github.maershal.spanigation.data.story.AssetStoryRepository
import io.github.maershal.spanigation.data.story.parseStory
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.course.CourseCatalog
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.story.APPROVED_STORIES
import io.github.maershal.spanigation.domain.story.storyOptions
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The stories in content/stories/, read as the app reads them. Their Spanish is checked by spanish-checker, not here. */
class StoryContentTest {
    private val content = File(checkNotNull(System.getProperty("spanigation.repository")), "content")
    private val folder = content.resolve("stories")
    private val files = folder.listFiles { file -> file.extension == "json" }.orEmpty().sorted()
    private val repository = AssetStoryRepository({ folder.list().orEmpty().toList() }, { folder.resolve(it).inputStream() })
    private val stories = runBlocking { repository.stories() }

    /** Forms of verbs by the verb and the tense, from the packs of the app. */
    private val forms: Map<Pair<String, String>, Map<Person, String>> by lazy {
        content.listFiles { file -> file.name.startsWith("czasowniki-") }.orEmpty()
            .flatMap { Json.parseToJsonElement(it.readText()).jsonObject.getValue("forms").jsonArray }.map { it.jsonObject }
            .groupBy { it.getValue("verbId").jsonPrimitive.content to it.getValue("category").jsonPrimitive.content }
            .mapValues { (_, same) ->
                same.associate {
                    checkNotNull(Person.fromCode(it.getValue("person").jsonPrimitive.content)) to
                        it.getValue("answers").jsonArray.first().jsonPrimitive.content
                }
            }
    }

    @Test
    fun everyStoryHasItsMilestoneAndApproval() {
        assertEquals(files.map { it.nameWithoutExtension }, stories.map { it.id })
        assertEquals(stories.size, stories.map { it.milestone }.toSet().size)
        for (story in stories) {
            assertTrue(story.id, CourseCatalog.milestones.any { it.number == story.milestone })
            assertEquals(story.id, ContentTrust.APPROVED, story.trust)
        }
    }

    @Test
    fun onlyTheApprovedTextIsNotADraft() {
        val text = files.first().readText()
        assertEquals(APPROVED_STORIES.getValue("historia-01"), contentHash(text))
        assertEquals(ContentTrust.EXAMPLE, parseStory(text.replace("Consuegra", "Toledo")).trust)
    }

    @Test
    fun everyGapAsksForATenseOfItsMilestoneAndHasThreeOptions() {
        for (story in stories) {
            val milestone = CourseCatalog.milestones.single { it.number == story.milestone }
            val gaps = story.scenes.flatMap { it.lines }.filter { it.gap != null }
            assertEquals("${story.id}: another verb in every gap", gaps.size, gaps.map { it.gap?.slot?.verbId }.toSet().size)
            gaps.forEachIndexed { index, line ->
                val slot = checkNotNull(line.gap).slot
                assertTrue(line.id, slot.category in milestone.categories)
                val options = storyOptions(line, forms[slot.verbId to slot.category.code].orEmpty(), index)
                assertEquals("${line.id}: $options", 3, options.toSet().size)
                assertEquals(line.id, 1, options.count { it.equals(line.gap?.answer, ignoreCase = true) })
            }
        }
    }

    /** What is above a gap on the screen must not give its form away. */
    @Test
    fun earlierLinesOfASceneDoNotShowTheForm() {
        for (scene in stories.flatMap { it.scenes }) {
            scene.lines.forEachIndexed { index, line ->
                val answer = line.gap?.answer ?: return@forEachIndexed
                val word = Regex("(?<!\\p{L})${Regex.escape(answer)}(?!\\p{L})", RegexOption.IGNORE_CASE)
                val seen = scene.lines.take(index).map { it.wholeEs } + line.textEs
                assertFalse(line.id, seen.any { word.containsMatchIn(it) })
            }
        }
    }

    @Test
    fun everySceneHasAPicture() = runBlocking {
        for (story in stories) {
            for (scene in story.scenes) {
                val bytes = repository.picture(story.id, scene.id)
                assertEquals("${story.id} ${scene.id}", "WEBP", bytes.copyOfRange(8, 12).decodeToString())
                assertTrue("${story.id} ${scene.id}: ${bytes.size} B", bytes.size < 150_000)
            }
        }
    }
}
