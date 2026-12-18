package app.nimbo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.nimbo.R

// Mesma identidade visual do Prisma: grafite/branco suave, cantos cortados na diagonal,
// Space Grotesk nos títulos e Inter no texto (fontes com licença OFL).
private val LightScheme = lightColorScheme(
    primary = Color(0xFF111114),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDADADF),
    onPrimaryContainer = Color(0xFF111114),
    secondary = Color(0xFF45454B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4E4E9),
    onSecondaryContainer = Color(0xFF151518),
    tertiary = Color(0xFF5A5A62),
    background = Color(0xFFF3F3F5),
    onBackground = Color(0xFF151518),
    surface = Color(0xFFF3F3F5),
    onSurface = Color(0xFF151518),
    surfaceVariant = Color(0xFFE6E6EA),
    onSurfaceVariant = Color(0xFF5A5A62),
    outline = Color(0xFF8B8B94),
    outlineVariant = Color(0xFFD2D2D8),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F7F9),
    surfaceContainer = Color(0xFFEDEDF0),
    surfaceContainerHigh = Color(0xFFE6E6EA),
    surfaceContainerHighest = Color(0xFFDEDEE3)
)

private val GraphiteScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = Color(0xFF111111),
    primaryContainer = Color(0xFF3A3A3F),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFD6D6DB),
    onSecondary = Color(0xFF111111),
    secondaryContainer = Color(0xFF2E2E33),
    onSecondaryContainer = Color(0xFFF2F2F5),
    tertiary = Color(0xFFBDBDC4),
    background = Color(0xFF0F0F11),
    onBackground = Color(0xFFF2F2F5),
    surface = Color(0xFF0F0F11),
    onSurface = Color(0xFFF2F2F5),
    surfaceVariant = Color(0xFF1C1C20),
    onSurfaceVariant = Color(0xFFA8A8B0),
    outline = Color(0xFF5E5E66),
    outlineVariant = Color(0xFF2C2C31),
    surfaceContainerLowest = Color(0xFF0B0B0D),
    surfaceContainerLow = Color(0xFF151518),
    surfaceContainer = Color(0xFF1B1B1F),
    surfaceContainerHigh = Color(0xFF232328),
    surfaceContainerHighest = Color(0xFF2C2C32)
)

private val AppShapes = Shapes(
    extraSmall = CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp),
    small = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp),
    medium = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp),
    large = CutCornerShape(topStart = 16.dp, bottomEnd = 16.dp),
    extraLarge = CutCornerShape(topStart = 20.dp, bottomEnd = 20.dp)
)

@OptIn(ExperimentalTextApi::class)
private fun variableFont(resId: Int, weight: FontWeight) = Font(
    resId = resId,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
)

private val fontWeights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)
private val SpaceGrotesk = FontFamily(fontWeights.map { variableFont(R.font.space_grotesk, it) })
private val Inter = FontFamily(fontWeights.map { variableFont(R.font.inter, it) })

private fun appTypography(): Typography {
    val base = Typography()
    fun TextStyle.title() = copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold)
    fun TextStyle.body() = copy(fontFamily = Inter)
    return base.copy(
        displayLarge = base.displayLarge.title(),
        displayMedium = base.displayMedium.title(),
        displaySmall = base.displaySmall.title(),
        headlineLarge = base.headlineLarge.title(),
        headlineMedium = base.headlineMedium.title(),
        headlineSmall = base.headlineSmall.title(),
        titleLarge = base.titleLarge.title(),
        titleMedium = base.titleMedium.title(),
        titleSmall = base.titleSmall.title(),
        bodyLarge = base.bodyLarge.body(),
        bodyMedium = base.bodyMedium.body(),
        bodySmall = base.bodySmall.body(),
        labelLarge = base.labelLarge.body().copy(fontWeight = FontWeight.SemiBold),
        labelMedium = base.labelMedium.body().copy(fontWeight = FontWeight.Medium),
        labelSmall = base.labelSmall.body().copy(fontWeight = FontWeight.Medium)
    )
}

/** Canto cortado na diagonal (assinatura visual do app). */
fun Cut(size: Dp) = CutCornerShape(topStart = size, bottomEnd = size)

val ButtonShape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp)

@Composable
fun isDark(themeMode: String): Boolean = when (themeMode) {
    "dark", "black" -> true
    "light" -> false
    else -> isSystemInDarkTheme()
}

/** Temas: "system", "light" (branco suave), "dark" (grafite) e "black" (preto puro, para OLED). */
@Composable
fun NimboTheme(themeMode: String, content: @Composable () -> Unit) {
    val dark = isDark(themeMode)
    val scheme = when {
        dark && themeMode == "black" -> GraphiteScheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF080808),
            surfaceContainer = Color(0xFF101010),
            surfaceContainerHigh = Color(0xFF181818),
            surfaceContainerHighest = Color(0xFF202020)
        )
        dark -> GraphiteScheme
        else -> LightScheme
    }
    val typography = appTypography()
    MaterialTheme(colorScheme = scheme, shapes = AppShapes, typography = typography) {
        CompositionLocalProvider(LocalTextStyle provides typography.bodyLarge, content = content)
    }
}
