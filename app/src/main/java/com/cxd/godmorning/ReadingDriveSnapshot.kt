package com.cxd.godmorning

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.InputStream

private val gson = Gson()
private val deletionKey = Regex("(note|highlight)-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")

// An equal timestamp can occur if devices edit independently in the same millisecond.
internal fun ReadingSyncRecord.compareForSync(other: ReadingSyncRecord): Int {
    val versionOrder = version.compareTo(other.version)
    if (versionOrder != 0 || this == other) return versionOrder
    return gson.toJson(this).compareTo(gson.toJson(other))
}

internal fun MutableMap<String, ReadingSyncRecord>.mergeDriveRecords(records: Iterable<ReadingSyncRecord>) {
    for (record in records) {
        val existing = this[record.key]
        if (existing == null || record.compareForSync(existing) > 0) this[record.key] = record
    }
}

internal object ReadingDriveSnapshot {
    fun encode(records: Collection<ReadingSyncRecord>): ByteArray {
        val backup = ReadingBackup(
            records.filterIsInstance<ReadingSyncRecord.Note>().map { it.note }.sortedBy { it.id },
            records.filterIsInstance<ReadingSyncRecord.Highlight>().map { it.highlight }.sortedBy { it.id }
        )
        val deletions = records.filterIsInstance<ReadingSyncRecord.Deleted>()
            .map { it.deletion }.sortedBy { it.recordKey }
        val root = JsonObject().apply {
            addProperty("version", 1)
            add("backup", JsonParser.parseString(backup.encode(exportedAt = 0).toString(Charsets.UTF_8)))
            add("deletions", gson.toJsonTree(deletions))
        }
        val bytes = gson.toJson(root).toByteArray(Charsets.UTF_8)
        require(bytes.size <= 64 * 1024 * 1024)
        return bytes
    }

    fun decode(input: InputStream): List<ReadingSyncRecord> {
        val bytes = ReadingBackup.readLimited(input)
        val root = JsonParser.parseString(bytes.toString(Charsets.UTF_8)).asJsonObject
        require(root.getAsJsonPrimitive("version").asBigDecimal.intValueExact() == 1)
        val backup = ReadingBackup.decode(root.getAsJsonObject("backup"))
        val deletions = root.getAsJsonArray("deletions").map { value ->
            val entry = value.asJsonObject
            val key = entry.getAsJsonPrimitive("recordKey").asString
            require(deletionKey.matches(key))
            val time = entry.getAsJsonPrimitive("modifiedAt").asBigDecimal.longValueExact()
            ReadingSyncRecord.Deleted(ReadingDeletion(key, time))
        }
        val records = backup.notes.map { ReadingSyncRecord.Note(it) } +
            backup.highlights.map { ReadingSyncRecord.Highlight(it) } + deletions
        require(records.distinctBy { it.key }.size == records.size)
        return records
    }
}
