package ng.drlca.mobile.data

enum class AppLanguage(val code: String, val label: String, val shortLabel: String) {
    EN("en", "English", "EN"),
    PCM("pcm", "Nigerian Pidgin", "Pidgin"),
    HA("ha", "Hausa", "HA"),
    IG("ig", "Igbo", "IG"),
    YO("yo", "Yorùbá", "YO");

    val isTranslated: Boolean get() = this != EN
}

enum class ConnectionMode {
    CHECKING,
    ONLINE,
    OFFLINE_MANUAL,
    OFFLINE_UNREACHABLE
}

enum class OnboardingStep {
    SPLASH,
    PICK_LANGUAGE,
    PICK_NAME,
    RETURNING,
    DONE
}

data class HelplineInfo(
    val name: String = "DRAC Toll-Free (National Helpline)",
    val phone: String = "08000-3000-100"
)

data class ExcerptItem(
    val tag: String,
    val docId: String,
    val ref: String,
    val text: String,
    val score: Double,
    val retrievalSource: String = "offline-hybrid"
)

data class NgoItem(
    val name: String,
    val disabilityFocus: String = "",
    val location: String = "",
    val phone: String = "",
    val email: String = "",
    val website: String = "",
    val description: String = "",
    val isHelpline: Boolean = false
)

data class CitationCheckItem(
    val tag: String,
    val numberOk: Boolean
)

data class AgentTraceItem(
    val agent: String,
    val status: String,
    val detail: String
)

data class CaseNewsItem(
    val index: Int,
    val title: String,
    val source: String = "",
    val published: String = "",
    val url: String = "",
    val trusted: Boolean = false
)

data class ChatResponse(
    val threadId: String,
    val route: String,
    val routeReason: String,
    val language: String = "en",
    val translationNotice: String? = null,
    val helpline: HelplineInfo = HelplineInfo(),
    val legalNotice: String = "",
    val answer: String? = null,
    val refused: Boolean = false,
    val citeWarning: String? = null,
    val citeCheck: List<CitationCheckItem> = emptyList(),
    val excerpts: List<ExcerptItem> = emptyList(),
    val statusNotes: List<String> = emptyList(),
    val ngos: List<NgoItem> = emptyList(),
    val caseNewsSummary: String? = null,
    val caseNewsNotice: String? = null,
    val caseNewsItems: List<CaseNewsItem> = emptyList(),
    val attachmentSummaries: List<String> = emptyList(),
    val extractedMediaText: String = "",
    val agentTrace: List<AgentTraceItem> = emptyList(),
    val modelUsed: String? = null,
    val error: String? = null,
    val isOfflineFallback: Boolean = false
)

data class PendingAttachment(
    val name: String,
    val mimeType: String,
    val bytes: ByteArray
)

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val attachmentName: String? = null,
    val response: ChatResponse? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

data class HealthStatus(
    val ok: Boolean,
    val message: String,
    val corpusVersion: String = "",
    val corpusChunks: Int = 0,
    val faissReady: Boolean = false,
    val faissChunks: Int = 0,
    val model: String = "",
    val deepseekConfigured: Boolean = false
)

data class VectorManifest(
    val corpusVersion: String,
    val corpusSha256: String,
    val modelName: String,
    val count: Int,
    val dim: Int,
    val onnxFile: String,
    val embeddingsFile: String,
    val vocabFile: String,
    val onnxInputs: List<String>,
    val onnxOutput: String
)
