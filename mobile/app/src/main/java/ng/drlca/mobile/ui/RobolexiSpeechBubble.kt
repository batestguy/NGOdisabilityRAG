package ng.drlca.mobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ng.drlca.mobile.R

/**
 * Renders Robolexi (female Nigerian lawyer caricature) with her name attached
 * directly below her portrait and a cartoon speech bubble pointing to her mouth.
 */
@Composable
fun RobolexiSpeechBubble(
    nameLabel: String,
    highContrast: Boolean,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = if (highContrast) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier.width(74.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White,
                modifier = Modifier
                    .size(62.dp)
                    .border(
                        width = 2.dp,
                        color = if (highContrast) Color(0xFFFFFF00) else MaterialTheme.colorScheme.primary,
                        shape = CircleShape
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.robolexi_avatar),
                    contentDescription = null, // Decorative; bubble text reads directly for TalkBack
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                )
            }
            Spacer(Modifier.height(4.dp))
            Surface(
                color = if (highContrast) Color.Black else MaterialTheme.colorScheme.primaryContainer,
                border = if (highContrast) BorderStroke(1.dp, Color(0xFFFFFF00)) else null,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = nameLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (highContrast) Color(0xFFFFFF00) else MaterialTheme.colorScheme.onPrimaryContainer,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        // Cartoon speech-bubble tail + rounded speech bubble
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.Top
        ) {
            Canvas(
                modifier = Modifier
                    .padding(top = 20.dp)
                    .size(width = 11.dp, height = 18.dp)
            ) {
                val tailFill = Path().apply {
                    moveTo(size.width, 0f)
                    lineTo(0f, size.height / 2f)
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(path = tailFill, color = containerColor)
                val tailStroke = Path().apply {
                    moveTo(size.width, 0f)
                    lineTo(0f, size.height / 2f)
                    lineTo(size.width, size.height)
                }
                drawPath(
                    path = tailStroke,
                    color = borderColor,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
            Surface(
                color = containerColor,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, borderColor),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    content = content
                )
            }
        }
    }
}
