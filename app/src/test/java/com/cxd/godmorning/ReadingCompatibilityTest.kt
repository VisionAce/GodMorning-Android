package com.cxd.godmorning

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

class ReadingCompatibilityTest {
    @Test
    fun noteSearchCombinesKeywordsAcrossFieldsAndUsesLocalModificationDate() {
        val start = Instant.parse("2026-11-08T16:00:00Z").toEpochMilli()
        val end = Instant.parse("2026-11-09T16:00:00Z").toEpochMilli()
        val note = ReadingNote("1", "message", "綱要", "Café", "憑信", start, "題目", "第四週", 0L)
        val last = note.copy(id = "2", modifiedAt = end - 1)
        val notes = listOf(note, last, note.copy(id = "3", modifiedAt = start - 1),
            note.copy(id = "4", modifiedAt = end), note.copy(id = "5", excerpt = null))
        val day = LocalDate.of(2026, 11, 9)
        val zone = ZoneId.of("Asia/Taipei")

        assertEquals(listOf(note, last),
            filterReadingNotes(notes, "ＣＡＦＥ　憑信 第四週 題目 綱要", day..day, zone))
        assertEquals(notes, filterReadingNotes(notes, "   ", null, zone))
    }

    @Test
    fun taipeiWeekRollsOverOnSundayAtEight() {
        val previous = read("10", "2026-11-02")
        val next = read("11", "2026-11-09")
        val reads = listOf(previous, next)
        val before = ReadingWeek(Instant.parse("2026-11-08T11:59:59Z"))
        val after = ReadingWeek(Instant.parse("2026-11-08T12:00:00Z"))

        assertEquals(listOf(previous), before.current(reads))
        assertTrue(before.archived(reads).isEmpty())
        assertEquals(listOf(next), after.current(reads))
        assertEquals(listOf(previous), after.archived(reads))
    }

    @Test
    fun legacyDatesUseMondayNoonAndKeepTheLatestRevision() {
        val original = read("10", "not-a-date")
        val revision = original.copy(id = "11", created_day = date("2026-11-03T00:00:00Z"))
        val week = ReadingWeek(Instant.parse("2026-11-08T00:00:00Z"))

        assertEquals(listOf(revision), week.current(listOf(original, revision)))
        assertTrue(week.archived(listOf(original, revision)).isEmpty())
    }

    @Test
    fun iosBackupPreservesUtf16OffsetsAndMatchesLegacyDocumentIDs() {
        val read = read("10", "2026-11-02")
        val revised = read.copy(id = "11", noteMessageID = "stable-id")
        val identity = revised.readingIdentity(listOf(read, revised))
        assertEquals(setOf("stable-id", "10", "11", "message-v1:1793577600:4:20266:訓練6:第一"), identity.ids)

        val json = """
            {
              "format": "ReadFreshAnnotations", "version": 1, "exportedAt": 1793577600000.25,
              "notes": [{
                "id": "235B29DC-E580-40F6-9223-79E2A9E6BCDA", "messageID": "10", "section": "綱要",
                "text": "筆記", "excerpt": "📖", "modifiedAt": 1793577600000.25,
                "origin": {"title": "原文", "week": "第一", "date": 1793577600000}
              }],
              "highlights": [{
                "id": "B42A8260-B025-4E25-BF8A-11756C5C682A", "messageID": "10", "documentID": "10",
                "section": "綱要", "page": "1", "pageIndex": 0, "paragraphIndex": 0,
                "paragraphText": "讀📖經\n", "excerpt": "📖", "location": 1, "length": 2,
                "modifiedAt": 1793577600000.25
              }]
            }
        """.trimIndent()
        val backup = ReadingBackup.decode(json.byteInputStream())
        assertEquals(backup, ReadingBackup.decode(backup.encode().inputStream()))
        assertEquals(1793577600000L, backup.notes.single().modifiedAt)
        assertEquals("原文", backup.notes.single().title)
        assertTrue(backup.notes.single().messageID in identity.ids)

        val mark = backup.highlights.single()
        val moved = ReadingParagraph("2", 1, 1, "一起讀📖經\n")
        assertEquals(3, mark.resolve(listOf(moved), revised.id)?.start)
        assertNull(mark.resolve(listOf(moved, moved.copy(pageIndex = 2)), revised.id))
        assertThrows(IllegalArgumentException::class.java) {
            ReadingBackup.decode(json.replace("\"length\": 2", "\"length\": 1").byteInputStream())
        }
        assertThrows(ArithmeticException::class.java) {
            ReadingBackup.decode(json.replace("1793577600000.25", "9223372036854775808").byteInputStream())
        }
    }

    private fun read(id: String, week: String) = ReadData_v2(
        id = id,
        created_day = date("2026-11-02T00:00:00Z"),
        started_day = date("2026-11-02T00:00:00Z"),
        ended_day = date("2026-11-09T00:00:00Z"),
        section_name = "原文", section_number = "第一", training_name = "訓練",
        training_topic = "主題", training_year = "2026", type = "",
        day_messages = emptyList(), outline = emptyList(), readingWeek = week
    )

    private fun date(iso: String) = Date.from(Instant.parse(iso))
}
