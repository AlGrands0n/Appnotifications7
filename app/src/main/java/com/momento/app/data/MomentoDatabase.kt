package com.momento.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.momento.app.domain.Palette

/** Keys match the nameKey values resolved to localized labels in the UI. */
private val DEFAULT_CATEGORIES: List<Pair<String, Int>> = listOf(
    "personal" to Palette.colors[0],
    "work" to Palette.colors[1],
    "study" to Palette.colors[2],
    "important_events" to Palette.colors[3],
    "meetings" to Palette.colors[4],
    "health" to Palette.colors[5],
    "family" to Palette.colors[6],
    "shopping" to Palette.colors[7],
    "bills" to Palette.colors[4],
    "travel" to Palette.colors[0],
)

@Database(
    entities = [
        ReminderEntity::class,
        CategoryEntity::class,
        CompletionEntity::class,
        ExclusionEntity::class,
        AudioAssetEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class MomentoDatabase : RoomDatabase() {

    abstract fun dao(): MomentoDao

    companion object {
        private const val DB_NAME = "momento.db"

        /** Adds the audio library table and the reminder's audio reference. Existing rows are kept. */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `audio_assets` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`displayName` TEXT NOT NULL, " +
                        "`uri` TEXT NOT NULL, " +
                        "`mimeType` TEXT NOT NULL, " +
                        "`durationMs` INTEGER NOT NULL, " +
                        "`category` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)",
                )
                db.execSQL("ALTER TABLE `reminders` ADD COLUMN `audioId` INTEGER")
            }
        }

        fun build(context: Context): MomentoDatabase =
            Room.databaseBuilder(context, MomentoDatabase::class.java, DB_NAME)
                .addMigrations(MIGRATION_1_2)
                .addCallback(SeedCallback)
                .build()
    }

    private object SeedCallback : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            DEFAULT_CATEGORIES.forEachIndexed { index, (key, color) ->
                db.execSQL(
                    "INSERT INTO categories (name, nameKey, colorArgb, sortOrder) VALUES (?, ?, ?, ?)",
                    arrayOf<Any?>(key, key, color, index),
                )
            }
        }
    }
}
