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
 * A backup [isOfThisVersion] has to name every table and every column. An older one may lack some: SQLite then puts in
 * the default value or null, and refuses the row when the column allows neither.
 */
internal class RowLoader(private val db: SupportSQLiteDatabase, private val isOfThisVersion: Boolean) : AutoCloseable {
    private val tables = db.columnsToBackUp()
    private val statements = mutableMapOf<Pair<String, Set<String>>, SupportSQLiteStatement>()

    /** Empties everything that a backup replaces, so call it first. */
    fun start(tablesInBackup: Set<String>) {
        if (!tables.keys.containsAll(tablesInBackup)) throw UnfitBackupException("Unknown table")
        if (isOfThisVersion && tablesInBackup != tables.keys) throw UnfitBackupException("Missing table")
        db.execSQL("PRAGMA defer_foreign_keys = ON")
        for (table in tables.keys) db.execSQL("DELETE FROM `$table`")
        // Rows bring their own numbers, and the counters then follow the highest one.
        db.execSQL("DELETE FROM sqlite_sequence")
    }

    fun insert(table: String, row: Map<String, Any?>) {
        val columns = tables[table] ?: throw UnfitBackupException("Unknown table")
        if (!columns.keys.containsAll(row.keys)) unfit(table, "unknown column")
        if (isOfThisVersion && row.size != columns.size) unfit(table, "missing column")
        if (row.isEmpty()) unfit(table, "empty row")
        val statement = statements.getOrPut(table to row.keys) {
            val names = row.keys.joinToString { "`$it`" }
            db.compileStatement("INSERT INTO `$table` ($names) VALUES (${row.keys.joinToString { "?" }})")
        }
        statement.clearBindings()
        for ((index, entry) in row.entries.withIndex()) {
            val (column, value) = entry
            // SQLite itself would accept a text in a column of numbers.
            when {
                value == null -> statement.bindNull(index + 1)
                columns[column] == "INTEGER" ->
                    statement.bindLong(index + 1, value as? Long ?: unfit(table, "no number in $column"))
                columns[column] == "TEXT" ->
                    statement.bindString(index + 1, value as? String ?: unfit(table, "no text in $column"))
                else -> unfit(table, "unsupported type of $column")
            }
        }
        statement.executeInsert()
    }

    /** Compares relations here, because a failed COMMIT would leave the connection inside the transaction. */
    fun finish() {
        val isBroken = db.query("PRAGMA foreign_key_check").use { it.moveToFirst() }
        if (isBroken) throw UnfitBackupException("Broken relation")
    }

    override fun close() = statements.values.forEach { it.close() }
}
