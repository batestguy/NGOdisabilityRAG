package ng.drlca.mobile.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ng.drlca.mobile.data.NgoItem

@Composable
fun NgoDirectoryScreen(
    strings: UiStrings,
    ngos: List<NgoItem>,
    highContrast: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }

    val filtered = remember(query, ngos) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) ngos
        else {
            val helpline = ngos.filter { it.isHelpline }
            val matches = ngos.filter { !it.isHelpline }.filter {
                it.name.lowercase().contains(q) ||
                    it.location.lowercase().contains(q) ||
                    it.disabilityFocus.lowercase().contains(q) ||
                    it.description.lowercase().contains(q)
            }
            helpline + matches
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(strings.ngoSearchHint) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "${filtered.size} organisation(s) (DRAC helpline pinned first)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(filtered, key = { "${it.name}|${it.phone}" }) { ngo ->
                NgoCard(
                    ngo = ngo,
                    callLabel = strings.callNow,
                    highContrast = highContrast,
                    onCall = { phone ->
                        val cleaned = phone.replace(Regex("[^0-9+]"), "")
                        if (cleaned.isNotEmpty()) {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")))
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun NgoCard(
    ngo: NgoItem,
    callLabel: String,
    highContrast: Boolean,
    onCall: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (ngo.isHelpline) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (highContrast || ngo.isHelpline) 1.5.dp else 1.dp,
            color = if (highContrast) MaterialTheme.colorScheme.outline
            else if (ngo.isHelpline) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ngo.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    if (ngo.location.isNotBlank() || ngo.disabilityFocus.isNotBlank()) {
                        Text(
                            text = listOf(ngo.location, ngo.disabilityFocus).filter { it.isNotBlank() }.joinToString(" • "),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (ngo.phone.isNotBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onCall(ngo.phone) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(callLabel)
                    }
                }
            }
            if (ngo.phone.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text("Phone: ${ngo.phone}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            }
            if (ngo.description.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(ngo.description, style = MaterialTheme.typography.bodySmall)
            }
            if (ngo.website.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = ngo.website,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}
