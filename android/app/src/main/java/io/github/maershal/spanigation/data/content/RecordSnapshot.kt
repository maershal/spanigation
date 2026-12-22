package io.github.maershal.spanigation.data.content

import io.github.maershal.spanigation.domain.content.BuildBlock
import io.github.maershal.spanigation.domain.content.CategoryNote
import io.github.maershal.spanigation.domain.content.Exercise
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.NotApplicable
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbForm
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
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
