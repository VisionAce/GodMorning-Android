package com.cxd.godmorning

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ReadData_v2::class, ReadingNote::class, ReadingHighlight::class, ReadingDeletion::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun readDataDao(): ReadDataDao
    abstract fun readingAnnotationDao(): ReadingAnnotationDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        internal val migration1To2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE read_data ADD COLUMN readingWeek TEXT")
                db.execSQL("ALTER TABLE read_data ADD COLUMN noteMessageID TEXT")
                db.execSQL(
                    """
                    CREATE TABLE reading_notes (
                        id TEXT NOT NULL PRIMARY KEY, messageID TEXT NOT NULL,
                        section TEXT NOT NULL, text TEXT NOT NULL, excerpt TEXT,
                        modifiedAt INTEGER NOT NULL, title TEXT, week TEXT, date INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE reading_highlights (
                        id TEXT NOT NULL PRIMARY KEY, messageID TEXT NOT NULL, documentID TEXT NOT NULL,
                        section TEXT NOT NULL, page TEXT NOT NULL, pageIndex INTEGER NOT NULL,
                        paragraphIndex INTEGER NOT NULL, paragraphText TEXT NOT NULL, excerpt TEXT NOT NULL,
                        location INTEGER NOT NULL, length INTEGER NOT NULL, modifiedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        internal val migration2To3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE reading_deletions (recordKey TEXT NOT NULL PRIMARY KEY, modifiedAt INTEGER NOT NULL)")
            }
        }

        fun getDatabase(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, AppDatabase::class.java, "godmorning_database"
            ).addMigrations(migration1To2, migration2To3).build().also { instance = it }
        }
    }
}
