package ng.drlca.mobile.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ng.drlca.mobile.data.AppLanguage
import ng.drlca.mobile.data.HealthStatus

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    strings: UiStrings,
    highContrast: Boolean,
    onHighContrastChange: (Boolean) -> Unit,
    fontScale: Float,
    onFontScaleChange: (Float) -> Unit,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    offlineOnly: Boolean,
    onOfflineOnlyChange: (Boolean) -> Unit,
    backendUrl: String,
    onBackendUrlChange: (String) -> Unit,
    healthStatus: HealthStatus?,
    isTesting: Boolean,
    onTestConnection: () -> Unit,
    onReplayWelcome: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = strings.settingsTitle,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.semantics { heading() }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.highContrast, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(checked = highContrast, onCheckedChange = onHighContrastChange)
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "${strings.textSize}: ${String.format("%.1f", fontScale)}x",
                style = MaterialTheme.typography.bodyLarge
            )
            Slider(
                value = fontScale,
                onValueChange = onFontScaleChange,
                valueRange = 1.0f..1.6f,
                steps = 5
            )
        }

        HorizontalDivider()

        Text(strings.appLanguage, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AppLanguage.entries.forEach { lang ->
                FilterChip(
                    selected = language == lang,
                    onClick = { onLanguageChange(lang) },
                    label = { Text(lang.label) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Text(
            text = strings.languageNote,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        HorizontalDivider()

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.offlineOnlyToggle, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(checked = offlineOnly, onCheckedChange = onOfflineOnlyChange)
        }

        OutlinedTextField(
            value = backendUrl,
            onValueChange = onBackendUrlChange,
            label = { Text(strings.backendUrlLabel) },
            supportingText = { Text("Phone on Wi-Fi: http://<PC-IP>:8000") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onTestConnection,
                enabled = !isTesting,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (isTesting) "Checking…" else strings.testConnection)
            }
            OutlinedButton(
                onClick = onReplayWelcome,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(strings.replayIntroBtn)
            }
        }

        healthStatus?.let { hs ->
            val summary = if (hs.ok) {
                "Connected (${hs.corpusVersion}, ${hs.corpusChunks} law sections, FAISS: ${if (hs.faissReady) "${hs.faissChunks} ready" else "not built"}, AI model: ${hs.model.ifBlank { "n/a" }})"
            } else {
                "Not connected: ${hs.message}. App will use offline search."
            }
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = if (hs.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}
