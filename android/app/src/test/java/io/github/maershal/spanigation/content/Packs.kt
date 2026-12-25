package io.github.maershal.spanigation.content

import io.github.maershal.spanigation.data.content.JsonContentPackReader
import io.github.maershal.spanigation.domain.content.ContentPack
import io.github.maershal.spanigation.domain.content.IssueCode
import io.github.maershal.spanigation.domain.content.KnownContent
import io.github.maershal.spanigation.domain.content.PackIssue
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.content.PackStage
import io.github.maershal.spanigation.domain.content.PackValidator
import io.github.maershal.spanigation.domain.content.ParsedPack
import io.github.maershal.spanigation.domain.content.ValidPack
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail

/** Repository files used as samples. Tests change copies in memory, never the files. */
object Packs {
    private val repository = File(checkNotNull(System.getProperty("spanigation.repository")))

    val starter = text("content/talia-startowa-01.json")
    val madrid = text("docs/madryt-demo.json")
    val valencia = text("content/walencja-01.json")
    /** The same 25 verbs, one pack for each tense. */
    val verbTenses = listOf("presente", "indefinido", "imperfecto", "perfecto").map { text("content/czasowniki-25-$it.json") }

    /** Ten more verbs in the same four tenses. */
    val moreVerbTenses = listOf("presente", "indefinido", "imperfecto", "perfecto").map { text("content/czasowniki-26-35-$it.json") }

    /** Seventy more verbs with their places in the ranking. */
    val rankedVerbTenses = listOf("presente", "indefinido", "imperfecto", "perfecto").map { text("content/czasowniki-36-105-$it.json") }

    /** Verbs up to 400 in the same four tenses. */
    val everydayVerbTenses = listOf("presente", "indefinido", "imperfecto", "perfecto").map { text("content/czasowniki-106-400-$it.json") }

    /** One tense and one mood for all 400 verbs; commands leave out verbs that nobody commands. */
    val future = text("content/czasowniki-1-400-futuro.json")
    val commands = text("content/czasowniki-1-400-rozkazy.json")

    /** Thirty more verbs with all six tenses and moods in one pack. */
    val moreEverydayVerbs = text("content/czasowniki-401-430.json")

    /** Explanations of the forms that the packs above leave without any: *soy, voy, he, estoy*. */
    val irregularForms = text("content/objasnienia-form-nieregularnych.json")

    /** Only places for the verbs of [verbTenses] and [moreVerbTenses]. */
    val places = text("content/miejsca-w-rankingu-1-35.json")

    /** Eight sentences that need all of [verbTenses]. */
    val granada = text("content/granada-01.json")

    /** Three sentences for each of the 25 most frequent verbs. */
    val sentences = listOf("01", "02").map { text("content/zdania-$it.json") }
    val valenciaSource = text("docs/walencja-01.md")
    val schema = text("docs/paczka-v1.schema.json")

    /** One of the packs that come with the app. */
    fun bundled(packId: String) = text("content/$packId.json")

    /** Files of the guides are named after their IDs. */
    val guideIds: Set<String> = checkNotNull(repository.resolve("content/grammar").list()).mapTo(mutableSetOf()) { it.removeSuffix(".json") }

    /** Small valid pack that uses every list and every optional field. */
    val complete = small(
        """, "examples": [
            {"id": "full-01.ex1", "verbId": "volver", "formId": "volver.perf.2pl", "answer": "habéis vuelto",
             "es": "¿Vosotros ya habéis vuelto a casa?", "pl": "Czy wróciliście już do domu?",
             "targetStart": 13, "targetEnd": 26, "register": "neutral", "whyPl": "Wynik trwa."},
            {"id": "full-01.ex2", "verbId": "volver", "formId": "volver.pret.2pl", "answer": "volvisteis",
             "es": "Volvisteis tarde.", "pl": "Wróciliście późno.", "targetStart": 0, "targetEnd": 10}
        ]""",
    )

    /** The same pack without example sentences, for tests that change the answers of its forms. */
    val withoutExamples = small("")

