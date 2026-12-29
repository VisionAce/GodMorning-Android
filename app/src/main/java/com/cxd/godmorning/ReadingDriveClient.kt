package com.cxd.godmorning

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal data class DriveAccount(val id: String, val email: String?)
internal data class DriveSnapshotFile(val id: String, val name: String)

internal class DriveRequestException(val status: Int, val reason: String?) : IOException("Drive HTTP $status")

internal class ReadingDriveClient(
    private val accessToken: String,
    private val origin: String = "https://www.googleapis.com"
) {
    fun account(): DriveAccount = request("$origin/drive/v3/about?fields=user(permissionId,emailAddress)") { response ->
        val user = response.json().getAsJsonObject("user")
        DriveAccount(user["permissionId"].asString.also { require(it.isNotBlank()) }, user["emailAddress"]?.asString)
    }

    fun snapshots(): List<DriveSnapshotFile> = buildList {
        var token: String? = null
        do {
            val query = "name contains '$NAME_PREFIX' and trashed = false".urlEncoded()
            val paging = token?.let { "&pageToken=${it.urlEncoded()}" }.orEmpty()
            val page = request(
                "$origin/drive/v3/files?spaces=appDataFolder&q=$query&fields=nextPageToken,files(id,name)&pageSize=100$paging"
            ) { it.json() }
            for (entry in page.getAsJsonArray("files") ?: JsonArray()) {
                val file = entry.asJsonObject
                val name = file["name"].asString
                if (name.startsWith(NAME_PREFIX)) add(DriveSnapshotFile(file["id"].asString, name))
            }
            token = page["nextPageToken"]?.asString
        } while (token != null)
    }

    fun download(id: String): List<ReadingSyncRecord> =
        request("$origin/drive/v3/files/${id.urlEncoded()}?alt=media") {
            it.inputStream.use(ReadingDriveSnapshot::decode)
        }

    fun upload(name: String, bytes: ByteArray) {
        val metadata = JsonObject().apply {
            addProperty("name", name)
            addProperty("mimeType", "application/json")
            add("parents", JsonArray().apply { add("appDataFolder") })
        }.toString().toByteArray(Charsets.UTF_8)
        val session = request(
            "$origin/upload/drive/v3/files?uploadType=resumable&fields=id",
            method = "POST", body = metadata,
            headers = mapOf("X-Upload-Content-Type" to "application/json", "X-Upload-Content-Length" to bytes.size.toString())
        ) { requireNotNull(it.getHeaderField("Location")) }
        val target = URL(session)
        val api = URL(origin)
        require(target.protocol == api.protocol && target.host == api.host && target.port == api.port && target.userInfo == null)
        request(session, method = "PUT", body = bytes) { it.json()["id"].asString }
    }

    fun delete(id: String) {
        request("$origin/drive/v3/files/${id.urlEncoded()}", method = "DELETE") { }
    }

    private fun <T> request(
        url: String,
        method: String = "GET",
        body: ByteArray? = null,
        headers: Map<String, String> = emptyMap(),
        read: (HttpURLConnection) -> T
    ): T {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.requestMethod = method
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("Authorization", "Bearer $accessToken")
            headers.forEach(connection::setRequestProperty)
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { it.write(body) }
            }
            val status = connection.responseCode
            if (status !in 200..299) {
                val reason = runCatching {
                    connection.errorStream?.bufferedReader()?.use {
                        JsonParser.parseReader(it).asJsonObject.getAsJsonObject("error")
                            .getAsJsonArray("errors").first().asJsonObject["reason"].asString
                    }
                }.getOrNull()
                throw DriveRequestException(status, reason)
            }
            return read(connection)
        } finally {
            connection.disconnect()
        }
    }

    private fun HttpURLConnection.json(): JsonObject =
        inputStream.bufferedReader().use { JsonParser.parseReader(it).asJsonObject }

    private fun String.urlEncoded() = URLEncoder.encode(this, "UTF-8")

    companion object {
        const val NAME_PREFIX = "godmorning-reading-v1-"
    }
}
