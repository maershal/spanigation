package io.github.maershal.spanigation.data.content

import io.github.maershal.spanigation.domain.content.BuildBlock
import io.github.maershal.spanigation.domain.content.CategoryNote
import io.github.maershal.spanigation.domain.content.Exercise
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.NotApplicable
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbExample
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.library.RecordSource
import io.github.maershal.spanigation.domain.library.RecordType
import io.github.maershal.spanigation.domain.library.StoredRecord
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * One version of a library record in the change log, complete enough to bring it back:
 * `{"version": 1, "revision": 2, "active": true, "batchId": 5, "record": {…}}`.
 * The record looks exactly like in exchange format v1. Stored for good, so a new layout needs a new version number.
 */
internal fun recordSnapshot(record: Any, revision: Int, isActive: Boolean, batchId: Long): String = buildJsonObject {
    put("version", 1)
    put("revision", revision)
    put("active", isActive)
    put("batchId", batchId)
    put("record", recordJson(record))
}.toString()

/** The other direction of [recordSnapshot]. [sourceOf] describes a batch by its ID. */
internal fun readSnapshot(type: RecordType, text: String, sourceOf: (Long) -> RecordSource): StoredRecord<Any> {
    val snapshot = Json.parseToJsonElement(text).jsonObject
    fun number(name: String) = snapshot.getValue(name).jsonPrimitive.long
    check(number("version") == 1L) { "Unknown version of a snapshot" }
    val record = snapshot.getValue("record")
    return StoredRecord(
        value = when (type) {
            RecordType.VERB -> Json.decodeFromJsonElement<VerbDto>(record).toDomain()
            RecordType.FORM -> Json.decodeFromJsonElement<FormDto>(record).toDomain()
            RecordType.EXERCISE -> Json.decodeFromJsonElement<ExerciseDto>(record).toDomain()
            RecordType.NOTE -> Json.decodeFromJsonElement<NoteDto>(record).toDomain()
            RecordType.BUILD -> Json.decodeFromJsonElement<BuildDto>(record).toDomain()
            RecordType.NOT_APPLICABLE -> Json.decodeFromJsonElement<ExceptionDto>(record).toDomain()
            RecordType.EXAMPLE -> Json.decodeFromJsonElement<VerbExampleDto>(record).toDomain()
        },
        isActive = snapshot.getValue("active").jsonPrimitive.boolean,
        revision = number("revision").toInt(),
        source = sourceOf(number("batchId")),
    )
}

private fun recordJson(record: Any): JsonObject = buildJsonObject {
    when (record) {
        is Verb -> {
            put("id", record.id)
            put("lemma", record.lemma)
            put("pl", record.pl)
            record.rank?.let { put("rank", it) }
            record.regularity?.let { put("regularity", it.code) }
            record.pronominal?.let { put("pronominal", it) }
        }
        is VerbForm -> {
            put("id", record.id)
            putSlot(record.slot)
            putJsonArray("answers") { record.answers.forEach { add(it) } }
        }
        is Exercise -> {
            put("id", record.id)
            put("level", record.level.name)
            put("topic", record.topic)
            putJsonArray("formIds") { record.formIds.forEach { add(it) } }
            put("es", record.sentenceEs)
            put("pl", record.pl)
            put("whyPl", record.whyPl)
        }
        is CategoryNote -> {
            put("category", record.category.code)
            put("meaningPl", record.meaningPl)
            put("cuesPl", record.cuesPl)
            put("pitfallPl", record.pitfallPl)
            put("contrastPl", record.contrastPl)
            putJsonArray("examples") {
                for (example in record.examples) {
                    addJsonObject {
                        put("es", example.es)
                        put("pl", example.pl)
                        put("whyPl", example.whyPl)
                    }
                }
            }
        }
        is FormBuild -> {
            put("formId", record.formId)
            put("answer", record.answer)
            put("rulePl", record.rulePl)
            putJsonArray("blocks") { for (block in record.blocks) addJsonObject { putBlock(block) } }
        }
        is NotApplicable -> {
            putSlot(record.slot)
            put("reasonPl", record.reasonPl)
        }
        is VerbExample -> {
            put("id", record.id)
            put("verbId", record.verbId)
            put("formId", record.formId)
            put("answer", record.answer)
            put("es", record.es)
            put("pl", record.pl)
            put("targetStart", record.targetStart)
            put("targetEnd", record.targetEnd)
            record.register?.let { put("register", it.code) }
            record.whyPl?.let { put("whyPl", it) }
        }
        else -> error("Unknown record")
    }
}

private fun JsonObjectBuilder.putSlot(slot: FormSlot) {
    put("verbId", slot.verbId)
    put("category", slot.category.code)
    put("person", slot.person.code)
}

private fun JsonObjectBuilder.putBlock(block: BuildBlock) = when (block) {
    is BuildBlock.Keep -> putText("keep", block.text)
    is BuildBlock.Remove -> putText("remove", block.text)
    is BuildBlock.Add -> putText("add", block.text)
    is BuildBlock.Replace -> {
        put("op", "replace")
        put("from", block.from)
        put("to", block.to)
    }
}

private fun JsonObjectBuilder.putText(op: String, text: String) {
    put("op", op)
    put("text", text)
}
