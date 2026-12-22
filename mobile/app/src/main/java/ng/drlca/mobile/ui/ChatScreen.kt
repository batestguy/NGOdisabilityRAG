package ng.drlca.mobile.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ng.drlca.mobile.R
import ng.drlca.mobile.data.AppLanguage
import ng.drlca.mobile.data.ChatMessage
import ng.drlca.mobile.data.ConnectionMode
import ng.drlca.mobile.data.OnboardingStep
import ng.drlca.mobile.data.PendingAttachment

@Composable
fun ChatScreen(
    strings: UiStrings,
    messages: List<ChatMessage>,
    onboardingStep: OnboardingStep,
    nameInput: String,
    onNameInputChange: (String) -> Unit,
    onSelectOnboardingLanguage: (AppLanguage) -> Unit,
    onBackToLanguage: () -> Unit,
    onCompleteOnboarding: (String?) -> Unit,
    assistantReplyCount: Int,
    isAtHardLimit: Boolean,
    showSoftLimit: Boolean,
    onDismissSoftLimit: () -> Unit,
    lastCopyableAnswer: String?,
    onClearChat: () -> Unit,
    inputText: String,
    onInputChange: (String) -> Unit,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    connectionMode: ConnectionMode,
    pendingAttachment: PendingAttachment?,
    onClearAttachment: () -> Unit,
    onPickAttachment: () -> Unit,
    onStartVoice: () -> Unit,
    onSend: () -> Unit,
    isSending: Boolean,
    speakingId: String?,
    onSpeak: (String, String) -> Unit,
    onStopSpeak: () -> Unit,
    highContrast: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val isOffline = connectionMode == ConnectionMode.OFFLINE_MANUAL ||
        connectionMode == ConnectionMode.OFFLINE_UNREACHABLE

    LaunchedEffect(messages.size, isSending) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Gentle Streamlit watermark photo (hidden in High-Contrast mode)
        if (!highContrast) {
            Image(
                painter = painterResource(id = R.drawable.watermark_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.07f)
            )
        }
        Column(modifier = Modifier.fillMaxSize()) {
        // Quick language selector row + visible Clear button right at the top of chat
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = language == lang,
                        onClick = { onLanguageChange(lang) },
                        label = { Text(lang.shortLabel) },
                        modifier = Modifier.heightIn(min = 40.dp)
                    )
                }
            }
            if (messages.isNotEmpty() || onboardingStep == OnboardingStep.DONE) {
                Spacer(Modifier.width(4.dp))
                OutlinedButton(
                    onClick = onClearChat,
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.clearChat, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Gentle optional reminder at 25+ replies
        if (showSoftLimit) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(strings.softLimitText, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onClearChat, modifier = Modifier.heightIn(min = 40.dp)) {
                            Text(strings.startFresh)
                        }
                        OutlinedButton(onClick = onDismissSoftLimit, modifier = Modifier.heightIn(min = 40.dp)) {
                            Text(strings.keepGoing)
                        }
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            if (messages.isEmpty() && onboardingStep != OnboardingStep.DONE) {
                item {
                    OnboardingCard(
                        step = onboardingStep,
                        strings = strings,
                        nameInput = nameInput,
                        onNameInputChange = onNameInputChange,
                        onSelectLanguage = onSelectOnboardingLanguage,
                        onBackToLanguage = onBackToLanguage,
                        onCompleteName = onCompleteOnboarding,
                        highContrast = highContrast
                    )
                }
            } else if (messages.isEmpty()) {
                item {
                    RobolexiSpeechBubble(
                        nameLabel = strings.assistantName,
                        highContrast = highContrast,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        borderColor = if (highContrast) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = strings.welcomeTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(strings.welcomeBody, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                if (msg.isUser) {
                    UserBubble(msg = msg, highContrast = highContrast)
                } else {
                    AssistantBubble(
                        msg = msg,
                        strings = strings,
                        isSpeaking = speakingId == msg.id,
                        onSpeak = { txt -> onSpeak(msg.id, txt) },
                        onStopSpeak = onStopSpeak,
                        highContrast = highContrast,
                        onCallPhone = { phone ->
                            val cleaned = phone.replace(Regex("[^0-9+]"), "")
                            if (cleaned.isNotEmpty()) {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")))
                            }
                        }
                    )
                }
            }

            if (isSending) {
                item {
                    RobolexiSpeechBubble(
                        nameLabel = strings.assistantName,
                        highContrast = highContrast,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        borderColor = if (highContrast) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                if (isOffline) "Robolexi is searching saved laws offline…" else "Robolexi is checking laws & citations…",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }

        // Attachment chip preview
        pendingAttachment?.let { att ->
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${att.name} (${att.bytes.size / 1024} KB)",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearAttachment) {
                        Icon(Icons.Default.Close, contentDescription = "Remove attachment")
                    }
                }
            }
        }

        if (isAtHardLimit) {
            Surface(
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${strings.hardLimitTitle} ($assistantReplyCount)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(strings.hardLimitBody, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onClearChat, modifier = Modifier.heightIn(min = 44.dp)) {
                            Text(strings.startFresh)
                        }
                        if (!lastCopyableAnswer.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("DRLCA answer", lastCopyableAnswer))
                                    Toast.makeText(context, strings.copiedToast, Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.heightIn(min = 44.dp)
                            ) {
                                Text(strings.copyLastAnswer)
                            }
                        }
                    }
                }
            }
        }

        if (isOffline) {
            Text(
                text = strings.attachOnlineOnly,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp)
            )
        }

        // Composer bar
        Surface(
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPickAttachment,
                    enabled = !isOffline && !isSending && !isAtHardLimit,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = "Attach photo or PDF")
                }
                IconButton(
                    onClick = onStartVoice,
                    enabled = !isSending && !isAtHardLimit,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Mic, contentDescription = "Speak question")
                }
                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    enabled = !isAtHardLimit,
                    placeholder = { Text(strings.inputHint) },
                    maxLines = 3,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onSend,
                    enabled = !isAtHardLimit && !isSending && (inputText.isNotBlank() || pendingAttachment != null),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.send)
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingCard(
    step: OnboardingStep,
    strings: UiStrings,
    nameInput: String,
    onNameInputChange: (String) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onBackToLanguage: () -> Unit,
    onCompleteName: (String?) -> Unit,
    highContrast: Boolean
) {
    RobolexiSpeechBubble(
        nameLabel = strings.assistantName,
        highContrast = highContrast,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        borderColor = if (highContrast) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (step == OnboardingStep.PICK_LANGUAGE) {
                // Compact collaboration badge: JJMB Data Science Hub ABOVE Impact Mosaic
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.jjmb_logo),
                            contentDescription = "JJMB Data Science Hub logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(width = 76.dp, height = 58.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White)
                        )
                        Image(
                            painter = painterResource(id = R.drawable.impact_mosaic_logo),
                            contentDescription = "Impact Mosaic disability unity emblem",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(width = 76.dp, height = 58.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White)
                        )
                        Text(
                            text = strings.collabLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF1A2A22)
                        )
                    }
                }
                Text(
                    text = strings.selectLanguageStep,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = strings.pickLanguageTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(strings.pickLanguageSubtitle, style = MaterialTheme.typography.bodySmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        Button(
                            onClick = { onSelectLanguage(lang) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(lang.label)
                        }
                    }
                }
            } else {
                Text(
                    text = strings.pickNameTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { if (it.length <= 32) onNameInputChange(it) },
                    label = { Text(strings.pickNameHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = strings.privacyNameNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onCompleteName(nameInput) },
                        enabled = nameInput.isNotBlank(),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(strings.useThisName)
                    }
                    OutlinedButton(
                        onClick = { onCompleteName(null) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(strings.skipAnonymous)
                    }
                }
                TextButton(
                    onClick = onBackToLanguage,
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Text(strings.changeLanguage)
                }
            }
        }
    }
}

