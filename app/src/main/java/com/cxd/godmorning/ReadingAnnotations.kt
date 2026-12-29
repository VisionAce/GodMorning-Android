package com.cxd.godmorning

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "reading_notes")
data class ReadingNote(
    @PrimaryKey val id: String,
    val messageID: String,
    val section: String,
    val text: String,
    val excerpt: String?,
    val modifiedAt: Long,
    val title: String?,
    val week: String?,
    val date: Long?
)

@Entity(tableName = "reading_highlights")
data class ReadingHighlight(
    @PrimaryKey val id: String,
    val messageID: String,
    val documentID: String,
    val section: String,
    val page: String,
    val pageIndex: Int,
    val paragraphIndex: Int,
    val paragraphText: String,
    val excerpt: String,
    val location: Int,
    val length: Int,
    val modifiedAt: Long
) {
    fun isValid(): Boolean =
        pageIndex >= 0 && paragraphIndex >= 0 && location in paragraphText.indices &&
            length in 1..(paragraphText.length - location) &&
            paragraphText.isCodePointBoundary(location) &&
            paragraphText.isCodePointBoundary(location + length) &&
            paragraphText.substring(location, location + length) == excerpt
}

private fun String.isCodePointBoundary(index: Int): Boolean =
    index == 0 || index == length || !(this[index - 1].isHighSurrogate() && this[index].isLowSurrogate())

@Entity(tableName = "reading_deletions")
data class ReadingDeletion(@PrimaryKey val recordKey: String, val modifiedAt: Long)

@Dao
interface ReadingAnnotationDao {
    @Query("SELECT * FROM reading_notes ORDER BY modifiedAt DESC, id")
    fun observeNotes(): Flow<List<ReadingNote>>

    @Query("SELECT * FROM reading_highlights")
    fun observeHighlights(): Flow<List<ReadingHighlight>>

    @Query("SELECT * FROM reading_notes")
    suspend fun notes(): List<ReadingNote>

    @Query("SELECT * FROM reading_highlights")
    suspend fun highlights(): List<ReadingHighlight>

    @Query("SELECT * FROM reading_notes WHERE id = :id")
    suspend fun note(id: String): ReadingNote?

    @Query("SELECT * FROM reading_highlights WHERE id IN (:ids)")
    suspend fun highlights(ids: List<String>): List<ReadingHighlight>

    @Query("SELECT * FROM reading_deletions")
    suspend fun deletions(): List<ReadingDeletion>

    @Query("SELECT * FROM reading_deletions WHERE recordKey = :key")
    suspend fun deletion(key: String): ReadingDeletion?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveDeletion(deletion: ReadingDeletion)

    @Query("DELETE FROM reading_deletions WHERE recordKey = :recordKey")
    suspend fun clearDeletion(recordKey: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveNote(note: ReadingNote)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveHighlight(highlight: ReadingHighlight)

    @Query("DELETE FROM reading_notes WHERE id = :id")
    suspend fun deleteNote(id: String)

    @Query("DELETE FROM reading_highlights WHERE id IN (:ids)")
    suspend fun deleteHighlights(ids: List<String>)
}

internal data class ReadingIdentity(val messageID: String, val ids: Set<String>)

internal fun ReadData_v2.readingIdentity(reads: List<ReadData_v2>): ReadingIdentity {
    val legacyID = legacyMessageID()
    val related = reads.filter {
        (noteMessageID != null && it.noteMessageID == noteMessageID) ||
            (legacyID != null && it.legacyMessageID() == legacyID)
    }
    val explicitIDs = related.mapNotNull { it.noteMessageID }.toSet()
    val messageID = noteMessageID ?: explicitIDs.singleOrNull() ?: legacyID ?: id
    val ids = buildSet {
        add(messageID)
        add(id)
        if (legacyID != null && explicitIDs.size <= 1) add(legacyID)
        related.filter { it.noteMessageID == messageID || (it.noteMessageID == null && explicitIDs.size <= 1) }
            .forEach { add(it.id) }
    }
    return ReadingIdentity(messageID, ids)
}

private fun ReadData_v2.legacyMessageID(): String? {
    val start = started_day ?: return null
    val fields = listOf(training_year, training_name, section_number)
    if (fields.any { it.isBlank() }) return null
    val parts = fields.joinToString("") { "${it.toByteArray(Charsets.UTF_8).size}:$it" }
    return "message-v1:${start.time / 1000}:$parts"
}

internal data class ReadingParagraph(
    val page: String,
    val pageIndex: Int,
    val paragraphIndex: Int,
    val text: String
)

internal fun ReadData_v2.paragraphs(section: String): List<ReadingParagraph> {
    val isOutline = section == "綱要"
    val pages = if (isOutline) outline else day_messages.filter { it.day == section }.flatMap { it.data }
    val marker = if (isOutline) "詩歌：" else "晨興餧養"
    return pages.flatMapIndexed { pageIndex, page ->
        val start = page.context.indexOfFirst { marker in it }.coerceAtLeast(0)
        (start until page.context.size).map { index ->
            ReadingParagraph(page.page, pageIndex, index, page.context[index] + "\n")
        }
    }
}

internal data class ResolvedHighlight(
    val highlight: ReadingHighlight,
    val paragraph: ReadingParagraph,
    val start: Int
) {
    val end = start + highlight.length
}

internal fun ReadingHighlight.resolve(
    paragraphs: List<ReadingParagraph>,
    currentDocumentID: String
): ResolvedHighlight? {
    if (!isValid()) return null
    val original = paragraphs.firstOrNull {
        it.page == page && it.pageIndex == pageIndex && it.paragraphIndex == paragraphIndex
    }
    if (original != null && original.text == paragraphText &&
        (documentID == currentDocumentID || paragraphs.count { it.text == paragraphText } == 1)
    ) {
        return ResolvedHighlight(this, original, location)
    }

    var match: ResolvedHighlight? = null
    for (paragraph in paragraphs) {
        val start = paragraph.text.indexOf(excerpt)
        if (start < 0) continue
        if (match != null || paragraph.text.indexOf(excerpt, start + 1) >= 0) return null
        match = ResolvedHighlight(this, paragraph, start)
    }
    return match
}
