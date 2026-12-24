package io.github.maershal.spanigation.content

import com.networknt.schema.InputFormat
import com.networknt.schema.JsonSchemaFactory
import com.networknt.schema.SpecVersion
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The hand-written structure check must give the same verdict as the published JSON Schema. */
class SchemaAgreementTest {
    private val schema = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012).getSchema(Packs.schema)

    private val replacements: List<JsonElement> = listOf(
        JsonNull, JsonPrimitive(true), JsonPrimitive(0), JsonPrimitive(1), JsonPrimitive(2), JsonPrimitive(1.5),
        JsonPrimitive(2147483648L), JsonPrimitive(""), JsonPrimitive(" "), JsonPrimitive("x"), JsonPrimitive("X"),
        JsonPrimitive("_"), JsonPrimitive("___"), JsonPrimitive("a ___"), JsonPrimitive("a ___ b ___"),
        JsonPrimitive("a b"), JsonPrimitive("a  b"), JsonPrimitive(" a"), JsonPrimitive("a."), JsonPrimitive("a.b"),
        JsonPrimitive("ir.pret.2sg"), JsonPrimitive("ir.imp.aff.1sg"), JsonPrimitive("ir.ind.pret.2sg"),
        JsonPrimitive("keep"), JsonPrimitive("remove"), JsonPrimitive("replace"), JsonPrimitive("regular"),
        JsonPrimitive("C2"), JsonPrimitive("es-ES"), JsonPrimitive("formal"), JsonPrimitive(-1), JsonPrimitive(2.0),
        JsonPrimitive(4000), JsonPrimitive(4001),
        JsonPrimitive("a".repeat(64)), JsonPrimitive("a".repeat(65)), JsonPrimitive("a".repeat(96)),
        JsonPrimitive("a".repeat(97)), JsonPrimitive("😀".repeat(120)), JsonPrimitive("a".repeat(121)),
        JsonPrimitive("a".repeat(4000)), JsonPrimitive("a".repeat(4001)),
        JsonArray(emptyList()), JsonObject(emptyMap()),
    )

    @Test
    fun samplesMatchSchema() {
        for (text in listOf(Packs.starter, Packs.madrid, Packs.valencia, Packs.complete)) {
            assertEquals(emptySet<Any>(), schema.validate(text, InputFormat.JSON))
            accepted(read(text))
        }
    }

    @Test
    fun brokenPacksGetSameVerdict() {
        val variants = variantsOf(Json.parseToJsonElement(Packs.complete)).toList()
        val verdicts = variants.groupingBy { assertSameVerdict(it) }.eachCount()
        // Both verdicts must be well represented, otherwise agreement would prove little.
        assertTrue("$verdicts", verdicts.getValue(true) > 300 && verdicts.getValue(false) > 1000)
    }

    @Test
    fun everyCategoryAndPersonPairGetsSameVerdict() {
        var allowed = 0
        for (category in VerbCategory.entries.map { it.code } + "ind.unknown") {
            for (person in Person.entries.map { it.code } + "2du") {
                val text = Packs.complete.edit(
                    """"category": "imp.aff", "person": "1pl"""", """"category": "$category", "person": "$person"""",
                )
                if (assertSameVerdict(Json.parseToJsonElement(text))) allowed++
            }
        }
        assertEquals(108, allowed)
    }

    private fun assertSameVerdict(pack: JsonElement): Boolean {
        val text = pack.toString()
        val expected = schema.validate(text, InputFormat.JSON)
        val actual = read(text)
        val details = (actual as? PackResult.Rejected)?.issues.orEmpty().joinToString("\n")
        assertEquals("Schema: $expected\nReader: $details\n$text", expected.isEmpty(), actual is PackResult.Accepted)
        return expected.isEmpty()
    }

    /** Every single change: a value replaced, a field removed or added, a list item removed or repeated. */
    private fun variantsOf(node: JsonElement): Sequence<JsonElement> = sequence {
        yieldAll(replacements)
        when (node) {
            is JsonObject -> {
                yield(JsonObject(node + ("unknown" to JsonPrimitive("x"))))
                for ((key, child) in node) {
                    yield(JsonObject(node - key))
                    for (variant in variantsOf(child)) yield(JsonObject(node + (key to variant)))
                }
            }
            is JsonArray -> node.forEachIndexed { i, child ->
                yield(JsonArray(node.filterIndexed { index, _ -> index != i }))
                yield(JsonArray(node + child))
                for (variant in variantsOf(child)) yield(JsonArray(node.toMutableList().also { it[i] = variant }))
            }
            else -> Unit
        }
    }
}
