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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import ng.drlca.mobile.data.AppLanguage
import ng.drlca.mobile.data.OnboardingStep
import ng.drlca.mobile.data.PendingAttachment
import ng.drlca.mobile.ui.AboutScreen
import ng.drlca.mobile.ui.ChatScreen
import ng.drlca.mobile.ui.DrlcaTheme
import ng.drlca.mobile.ui.HelplineAndModeHeader
import ng.drlca.mobile.ui.I18n
import ng.drlca.mobile.ui.NgoDirectoryScreen
import ng.drlca.mobile.ui.SettingsScreen
import ng.drlca.mobile.ui.UiStrings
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
                        engine?.language = Locale.forLanguageTag(I18n.voiceLocale(vm.language))
                    }
                }
                engine
            }
            LaunchedEffect(vm.language) {
                tts.language = Locale.forLanguageTag(I18n.voiceLocale(vm.language))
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
                when (vm.onboardingStep) {
                    OnboardingStep.SPLASH -> StudioSplashScreen(
                        strings = strings,
                        onContinue = { vm.finishSplash() }
                    )

                    OnboardingStep.PICK_LANGUAGE -> FullScreenLanguageOnboarding(
                        strings = strings,
                        selectedLanguage = vm.language,
                        highContrast = vm.highContrast,
                        onSelectLanguage = { vm.selectOnboardingLanguage(it) }
                    )

                    OnboardingStep.PICK_NAME -> FullScreenNameOnboarding(
                        strings = strings,
                        nameInput = vm.nameInput,
                        onNameInputChange = { vm.nameInput = it },
                        onContinue = { vm.completeOnboarding(it) },
                        onBackToLanguage = { vm.backToLanguageStep() },
                        highContrast = vm.highContrast
                    )

                    OnboardingStep.RETURNING -> FullScreenReturningPrompt(
                        strings = strings,
                        language = vm.language,
                        preferredName = vm.preferredName,
                        onContinue = { vm.confirmReturning() },
                        onSwitchName = { vm.switchReturningName() },
                        onChangeLanguage = { vm.switchReturningLanguage() },
                        highContrast = vm.highContrast
                    )

                    OnboardingStep.DONE -> Scaffold(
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
                                assistantReplyCount = vm.assistantReplyCount,
                                isAtHardLimit = vm.isAtHardLimit,
                                showSoftLimit = vm.assistantReplyCount >= MainViewModel.SOFT_REPLY_LIMIT &&
                                    !vm.isAtHardLimit && !vm.softLimitDismissed,
                                onDismissSoftLimit = { vm.dismissSoftLimit() },
                                lastCopyableAnswer = vm.lastCopyableAnswer(),
                                onClearChat = { vm.resetChat() },
                                onOpenLanguageSettings = { vm.selectedTab = 3 },
                                onOpenNgos = { vm.selectedTab = 2 },
                                inputText = vm.inputText,
                                onInputChange = { vm.inputText = it },
                                language = vm.language,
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
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, I18n.voiceLocale(vm.language))
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, strings.inputHint)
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
                                language = vm.language,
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
                                onLanguageChange = { vm.setAppLanguage(it) },
                                offlineOnly = vm.offlineOnly,
                                onOfflineOnlyChange = { vm.setOfflineOnlyMode(it) },
                                backendUrl = vm.backendUrl,
                                onBackendUrlChange = { vm.backendUrl = it },
                                healthStatus = vm.healthStatus,
                                isTesting = vm.isTestingConnection,
                                onTestConnection = { vm.refreshConnection() },
                                onReplayWelcome = { vm.replayWelcome() },
                                modifier = Modifier.padding(padding)
                            )
                        }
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

