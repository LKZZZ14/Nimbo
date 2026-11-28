package app.nimbo.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Paleta de reserva (quando as cores do sistema estão desligadas ou no Android < 12):
// claro em "branco gelo" e escuro em preto neutro.
private val LightColors = lightColorScheme(
    primary = Color(0xFF3B6FD4),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FA),
    onPrimaryContainer = Color(0xFF0B2A5E),
    secondary = Color(0xFF565F71),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDAE2F9),
    onSecondaryContainer = Color(0xFF131C2B),
    background = Color(0xFFF2F3F5),
    onBackground = Color(0xFF1B1B1B),
    surface = Color(0xFFF2F3F5),
    onSurface = Color(0xFF1B1B1B),
    surfaceVariant = Color(0xFFE3E5E9),
    onSurfaceVariant = Color(0xFF5F6368),
    surfaceContainerLowest = Color(0xFFF7F8F9),
    surfaceContainerLow = Color(0xFFEDEEF0),
    surfaceContainer = Color(0xFFE8EAED),
    surfaceContainerHigh = Color(0xFFE1E3E6),
    surfaceContainerHighest = Color(0xFFDADCE0),
    outline = Color(0xFF8A8F96),
    outlineVariant = Color(0xFFC9CCD1)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AB4F8),
    onPrimary = Color(0xFF062E6F),
    primaryContainer = Color(0xFF2C4F8C),
    onPrimaryContainer = Color(0xFFD6E3FF),
    secondary = Color(0xFFB4C5E4),
    onSecondary = Color(0xFF1F2F46),
    secondaryContainer = Color(0xFF33415C),
    onSecondaryContainer = Color(0xFFD6E3FF),
    background = Color(0xFF1B1B1B),
    onBackground = Color(0xFFE6E6E6),
    surface = Color(0xFF1B1B1B),
    onSurface = Color(0xFFE6E6E6),
    surfaceVariant = Color(0xFF2B2B2B),
    onSurfaceVariant = Color(0xFFB8B8B8),
    surfaceContainerLowest = Color(0xFF141414),
    surfaceContainerLow = Color(0xFF232323),
    surfaceContainer = Color(0xFF2B2B2B),
    surfaceContainerHigh = Color(0xFF333333),
    surfaceContainerHighest = Color(0xFF3B3B3B),
    outline = Color(0xFF8E8E8E),
    outlineVariant = Color(0xFF444444)
)

@Composable
fun isDark(themeMode: String): Boolean = when (themeMode) {
    "dark" -> true
    "light" -> false
    else -> isSystemInDarkTheme()
}

@Composable
fun NimboTheme(themeMode: String, dynamicColor: Boolean, content: @Composable () -> Unit) {
    val dark = isDark(themeMode)
    val context = LocalContext.current
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
