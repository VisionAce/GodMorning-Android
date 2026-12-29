package com.cxd.godmorning

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ReadingMigrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun migrationPreservesV1ReadingAndRestoresAnnotationsIdempotently() = runBlocking {
        val name = "migration-${UUID.randomUUID()}.db"
        try {
            val path = context.getDatabasePath(name)
            path.parentFile?.mkdirs()
            SQLiteDatabase.openOrCreateDatabase(path.path, null).use { database ->
                database.execSQL(
                    """
                    CREATE TABLE read_data (
                        id TEXT NOT NULL PRIMARY KEY, created_day INTEGER, ended_day INTEGER,
                        section_name TEXT NOT NULL, section_number TEXT NOT NULL, started_day INTEGER,
                        training_name TEXT NOT NULL, training_topic TEXT NOT NULL, training_year TEXT NOT NULL,
                        type TEXT NOT NULL, day_messages TEXT NOT NULL, outline TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                database.execSQL(
                    "INSERT INTO read_data VALUES ('1', 0, 10, '舊訊息', '第一', 0, '訓練', '主題', '2026', '', '[]', '[]')"
                )
                database.version = 1
            }
            val database = Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(AppDatabase.migration1To2, AppDatabase.migration2To3).build()
            try {
                val cached = database.readDataDao().getAllReadData().first().single()
                assertEquals("舊訊息", cached.section_name)
                assertNull(cached.readingWeek)
                val note = cached.newNote(cached.readingIdentity(listOf(cached)), "綱要", "內容", null)
                val backup = ReadingBackup(listOf(note), emptyList())
                assertEquals(1, backup.mergeInto(database))
                assertEquals(0, backup.mergeInto(database))
                val newer = note.copy(text = "較新的本機內容", modifiedAt = note.modifiedAt + 1)
                database.readingAnnotationDao().saveNote(newer)
                assertEquals(0, backup.mergeInto(database))
                assertEquals(newer, database.readingAnnotationDao().notes().single())

                val deletion = ReadingSyncRecord.Deleted(ReadingDeletion(noteKey(note.id), newer.modifiedAt))
                database.mergeSyncRecords(listOf(deletion))
                database.mergeSyncRecords(listOf(ReadingSyncRecord.Note(newer)))
                assertTrue(database.readingAnnotationDao().notes().isEmpty())
                assertEquals(0, ReadingBackup(listOf(newer), emptyList()).mergeInto(database))
                assertEquals(deletion, database.readSyncRecords()[deletion.key])

                val restored = newer.copy(modifiedAt = newer.modifiedAt + 1)
                database.mergeSyncRecords(listOf(ReadingSyncRecord.Note(restored)))
                database.mergeSyncRecords(listOf(deletion))
                assertEquals(restored, database.readingAnnotationDao().notes().single())
                assertTrue(database.readingAnnotationDao().deletions().isEmpty())
            } finally {
                database.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun bundledHymnsSupportDirectorySearchLyricsAndScorePages() {
        val repository = HymnRepository(context)
        val catalog = HymnCatalog.Main
        val group = repository.directory(catalog).first()
        val section = repository.directory(catalog, group.group).first()
        assertEquals(1, section.first)
        assertTrue(repository.search("榮耀歸於聖父", catalog).any { it.number == "1" })
        val detail = requireNotNull(repository.detail(catalog, "1"))
        assertTrue(detail.lyrics.first().contains("榮耀歸於聖父"))
        val bitmap = requireNotNull(repository.score(detail.pages.first()))
        assertTrue(bitmap.width > 0)
        bitmap.recycle()
    }
}
