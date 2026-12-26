package io.github.maershal.spanigation.grammar

import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.parsed
import io.github.maershal.spanigation.data.grammar.AssetGrammarRepository
import io.github.maershal.spanigation.data.grammar.parseGuide
import io.github.maershal.spanigation.data.library.contentHash
import io.github.maershal.spanigation.domain.grammar.APPROVED_GUIDES
import io.github.maershal.spanigation.domain.grammar.CalloutKind
import io.github.maershal.spanigation.domain.grammar.GrammarBlock
import io.github.maershal.spanigation.domain.grammar.GrammarExample
import io.github.maershal.spanigation.domain.grammar.GrammarGuide
import io.github.maershal.spanigation.domain.grammar.GuideCatalog
import io.github.maershal.spanigation.domain.grammar.GuideIcon
import io.github.maershal.spanigation.domain.grammar.GuideMeta
import io.github.maershal.spanigation.domain.grammar.GuideTopic
import io.github.maershal.spanigation.domain.grammar.PictureContent
import io.github.maershal.spanigation.domain.grammar.SceneArt
import io.github.maershal.spanigation.domain.grammar.TextSpan
import io.github.maershal.spanigation.domain.library.APPROVED_LIBRARY
import io.github.maershal.spanigation.domain.library.ContentTrust
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The guides in content/grammar/, read as the app reads them. Their Spanish is checked by spanish-checker, not here. */
class GrammarContentTest {
    private val guides = Guides.all

    @Test
    fun guidesHaveTheirFileNamesAsIds() {
        assertEquals(WITH_QUIZ + WITHOUT_QUIZ, guides.map { it.id }.toSet())
        assertEquals(Guides.files.map { it.nameWithoutExtension }.toSet(), guides.map { it.id }.toSet())
        assertEquals("Once each", 20, guides.size)
        assertEquals("The easiest first", guides.sortedBy { it.level }, guides)
    }

    /** A guide without a topic would land in the last group with the sign of a plain book. */
    @Test
    fun everyGuideHasATopic() {
        for (guide in guides) assertTrue(guide.id, GuideCatalog.hasExplicitTopic(guide))
    }

    @Test
    fun relatedVerbsAreInTheBundledLibrary() {
        val known = APPROVED_LIBRARY.flatMap { parsed(Packs.bundled(it.packId)).content.verbs }.map { it.id }.toSet()
        for (guide in guides) {
            assertEquals(guide.id, emptySet<String>(), guide.relatedVerbs.toSet() - known)
            assertEquals(guide.id, guide.relatedVerbs.distinct(), guide.relatedVerbs)
            assertEquals(guide.id, guide.relatedCategories.distinct(), guide.relatedCategories)
        }
    }

    @Test
    fun textsHaveNoMarkupAndNoStrayPieces() {
        for (guide in guides) {
            for (text in guide.texts()) {
                assertTrue("${guide.id}: $text", text.isNotBlank() && text.none { it in "<>*_{}[]\\`" } && "  " !in text)
            }
        }
    }

    @Test
    fun highlightsAreWholeWordsAndExamplesAreNotRepeated() {
        val examples = guides.flatMap { it.blocks }.filterIsInstance<GrammarBlock.ExampleList>().flatMap { it.items }
        assertTrue(examples.size >= 15)
        assertEquals(examples.size, examples.map { it.es }.distinct().size)
        examples.forEach(::assertWholeWords)
    }

    private fun assertWholeWords(example: GrammarExample) {
        assertEquals(example.es, example.highlight.trim(), example.highlight)
        assertTrue(example.es, example.es.getOrNull(example.highlightStart - 1)?.isLetter() != true)
        assertTrue(example.es, example.es.getOrNull(example.highlightEnd)?.isLetter() != true)
    }

