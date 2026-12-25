package io.github.maershal.spanigation.data.backup

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteStatement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

/** Tables that belong to SQLite, Android or Room, or to this phone only. A backup never contains them. */
internal val TABLES_OUTSIDE_BACKUP = setOf("android_metadata", "room_master_table", "sqlite_sequence", "pending_restore")

/** Column names with their declared types, by table. */
internal fun SupportSQLiteDatabase.backedUpTables(): Map<String, Map<String, String>> {
    val names = query("SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name").use { rows ->
        buildList { while (rows.moveToNext()) add(rows.getString(0)) }
    }
    return (names - TABLES_OUTSIDE_BACKUP).associateWith { table ->
        query("SELECT name, type FROM pragma_table_info('$table')").use { rows ->
            buildMap { while (rows.moveToNext()) put(rows.getString(0), rows.getString(1)) }
        }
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
    private val tables = db.backedUpTables()
    private val statements = mutableMapOf<Pair<String, Set<String>>, SupportSQLiteStatement>()

    /** Empties everything that a backup replaces, so call it first. */
    fun start(tablesInBackup: Set<String>) {
        if (!tables.keys.containsAll(tablesInBackup)) throw DamagedBackupException("Unknown table")
        if (isOfThisVersion && tablesInBackup != tables.keys) throw DamagedBackupException("Missing table")
        db.execSQL("PRAGMA defer_foreign_keys = ON")
        for (table in tables.keys) db.execSQL("DELETE FROM `$table`")
        // Rows bring their own numbers, and the counters then follow the highest one.
        db.execSQL("DELETE FROM sqlite_sequence")
    }

    fun insert(table: String, row: JsonObject) {
        val columns = tables[table] ?: throw DamagedBackupException("Unknown table")
        if (!columns.keys.containsAll(row.keys)) damaged(table, "unknown column")
        if (isOfThisVersion && row.size != columns.size) damaged(table, "missing column")
        if (row.isEmpty()) damaged(table, "empty row")
        val statement = statements.getOrPut(table to row.keys) {
            val names = row.keys.joinToString { "`$it`" }
            db.compileStatement("INSERT INTO `$table` ($names) VALUES (${row.keys.joinToString { "?" }})")
        }
        statement.clearBindings()
        for ((index, entry) in row.entries.withIndex()) {
            val (column, value) = entry
            // SQLite itself would accept a text in a column of numbers.
            when {
                value == JsonNull -> statement.bindNull(index + 1)
                columns[column] == "INTEGER" ->
                    statement.bindLong(index + 1, value.wholeNumberOrNull() ?: damaged(table, "no number in $column"))
                columns[column] == "TEXT" ->
                    statement.bindString(index + 1, value.textOrNull() ?: damaged(table, "no text in $column"))
                else -> damaged(table, "unsupported type of $column")
            }
        }
        statement.executeInsert()
    }

    /** Compares relations here, because a failed COMMIT would leave the connection inside the transaction. */
    fun finish() {
        val isBroken = db.query("PRAGMA foreign_key_check").use { it.moveToFirst() }
        if (isBroken) throw DamagedBackupException("Broken relation")
    }

    override fun close() = statements.values.forEach { it.close() }
}
