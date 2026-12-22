package ng.drlca.mobile.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * 100% offline hybrid RAG repository bundled inside the APK:
 *   1. SQLite FTS5 lexical search (assets/legal_v3.db)
 *   2. On-device ONNX Runtime semantic search (assets/vectorstore/)
 *   3. Reciprocal Rank Fusion (1 / (60 + rank))
 *   4. Verified NGO directory with DRAC Toll-Free 08000-3000-100 pinned at index 0
 */
class OfflineRepository(private val context: Context) {
    private val vectorStore = OnDeviceVectorStore(context)
    private val sqlite by lazy { LocalSqliteSearch(context, expectedSha256 = vectorStore.corpusSha256) }

    @Volatile
    private var cachedMeta: CorpusMeta? = null

    private data class CorpusMeta(
        val legalNotice: String,
        val refusalMessage: String,
        val statusNotes: Map<String, String>
    )

    private fun loadMeta(): CorpusMeta {
        cachedMeta?.let { return it }
        return try {
            val raw = context.assets.open("legal_corpus_v3.json").bufferedReader().use { it.readText() }
            val j = JSONObject(raw)
            val notesObj = j.optJSONObject("status_notes")
            val notes = HashMap<String, String>()
            if (notesObj != null) {
                val keys = notesObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    notes[k] = notesObj.getString(k)
                }
            }
            val meta = CorpusMeta(
                legalNotice = j.optString("legal_notice"),
                refusalMessage = j.optString(
                    "refusal_message",
                    "I could not find matching text in the saved Nigerian disability law documents."
                ),
                statusNotes = notes
            )
            cachedMeta = meta
            meta
        } catch (_: Exception) {
            CorpusMeta(
                legalNotice = "General information from Nigerian law — not legal advice.",
                refusalMessage = "I could not find matching text in the saved Nigerian disability law documents.",
                statusNotes = emptyMap()
            )
        }
    }

    fun loadNgos(): List<NgoItem> {
        return try {
            val raw = context.assets.open("ngo_verified.json").bufferedReader().use { it.readText() }
            val j = JSONObject(raw)
            val arr = j.getJSONArray("ngos")
            val out = ArrayList<NgoItem>(arr.length())
            for (i in 0 until arr.length()) {
                val n = arr.getJSONObject(i)
                out.add(
                    NgoItem(
                        name = n.optString("name"),
                        disabilityFocus = n.optString("disability_focus"),
                        location = n.optString("location"),
                        phone = n.optString("phone"),
                        email = n.optString("email"),
                        website = n.optString("website"),
                        description = n.optString("description"),
                        isHelpline = n.optBoolean("is_helpline", i == 0)
                    )
                )
            }
            out
        } catch (_: Exception) {
            listOf(
                NgoItem(
                    name = "DRAC Toll-Free (National Helpline)",
                    disabilityFocus = "national helpline",
                    location = "Nigeria (national)",
                    phone = "08000-3000-100",
                    isHelpline = true
                )
            )
        }
    }

    suspend fun searchOffline(
        question: String,
        threadId: String,
        language: AppLanguage
    ): ChatResponse = withContext(Dispatchers.IO) {
        val meta = loadMeta()
        val allNgos = loadNgos()
        val qLower = question.lowercase()

        val helpIntent = Regex("\\b(ngo|help|organisation|organization|contact|support|group|centre|center|phone|call)\\b")
            .containsMatchIn(qLower)
        val matchedNgos = matchNgos(allNgos, qLower, helpIntent)

        // 1. SQLite FTS5 lexical hits
        val ftsHits = sqlite.searchFts(question, limit = 24)

        // 2. On-device ONNX Runtime semantic vector hits (lazy-initialized)
        val vecHits = vectorStore.search(question, topK = 24, minCosine = 0.50)

        // Resolve vector chunk texts from SQLite
        val vecChunkMap = sqlite.getChunksByIds(vecHits.map { it.chunkId })

        // 3. Reciprocal Rank Fusion (1 / (60 + rank))
        val rrfK = 60.0
        data class Fused(
            val item: ExcerptItem,
            var rrf: Double = 0.0,
            val sources: MutableSet<String> = mutableSetOf()
        )
        val fusedMap = LinkedHashMap<Int, Fused>()

        ftsHits.forEachIndexed { idx, (id, item) ->
            val f = fusedMap.getOrPut(id) { Fused(item) }
            f.rrf += 1.0 / (rrfK + idx + 1)
            f.sources.add("fts5")
        }

        vecHits.forEachIndexed { idx, vh ->
            val base = vecChunkMap[vh.chunkId] ?: return@forEachIndexed
            val f = fusedMap.getOrPut(vh.chunkId) { Fused(base.copy(score = vh.cosine)) }
            f.rrf += 1.0 / (rrfK + idx + 1)
            f.sources.add("vector")
        }

        val topExcerpts = fusedMap.values
            .sortedByDescending { it.rrf }
            .take(10)
            .map { f ->
                val label = when {
                    f.sources.size > 1 -> "offline-hybrid"
                    "vector" in f.sources -> "offline-vector"
                    else -> "offline-fts5"
                }
                f.item.copy(retrievalSource = label)
            }

        val seenDocs = topExcerpts.map { it.docId }.toSet()
        val notes = meta.statusNotes.filterKeys { it in seenDocs }.values.toList()

        val modeLabel = when {
            ftsHits.isNotEmpty() && vecHits.isNotEmpty() -> "hybrid"
            vecHits.isNotEmpty() -> "vector"
            else -> "lexical"
        }
        val trace = mutableListOf(
            AgentTraceItem(
                agent = "Offline Hybrid Search",
                status = modeLabel,
                detail = "lexical=${ftsHits.size}, vector=${vecHits.size}"
            )
        )
        if (helpIntent) {
            trace.add(AgentTraceItem("Offline NGO Lookup", "ok", "${matchedNgos.size} org(s) incl. DRAC"))
        }

        val answerText = when {
            topExcerpts.isEmpty() && !helpIntent -> meta.refusalMessage
            topExcerpts.isEmpty() && helpIntent ->
                "Showing saved Nigerian support organisations offline (DRAC Toll-Free 08000-3000-100 first)."
            else -> null
        }

        val offlineLangNote = if (language.isTranslated) {
            "Offline mode: AI translation into ${language.label} needs internet. Showing exact saved English Nigerian law excerpts."
        } else {
            null
        }

        ChatResponse(
            threadId = threadId,
            route = if (helpIntent && topExcerpts.isEmpty()) "ngo" else if (helpIntent) "both" else "legal",
            routeReason = "offline on-device hybrid search",
            language = "en",
            translationNotice = offlineLangNote,
            helpline = HelplineInfo(),
            legalNotice = meta.legalNotice,
            answer = answerText,
            refused = topExcerpts.isEmpty() && !helpIntent,
            excerpts = topExcerpts,
            statusNotes = notes,
            ngos = matchedNgos,
            agentTrace = trace,
            isOfflineFallback = true
        )
    }

    private fun matchNgos(all: List<NgoItem>, qLower: String, helpIntent: Boolean): List<NgoItem> {
        val helpline = all.filter { it.isHelpline }
        if (!helpIntent) return helpline
        val words = Regex("[a-z]{3,}").findAll(qLower).map { it.value }.toSet()
        val scored = all.filter { !it.isHelpline }.map { ngo ->
            val hay = "${ngo.name} ${ngo.location} ${ngo.disabilityFocus} ${ngo.description}".lowercase()
            val hits = words.count { hay.contains(it) }
            ngo to hits
        }.sortedByDescending { it.second }
        val chosen = scored.filter { it.second > 0 }.take(4).map { it.first }
        return helpline + (chosen.ifEmpty { scored.take(3).map { it.first } })
    }

    fun close() {
        sqlite.close()
        vectorStore.close()
    }
}
