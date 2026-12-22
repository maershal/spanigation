package io.github.maershal.spanigation.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RenameColumn
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Rules for changing the schema:
 * 1. Raise [VERSION] and build; Room writes `schemas/…/<version>.json`. Commit it, never edit an old one.
 * 2. Add an [AutoMigration], or a [Migration] to [MIGRATIONS] when Room cannot write it, and a test that starts
 *    from real rows of the previous version.
 * 3. Never allow a destructive fallback. Without a migration the app must refuse to open the file.
 */
@Database(
    version = SpanigationDatabase.VERSION,
    entities = [
        VerbEntity::class,
        CategoryEntity::class,
        FormEntity::class,
        AnswerEntity::class,
        NotApplicableEntity::class,
        ExerciseEntity::class,
        ExerciseFormEntity::class,
        HintPermissionEntity::class,
        NoteEntity::class,
        NoteExampleEntity::class,
        BuildEntity::class,
        BuildBlockEntity::class,
        ImportBatchEntity::class,
        DraftEntity::class,
        ChangeEntity::class,
        ReviewStateEntity::class,
        SessionEntity::class,
        OccurrenceEntity::class,
        AttemptEntity::class,
        PracticeExclusionEntity::class,
    ],
    autoMigrations = [
        AutoMigration(from = 1, to = 2, spec = SeveralFormsInBook::class),
        // Only adds the empty table of practice exclusions.
        AutoMigration(from = 2, to = 3),
    ],
)
abstract class SpanigationDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao

    abstract fun excerptDao(): ExcerptDao

    abstract fun draftDao(): DraftDao

    abstract fun changeLogDao(): ChangeLogDao

    abstract fun contentInsertDao(): ContentInsertDao

    abstract fun contentUpdateDao(): ContentUpdateDao

    abstract fun learningDao(): LearningDao

    companion object {
        const val VERSION = 3
        const val FILE_NAME = "spanigation.db"

        val MIGRATIONS: Array<Migration> = emptyArray()

        fun open(context: Context, fileName: String = FILE_NAME): SpanigationDatabase =
            Room.databaseBuilder(context, SpanigationDatabase::class.java, fileName)
                .addMigrations(*MIGRATIONS)
                .build()
    }
}

/** Version 1 stored the ID of the only unfolded form, version 2 stores a JSON list. Null is still a closed book. */
@RenameColumn("session_occurrences", fromColumnName = "bookFormId", toColumnName = "openBookForms")
internal class SeveralFormsInBook : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        // Form IDs contain no character that JSON would escape.
        db.execSQL(
            """
            UPDATE session_occurrences SET openBookForms = '["' || openBookForms || '"]'
            WHERE openBookForms IS NOT NULL
            """,
        )
    }
}
