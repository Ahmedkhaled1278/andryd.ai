package ai.androidassistant.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.androidassistant.app.R
import ai.androidassistant.app.data.AppFontOption
import ai.androidassistant.app.data.AppearanceMode

data class SpatialThemeConfig(
    val depthEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val isDark: Boolean = false
)

val LocalSpatialConfig = staticCompositionLocalOf { SpatialThemeConfig() }

@OptIn(ExperimentalTextApi::class)
private fun variableArabicFont(resId: Int): FontFamily = FontFamily(
    Font(
        resId = resId,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = resId,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        resId = resId,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    ),
    Font(
        resId = resId,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    )
)

val ReadexProFontFamily = variableArabicFont(R.font.readex_pro)
val AlexandriaFontFamily = variableArabicFont(R.font.alexandria)
val CairoFontFamily = variableArabicFont(R.font.cairo)

val IbmPlexArabicFontFamily = FontFamily(
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_arabic_semibold, FontWeight.SemiBold),
    Font(R.font.ibm_plex_sans_arabic_bold, FontWeight.Bold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium)
)

fun fontFamilyFor(option: AppFontOption): FontFamily = when (option) {
    AppFontOption.READEX_PRO -> ReadexProFontFamily
    AppFontOption.IBM_PLEX_ARABIC -> IbmPlexArabicFontFamily
    AppFontOption.ALEXANDRIA -> AlexandriaFontFamily
    AppFontOption.CAIRO -> CairoFontFamily
}

fun buildAppTypography(fontFamily: FontFamily): Typography = Typography(
    displaySmall = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 31.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.2).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 23.sp,
        lineHeight = 34.sp
    ),
    titleLarge = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 25.sp
    ),
    titleSmall = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.5.sp,
        lineHeight = 27.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 23.sp
    ),
    bodySmall = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp
    )
)

// Porcelain & sapphire light spatial palette
private val LightColors = lightColorScheme(
    primary = Color(0xFF1A68E8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E4FF),
    onPrimaryContainer = Color(0xFF041C47),
    secondary = Color(0xFF6352E8),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8E4FF),
    onSecondaryContainer = Color(0xFF1E135C),
    tertiary = Color(0xFF0E7A56),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC5F4E1),
    onTertiaryContainer = Color(0xFF052B1E),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFF4F7FC),
    onBackground = Color(0xFF161A22),
    surface = Color(0xFFF4F7FC),
    onSurface = Color(0xFF161A22),
    surfaceVariant = Color(0xFFE9EFF8),
    onSurfaceVariant = Color(0xFF444A58),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFCFF),
    surfaceContainer = Color(0xFFEEF3FB),
    surfaceContainerHigh = Color(0xFFE5ECF6),
    surfaceContainerHighest = Color(0xFFD9E2F0),
    outline = Color(0xFF707887),
    outlineVariant = Color(0xFFD7DFEC)
)

// Flagship obsidian & luminous sapphire spatial dark palette
private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AB8FF),
    onPrimary = Color(0xFF052866),
    primaryContainer = Color(0xFF12377A),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFFB9ACFF),
    onSecondary = Color(0xFF251666),
    secondaryContainer = Color(0xFF332670),
    onSecondaryContainer = Color(0xFFECE8FF),
    tertiary = Color(0xFF63DCAB),
    onTertiary = Color(0xFF033826),
    tertiaryContainer = Color(0xFF0A4F38),
    onTertiaryContainer = Color(0xFFC5F4E1),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    background = Color(0xFF0B0E14),
    onBackground = Color(0xFFE7ECF5),
    surface = Color(0xFF0B0E14),
    onSurface = Color(0xFFE7ECF5),
    surfaceVariant = Color(0xFF141A24),
    onSurfaceVariant = Color(0xFFA9B2C3),
    surfaceContainerLowest = Color(0xFF070A0F),
    surfaceContainerLow = Color(0xFF121722),
    surfaceContainer = Color(0xFF171E2B),
    surfaceContainerHigh = Color(0xFF1F2838),
    surfaceContainerHighest = Color(0xFF283347),
    outline = Color(0xFF6B7487),
    outlineVariant = Color(0xFF273144)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun AndroidAiTheme(
    appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    dynamicColor: Boolean = false,
    spatialDepthEnabled: Boolean = true,
    hapticsEnabled: Boolean = true,
    textScale: Float = 1.0f,
    fontOption: AppFontOption = AppFontOption.READEX_PRO,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (appearanceMode) {
        AppearanceMode.SYSTEM -> systemDark
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK -> true
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    val typography = remember(fontOption) {
        buildAppTypography(fontFamilyFor(fontOption))
    }

    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = currentDensity.fontScale * textScale.coerceIn(0.85f, 1.3f)
    )

    CompositionLocalProvider(
        LocalSpatialConfig provides SpatialThemeConfig(
            depthEnabled = spatialDepthEnabled,
            hapticsEnabled = hapticsEnabled,
            isDark = darkTheme
        ),
        LocalDensity provides scaledDensity
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = AppShapes,
            content = content
        )
    }
}
