package ng.drlca.mobile.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import java.io.File
import java.io.FileOutputStream

/**
 * Offline SQLite FTS5 lexical search over bundled assets/legal_v3.db.
 * Copies the pre-built database from assets once per corpus hash.
 */
class LocalSqliteSearch(
    private val context: Context,
    private val expectedSha256: String = ""
) {
    @Volatile
    private var db: SQLiteDatabase? = null

    private fun ensureOpen(): SQLiteDatabase? {
        db?.let { if (it.isOpen) return it }
        return synchronized(this) {
            db?.let { if (it.isOpen) return it }
            try {
                val targetDir = File(context.filesDir, "offline_db")
                targetDir.mkdirs()
                val suffix = expectedSha256.take(10).ifBlank { "v3" }
                val targetFile = File(targetDir, "legal_$suffix.db")
                if (!targetFile.exists() || targetFile.length() == 0L) {
                    // Clean up older copied DBs to save storage
                    targetDir.listFiles()?.forEach { f ->
                        if (f.name.startsWith("legal_") && f.name != targetFile.name) {
                            f.delete()
                        }
                    }
                    context.assets.open("legal_v3.db").use { input ->
                        FileOutputStream(targetFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                }
                val opened = SQLiteDatabase.openDatabase(
                    targetFile.absolutePath,
                    null,
                    SQLiteDatabase.OPEN_READONLY
                )
                db = opened
                opened
            } catch (e: Exception) {
                Log.e("DRLCA_OFFLINE", "SQLite open failed", e)
                null
            }
        }
    }

    fun getChunksByIds(ids: List<Int>): Map<Int, ExcerptItem> {
        val database = ensureOpen() ?: return emptyMap()
        if (ids.isEmpty()) return emptyMap()
        val placeholders = ids.joinToString(",") { "?" }
        val args = ids.map { it.toString() }.toTypedArray()
        val out = HashMap<Int, ExcerptItem>(ids.size)
        database.rawQuery(
            "SELECT id, doc_id, ref, tag, text FROM chunks WHERE id IN ($placeholders)",
            args
        ).use { c ->
            while (c.moveToNext()) {
                val id = c.getInt(0)
                out[id] = ExcerptItem(
                    tag = c.getString(3),
                    docId = c.getString(1),
                    ref = c.getString(2),
                    text = c.getString(4),
                    score = 0.0,
                    retrievalSource = "offline-vector"
                )
            }
        }
        return out
    }

    @Volatile
    private var fts5Available: Boolean? = null

    fun searchFts(query: String, limit: Int = 24): List<Pair<Int, ExcerptItem>> {
        val database = ensureOpen() ?: return emptyList()
        val tokens = tokenizeForFts(query)
        if (tokens.isEmpty()) return emptyList()

        // Try SQLite FTS5 only if supported by this Android build's libsqlite.
        if (fts5Available != false) {
            val matchExpr = tokens.joinToString(" OR ") { "\"$it\"*" }
            val results = ArrayList<Pair<Int, ExcerptItem>>(limit)
            try {
                database.rawQuery(
                    """
                    SELECT c.id, c.doc_id, c.ref, c.tag, c.text, bm25(chunks_fts) AS rank_score
                    FROM chunks_fts
                    JOIN chunks c ON c.id = chunks_fts.rowid
                    WHERE chunks_fts MATCH ?
                    ORDER BY rank_score ASC
                    LIMIT ?
                    """.trimIndent(),
                    arrayOf(matchExpr, limit.toString())
                ).use { c ->
                    while (c.moveToNext()) {
                        val id = c.getInt(0)
                        val bm25 = c.getDouble(5)
                        val readableScore = (-bm25).coerceAtLeast(0.0)
                        results.add(
                            id to ExcerptItem(
                                tag = c.getString(3),
                                docId = c.getString(1),
                                ref = c.getString(2),
                                text = c.getString(4),
                                score = readableScore,
                                retrievalSource = "offline-fts5"
                            )
                        )
                    }
                }
                fts5Available = true
                return results
            } catch (e: Exception) {
                fts5Available = false
                Log.i("DRLCA_OFFLINE", "SQLite FTS5 unavailable on this device; using built-in SQLite keyword search (${e.message?.take(80)})")
            }
        }

        // Portable fallback that works on 100% of Android builds (API 26+):
        // rank chunks by distinct matched query terms + total term hits via parameterized LIKE.
        return searchPortableSql(database, tokens, limit)
    }

    private fun searchPortableSql(
        database: SQLiteDatabase,
        tokens: List<String>,
        limit: Int
    ): List<Pair<Int, ExcerptItem>> {
        val whereClause = tokens.joinToString(" OR ") { "lower(text) LIKE ? OR lower(tag) LIKE ?" }
        val args = ArrayList<String>(tokens.size * 2)
        for (t in tokens) {
            args.add("%$t%")
            args.add("%$t%")
        }
        val scored = ArrayList<Triple<Int, Double, ExcerptItem>>()
        try {
            database.rawQuery(
                "SELECT id, doc_id, ref, tag, text FROM chunks WHERE $whereClause",
                args.toTypedArray()
            ).use { c ->
                while (c.moveToNext()) {
                    val id = c.getInt(0)
                    val docId = c.getString(1)
                    val ref = c.getString(2)
                    val tag = c.getString(3)
                    val text = c.getString(4)
                    val hay = "$tag $text".lowercase()
                    var distinct = 0
                    var total = 0
                    for (t in tokens) {
                        var idx = hay.indexOf(t)
                        if (idx >= 0) {
                            distinct++
                            while (idx >= 0 && total < 12) {
                                total++
                                idx = hay.indexOf(t, idx + t.length)
                            }
                        }
                    }
                    val score = distinct * 2.0 + total * 0.25
                    if (score > 0.0) {
                        scored.add(
                            Triple(
                                id,
                                score,
                                ExcerptItem(
                                    tag = tag,
                                    docId = docId,
                                    ref = ref,
                                    text = text,
                                    score = score,
                                    retrievalSource = "offline-sql"
                                )
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("DRLCA_OFFLINE", "Portable SQLite search failed", e)
            return emptyList()
        }
        scored.sortByDescending { it.second }
        return scored.take(limit).map { it.first to it.third }
    }

    private fun tokenizeForFts(raw: String): List<String> {
        val stop = setOf(
            "the", "and", "for", "with", "that", "this", "from", "are", "was", "were",
            "have", "has", "had", "can", "could", "will", "would", "should", "about",
            "what", "when", "where", "who", "how", "why", "under", "does", "did", "not",
            "you", "your", "they", "them", "their", "because", "into", "over", "also"
        )
        return Regex("[a-z0-9]{2,}")
            .findAll(raw.lowercase())
            .map { it.value }
            .filter { it !in stop }
            .distinct()
            .take(12)
            .toList()
    }

    fun close() {
        try {
            db?.close()
        } catch (_: Exception) {
        }
        db = null
    }
}