    private fun small(examples: String) = """
        {
          "schemaVersion": 1, "packId": "full-01", "titlePl": "Pełna", "locale": "es-ES", "source": "test",
          "verbs": [{"id": "volver", "lemma": "volver", "pl": "wracać", "rank": 7, "regularity": "irregular", "pronominal": false}],
          "forms": [
            {"id": "volver.perf.2pl", "verbId": "volver", "category": "ind.perf", "person": "2pl", "answers": ["habéis vuelto"]},
            {"id": "volver.pret.2pl", "verbId": "volver", "category": "ind.pret", "person": "2pl", "answers": ["volvisteis"]},
            {"id": "volver.nf.part.none", "verbId": "volver", "category": "nf.part", "person": "none", "answers": ["vuelto"]}
          ],
          "exercises": [{
            "id": "full-01.01", "level": "B1", "topic": "podróż", "formIds": ["volver.perf.2pl", "volver.pret.2pl"],
            "es": "¿Vosotros ya ___?", "pl": "Czy już wróciliście?", "whyPl": "Wynik trwa."
          }],
          "notes": [{
            "category": "ind.perf", "meaningPl": "Sens", "cuesPl": "Wskazówki", "pitfallPl": "Pułapka", "contrastPl": "Kontrast",
            "examples": [{"es": "He vuelto.", "pl": "Wróciłem.", "whyPl": "Już."}, {"es": "Has vuelto.", "pl": "Wróciłeś.", "whyPl": "Już."}]
          }],
          "builds": [{
            "formId": "volver.perf.2pl", "answer": "habéis vuelto", "rulePl": "Haber i imiesłów.",
            "blocks": [{"op": "add", "text": "habéis "}, {"op": "replace", "from": "volver", "to": "vuelto"}]
          }],
          "notApplicable": [{"verbId": "volver", "category": "imp.aff", "person": "1pl", "reasonPl": "Przykład"}]$examples
        }
    """.trimIndent()

    fun text(path: String): String = repository.resolve(path).readText()
}

fun read(text: String): PackResult<ParsedPack> = JsonContentPackReader().read(text)

fun parsed(text: String): ParsedPack = accepted(read(text))

fun check(text: String, known: KnownContent = KnownContent.Empty): PackResult<ValidPack> =
    when (val result = read(text)) {
        is PackResult.Accepted -> PackValidator.validate(result.value, known)
        is PackResult.Rejected -> result
    }

fun valid(text: String, known: KnownContent = KnownContent.Empty): ContentPack = accepted(check(text, known)).content

fun <T> accepted(result: PackResult<T>): T = when (result) {
    is PackResult.Accepted -> result.value
    is PackResult.Rejected -> throw AssertionError(result.issues.joinToString("\n"))
}

/** Asserts that [text] is refused for exactly one reason. */
fun assertRefused(
    text: String,
    stage: PackStage,
    code: IssueCode,
    path: String,
    recordId: String?,
    known: KnownContent = KnownContent.Empty,
): PackIssue {
    val result = check(text, known)
    if (result !is PackResult.Rejected) {
        fail("Accepted, expected $code at $path")
        error("unreachable")
    }
    assertEquals(result.issues.joinToString("\n"), 1, result.totalIssues)
    val issue = result.issues.single()
    assertEquals(stage, result.stage)
    assertEquals(code, issue.code)
    assertEquals(path, issue.path)
    assertEquals(recordId, issue.recordId)
    assertTrue(issue.messagePl.isNotBlank())
    return issue
}

/** Replaces [old], which must occur exactly once, so a test cannot silently change nothing. */
fun String.edit(old: String, new: String): String {
    assertEquals("Occurrences of $old", 1, split(old).size - 1)
    return replace(old, new)
}

fun ContentPack.asKnown(): KnownContent = KnownContent(verbs.associateBy { it.id }, forms.associateBy { it.id })

operator fun KnownContent.plus(other: KnownContent): KnownContent =
    KnownContent(verbs + other.verbs, forms + other.forms)
