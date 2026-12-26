package io.github.maershal.spanigation.data.grammar

import io.github.maershal.spanigation.data.library.contentHash
import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.grammar.APPROVED_GUIDES
import io.github.maershal.spanigation.domain.grammar.BorderSide
import io.github.maershal.spanigation.domain.grammar.BorderUse
import io.github.maershal.spanigation.domain.grammar.Branch
import io.github.maershal.spanigation.domain.grammar.BranchCase
import io.github.maershal.spanigation.domain.grammar.CalloutKind
import io.github.maershal.spanigation.domain.grammar.GrammarBlock
import io.github.maershal.spanigation.domain.grammar.GrammarExample
import io.github.maershal.spanigation.domain.grammar.GrammarGuide
import io.github.maershal.spanigation.domain.grammar.GrammarRepository
import io.github.maershal.spanigation.domain.grammar.GrammarSection
import io.github.maershal.spanigation.domain.grammar.GuideIcon
import io.github.maershal.spanigation.domain.grammar.GuideTopic
import io.github.maershal.spanigation.domain.grammar.PictureContent
import io.github.maershal.spanigation.domain.grammar.PictureScene
import io.github.maershal.spanigation.domain.grammar.SceneArt
import io.github.maershal.spanigation.domain.grammar.SceneAxis
import io.github.maershal.spanigation.domain.grammar.SyllableGroup
import io.github.maershal.spanigation.domain.grammar.SyllableWord
import io.github.maershal.spanigation.domain.grammar.TextSpan
import io.github.maershal.spanigation.domain.grammar.TileTone
import io.github.maershal.spanigation.domain.grammar.TimelineScene
import io.github.maershal.spanigation.domain.grammar.TimelineVariant
import io.github.maershal.spanigation.domain.grammar.WordTile
import io.github.maershal.spanigation.domain.library.ContentTrust
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Reads the guides that come with the app, once. [list] gives the names of their files and [open] one of them. */
class AssetGrammarRepository(
    private val list: () -> List<String>,
    private val open: (String) -> InputStream,
) : GrammarRepository {
    private val lock = Mutex()
    private var guides: List<GrammarGuide>? = null

    override suspend fun guides(): List<GrammarGuide> = lock.withLock {
        guides ?: withContext(Dispatchers.IO) {
            list().filter { it.endsWith(".json") }
                .map { name -> parseGuide(open(name).use { it.readBytes() }.decodeToString(throwOnInvalidSequence = true)) }
                .sortedWith(compareBy({ it.level }, { it.titlePl }))
        }.also { guides = it }
    }

    companion object {
        const val FOLDER = "grammar"
    }
}

/** Fails on anything that the format grammar-v1 does not know, because the files are a part of the app. */
internal fun parseGuide(text: String, approved: Map<String, String> = APPROVED_GUIDES): GrammarGuide {
    val guide = Json.decodeFromString<GuideDto>(text)
    require(guide.schemaVersion == 1) { "Unknown version of ${guide.id}" }
    return guide.toDomain(if (approved[guide.id] == contentHash(text)) ContentTrust.APPROVED else ContentTrust.EXAMPLE)
}

/**
 * The format grammar-v1, apart from packs. Texts are lists of plain pieces instead of any markup. Fields with a default
 * may be left out.
 */
@Serializable
private data class GuideDto(
    val schemaVersion: Int,
    val id: String,
    val titlePl: String,
    val summaryPl: String,
    val level: String,
    val relatedVerbs: List<String>,
    val relatedCategories: List<String>,
    val sections: List<SectionDto>,
    val topic: String? = null,
    val icon: String? = null,
    val keywords: List<String> = emptyList(),
    val order: Int? = null,
) {
    fun toDomain(trust: ContentTrust) = GrammarGuide(
        id, titlePl, summaryPl, Level.valueOf(level), relatedVerbs,
        relatedCategories.map { requireNotNull(VerbCategory.fromCode(it)) { "Unknown tense $it in $id" } },
        sections.map { section -> GrammarSection(section.id, section.titlePl, section.blocks.map { it.toDomain() }) },
        trust,
        topic?.let { requireNotNull(GuideTopic.fromCode(it)) { "Unknown topic $it in $id" } },
        icon?.let { requireNotNull(GuideIcon.fromCode(it)) { "Unknown icon $it in $id" } },
        keywords,
        order,
    )
}

@Serializable
private data class SectionDto(val id: String, val titlePl: String, val blocks: List<BlockDto>)

@Serializable
private data class SpanDto(val text: String, val es: Boolean = false, val bold: Boolean = false)

private fun List<SpanDto>.toDomain() = map { TextSpan(it.text, it.es, it.bold) }

@Serializable
private sealed interface BlockDto {
    fun toDomain(): GrammarBlock
}

@Serializable
@SerialName("prose")
private data class ProseDto(val text: List<SpanDto>) : BlockDto {
    override fun toDomain() = GrammarBlock.Prose(text.toDomain())
}

@Serializable
@SerialName("table")
private data class TableDto(val headersPl: List<List<SpanDto>>, val rows: List<List<List<SpanDto>>>) : BlockDto {
    override fun toDomain() =
        GrammarBlock.ComparisonTable(headersPl.map { it.toDomain() }, rows.map { row -> row.map { it.toDomain() } })
}

@Serializable
@SerialName("callout")
private data class CalloutDto(val kind: String, val titlePl: String, val body: List<SpanDto>) : BlockDto {
    override fun toDomain() = GrammarBlock.Callout(CalloutKind.valueOf(kind), titlePl, body.toDomain())
}

