package ng.drlca.mobile.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class ApiClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun normalizeBase(baseUrl: String): String {
        val trimmed = baseUrl.trim().trimEnd('/')
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
    }

    suspend fun checkHealth(baseUrl: String): HealthStatus = withContext(Dispatchers.IO) {
        try {
            val url = "${normalizeBase(baseUrl)}/health"
            val req = Request.Builder().url(url).get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext HealthStatus(false, "HTTP ${resp.code}")
                }
                val json = JSONObject(resp.body?.string() ?: "{}")
                HealthStatus(
                    ok = json.optString("status") == "ok",
                    message = "Connected",
                    corpusVersion = json.optString("corpus_version"),
                    corpusChunks = json.optInt("corpus_chunks"),
                    faissReady = json.optBoolean("faiss_ready"),
                    faissChunks = json.optInt("faiss_chunks"),
                    model = json.optString("model"),
                    deepseekConfigured = json.optBoolean("deepseek_configured")
                )
            }
        } catch (e: Exception) {
            HealthStatus(false, e.message ?: "Unreachable")
        }
    }

    suspend fun resetThread(baseUrl: String, threadId: String) = withContext(Dispatchers.IO) {
        try {
            val url = "${normalizeBase(baseUrl)}/reset/$threadId"
            val req = Request.Builder()
                .url(url)
                .post("".toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(req).execute().use { }
        } catch (_: Exception) {
            // Best-effort when offline
        }
    }

    suspend fun sendChat(
        baseUrl: String,
        message: String,
        threadId: String,
        language: AppLanguage,
        plainLanguage: Boolean = true,
        userName: String? = null,
        attachment: PendingAttachment? = null
    ): ChatResponse = withContext(Dispatchers.IO) {
        val url = "${normalizeBase(baseUrl)}/chat"
        val cleanName = userName?.trim()?.takeIf { it.isNotEmpty() }
        val req = if (attachment == null) {
            val jsonObj = JSONObject()
                .put("message", message)
                .put("thread_id", threadId)
                .put("language", language.code)
                .put("use_llm", true)
                .put("plain_language", plainLanguage)
                .put("use_faiss", true)
            if (cleanName != null) jsonObj.put("user_name", cleanName)
            val payload = jsonObj.toString()
            Request.Builder()
                .url(url)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
        } else {
            val part = attachment.bytes.toRequestBody(
                attachment.mimeType.toMediaTypeOrNull() ?: "application/octet-stream".toMediaType()
            )
            val builder = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("message", message)
                .addFormDataPart("thread_id", threadId)
                .addFormDataPart("language", language.code)
                .addFormDataPart("use_llm", "true")
                .addFormDataPart("plain_language", plainLanguage.toString())
                .addFormDataPart("use_faiss", "true")
            if (cleanName != null) builder.addFormDataPart("user_name", cleanName)
            builder.addFormDataPart("file", attachment.name, part)
            Request.Builder().url(url).post(builder.build()).build()
        }

        http.newCall(req).execute().use { resp ->
            val raw = resp.body?.string() ?: "{}"
            if (!resp.isSuccessful) {
                throw IllegalStateException("Server returned HTTP ${resp.code}: ${raw.take(200)}")
            }
            parseChatResponse(JSONObject(raw))
        }
    }

    private fun parseChatResponse(j: JSONObject): ChatResponse {
        val helpObj = j.optJSONObject("helpline")
        val helpline = HelplineInfo(
            name = helpObj?.optString("name")?.ifBlank { null } ?: "DRAC Toll-Free (National Helpline)",
            phone = helpObj?.optString("phone")?.ifBlank { null } ?: "08000-3000-100"
        )

        val citeArr = j.optJSONArray("cite_check")
        val cites = ArrayList<CitationCheckItem>()
        if (citeArr != null) {
            for (i in 0 until citeArr.length()) {
                val c = citeArr.getJSONObject(i)
                cites.add(CitationCheckItem(c.optString("tag"), c.optBoolean("number_ok")))
            }
        }

        val exArr = j.optJSONArray("excerpts")
        val excerpts = ArrayList<ExcerptItem>()
        if (exArr != null) {
            for (i in 0 until exArr.length()) {
                val e = exArr.getJSONObject(i)
                excerpts.add(
                    ExcerptItem(
                        tag = e.optString("tag"),
                        docId = e.optString("doc_id"),
                        ref = e.optString("ref"),
                        text = e.optString("text"),
                        score = e.optDouble("score", 0.0),
                        retrievalSource = e.optString("retrieval_source", "lexical")
                    )
                )
            }
        }

        val notesArr = j.optJSONArray("status_notes")
        val notes = ArrayList<String>()
        if (notesArr != null) {
            for (i in 0 until notesArr.length()) {
                notes.add(notesArr.getString(i))
            }
        }

        val ngoArr = j.optJSONArray("ngos")
        val ngos = ArrayList<NgoItem>()
        if (ngoArr != null) {
            for (i in 0 until ngoArr.length()) {
                val n = ngoArr.getJSONObject(i)
                ngos.add(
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
        }

        val attArr = j.optJSONArray("attachment_summaries")
        val atts = ArrayList<String>()
        if (attArr != null) {
            for (i in 0 until attArr.length()) atts.add(attArr.getString(i))
        }

        val trArr = j.optJSONArray("agent_trace")
        val trace = ArrayList<AgentTraceItem>()
        if (trArr != null) {
            for (i in 0 until trArr.length()) {
                val t = trArr.getJSONObject(i)
                trace.add(
                    AgentTraceItem(
                        agent = t.optString("agent"),
                        status = t.optString("status"),
                        detail = t.optString("detail")
                    )
                )
            }
        }

        val newsArr = j.optJSONArray("case_news_items")
        val newsItems = ArrayList<CaseNewsItem>()
        if (newsArr != null) {
            for (i in 0 until newsArr.length()) {
                val item = newsArr.getJSONObject(i)
                newsItems.add(
                    CaseNewsItem(
                        index = item.optInt("index", i + 1),
                        title = item.optString("title"),
                        source = item.optString("source"),
                        published = item.optString("published"),
                        url = item.optString("url"),
                        trusted = item.optBoolean("trusted", false)
                    )
                )
            }
        }

        return ChatResponse(
            threadId = j.optString("thread_id", "default"),
            route = j.optString("route", "clarify"),
            routeReason = j.optString("route_reason"),
            language = j.optString("language", "en"),
            translationNotice = if (j.isNull("translation_notice")) null else j.optString("translation_notice").ifBlank { null },
            helpline = helpline,
            legalNotice = j.optString("legal_notice"),
            answer = if (j.isNull("answer")) null else j.optString("answer").ifBlank { null },
            refused = j.optBoolean("refused", false),
            citeWarning = if (j.isNull("cite_warning")) null else j.optString("cite_warning").ifBlank { null },
            citeCheck = cites,
            excerpts = excerpts,
            statusNotes = notes,
            ngos = ngos,
            caseNewsSummary = if (j.isNull("case_news_summary")) null else j.optString("case_news_summary").ifBlank { null },
            caseNewsNotice = if (j.isNull("case_news_notice")) null else j.optString("case_news_notice").ifBlank { null },
            caseNewsItems = newsItems,
            attachmentSummaries = atts,
            extractedMediaText = j.optString("extracted_media_text"),
            agentTrace = trace,
            modelUsed = if (j.isNull("model_used")) null else j.optString("model_used").ifBlank { null },
            error = if (j.isNull("error")) null else j.optString("error").ifBlank { null }
        )
    }
}
