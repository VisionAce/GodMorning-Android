package com.cxd.godmorning

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.net.InetSocketAddress

class ReadingDriveSyncTest {
    @Test
    fun deviceSnapshotsMergeOfflineChangesWithoutRestoringDeletedNotes() = runBlocking {
        FakeDrive().use { drive ->
            val client = ReadingDriveClient("test-token", drive.origin)
            val a = "${ReadingDriveClient.NAME_PREFIX}device-a.json"
            val b = "${ReadingDriveClient.NAME_PREFIX}device-b.json"
            val first = note("00000000-0000-0000-0000-000000000001", "原稿", 100)
            val second = note("00000000-0000-0000-0000-000000000002", "裝置 B 新增", 101)
            val deleted = ReadingSyncRecord.Deleted(ReadingDeletion(first.key, 102))

            assertEquals("drive-owner", client.account().id)
            synchronizeDrive(client, a, mapOf(first.key to first)) { true }
            assertEquals(mapOf(first.key to first), synchronizeDrive(client, b, emptyMap()) { true })

            val onB = mapOf(deleted.key to deleted, second.key to second)
            assertEquals(onB, synchronizeDrive(client, b, onB) { true })
            assertEquals(onB, synchronizeDrive(client, a, mapOf(first.key to first)) { true })

            val edit = second.copy(note = second.note.copy(text = "裝置 A 編輯", modifiedAt = 103))
            val onA = mapOf(deleted.key to deleted, edit.key to edit)
            assertEquals(onA, synchronizeDrive(client, a, onA) { true })
            assertEquals(onA, synchronizeDrive(client, b, onB) { true })
            assertEquals(listOf(a, b), client.snapshots().map { it.name }.sorted())
            assertEquals(3, drive.uploadCount)
        }
    }

    @Test
    fun identicalTimestampsResolveConsistentlyAndDeletionWins() {
        val first = note("00000000-0000-0000-0000-000000000001", "甲", 100)
        val second = first.copy(note = first.note.copy(text = "乙"))
        fun merge(vararg records: ReadingSyncRecord) =
            mutableMapOf<String, ReadingSyncRecord>().apply { mergeDriveRecords(records.asList()) }
        assertEquals(merge(first, second), merge(second, first))
        val deleted = ReadingSyncRecord.Deleted(ReadingDeletion(first.key, 100))
        assertEquals(deleted, merge(first, deleted, second)[first.key])
    }

    private fun note(id: String, text: String, at: Long) =
        ReadingSyncRecord.Note(ReadingNote(id, "message", "綱要", text, "摘錄", at, "標題", null, null))

    private class FakeDrive : AutoCloseable {
        private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val origin = "http://127.0.0.1:${server.address.port}"
        private val files = linkedMapOf<String, Pair<String, ByteArray>>()
        private val uploads = mutableMapOf<String, String>()
        private var nextId = 0
        var uploadCount = 0
            private set

        init {
            server.createContext("/") { exchange ->
                exchange.use { handle(it) }
            }
            server.start()
        }

        private fun handle(call: HttpExchange) {
            if (call.requestHeaders.getFirst("Authorization") != "Bearer test-token") {
                call.sendResponseHeaders(401, -1)
                return
            }
            val path = call.requestURI.path
            val id = path.substringAfterLast('/')
            when {
                path == "/drive/v3/about" -> call.reply("""{"user":{"permissionId":"drive-owner"}}""".toByteArray())
                path == "/drive/v3/files" -> {
                    val offset = call.requestURI.query.substringAfter("pageToken=", "0").toInt()
                    val page = JsonArray()
                    files.entries.drop(offset).take(1).forEach { (key, file) ->
                        page.add(JsonObject().apply {
                            addProperty("id", key)
                            addProperty("name", file.first)
                        })
                    }
                    val result = JsonObject().apply {
                        add("files", page)
                        if (offset + 1 < files.size) addProperty("nextPageToken", offset + 1)
                    }
                    call.reply(result.toString().toByteArray())
                }
                path == "/upload/drive/v3/files" && call.requestMethod == "POST" -> {
                    val metadata = JsonParser.parseReader(call.requestBody.reader()).asJsonObject
                    check(metadata.getAsJsonArray("parents").single().asString == "appDataFolder")
                    val uploadId = (++nextId).toString()
                    uploads[uploadId] = metadata["name"].asString
                    call.responseHeaders.set("Location", "$origin/upload-session/$uploadId")
                    call.sendResponseHeaders(200, -1)
                }
                path.startsWith("/upload-session/") && call.requestMethod == "PUT" -> {
                    files[id] = checkNotNull(uploads.remove(id)) to call.requestBody.readBytes()
                    uploadCount++
                    call.reply("""{"id":"$id"}""".toByteArray())
                }
                call.requestMethod == "DELETE" && files.remove(id) != null -> call.sendResponseHeaders(204, -1)
                call.requestMethod == "GET" && files.containsKey(id) -> call.reply(files.getValue(id).second)
                else -> call.sendResponseHeaders(404, -1)
            }
        }

        private fun HttpExchange.reply(bytes: ByteArray) {
            sendResponseHeaders(200, bytes.size.toLong())
            responseBody.write(bytes)
        }

        override fun close() = server.stop(0)
    }
}
