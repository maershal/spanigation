package io.github.maershal.spanigation.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

/**
 * Rules for changing the schema:
 * 1. Raise [VERSION] and build; Room writes `schemas/…/<version>.json`. Commit it, never edit an old one.
 * 2. Add a [Migration] to [MIGRATIONS] and a test that starts from real rows of the previous version.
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
    ],
)
abstract class SpanigationDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao

    abstract fun contentInsertDao(): ContentInsertDao

    abstract fun learningDao(): LearningDao

    companion object {
        const val VERSION = 1
        const val FILE_NAME = "spanigation.db"

        val MIGRATIONS: Array<Migration> = emptyArray()

        fun open(context: Context, fileName: String = FILE_NAME): SpanigationDatabase =
            Room.databaseBuilder(context, SpanigationDatabase::class.java, fileName)
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
