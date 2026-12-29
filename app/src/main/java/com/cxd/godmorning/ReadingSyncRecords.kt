package com.cxd.godmorning

import androidx.room.withTransaction

internal fun noteKey(id: String) = "note-$id"
internal fun highlightKey(id: String) = "highlight-$id"

internal data class SyncVersion(val modifiedAt: Long, val deleted: Boolean) : Comparable<SyncVersion> {
    override fun compareTo(other: SyncVersion): Int =
        modifiedAt.compareTo(other.modifiedAt).takeIf { it != 0 } ?: deleted.compareTo(other.deleted)
}

internal sealed interface ReadingSyncRecord {
    val key: String
    val version: SyncVersion

    data class Note(val note: ReadingNote) : ReadingSyncRecord {
        override val key = noteKey(note.id)
        override val version = SyncVersion(note.modifiedAt, deleted = false)
    }

    data class Highlight(val highlight: ReadingHighlight) : ReadingSyncRecord {
        override val key = highlightKey(highlight.id)
        override val version = SyncVersion(highlight.modifiedAt, deleted = false)
    }

    data class Deleted(val deletion: ReadingDeletion) : ReadingSyncRecord {
        override val key = deletion.recordKey
        override val version = SyncVersion(deletion.modifiedAt, deleted = true)
    }
}

internal suspend fun AppDatabase.readSyncRecords() = withTransaction {
    readingAnnotationDao().syncRecords()
}

internal suspend fun AppDatabase.mergeSyncRecords(records: Collection<ReadingSyncRecord>) = withTransaction {
    val dao = readingAnnotationDao()
    val existing = dao.syncRecords()
    for (record in records) {
        val local = existing[record.key]
        if (record == local || (local != null && record.compareForSync(local) < 0)) continue
        when (record) {
            is ReadingSyncRecord.Note -> {
                dao.saveNote(record.note)
                dao.clearDeletion(record.key)
            }
            is ReadingSyncRecord.Highlight -> {
                dao.saveHighlight(record.highlight)
                dao.clearDeletion(record.key)
            }
            is ReadingSyncRecord.Deleted -> {
                val id = record.key.substringAfter('-')
                if (record.key.startsWith("note-")) dao.deleteNote(id)
                else dao.deleteHighlights(listOf(id))
                dao.saveDeletion(record.deletion)
            }
        }
    }
}

private suspend fun ReadingAnnotationDao.syncRecords() = buildList<ReadingSyncRecord> {
    addAll(notes().map { ReadingSyncRecord.Note(it) })
    addAll(highlights().map { ReadingSyncRecord.Highlight(it) })
    addAll(deletions().map { ReadingSyncRecord.Deleted(it) })
}.associateBy { it.key }

internal fun nextAnnotationTimestamp(previous: Long): Long =
    maxOf(System.currentTimeMillis(), Math.addExact(previous, 1L))
