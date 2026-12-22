package io.github.maershal.spanigation.content

import io.github.maershal.spanigation.data.content.recordSnapshot
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordSnapshotTest {
    private fun record(value: Any) =
        Json.parseToJsonElement(recordSnapshot(value, 1, isActive = true, batchId = 1)).jsonObject.getValue("record")

    /** The log must be enough to bring a record back, so all of them are read again as a pack. */
    @Test
    fun everyRecordSurvivesTheLog() {
        for (text in listOf(Packs.complete, Packs.starter, Packs.madrid, Packs.valencia)) {
            val pack = parsed(text).content
            val fields = Json.parseToJsonElement(text).jsonObject + mapOf(
                "verbs" to pack.verbs, "forms" to pack.forms, "exercises" to pack.exercises, "notes" to pack.notes,
                "builds" to pack.builds, "notApplicable" to pack.notApplicable,
            ).mapValues { (_, records) -> kotlinx.serialization.json.JsonArray(records.map(::record)) }
            assertEquals(pack, parsed(JsonObject(fields).toString()).content)
        }
    }

    @Test
    fun layoutIsFixed() {
        val exception = parsed(Packs.complete).content.notApplicable.single()
        assertEquals(
            """{"version":1,"revision":3,"active":false,"batchId":7,"record":""" +
                """{"verbId":"volver","category":"imp.aff","person":"1pl","reasonPl":"Przykład"}}""",
            recordSnapshot(exception, revision = 3, isActive = false, batchId = 7),
        )
    }
}
