package ng.drlca.mobile

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import ng.drlca.mobile.data.PendingAttachment
import ng.drlca.mobile.ui.AboutScreen
import ng.drlca.mobile.ui.ChatScreen
import ng.drlca.mobile.ui.DrlcaTheme
import ng.drlca.mobile.ui.HelplineAndModeHeader
import ng.drlca.mobile.ui.I18n
import ng.drlca.mobile.ui.NgoDirectoryScreen
import ng.drlca.mobile.ui.SettingsScreen
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContent {
            val vm: MainViewModel = viewModel()
            val context = LocalContext.current
            val strings = I18n.get(vm.language)

            var speakingId by remember { mutableStateOf<String?>(null) }
            val tts = remember {
                var engine: TextToSpeech? = null
                engine = TextToSpeech(context) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        engine?.language = Locale.forLanguageTag("en-NG")
                    }
                }
                engine
            }
            DisposableEffect(Unit) {
                onDispose {
                    tts.stop()
                    tts.shutdown()
                }
            }

            val filePicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                if (uri != null) {
                    try {
                        val cr = context.contentResolver
                        val mime = cr.getType(uri) ?: "application/octet-stream"
                        val name = resolveFileName(uri) ?: "attachment"
                        val bytes = cr.openInputStream(uri)?.use { it.readBytes() }
                        if (bytes != null) {
                            if (bytes.size > 10 * 1024 * 1024) {
                                Toast.makeText(context, "File must be 10 MB or smaller.", Toast.LENGTH_SHORT).show()
                            } else {
                                vm.pendingAttachment = PendingAttachment(name, mime, bytes)
                            }
                        }
                    } catch (e: Exception) {
                        Toast.makeText(context, "Could not read file: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }

            val voiceLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) { result ->
                if (result.resultCode == Activity.RESULT_OK) {
                    val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                    if (!spoken.isNullOrBlank()) {
                        vm.inputText = if (vm.inputText.isBlank()) spoken else "${vm.inputText} $spoken"
                    }
                }
            }

            DrlcaTheme(highContrast = vm.highContrast, fontScale = vm.fontScale) {
                Scaffold(
                    topBar = {
                        HelplineAndModeHeader(
                            strings = strings,
                            mode = vm.connectionMode,
                            highContrast = vm.highContrast,
                            onRetry = { vm.refreshConnection() }
                        )
                    },
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = vm.selectedTab == 0,
                                onClick = { vm.selectedTab = 0 },
                                icon = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null) },
                                label = { Text(strings.tabChat) }
                            )
                            NavigationBarItem(
                                selected = vm.selectedTab == 1,
                                onClick = { vm.selectedTab = 1 },
                                icon = { Icon(Icons.Default.Info, contentDescription = null) },
                                label = { Text(strings.tabAbout) }
                            )
                            NavigationBarItem(
                                selected = vm.selectedTab == 2,
                                onClick = { vm.selectedTab = 2 },
                                icon = { Icon(Icons.Default.Group, contentDescription = null) },
                                label = { Text(strings.tabNgos) }
                            )
                            NavigationBarItem(
                                selected = vm.selectedTab == 3,
                                onClick = { vm.selectedTab = 3 },
                                icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                label = { Text(strings.tabSettings) }
                            )
                        }
                    }
                ) { padding ->
                    when (vm.selectedTab) {
                        0 -> ChatScreen(
                            strings = strings,
                            messages = vm.messages,
                            onboardingStep = vm.onboardingStep,
                            nameInput = vm.nameInput,
                            onNameInputChange = { vm.nameInput = it },
                            onSelectOnboardingLanguage = { vm.selectOnboardingLanguage(it) },
                            onBackToLanguage = { vm.backToLanguageStep() },
                            onCompleteOnboarding = { vm.completeOnboarding(it) },
                            assistantReplyCount = vm.assistantReplyCount,
                            isAtHardLimit = vm.isAtHardLimit,
                            showSoftLimit = vm.assistantReplyCount >= MainViewModel.SOFT_REPLY_LIMIT &&
                                !vm.isAtHardLimit && !vm.softLimitDismissed,
                            onDismissSoftLimit = { vm.dismissSoftLimit() },
                            lastCopyableAnswer = vm.lastCopyableAnswer(),
                            onClearChat = { vm.resetChat() },
                            inputText = vm.inputText,
                            onInputChange = { vm.inputText = it },
                            language = vm.language,
                            onLanguageChange = { vm.language = it },
                            connectionMode = vm.connectionMode,
                            pendingAttachment = vm.pendingAttachment,
                            onClearAttachment = { vm.pendingAttachment = null },
                            onPickAttachment = {
                                filePicker.launch(arrayOf("image/*", "application/pdf", "text/plain"))
                            },
                            onStartVoice = {
                                try {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                        )
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your question")
                                    }
                                    voiceLauncher.launch(intent)
                                } catch (_: Exception) {
                                    Toast.makeText(context, "Voice input is not available on this device.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onSend = { vm.sendMessage() },
                            isSending = vm.isSending,
                            speakingId = speakingId,
                            onSpeak = { id, text ->
                                val cleanSpeech = text.replace(Regex("₦\\s?([0-9,]+)"), "$1 naira")
                                    .replace(Regex("N\\s?([0-9]{1,3}(?:,[0-9]{3})+)"), "$1 naira")
                                speakingId = id
                                tts.speak(cleanSpeech, TextToSpeech.QUEUE_FLUSH, null, id)
                            },
                            onStopSpeak = {
                                tts.stop()
                                speakingId = null
                            },
                            highContrast = vm.highContrast,
                            modifier = Modifier.padding(padding)
                        )
                        1 -> AboutScreen(
                            strings = strings,
                            highContrast = vm.highContrast,
                            modifier = Modifier.padding(padding)
                        )
                        2 -> NgoDirectoryScreen(
                            strings = strings,
                            ngos = vm.ngos,
                            highContrast = vm.highContrast,
                            modifier = Modifier.padding(padding)
                        )
                        3 -> SettingsScreen(
                            strings = strings,
                            highContrast = vm.highContrast,
                            onHighContrastChange = { vm.highContrast = it },
                            fontScale = vm.fontScale,
                            onFontScaleChange = { vm.fontScale = it },
                            language = vm.language,
                            onLanguageChange = { vm.language = it },
                            offlineOnly = vm.offlineOnly,
                            onOfflineOnlyChange = { vm.setOfflineOnlyMode(it) },
                            backendUrl = vm.backendUrl,
                            onBackendUrlChange = { vm.backendUrl = it },
                            healthStatus = vm.healthStatus,
                            isTesting = vm.isTestingConnection,
                            onTestConnection = { vm.refreshConnection() },
                            onResetChat = { vm.resetChat() },
                            modifier = Modifier.padding(padding)
                        )
                    }
                }
            }
        }
    }

    private fun resolveFileName(uri: Uri): String? {
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment
    }
}
