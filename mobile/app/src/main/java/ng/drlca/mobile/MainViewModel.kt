package ng.drlca.mobile

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ng.drlca.mobile.data.ApiClient
import ng.drlca.mobile.data.AppLanguage
import ng.drlca.mobile.data.ChatMessage
import ng.drlca.mobile.data.ConnectionMode
import ng.drlca.mobile.data.HealthStatus
import ng.drlca.mobile.data.NgoItem
import ng.drlca.mobile.data.OfflineRepository
import ng.drlca.mobile.data.OnboardingStep
import ng.drlca.mobile.data.PendingAttachment
import ng.drlca.mobile.ui.I18n
import java.util.UUID

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val api = ApiClient()
    private val offlineRepo = OfflineRepository(app.applicationContext)

    var selectedTab by mutableStateOf(0)
    var language by mutableStateOf(AppLanguage.EN)
    var highContrast by mutableStateOf(false)
    var fontScale by mutableFloatStateOf(1.0f)
    var offlineOnly by mutableStateOf(false)
    var backendUrl by mutableStateOf("http://10.0.2.2:8000")
    var connectionMode by mutableStateOf(ConnectionMode.CHECKING)
    var healthStatus by mutableStateOf<HealthStatus?>(null)
    var isTestingConnection by mutableStateOf(false)

    // Deterministic onboarding & personalization state (ephemeral, never saved to disk)
    var onboardingStep by mutableStateOf(OnboardingStep.PICK_LANGUAGE)
    var preferredName by mutableStateOf<String?>(null)
    var nameInput by mutableStateOf("")
    var softLimitDismissed by mutableStateOf(false)

    var threadId by mutableStateOf("phone-${UUID.randomUUID().toString().take(8)}")
    var inputText by mutableStateOf("")
    var pendingAttachment by mutableStateOf<PendingAttachment?>(null)
    var isSending by mutableStateOf(false)

    val messages = mutableStateListOf<ChatMessage>()

    // Zero main-thread asset I/O at launch; load full 21 rows asynchronously on IO dispatcher.
    var ngos by mutableStateOf(
        listOf(
            NgoItem(
                name = "DRAC Toll-Free (National Helpline)",
                disabilityFocus = "national helpline",
                location = "Nigeria (national)",
                phone = "08000-3000-100",
                description = "National disability helpline -- always listed first.",
                isHelpline = true
            )
        )
    )
        private set

    val assistantReplyCount: Int
        get() = messages.count { !it.isUser && it.response != null }

    val isAtHardLimit: Boolean
        get() = assistantReplyCount >= HARD_REPLY_LIMIT

    init {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { offlineRepo.loadNgos() }
            ngos = loaded
        }
        refreshConnection()
    }

    fun selectOnboardingLanguage(lang: AppLanguage) {
        language = lang
        onboardingStep = OnboardingStep.PICK_NAME
    }

    fun backToLanguageStep() {
        onboardingStep = OnboardingStep.PICK_LANGUAGE
    }

    fun completeOnboarding(rawName: String?) {
        val cleaned = sanitizeName(rawName)
        preferredName = cleaned
        nameInput = ""
        onboardingStep = OnboardingStep.DONE
        val greeting = I18n.get(language).personalizedReady(cleaned)
        messages.add(
            ChatMessage(
                id = UUID.randomUUID().toString(),
                isUser = false,
                text = greeting,
                response = null
            )
        )
    }

    fun dismissSoftLimit() {
        softLimitDismissed = true
    }

    fun lastCopyableAnswer(): String? {
        return messages.lastOrNull { !it.isUser }?.let { msg ->
            msg.response?.answer?.takeIf { it.isNotBlank() }
                ?: msg.response?.excerpts?.take(3)?.joinToString("\n\n") { "${it.tag}: ${it.text}" }
                ?: msg.text.takeIf { it.isNotBlank() }
        }
    }

    fun setOfflineOnlyMode(enabled: Boolean) {
        offlineOnly = enabled
        if (enabled) {
            connectionMode = ConnectionMode.OFFLINE_MANUAL
        } else {
            refreshConnection()
        }
    }

    fun refreshConnection() {
        if (offlineOnly) {
            connectionMode = ConnectionMode.OFFLINE_MANUAL
            return
        }
        viewModelScope.launch {
            isTestingConnection = true
            connectionMode = ConnectionMode.CHECKING
            val status = api.checkHealth(backendUrl)
            healthStatus = status
            connectionMode = if (status.ok) ConnectionMode.ONLINE else ConnectionMode.OFFLINE_UNREACHABLE
            isTestingConnection = false
        }
    }

    fun resetChat() {
        val oldThread = threadId
        messages.clear()
        pendingAttachment = null
        preferredName = null
        nameInput = ""
        softLimitDismissed = false
        onboardingStep = OnboardingStep.PICK_LANGUAGE
        threadId = "phone-${UUID.randomUUID().toString().take(8)}"
        if (!offlineOnly) {
            viewModelScope.launch { api.resetThread(backendUrl, oldThread) }
        }
    }

    fun sendMessage() {
        if (isAtHardLimit) return
        val trimmed = inputText.trim()
        val att = pendingAttachment
        if (trimmed.isEmpty() && att == null) return

        // Typing a question directly never gets blocked by onboarding
        if (onboardingStep != OnboardingStep.DONE) {
            onboardingStep = OnboardingStep.DONE
        }

        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = trimmed,
            attachmentName = att?.name
        )
        messages.add(userMsg)
        inputText = ""
        pendingAttachment = null
        isSending = true

        viewModelScope.launch {
            val useOfflineDirect = offlineOnly || connectionMode == ConnectionMode.OFFLINE_MANUAL
            val resp = if (useOfflineDirect) {
                offlineRepo.searchOffline(trimmed, threadId, language)
            } else {
                try {
                    val online = api.sendChat(
                        baseUrl = backendUrl,
                        message = trimmed,
                        threadId = threadId,
                        language = language,
                        plainLanguage = true,
                        userName = preferredName,
                        attachment = att
                    )
                    connectionMode = ConnectionMode.ONLINE
                    online
                } catch (_: Exception) {
                    connectionMode = ConnectionMode.OFFLINE_UNREACHABLE
                    offlineRepo.searchOffline(trimmed, threadId, language)
                }
            }

            messages.add(
                ChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = resp.answer ?: "",
                    response = resp
                )
            )
            isSending = false
        }
    }

    override fun onCleared() {
        offlineRepo.close()
        super.onCleared()
    }

    companion object {
        const val SOFT_REPLY_LIMIT = 25
        const val HARD_REPLY_LIMIT = 50

        fun sanitizeName(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val collapsed = raw.trim().replace(Regex("\\s+"), " ")
            if (collapsed.length > 32) return null
            if (collapsed.split(" ").size > 3) return null
            if (collapsed.any { !(it.isLetter() || it == ' ' || it == '-' || it == '\'' || it == '’') }) {
                return null
            }
            return collapsed
        }
    }
}
