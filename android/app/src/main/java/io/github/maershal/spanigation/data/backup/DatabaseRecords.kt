package io.github.maershal.spanigation.data.backup

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.maershal.spanigation.domain.backup.BackupCounts

/**
 * Every table with data of the user, by name. The list comes from the database itself, so a new table gets into the
 * backup without any change here, as long as its columns are of the type `INTEGER` or `TEXT`.
 */
internal fun SupportSQLiteDatabase.tablesToBackUp(): List<String> =
    query("SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name").use { rows ->
        buildList { while (rows.moveToNext()) add(rows.getString(0)) }
    }.filterNot { it in SKIPPED || it.startsWith(OF_SQLITE) }

/** Call it in one transaction with everything else that has to match. [onRow] may throw to stop the work. */
internal fun SupportSQLiteDatabase.writeTables(writer: BackupWriter, onRow: () -> Unit) {
    for (table in tablesToBackUp()) {
        writer.table(table)
        writeRows(table, columns(table), writer, onRow)
    }
}

/** Compares with what the database says about itself, in the same transaction as [writeTables]. */
internal fun SupportSQLiteDatabase.checkCounts(counts: BackupCounts) {
    for (table in tablesToBackUp()) {
        val rows = query("SELECT COUNT(*) FROM `$table`").use {
            it.moveToFirst()
            it.getLong(0)
        }
        check(counts.perKind[table]?.toLong() == rows) { "Some rows are missing" }
    }
}

private class Column(val name: String, val isText: Boolean)

private fun SupportSQLiteDatabase.columns(table: String): List<Column> =
    query("PRAGMA table_info(`$table`)").use { rows ->
        val name = rows.getColumnIndexOrThrow("name")
        val type = rows.getColumnIndexOrThrow("type")
        buildList {
            while (rows.moveToNext()) {
                val isText = when (val declared = rows.getString(type)) {
                    "TEXT" -> true
                    "INTEGER" -> false
                    else -> error("A backup cannot hold a column of type $declared")
                }
                add(Column(rows.getString(name), isText))
            }
        }
    }

/**
 * Android reads rows through a window of about 2 MiB and fails on a longer one, while a draft alone takes up to 5 MiB.
 * So a long text comes back as null together with its length, and is then read in parts.
 */
private fun SupportSQLiteDatabase.writeRows(table: String, columns: List<Column>, writer: BackupWriter, onRow: () -> Unit) {
    // Two results for each column: its value and the length that decides how to read it.
    val selected = columns.joinToString {
        val name = "`${it.name}`"
        if (it.isText) "CASE WHEN length($name) <= $PART_LENGTH THEN $name END, length($name)" else "$name, 0"
    }
    var last = Long.MIN_VALUE
    do {
        // Pages, because a cursor over a whole table starts from its first row again for every new window.
        val page = query("SELECT rowid, $selected FROM `$table` WHERE rowid > ? ORDER BY rowid LIMIT $PAGE", arrayOf(last))
        val count = page.use { row ->
            while (row.moveToNext()) {
                onRow()
                last = row.getLong(0)
                writer.row(table) {
                    columns.forEachIndexed { index, column ->
                        val value = 1 + 2 * index
                        val length = row.getLong(value + 1)
                        if (length > PART_LENGTH) {
                            text(column.name, parts(table, column.name, last, length))
                        } else {
                            value(column.name, row, value)
                        }
                    }
                }
            }
            row.count
        }
    } while (count == PAGE)
}

private fun JsonObjectWriter.value(name: String, row: Cursor, index: Int) = when (val type = row.getType(index)) {
    Cursor.FIELD_TYPE_NULL -> nothing(name)
    Cursor.FIELD_TYPE_INTEGER -> field(name, row.getLong(index))
    Cursor.FIELD_TYPE_STRING -> field(name, row.getString(index))
    else -> error("A backup cannot hold a value of type $type")
}

/** SQLite counts code points here, so no part ends inside a character. Each takes at most 256 KiB. */
private fun SupportSQLiteDatabase.parts(table: String, column: String, rowId: Long, length: Long): Sequence<String> =
    (1..length step PART_LENGTH.toLong()).asSequence().map { start ->
        query("SELECT substr(`$column`, ?, $PART_LENGTH) FROM `$table` WHERE rowid = ?", arrayOf(start, rowId)).use {
            check(it.moveToFirst() && it.getType(0) == Cursor.FIELD_TYPE_STRING) { "Not a text" }
            it.getString(0)
        }
    }

/** Tables of Android, of Room, and the one that a restore under way will use. */
private val SKIPPED = setOf("android_metadata", "room_master_table", "pending_restore")

/** SQLite keeps this beginning of a name for its own tables, such as `sqlite_sequence`. */
private const val OF_SQLITE = "sqlite_"
private const val PART_LENGTH = 65_536
private const val PAGE = 500