@Serializable
@SerialName("examples")
private data class ExamplesDto(val items: List<ExampleDto>) : BlockDto {
    override fun toDomain() = GrammarBlock.ExampleList(items.map { it.toDomain() })
}

@Serializable
private data class ExampleDto(val es: String, val highlightStart: Int, val highlightEnd: Int, val pl: String, val whyPl: String) {
    fun toDomain() = GrammarExample(es, highlightStart, highlightEnd, pl, whyPl)
}

@Serializable
@SerialName("timeline")
private data class TimeSliderDto(val scenes: List<TimelineSceneDto>) : BlockDto {
    override fun toDomain() = GrammarBlock.TimeSlider(scenes.map { it.toDomain() })
}

@Serializable
private data class TimelineSceneDto(
    val id: String,
    val titlePl: String,
    val anchorLabelPl: String,
    val eventLabelPl: String,
    val axisLabels: List<String>,
    val before: TimelineVariantDto,
    val during: TimelineVariantDto,
    val after: TimelineVariantDto,
) {
    fun toDomain() = TimelineScene(
        id, titlePl, anchorLabelPl, eventLabelPl, axisLabels, before.toDomain(), during.toDomain(), after.toDomain(),
    )
}

@Serializable
private data class TimelineVariantDto(val labelPl: String, val example: ExampleDto) {
    fun toDomain() = TimelineVariant(labelPl, example.toDomain())
}

@Serializable
@SerialName("quiz")
private data class QuizDto(
    val titlePl: String,
    val topic: String,
    val exerciseIds: List<String>,
    val verbChoice: List<String> = emptyList(),
) : BlockDto {
    override fun toDomain() = GrammarBlock.InlineQuizRef(titlePl, topic, exerciseIds, verbChoice)
}

@Serializable
@SerialName("scenes")
private data class ScenesDto(val titlePl: String, val scenes: List<SceneDto>, val axis: SceneAxisDto? = null) : BlockDto {
    override fun toDomain() = GrammarBlock.Picture(titlePl, PictureContent.Scenes(scenes.map { it.toDomain() }, axis?.toDomain()))
}

@Serializable
private data class SceneAxisDto(val beforePl: String, val nowPl: String, val afterPl: String? = null) {
    fun toDomain() = SceneAxis(beforePl, nowPl, afterPl)
}

@Serializable
private data class SceneDto(
    val pl: String,
    val art: String? = null,
    val labelPl: String? = null,
    val tiles: List<TileDto> = emptyList(),
    val becomes: List<TileDto> = emptyList(),
    val text: List<SpanDto> = emptyList(),
) {
    fun toDomain() = PictureScene(
        pl, art?.let { requireNotNull(SceneArt.fromCode(it)) { "Unknown drawing $it" } }, labelPl,
        tiles.map { it.toDomain() }, becomes.map { it.toDomain() }, text.toDomain(),
    )
}

@Serializable
private data class TileDto(val text: String, val tone: String? = null) {
    fun toDomain() = WordTile(text, tone?.let { requireNotNull(TileTone.fromCode(it)) { "Unknown tone $it" } } ?: TileTone.PLAIN)
}

@Serializable
@SerialName("syllables")
private data class SyllablesDto(val titlePl: String, val groups: List<SyllableGroupDto>) : BlockDto {
    override fun toDomain() = GrammarBlock.Picture(titlePl, PictureContent.Syllables(groups.map { it.toDomain() }))
}

@Serializable
private data class SyllableGroupDto(val titlePl: String, val words: List<SyllableWordDto>) {
    fun toDomain() = SyllableGroup(titlePl, words.map { SyllableWord(it.labelPl, it.syllables, it.stressed) })
}

@Serializable
private data class SyllableWordDto(val labelPl: String, val syllables: List<String>, val stressed: Int)

@Serializable
@SerialName("branches")
private data class BranchesDto(
    val titlePl: String,
    val startPl: String,
    val questionPl: String,
    val branches: List<BranchDto>,
) : BlockDto {
    override fun toDomain() =
        GrammarBlock.Picture(titlePl, PictureContent.Branches(startPl, questionPl, branches.map { it.toDomain() }))
}

@Serializable
private data class BranchDto(val answer: String, val cases: List<BranchCaseDto>, val notePl: String) {
    fun toDomain() = Branch(answer, cases.map { BranchCase(it.labelPl, it.text.toDomain()) }, notePl)
}

@Serializable
private data class BranchCaseDto(val labelPl: String, val text: List<SpanDto>)

@Serializable
@SerialName("border")
private data class BorderDto(val titlePl: String, val sides: List<BorderSideDto>) : BlockDto {
    override fun toDomain() = GrammarBlock.Picture(titlePl, PictureContent.Border(sides.map { it.toDomain() }))
}

@Serializable
private data class BorderSideDto(val word: String, val notePl: String, val example: List<SpanDto>, val uses: List<BorderUseDto>) {
    fun toDomain() = BorderSide(word, notePl, example.toDomain(), uses.map { BorderUse(it.wordPl, it.itemsPl) })
}

@Serializable
private data class BorderUseDto(val wordPl: String, val itemsPl: List<String>)

@Serializable
@SerialName("link")
private data class LinkDto(val guideId: String, val text: List<SpanDto>) : BlockDto {
    override fun toDomain() = GrammarBlock.CrossLink(guideId, text.toDomain())
}