@Composable
private fun StudioSplashScreen(
    strings: UiStrings,
    onContinue: () -> Unit
) {
    LaunchedEffect(Unit) {
        delay(7000L)
        onContinue()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .clickable { onContinue() }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.robolexi_avatar),
                contentDescription = "Robolexi portrait",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .border(3.dp, Color(0xFF0E6E47), CircleShape)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = strings.assistantName,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFF0E6E47)
            )
            Text(
                text = strings.splashSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF2E4036),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(22.dp))
            Text(
                text = strings.splashDevBy.uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFF4D6156)
            )
            Spacer(Modifier.height(10.dp))
            // JJMB Data Science Hub ABOVE Impact Mosaic
            Image(
                painter = painterResource(id = R.drawable.jjmb_logo),
                contentDescription = "JJMB Data Science Hub logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(width = 160.dp, height = 104.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White)
            )
            Text(
                text = "JJMB Data Science Hub",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFF1A2A22)
            )
            Text(
                text = "×",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFF0E6E47),
                modifier = Modifier.padding(vertical = 4.dp)
            )
            Image(
                painter = painterResource(id = R.drawable.impact_mosaic_logo),
                contentDescription = "Impact Mosaic disability unity emblem",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(width = 160.dp, height = 104.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White)
            )
            Text(
                text = "Impact Mosaic",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFF1A2A22)
            )
            Spacer(Modifier.height(20.dp))
            OutlinedButton(
                onClick = onContinue,
                border = BorderStroke(1.5.dp, Color(0xFF0E6E47)),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(strings.splashContinue, color = Color(0xFF0E6E47), fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = strings.helplineLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color(0xFF2E4036),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun OnboardingTopHelpline(strings: UiStrings, highContrast: Boolean) {
    val context = LocalContext.current
    Surface(
        color = if (highContrast) Color.Black else MaterialTheme.colorScheme.primary,
        contentColor = if (highContrast) Color(0xFFFFFF00) else MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = strings.helplineLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            Button(
                onClick = {
                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:080003000100")))
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (highContrast) Color(0xFFFFFF00) else Color.White,
                    contentColor = if (highContrast) Color.Black else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" ${strings.callNow}", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FullScreenLanguageOnboarding(
    strings: UiStrings,
    selectedLanguage: AppLanguage,
    highContrast: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        OnboardingTopHelpline(strings, highContrast)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.robolexi_avatar),
                contentDescription = "Robolexi",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = strings.selectLanguageStep,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = strings.pickLanguageTitle,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = strings.pickLanguageSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppLanguage.entries.forEach { lang ->
                    if (lang == selectedLanguage) {
                        Button(
                            onClick = { onSelectLanguage(lang) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                        ) {
                            Text(lang.label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onSelectLanguage(lang) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                        ) {
                            Text(lang.label, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FullScreenNameOnboarding(
    strings: UiStrings,
    nameInput: String,
    onNameInputChange: (String) -> Unit,
    onContinue: (String?) -> Unit,
    onBackToLanguage: () -> Unit,
    highContrast: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        OnboardingTopHelpline(strings, highContrast)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.robolexi_avatar),
                contentDescription = "Robolexi",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = strings.step2Label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = strings.pickNameTitle,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = nameInput,
                onValueChange = { if (it.length <= 32) onNameInputChange(it) },
                label = { Text(strings.pickNameHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = strings.privacyNameNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onContinue(nameInput) },
                    enabled = nameInput.isNotBlank(),
                    modifier = Modifier.heightIn(min = 50.dp)
                ) {
                    Text(strings.useThisName)
                }
                OutlinedButton(
                    onClick = { onContinue(null) },
                    modifier = Modifier.heightIn(min = 50.dp)
                ) {
                    Text(strings.skipAnonymous)
                }
            }
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onBackToLanguage,
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text(strings.changeLanguage)
            }
        }
    }
}

@Composable
private fun FullScreenReturningPrompt(
    strings: UiStrings,
    language: AppLanguage,
    preferredName: String?,
    onContinue: () -> Unit,
    onSwitchName: () -> Unit,
    onChangeLanguage: () -> Unit,
    highContrast: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        OnboardingTopHelpline(strings, highContrast)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.robolexi_avatar),
                        contentDescription = "Robolexi",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    )
                    Text(
                        text = strings.welcomeBackTitle,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = strings.continuePromptName(preferredName),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = strings.continuePromptLang(language.label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "${strings.rememberedNameLabel}: ${preferredName ?: strings.anonymousLabel}  •  ${strings.rememberedLangLabel}: ${language.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onContinue,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                    ) {
                        Text(strings.continuePrimaryBtn(preferredName, language.label), textAlign = TextAlign.Center)
                    }
                    OutlinedButton(
                        onClick = onSwitchName,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(strings.switchNameBtn)
                    }
                    OutlinedButton(
                        onClick = onChangeLanguage,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(strings.changeLangBtn)
                    }
                }
            }
        }
    }
}
