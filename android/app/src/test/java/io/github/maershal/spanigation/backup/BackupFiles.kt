package io.github.maershal.spanigation.backup

import io.github.maershal.spanigation.data.backup.BackupKind
import io.github.maershal.spanigation.data.backup.BackupReader
import io.github.maershal.spanigation.data.backup.BackupReading
import io.github.maershal.spanigation.data.backup.BackupRecord
import io.github.maershal.spanigation.data.backup.BackupWriter
import io.github.maershal.spanigation.domain.backup.BackupHeader
import io.github.maershal.spanigation.domain.backup.StoredPreference
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.time.Instant

val testHeader = BackupHeader(
    createdAt = Instant.parse("2026-12-25T13:30:00Z"),
    appVersion = "0.1.0-debug",
    isTrial = true,
    databaseVersion = 7,
    gradingVersion = 2,
    scheduleVersion = 1,
)

internal fun written(content: BackupWriter.() -> Unit): String {
    val output = ByteArrayOutputStream()
    BackupWriter(output).apply {
        header(testHeader)
        content()
        end()
    }
    return output.toByteArray().decodeToString()
}

/** One preference, a read guide, a verb with every type of value and an empty table. */
internal fun smallBackup(hasGuides: Boolean = true): String = written {
    preferences(BackupKind.SETTINGS, mapOf("theme" to StoredPreference.StringValue("DARK")))
    if (hasGuides) {
        preferences(BackupKind.GUIDE_PROGRESS, mapOf("read_ids" to StoredPreference.StringSetValue(setOf("por-vs-para"))))
    }
    table("drafts")
    table("verbs")
    row("verbs") {
        field("id", "tener")
        nothing("rank")
        field("revision", 1L)
    }
}

/** [records] between a good header and an end that fits them. */
internal fun backupOf(records: List<String>, counts: String): String {
    val before = (listOf(smallBackup().lines().first()) + records).joinToString("") { "$it\n" }
    return before + """{"kind":"end","counts":$counts,"sha256":"${sha256(before)}"}""" + "\n"
}

internal fun sha256(text: String): String =
    MessageDigest.getInstance("SHA-256").digest(text.encodeToByteArray()).joinToString("") { "%02x".format(it) }

internal class ReadBackup(val reading: BackupReading, val records: List<BackupRecord>)

internal fun read(text: String): ReadBackup {
    val records = mutableListOf<BackupRecord>()
    val reading = BackupReader().read(text.encodeToByteArray().inputStream(), onRecord = records::add)
    return ReadBackup(reading, records)
}
