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
 * 3. The index of valid grades is partial, see [createIndexOfValidGrades]. Room does not know about it: the schema files
 *    show a full one, and a migration that rebuilds the table `attempts` has to create the partial one again.
 * 4. Never allow a destructive fallback. Without a migration the app must refuse to open the file.
 * 5. A backup of an older version is loaded straight into the current tables, without the migrations. A table it lacks
 *    stays empty and a column it lacks gets its default value or null, so a new `NOT NULL` column without a default needs
 *    a rule of its own in `RowLoader`. So does a migration that renames or rewrites something. Every migration
 *    needs a test that restores a made-up backup of the version before it.
 * 6. Every new column that stores an enum, by name or by code, has to be added to `ENUM_COLUMNS`. Otherwise a restore
 *    does not notice a value that the app cannot read.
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
        FavoriteEntity::class,
        VerbExampleEntity::class,
        PendingRestoreEntity::class,
        SavedSetEntity::class,
        VerbListEntity::class,
        CourseProgressEntity::class,
        GrammarTrackedGuideEntity::class,
        GrammarReviewEntity::class,
    ],
    autoMigrations = [
        AutoMigration(from = 1, to = 2, spec = SeveralFormsInBook::class),
        // Only adds the empty table of practice exclusions.
        AutoMigration(from = 2, to = 3),
        // Only adds the empty table of favourites.
        AutoMigration(from = 4, to = 5),
        // Only adds the empty table of example sentences.
        AutoMigration(from = 5, to = 6),
        // Only adds an empty column to grades. The table is not rebuilt, so the partial index stays.
        AutoMigration(from = 6, to = 7),
        // Only adds the empty table of unfinished restores.
        AutoMigration(from = 7, to = 8),
        // Only adds the empty tables of saved sets and of lists of verbs.
        AutoMigration(from = 8, to = 9),
        // Only adds the empty table of progress on the path.
        AutoMigration(from = 9, to = 10),
        // Only adds empty columns to states of repetitions. The app then counts all of them again from the grades.
        AutoMigration(from = 10, to = 11),
        // Only adds the empty tables of grammar reviews.
        AutoMigration(from = 11, to = 12),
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

    abstract fun statsDao(): StatsDao

    abstract fun restoreDao(): RestoreDao

    abstract fun savedSetsDao(): SavedSetsDao

    abstract fun courseProgressDao(): CourseProgressDao

    abstract fun grammarReviewDao(): GrammarReviewDao

    companion object {
        const val VERSION = 12
        const val FILE_NAME = "spanigation.db"

        /** A voided grade no longer takes the place of a new one. No row changes. */
        private val ONE_VALID_GRADE = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) = createIndexOfValidGrades(db)
        }

        val MIGRATIONS: Array<Migration> = arrayOf(ONE_VALID_GRADE)

        fun open(context: Context, fileName: String = FILE_NAME): SpanigationDatabase =
            Room.databaseBuilder(context, SpanigationDatabase::class.java, fileName)
                .addMigrations(*MIGRATIONS)
                .addCallback(
                    object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) = createIndexOfValidGrades(db)
                    },
                )
                .build()

        /**
         * Replaces the full index made by Room. Room compares only the name, the columns and the uniqueness of an index,
         * so it accepts this one.
         */
        private fun createIndexOfValidGrades(db: SupportSQLiteDatabase) {
            db.execSQL("DROP INDEX IF EXISTS `index_attempts_sessionId_position`")
            db.execSQL(
                """
                CREATE UNIQUE INDEX `index_attempts_sessionId_position` ON `attempts` (`sessionId`, `position`)
                WHERE `voidedAt` IS NULL
                """,
            )
        }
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
