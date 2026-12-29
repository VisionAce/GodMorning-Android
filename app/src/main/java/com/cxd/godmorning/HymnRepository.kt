package com.cxd.godmorning

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.AtomicFile
import java.io.File
import java.util.zip.ZipFile

internal enum class HymnCatalog(val id: Int, val label: String) {
    Main(1, "大本詩歌"),
    Supplement(2, "補充本"),
    Children(3, "兒童詩歌")
}

internal data class HymnSummary(val catalog: HymnCatalog, val number: String, val title: String, val excerpt: String? = null) {
    val key = "${catalog.id}-$number"
}

internal data class HymnDirectory(val group: Int, val title: String, val first: Int, val last: Int)

internal data class HymnDetail(
    val title: String,
    val lyrics: List<String>,
    val pages: List<String>
)

internal class HymnRepository(private val context: Context) {
    fun directory(catalog: HymnCatalog, group: Int? = null): List<HymnDirectory> {
        val groupFilter = if (group == null) "" else "AND group_id = ?"
        val arguments = listOfNotNull(catalog.id.toString(), if (group == null) "1" else "2", group?.toString())
        return query(
            """
            SELECT group_id, dir, begin, end FROM hdir
            WHERE language = 'big5' AND catalog = ? AND level = ? $groupFilter ORDER BY group_id, begin, end
            """.trimIndent(), *arguments.toTypedArray()
        ) { HymnDirectory(getInt(0), getString(1), getInt(2), getInt(3)) }
    }

    fun hymns(catalog: HymnCatalog): List<HymnSummary> = query(
        """
        SELECT number, lyric FROM hymnal WHERE language = 'big5' AND catalog = ? AND serial = '0'
        ORDER BY number LIKE '附%', CAST(number AS INTEGER), number, article
        """.trimIndent(), catalog.id.toString()
    ) { HymnSummary(catalog, getString(0), getString(1).lyric().lineSequence().first()) }
        .distinctBy { it.number }

    fun search(term: String, catalog: HymnCatalog?): List<HymnSummary> = query(
        """
        WITH matches AS (
            SELECT catalog, number, lyric AS excerpt, _id, 0 AS source
            FROM hymnal WHERE language = 'big5' AND instr(lower(lyric), lower(?)) > 0
            UNION ALL
            SELECT catalog, number, chorus, _id, 1
            FROM hchorus WHERE language = 'big5' AND instr(lower(chorus), lower(?)) > 0
        )
        SELECT m.catalog, m.number, COALESCE((
            SELECT lyric FROM hymnal AS h WHERE language = 'big5' AND h.catalog = m.catalog
                AND h.number = m.number AND serial = '0' ORDER BY article LIMIT 1
        ), ''), (
            SELECT excerpt FROM matches AS match
            WHERE match.catalog = m.catalog AND match.number = m.number ORDER BY source, _id LIMIT 1
        )
        FROM matches AS m WHERE m.catalog BETWEEN 1 AND 3 AND (? = '0' OR m.catalog = ?)
        GROUP BY m.catalog, m.number
        ORDER BY m.catalog, m.number LIKE '附%', CAST(m.number AS INTEGER), m.number LIMIT 100
        """.trimIndent(), term, term, (catalog?.id ?: 0).toString(), (catalog?.id ?: 0).toString()
    ) {
        val book = HymnCatalog.entries.first { it.id == getInt(0) }
        val title = getString(2).lyric().lineSequence().first()
        val lines = getString(3).lyric().lines()
        val start = lines.indexOfFirst { it.contains(term, ignoreCase = true) }.coerceAtLeast(0)
        HymnSummary(book, getString(1), title, lines.drop(start).take(4).joinToString("\n"))
    }

    fun detail(catalog: HymnCatalog, number: String): HymnDetail? {
        val summary = hymns(catalog).firstOrNull { it.number == number } ?: return null
        val arguments = arrayOf(catalog.id.toString(), number)
        val verses = query(
            """
            SELECT article, serial, lyric FROM hymnal WHERE language = 'big5' AND catalog = ? AND number = ?
            AND CAST(serial AS INTEGER) > 0 ORDER BY article, CAST(serial AS INTEGER)
            """.trimIndent(), *arguments
        ) { Verse(getInt(0), getInt(1), getString(2).lyric()) }
        val choruses = query(
            """
            SELECT article, begin, end, chorus FROM hchorus
            WHERE language = 'big5' AND catalog = ? AND number = ? ORDER BY article, serial
            """.trimIndent(), *arguments
        ) { Chorus(getInt(0), getInt(1), getInt(2), getString(3).lyric()) }
        val lyrics = verses.map { verse ->
            val refrain = choruses.filter { it.article == verse.article && verse.number in it.first..it.last }
            (listOf("${verse.number}.\n${verse.text}") + refrain.map { "副歌\n${it.text}" }).joinToString("\n\n")
        }
        val pages = context.assets.open("hymn-scores.tsv").bufferedReader().useLines { lines ->
            val key = "${catalog.id}-$number|"
            lines.firstOrNull { it.startsWith(key) }?.removePrefix(key)?.split(',').orEmpty()
        }
        return HymnDetail(summary.title, lyrics, pages)
    }

    fun score(name: String): Bitmap? = openScores().use { zip ->
        val entry = zip.getEntry(name) ?: return null
        zip.getInputStream(entry).use { BitmapFactory.decodeStream(it) }
    }

    private fun openScores() = ZipFile(localAsset("hymn-scores.zip"))

    private fun <T> query(sql: String, vararg arguments: String, read: Cursor.() -> T): List<T> =
        SQLiteDatabase.openDatabase(localAsset("hymns.db").path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery(sql, arrayOf(*arguments)).use { cursor ->
                buildList { while (cursor.moveToNext()) add(cursor.read()) }
            }
        }

    private fun localAsset(name: String): File = synchronized(assetLock) {
        val file = File(context.cacheDir, "readfresh-1.9.3-$name")
        if (!file.exists()) {
            val atomic = AtomicFile(file)
            val output = atomic.startWrite()
            try {
                context.assets.open(name).use { it.copyTo(output) }
                atomic.finishWrite(output)
            } catch (error: Exception) {
                atomic.failWrite(output)
                throw error
            }
        }
        file
    }

    private fun String.lyric() = replace("\\n", "\n").trim()
    private data class Verse(val article: Int, val number: Int, val text: String)
    private data class Chorus(val article: Int, val first: Int, val last: Int, val text: String)

    private companion object {
        val assetLock = Any()
    }
}