    @Test
    fun timeSliderHasTenScenesThatCanBeHeard() {
        assertEquals(listOf("indefinido-vs-imperfecto"), guides.filter { it.timeSliders().isNotEmpty() }.map { it.id })
        val guide = guides.single { it.id == "indefinido-vs-imperfecto" }
        val scenes = guide.timeSliders().single().scenes
        assertEquals(10, scenes.size)
        assertEquals(10, scenes.map { it.id }.distinct().size)
        for (scene in scenes) {
            assertEquals(scene.id, 4, scene.axisLabels.size)
            assertEquals("The name of the event fits on its bar", 1, scene.eventLabelPl.split(' ').size)
        }
        val variants = scenes.flatMap { it.variants }.map { it.example }
        variants.forEach(::assertWholeWords)
        assertEquals(30, variants.map { it.es }.distinct().size)
        assertTrue(guide.audible.containsAll(variants.map { it.es }))
        val examples = guides.flatMap { it.blocks }.filterIsInstance<GrammarBlock.ExampleList>().flatMap { it.items }
        assertEquals(emptySet<String>(), variants.map { it.es }.toSet() intersect examples.map { it.es }.toSet())
    }

    private fun GrammarGuide.timeSliders() = blocks.filterIsInstance<GrammarBlock.TimeSlider>()

    @Test
    fun everyGuideComparesAndWarnsAndTheFirstFiveAskFiveQuestions() {
        for (guide in guides) {
            assertTrue(guide.id, guide.blocks.any { it is GrammarBlock.ComparisonTable })
            assertTrue(guide.id, guide.blocks.any { it is GrammarBlock.Callout })
            if (guide.id in WITHOUT_QUIZ) assertNull(guide.id, guide.quiz)
            else assertEquals(guide.id, 5, guide.quiz?.exerciseIds?.size)
        }
        val questions = guides.flatMap { it.quiz?.exerciseIds.orEmpty() }
        assertEquals("No sentence serves two guides", questions.size, questions.distinct().size)
    }

    @Test
    fun guidesWithoutAQuizWarnShowSentencesAndLeadFurther() {
        for (guide in guides.filter { it.id in WITHOUT_QUIZ }) {
            assertTrue(guide.id, guide.blocks.any { it is GrammarBlock.Callout && it.kind == CalloutKind.TRAP })
            assertTrue(guide.id, guide.blocks.any { it is GrammarBlock.CrossLink })
            val sentences = guide.blocks.filterIsInstance<GrammarBlock.ExampleList>().map { it.items.size }
            assertTrue("${guide.id}: $sentences", sentences.isNotEmpty() && sentences.all { it in 4..6 })
            assertTrue(guide.id, guide.sections.size in 4..5)
        }
    }

    @Test
    fun linksLeadToOtherGuides() {
        for (guide in guides) {
            for (link in guide.blocks.filterIsInstance<GrammarBlock.CrossLink>()) {
                assertTrue("${guide.id} → ${link.guideId}", link.guideId != guide.id && guides.any { it.id == link.guideId })
            }
        }
    }

    /** Fails after any change of a text, until the owner approves the new one. */
    @Test
    fun everyGuideOfTheAppIsApproved() {
        assertEquals(APPROVED_GUIDES.keys, guides.map { it.id }.toSet())
        for (guide in guides) assertEquals(guide.id, ContentTrust.APPROVED, guide.trust)
    }

    @Test
    fun onlyTheApprovedTextIsNotADraft() {
        val text = Guides.files.first().readText()
        val id = parseGuide(text).id
        assertEquals(ContentTrust.EXAMPLE, parseGuide(text, approved = emptyMap()).trust)
        assertEquals(ContentTrust.APPROVED, parseGuide(text, mapOf(id to contentHash(text))).trust)
        assertEquals(ContentTrust.EXAMPLE, parseGuide(text, mapOf(id to contentHash("$text\n"))).trust)
    }

    @Test
    fun brokenGuidesAreRefused() {
        val text = Guides.files.single { it.nameWithoutExtension == "ser-vs-estar" }.readText()
        val changes = listOf(
            "\"schemaVersion\": 1" to "\"schemaVersion\": 2",
            "\"level\": \"A2\"" to "\"level\": \"Z9\"",
            "\"ind.pres\"" to "\"ind.none\"",
            "\"type\": \"table\"" to "\"type\": \"html\"",
            "\"kind\": \"TIP\"" to "\"kind\": \"OTHER\"",
            "\"id\": \"wybor\"" to "\"id\": \"sprawdz\"",
            "\"summaryPl\"" to "\"summary\"",
            "\"schemaVersion\": 1" to "\"schemaVersion\": 1, \"topic\": \"other\"",
            "\"schemaVersion\": 1" to "\"schemaVersion\": 1, \"icon\": \"emoji\"",
            "\"schemaVersion\": 1" to "\"schemaVersion\": 1, \"keywords\": [\" \"]",
        )
        for ((old, new) in changes) {
            assertTrue(old, old in text)
            assertThrows(new, IllegalArgumentException::class.java) { parseGuide(text.replaceFirst(old, new)) }
        }
        val end = Regex("\"highlightEnd\": \\d+")
        assertThrows(IllegalArgumentException::class.java) { parseGuide(text.replaceFirst(end, "\"highlightEnd\": 999")) }
    }

