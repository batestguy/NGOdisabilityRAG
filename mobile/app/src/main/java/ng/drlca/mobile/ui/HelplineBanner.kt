package ng.drlca.mobile.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ng.drlca.mobile.data.ConnectionMode

@Composable
fun HelplineAndModeHeader(
    strings: UiStrings,
    mode: ConnectionMode,
    highContrast: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(modifier = modifier.fillMaxWidth()) {
        // Always-on-top national helpline banner (DRAC Toll-Free only)
        Surface(
            color = if (highContrast) Color.Black else MaterialTheme.colorScheme.primary,
            contentColor = if (highContrast) Color(0xFFFFFF00) else MaterialTheme.colorScheme.onPrimary,
            border = if (highContrast) BorderStroke(2.dp, Color(0xFFFFFF00)) else null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.helplineLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() }
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:080003000100"))
                            context.startActivity(dial)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (highContrast) Color(0xFFFFFF00) else Color.White,
                            contentColor = if (highContrast) Color.Black else MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.callNow, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    text = strings.notLegalAdvice,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (highContrast) Color.White else MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f),
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }

        // Explicit Online / Offline (limited features) indicator banner
        val (bg, fg, icon, text, showRetry) = when (mode) {
            ConnectionMode.ONLINE -> Quint(
                if (highContrast) Color.Black else Color(0xFFE6F4EA),
                if (highContrast) Color(0xFF00FF88) else Color(0xFF135E3A),
                Icons.Default.CloudDone,
                strings.onlineBanner,
                false
            )
            ConnectionMode.CHECKING -> Quint(
                if (highContrast) Color.Black else Color(0xFFE8F0FE),
                if (highContrast) Color(0xFF00FFFF) else Color(0xFF174EA6),
                Icons.Default.Sync,
                strings.checkingBanner,
                false
            )
            ConnectionMode.OFFLINE_MANUAL -> Quint(
                if (highContrast) Color.Black else Color(0xFFFFF4E5),
                if (highContrast) Color(0xFFFFB300) else Color(0xFF7A3E00),
                Icons.Default.CloudOff,
                strings.offlineManualBanner,
                false
            )
            ConnectionMode.OFFLINE_UNREACHABLE -> Quint(
                if (highContrast) Color.Black else Color(0xFFFFECEA),
                if (highContrast) Color(0xFFFF6B6B) else Color(0xFF8C1D18),
                Icons.Default.CloudOff,
                strings.offlineUnreachableBanner,
                true
            )
        }

        Surface(
            color = bg,
            contentColor = fg,
            border = if (highContrast) BorderStroke(1.5.dp, fg) else BorderStroke(0.5.dp, fg.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f)
                )
                if (showRetry) {
                    Spacer(Modifier.width(6.dp))
                    OutlinedButton(
                        onClick = onRetry,
                        border = BorderStroke(1.dp, fg),
                        modifier = Modifier.heightIn(min = 40.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = fg)
                        Spacer(Modifier.width(4.dp))
                        Text(strings.retry, color = fg, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

private data class Quint<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)
