package ng.drlca.mobile.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

private val StandardColors = lightColorScheme(
    primary = Color(0xFF0E6E47),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8F3E5),
    onPrimaryContainer = Color(0xFF063A24),
    secondary = Color(0xFF1F4E79),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDEAF7),
    onSecondaryContainer = Color(0xFF0D2842),
    tertiary = Color(0xFF9C4D00),
    onTertiary = Color.White,
    background = Color(0xFFF7F9F8),
    onBackground = Color(0xFF111815),
    surface = Color.White,
    onSurface = Color(0xFF111815),
    surfaceVariant = Color(0xFFEDF2EF),
    onSurfaceVariant = Color(0xFF33423B),
    error = Color(0xFFB3261E),
    onError = Color.White
)

private val HighContrastColors = darkColorScheme(
    primary = Color(0xFFFFFF00),
    onPrimary = Color.Black,
    primaryContainer = Color.Black,
    onPrimaryContainer = Color(0xFFFFFF00),
    secondary = Color(0xFF00FFFF),
    onSecondary = Color.Black,
    secondaryContainer = Color.Black,
    onSecondaryContainer = Color(0xFF00FFFF),
    tertiary = Color(0xFFFFB300),
    onTertiary = Color.Black,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF121212),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1E1E1E),
    onSurfaceVariant = Color.White,
    outline = Color.White,
    error = Color(0xFFFF6B6B),
    onError = Color.Black
)

@Composable
fun DrlcaTheme(
    highContrast: Boolean,
    fontScale: Float,
    content: @Composable () -> Unit
) {
    val baseDensity = LocalDensity.current
    val scaled = Density(
        density = baseDensity.density,
        fontScale = (baseDensity.fontScale * fontScale).coerceIn(0.9f, 2.2f)
    )
    CompositionLocalProvider(LocalDensity provides scaled) {
        MaterialTheme(
            colorScheme = if (highContrast) HighContrastColors else StandardColors,
            content = content
        )
    }
}