    @Test
    fun guideMayNameItsPlaceOnTheShelf() {
        val text = Guides.files.single { it.nameWithoutExtension == "ser-vs-estar" }.readText()
        val plain = parseGuide(text)
        assertEquals(listOf(null, null, emptyList<String>(), null), with(plain) { listOf(topic, icon, keywords, order) })
        val fields = "\"schemaVersion\": 1, \"topic\": \"nouns\", \"icon\": \"tag\", \"keywords\": [\"rodzaj\"], \"order\": 3"
        val placed = parseGuide(text.replaceFirst("\"schemaVersion\": 1", fields))
        assertEquals(GuideMeta(GuideTopic.NOUNS, GuideIcon.TAG, listOf("rodzaj"), 3), GuideCatalog.metaOf(placed))
    }

    @Test
    fun brokenTimeSlidersAreRefused() {
        val text = Guides.files.single { it.nameWithoutExtension == "indefinido-vs-imperfecto" }.readText()
        val end = Regex("\"highlightEnd\": \\d+")
        val timeline = text.indexOf("\"type\": \"timeline\"")
        val changes = mapOf(
            "three labels" to text.replaceFirst(Regex(",\\s*\"23:00\""), ""),
            "the same scene twice" to text.replaceFirst("\"id\": \"tren\"", "\"id\": \"cena\""),
            "no scenes" to text.replaceFirst(Regex("\"scenes\": \\[.*?\\n {5}]", RegexOption.DOT_MATCHES_ALL), "\"scenes\": []"),
            "the same sentence twice" to text.replaceFirst("Cuando llegó Ana, cenamos.", "Cuando llegó Ana, cenábamos."),
            "a highlight past the end" to
                text.substring(0, timeline) + text.substring(timeline).replaceFirst(end, "\"highlightEnd\": 999"),
            "an unknown field" to text.replaceFirst("\"anchorLabelPl\"", "\"note\": \"\", \"anchorLabelPl\""),
        )
        for ((name, broken) in changes) {
            assertTrue(name, broken != text)
            assertThrows(name, IllegalArgumentException::class.java) { parseGuide(broken) }
        }
    }

    @Test
    fun elevenGuidesHaveOnePictureEach() {
        val pictures = guides.associate { guide -> guide.id to guide.blocks.filterIsInstance<GrammarBlock.Picture>() }.filterValues { it.isNotEmpty() }
        assertEquals(
            setOf(
                "por-vs-para", "od-kiedy-hace-desde", "gustar-i-podobne", "przyimki-podstawowe", "zaimki-lo-la-le", "muy-czy-mucho",
                "saber-vs-conocer", "alfabet-sylaby-akcent", "ser-vs-estar", "zdania-z-si", "falszywi-przyjaciele",
            ),
            pictures.keys,
        )
        for ((id, all) in pictures) assertEquals(id, 1, all.size)
        val drawn = pictures.values.flatten().map { it.content }.filterIsInstance<PictureContent.Scenes>().flatMap { it.scenes }.mapNotNull { it.art }
        assertEquals("Every drawing is used once", SceneArt.entries.toSet(), drawn.toSet())
        assertEquals(drawn.size, drawn.distinct().size)
    }

    @Test
    fun brokenPicturesAreRefused() {
        fun text(id: String) = Guides.files.single { it.nameWithoutExtension == id }.readText()
        val accents = text("alfabet-sylaby-akcent")
        val time = text("od-kiedy-hace-desde")
        val coffee = text("gustar-i-podobne")
        val changes = mapOf(
            "an unknown drawing" to (time to time.replaceFirst("\"since-moment\"", "\"moon\"")),
            "a small drawing on an axis" to (time to time.replaceFirst("\"since-moment\"", "\"house\"")),
            "an unknown colour" to (coffee to coffee.replaceFirst("\"tone\": \"thing\"", "\"tone\": \"red\"")),
            "a stress without its syllable" to (accents to accents.replaceFirst("\"stressed\": 0", "\"stressed\": 5")),
            "a mark beside the stress" to (accents to accents.replaceFirst(Regex("\"ca\"(?=,\\s*\"fé\")"), "\"cá\"")),
            "a missing title" to (time to time.replaceFirst("Trwa czy już się stało", " ")),
        )
        for ((name, change) in changes) {
            val (whole, broken) = change
            assertTrue(name, broken != whole)
            assertThrows(name, IllegalArgumentException::class.java) { parseGuide(broken) }
        }
    }

