package com.cxd.godmorning

import androidx.room.withTransaction
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.UUID

internal data class ReadingBackup(val notes: List<ReadingNote>, val highlights: List<ReadingHighlight>) {
    fun encode(exportedAt: Long = System.currentTimeMillis()): ByteArray {
        val gson = GsonBuilder().setPrettyPrinting().create()
        val data = JsonObject().apply {
            addProperty("format", FORMAT)
            addProperty("version", VERSION)
            addProperty("exportedAt", exportedAt)
            add("notes", gson.toJsonTree(notes.map { note ->
                JsonObject().apply {
                    addProperty("id", note.id)
                    addProperty("messageID", note.messageID)
                    addProperty("section", note.section)
                    addProperty("text", note.text)
                    note.excerpt?.let { addProperty("excerpt", it) }
                    note.title?.let { title ->
                        add("origin", JsonObject().apply {
                            addProperty("title", title)
                            note.week?.let { addProperty("week", it) }
                            note.date?.let { addProperty("date", it) }
                        })
                    }
                    addProperty("modifiedAt", note.modifiedAt)
                }
            }))
            add("highlights", gson.toJsonTree(highlights))
        }
        return gson.toJson(data).toByteArray(Charsets.UTF_8).also { checkSize(it.size) }
    }

    suspend fun mergeInto(database: AppDatabase): Int = database.withTransaction {
        val dao = database.readingAnnotationDao()
        val existingNotes = dao.notes().associateBy { it.id }
        val existingHighlights = dao.highlights().associateBy { it.id }
        val deletions = dao.deletions().associateBy { it.recordKey }
        val changedNotes = notes.filter { note ->
            val newest = maxOf(existingNotes[note.id]?.modifiedAt ?: Long.MIN_VALUE,
                deletions[noteKey(note.id)]?.modifiedAt ?: Long.MIN_VALUE)
            note.modifiedAt > newest
        }
        val changedHighlights = highlights.filter { mark ->
            val newest = maxOf(existingHighlights[mark.id]?.modifiedAt ?: Long.MIN_VALUE,
                deletions[highlightKey(mark.id)]?.modifiedAt ?: Long.MIN_VALUE)
            mark.modifiedAt > newest
        }
        changedNotes.forEach { note ->
            val previous = existingNotes[note.id]
            val merged = if (note.title == null && previous != null) {
                note.copy(title = previous.title, week = previous.week, date = previous.date)
            } else {
                note
            }
            dao.saveNote(merged)
            dao.clearDeletion(noteKey(note.id))
        }
        changedHighlights.forEach { highlight ->
            dao.saveHighlight(highlight)
            dao.clearDeletion(highlightKey(highlight.id))
        }
        changedNotes.size + changedHighlights.size
    }

    companion object {
        private const val FORMAT = "ReadFreshAnnotations"
        private const val VERSION = 1
        private const val MAX_SIZE = 64 * 1024 * 1024

        suspend fun snapshot(database: AppDatabase): ReadingBackup = database.withTransaction {
            val dao = database.readingAnnotationDao()
            ReadingBackup(dao.notes(), dao.highlights())
        }

        internal fun readLimited(input: InputStream): ByteArray {
            val buffer = ByteArray(8192)
            val output = ByteArrayOutputStream()
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                checkSize(output.size() + count)
                output.write(buffer, 0, count)
            }
            return output.toByteArray()
        }

        fun decode(input: InputStream): ReadingBackup =
            decode(JsonParser.parseString(readLimited(input).toString(Charsets.UTF_8)).asJsonObject)

        internal fun decode(root: JsonObject): ReadingBackup {
            require(root.string("format") == FORMAT) { "請選擇 ReadFresh 匯出的筆記備份。" }
            require(root.integer("version") == VERSION) { "此備份版本目前無法讀取。" }
            root.timestamp("exportedAt")
            val notes = root.getAsJsonArray("notes").map { element ->
                val note = element.asJsonObject
                val origin = note.get("origin")?.takeUnless { it.isJsonNull }?.asJsonObject
                ReadingNote(
                    note.uuid(), note.identifier("messageID"), note.identifier("section"),
                    note.string("text"), note.optionalString("excerpt"), note.timestamp("modifiedAt"),
                    origin?.string("title"), origin?.optionalString("week"),
                    origin?.get("date")?.takeUnless { it.isJsonNull }?.let { origin.timestamp("date") }
                )
            }
            val highlights = root.getAsJsonArray("highlights").map { element ->
                val mark = element.asJsonObject
                ReadingHighlight(
                    mark.uuid(), mark.identifier("messageID"), mark.identifier("documentID"),
                    mark.identifier("section"), mark.string("page"), mark.integer("pageIndex"),
                    mark.integer("paragraphIndex"), mark.string("paragraphText"), mark.string("excerpt"),
                    mark.integer("location"), mark.integer("length"), mark.timestamp("modifiedAt")
                ).also { require(it.isValid()) }
            }
            require(notes.distinctBy { it.id }.size == notes.size)
            require(highlights.distinctBy { it.id }.size == highlights.size)
            return ReadingBackup(notes, highlights)
        }

        private fun checkSize(size: Int) = require(size <= MAX_SIZE) { "備份檔案超過 64 MB。" }

        private fun JsonObject.string(key: String): String {
            val value = getAsJsonPrimitive(key)
            require(value.isString)
            return value.asString
        }

        private fun JsonObject.optionalString(key: String): String? =
            get(key)?.takeUnless { it.isJsonNull }?.let { string(key) }

        private fun JsonObject.identifier(key: String): String = string(key).also { require(it.isNotEmpty()) }

        private fun JsonObject.uuid(): String {
            val raw = string("id")
            val uuid = UUID.fromString(raw).toString()
            require(uuid.equals(raw, ignoreCase = true))
            return uuid
        }

        private fun JsonObject.integer(key: String): Int {
            val value = getAsJsonPrimitive(key)
            require(value.isNumber)
            return value.asBigDecimal.intValueExact()
        }

        private fun JsonObject.timestamp(key: String): Long {
            val value = getAsJsonPrimitive(key)
            require(value.isNumber)
            val millis = value.asBigDecimal.toBigInteger()
            if (millis.bitLength() > 63) throw ArithmeticException("Timestamp is outside the Long range")
            return millis.toLong()
        }
    }
}
