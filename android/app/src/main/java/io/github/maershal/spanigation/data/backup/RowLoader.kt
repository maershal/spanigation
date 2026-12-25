package io.github.maershal.spanigation.data.backup

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteStatement

/** Declared types of columns by name, for every table that a backup replaces. */
internal fun SupportSQLiteDatabase.columnsToBackUp(): Map<String, Map<String, String>> = tablesToBackUp().associateWith { table ->
    query("PRAGMA table_info(`$table`)").use { rows ->
        val name = rows.getColumnIndexOrThrow("name")
        val type = rows.getColumnIndexOrThrow("type")
        buildMap { while (rows.moveToNext()) put(rows.getString(name), rows.getString(type)) }
    }
}

/**
 * Puts rows of a backup into [db], for the check and for the real replacement alike. Everything has to happen in one
 * transaction: rows come in any order of tables, so relations are compared only by [finish].
 *
 * A backup of this version has to name every table and every column. An older one may lack some: SQLite then puts in
 * the default value or null, and refuses the row when the column allows neither.
 *
 * Rows of one table go in together, because over a hundred thousand separate statements take most of the time.
 */
internal class RowLoader(private val db: SupportSQLiteDatabase) : AutoCloseable {
    private val tables = db.columnsToBackUp()
    private val statements = mutableMapOf<Triple<String, List<String>, Int>, SupportSQLiteStatement>()
    private var isOfThisVersion = true

    /** Rows of [table] with the same [columns], which wait for one statement. */
    private val waiting = mutableListOf<Map<String, Any?>>()
    private var table = ""
    private var columns = emptyList<String>()
    private var types = emptyList<String>()
    private var characters = 0

    /** Empties everything that a backup replaces, so call it first. */
    fun start(isOfThisVersion: Boolean) {
        this.isOfThisVersion = isOfThisVersion
        db.execSQL("PRAGMA defer_foreign_keys = ON")
        for (table in tables.keys) db.execSQL("DELETE FROM `$table`")
        // Rows bring their own numbers, and the counters then follow the highest one.
        db.execSQL("DELETE FROM sqlite_sequence")
    }

    /** The row may reach the database only with a later one or with [finish]. */
    fun insert(table: String, row: Map<String, Any?>) {
        if (table != this.table || row.size != columns.size || !row.keys.containsAll(columns)) {
            flush()
            open(table, row.keys)
        }
        waiting += row
        for (value in row.values) if (value is String) characters += value.length
        if (waiting.size == rowsAtOnce() || characters > MAX_CHARACTERS) flush()
    }

    /** Compares relations here, because a failed COMMIT would leave the connection inside the transaction. */
    fun finish(tablesInBackup: Set<String>) {
        flush()
        if (!tables.keys.containsAll(tablesInBackup)) throw UnfitBackupException("Unknown table")
        if (isOfThisVersion && tablesInBackup != tables.keys) throw UnfitBackupException("Missing table")
        val isBroken = db.query("PRAGMA foreign_key_check").use { it.moveToFirst() }
        if (isBroken) throw UnfitBackupException("Broken relation")
    }

    override fun close() = statements.values.forEach { it.close() }

    private fun open(table: String, names: Set<String>) {
        val known = tables[table] ?: throw UnfitBackupException("Unknown table")
        if (!known.keys.containsAll(names)) unfit(table, "unknown column")
        if (isOfThisVersion && names.size != known.size) unfit(table, "missing column")
        if (names.isEmpty()) unfit(table, "empty row")
        this.table = table
        columns = names.toList()
        types = columns.map(known::getValue)
    }

    private fun rowsAtOnce() = maxOf(1, MAX_VALUES / columns.size)

    private fun flush() {
        if (waiting.isEmpty()) return
        val size = if (waiting.size == rowsAtOnce()) waiting.size else 1
        for (rows in waiting.chunked(size)) insertTogether(rows)
        waiting.clear()
        characters = 0
    }

    private fun insertTogether(rows: List<Map<String, Any?>>) {
        val statement = statements.getOrPut(Triple(table, columns, rows.size)) {
            val row = columns.joinToString(prefix = "(", postfix = ")") { "?" }
            db.compileStatement("INSERT INTO `$table` (${columns.joinToString { "`$it`" }}) VALUES ${rows.joinToString { row }}")
        }
        statement.clearBindings()
        var index = 0
        for (row in rows) {
            for ((position, column) in columns.withIndex()) {
                index++
                val value = row[column]
                // SQLite itself would accept a text in a column of numbers.
                when {
                    value == null -> statement.bindNull(index)
                    types[position] == "INTEGER" -> statement.bindLong(index, value as? Long ?: unfit(table, "no number in $column"))
                    types[position] == "TEXT" -> statement.bindString(index, value as? String ?: unfit(table, "no text in $column"))
                    else -> unfit(table, "unsupported type of $column")
                }
            }
        }
        statement.executeInsert()
    }

    private companion object {
        /** SQLite of Android 8 takes up to 999 in one statement. */
        const val MAX_VALUES = 900

        /** Saved packs have megabytes each, so only small rows wait together. */
        const val MAX_CHARACTERS = 256 * 1024
    }
}