    private fun GrammarGuide.texts(): List<String> = listOf(titlePl, summaryPl) + keywords + sections.map { it.titlePl } + blocks.flatMap { block ->
        fun whole(spans: List<TextSpan>) = spans.joinToString("") { it.text }
        when (block) {
            is GrammarBlock.Prose -> listOf(whole(block.text))
            is GrammarBlock.ComparisonTable -> (block.rows + listOf(block.headers)).flatten().map(::whole)
            is GrammarBlock.Callout -> listOf(block.titlePl, whole(block.body))
            is GrammarBlock.ExampleList -> block.items.flatMap { listOf(it.es, it.pl, it.whyPl) }
            is GrammarBlock.TimeSlider -> block.scenes.flatMap { scene ->
                listOf(scene.titlePl, scene.anchorLabelPl, scene.eventLabelPl) + scene.axisLabels +
                    scene.variants.flatMap { listOf(it.labelPl, it.example.es, it.example.pl, it.example.whyPl) }
            }
            is GrammarBlock.Picture -> listOf(block.titlePl) + when (val content = block.content) {
                is PictureContent.Scenes -> content.axis?.run { listOfNotNull(beforePl, nowPl, afterPl) }.orEmpty() +
                    content.scenes.flatMap { scene ->
                        listOfNotNull(scene.labelPl, scene.pl, whole(scene.text).ifEmpty { null }) + (scene.tiles + scene.becomes).map { it.text }
                    }
                is PictureContent.Syllables -> content.groups.flatMap { group -> listOf(group.titlePl) + group.words.flatMap { listOf(it.labelPl, it.word) } }
                is PictureContent.Branches -> listOf(content.startPl, content.questionPl) +
                    content.branches.flatMap { branch -> listOf(branch.answer, branch.notePl) + branch.cases.flatMap { listOf(it.labelPl, whole(it.text)) } }
                is PictureContent.Border -> content.sides.flatMap { side ->
                    listOf(side.word, side.notePl, whole(side.example)) + side.uses.flatMap { listOf(it.wordPl) + it.itemsPl }
                }
            }
            is GrammarBlock.InlineQuizRef -> listOf(block.titlePl, block.topic)
            is GrammarBlock.CrossLink -> listOf(whole(block.text))
        }
    }

    private companion object {
        val WITH_QUIZ = setOf("ser-vs-estar", "por-vs-para", "subjuntivo", "indefinido-vs-imperfecto", "imperativo-zaimki")

        /** Their topics are more than forms of verbs, which are all that a quiz can ask for. */
        val WITHOUT_QUIZ = setOf(
            "rzeczowniki-rodzaj-liczba", "zaimki-osobowe-i-ty", "przymiotniki-i-stopniowanie", "pytania-i-przeczenia",
            "przyimki-podstawowe", "alfabet-sylaby-akcent", "gustar-i-podobne", "zaimki-lo-la-le", "od-kiedy-hace-desde",
            "falszywi-przyjaciele", "saber-vs-conocer", "rozne-znaczenia-se", "zdania-z-si", "czasowniki-z-przyimkami",
            "muy-czy-mucho",
        )
    }
}

object Guides {
    val files: List<File> = File(checkNotNull(System.getProperty("spanigation.repository")), "content/grammar")
        .listFiles { file -> file.extension == "json" }.orEmpty().sortedBy { it.name }

    /** Lazy, because the files are read on another thread, which would wait for this object to be ready. */
    val all: List<GrammarGuide> by lazy {
        val grammar = AssetGrammarRepository(
            list = { files.map { it.name } },
            open = { name -> files.single { it.name == name }.inputStream() },
        )
        runBlocking { grammar.guides() }
    }
}