@Composable
private fun UserBubble(msg: ChatMessage, highContrast: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            shape = RoundedCornerShape(14.dp),
            border = if (highContrast) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
            modifier = Modifier.fillMaxWidth(0.84f)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(msg.text.ifBlank { "(Attachment uploaded)" }, style = MaterialTheme.typography.bodyMedium)
                msg.attachmentName?.let { name ->
                    Spacer(Modifier.height(4.dp))
                    Text("Attached: $name", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssistantBubble(
    msg: ChatMessage,
    strings: UiStrings,
    isSpeaking: Boolean,
    onSpeak: (String) -> Unit,
    onStopSpeak: () -> Unit,
    highContrast: Boolean,
    onCallPhone: (String) -> Unit
) {
    val context = LocalContext.current
    val resp = msg.response
    var showExcerpts by remember(msg.id) { mutableStateOf(resp?.answer == null && (resp?.excerpts?.isNotEmpty() == true)) }

    RobolexiSpeechBubble(
        nameLabel = strings.assistantName,
        highContrast = highContrast,
        containerColor = MaterialTheme.colorScheme.surface,
        borderColor = if (highContrast) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (resp != null && resp.agentTrace.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (resp.isOfflineFallback) {
                        AssistChip(
                            onClick = {},
                            label = { Text("Offline search (limited)", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    resp.agentTrace.forEach { tr ->
                        AssistChip(
                            onClick = {},
                            label = { Text("${tr.agent}: ${tr.status}", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            if (resp?.translationNotice != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = resp.translationNotice,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            if (resp?.citeWarning != null) {
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = resp.citeWarning,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            val mainText = resp?.answer ?: msg.text
            if (mainText.isNotBlank()) {
                if (resp != null && !resp.isOfflineFallback && resp.citeCheck.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            Icons.Default.Verified,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            strings.verifiedAnswer,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(mainText, style = MaterialTheme.typography.bodyMedium)
            } else if (resp != null && resp.excerpts.isNotEmpty()) {
                Text(
                    strings.offlineExcerptsTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            resp?.statusNotes?.forEach { note ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(note, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(8.dp))
                }
            }

            // Read aloud button (TTS)
            val speechText = buildString {
                if (mainText.isNotBlank()) append(mainText)
                else if (resp != null && resp.excerpts.isNotEmpty()) {
                    resp.excerpts.take(2).forEach { append("${it.tag}. ${it.text}. ") }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (speechText.isNotBlank()) {
                    OutlinedButton(
                        onClick = { if (isSpeaking) onStopSpeak() else onSpeak(speechText) },
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Icon(
                            if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isSpeaking) strings.stopReading else strings.readAloud)
                    }
                }
                if (resp != null && resp.excerpts.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { showExcerpts = !showExcerpts },
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(if (showExcerpts) strings.hideExcerpts else "${strings.showExcerpts} (${resp.excerpts.size})")
                    }
                }
            }

            if (showExcerpts && resp != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    resp.excerpts.forEach { ex ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            border = if (highContrast) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "${ex.tag}  •  ${ex.retrievalSource}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(ex.text, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            // Separate unverified live web context card for Nigeria/Africa case news
            if (resp != null && resp.caseNewsItems.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = strings.recentCasesHeader,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        resp.caseNewsNotice?.let { notice ->
                            Text(notice, style = MaterialTheme.typography.labelSmall)
                        }
                        resp.caseNewsSummary?.let { summary ->
                            Text(summary, style = MaterialTheme.typography.bodySmall)
                        }
                        resp.caseNewsItems.forEach { item ->
                            OutlinedButton(
                                onClick = {
                                    if (item.url.isNotBlank()) {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url)))
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "[Web ${item.index}] ${item.title} (${item.source}, ${item.published})",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            // Show matched NGOs inline (skip duplicating just the single DRAC banner card on pure legal turns)
            val showInlineNgos = resp?.ngos?.takeIf { it.size > 1 || resp.route == "ngo" }
            if (!showInlineNgos.isNullOrEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    showInlineNgos.take(4).forEach { ngo ->
                        NgoCard(
                            ngo = ngo,
                            callLabel = strings.callNow,
                            highContrast = highContrast,
                            onCall = onCallPhone
                        )
                    }
                }
            }
        }
    }
}
