package com.libertymp3.player.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.libertymp3.player.data.ThemeMode

@Immutable
data class HarmoniaStyle(
    val mode: ThemeMode,
    val isDark: Boolean,
    val scheme: ColorScheme,
    val background: Brush,
    val glowA: Color,
    val glowB: Color,
    val stars: Boolean,
    val cardAlpha: Float,
    val cardBorder: Color?,
    val headingFont: FontFamily,
)

val LocalHarmoniaStyle = staticCompositionLocalOf<HarmoniaStyle> {
    error("HarmoniaStyle not provided")
}

private val HarmoniaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

// ---------------------------------------------------------------------------
// Palettes
// ---------------------------------------------------------------------------

private val LightColors = lightColorScheme(
    primary = Color(0xFF4338CA),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    inversePrimary = Color(0xFFA5B4FC),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = Color(0xFFF6F7FC),
    onBackground = Color(0xFF11131C),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF11131C),
    surfaceVariant = Color(0xFFE8ECF6),
    onSurfaceVariant = Color(0xFF575E71),
    surfaceTint = Color(0xFF4338CA),
    inverseSurface = Color(0xFF2C2F3A),
    inverseOnSurface = Color(0xFFF1F2F8),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    outline = Color(0xFFC5CBD9),
    outlineVariant = Color(0xFFE0E4EF),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9FAFE),
    surfaceContainer = Color(0xFFF1F3FA),
    surfaceContainerHigh = Color(0xFFEBEEF7),
    surfaceContainerHighest = Color(0xFFE4E8F2),
    surfaceDim = Color(0xFFDDE1EC),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA5B4FC),
    onPrimary = Color(0xFF1E1B4B),
    primaryContainer = Color(0xFF312E81),
    onPrimaryContainer = Color(0xFFE0E7FF),
    inversePrimary = Color(0xFF4338CA),
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF053B36),
    secondaryContainer = Color(0xFF134E4A),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFFFCD34D),
    onTertiary = Color(0xFF422A00),
    tertiaryContainer = Color(0xFF5C3D00),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = Color(0xFF0B0D12),
    onBackground = Color(0xFFE8EBF2),
    surface = Color(0xFF12151D),
    onSurface = Color(0xFFE8EBF2),
    surfaceVariant = Color(0xFF1C2230),
    onSurfaceVariant = Color(0xFFA9B1C2),
    surfaceTint = Color(0xFFA5B4FC),
    inverseSurface = Color(0xFFE3E5EE),
    inverseOnSurface = Color(0xFF2A2E39),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF3B4559),
    outlineVariant = Color(0xFF252C3A),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF2A303E),
    surfaceContainerLowest = Color(0xFF07090D),
    surfaceContainerLow = Color(0xFF0F1219),
    surfaceContainer = Color(0xFF141822),
    surfaceContainerHigh = Color(0xFF1A1F2B),
    surfaceContainerHighest = Color(0xFF212735),
    surfaceDim = Color(0xFF0B0D12),
)

private val CreamColors = lightColorScheme(
    primary = Color(0xFFAE6A43),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF5DCC8),
    onPrimaryContainer = Color(0xFF4A2A15),
    inversePrimary = Color(0xFFF0B89A),
    secondary = Color(0xFF7C8C68),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4EAD8),
    onSecondaryContainer = Color(0xFF33402A),
    tertiary = Color(0xFFC18A4C),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFBE7C8),
    onTertiaryContainer = Color(0xFF4D320F),
    background = Color(0xFFFBF3E7),
    onBackground = Color(0xFF3C2E24),
    surface = Color(0xFFFFFBF5),
    onSurface = Color(0xFF3C2E24),
    surfaceVariant = Color(0xFFF2E4D2),
    onSurfaceVariant = Color(0xFF796555),
    surfaceTint = Color(0xFFAE6A43),
    inverseSurface = Color(0xFF4C3A2E),
    inverseOnSurface = Color(0xFFFFF4E8),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    outline = Color(0xFFD9C4AE),
    outlineVariant = Color(0xFFEDDCC9),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFCF7),
    surfaceContainerLowest = Color(0xFFFFFDF9),
    surfaceContainerLow = Color(0xFFFEF8EF),
    surfaceContainer = Color(0xFFF9EFE1),
    surfaceContainerHigh = Color(0xFFF4E7D7),
    surfaceContainerHighest = Color(0xFFEEDFCB),
    surfaceDim = Color(0xFFEADBC8),
)

private val AzureColors = lightColorScheme(
    primary = Color(0xFF0369A1),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBFF),
    onPrimaryContainer = Color(0xFF053B63),
    inversePrimary = Color(0xFF7DD3FC),
    secondary = Color(0xFF0EA5E9),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6F0FF),
    onSecondaryContainer = Color(0xFF064663),
    tertiary = Color(0xFF0891B2),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCFFAFE),
    onTertiaryContainer = Color(0xFF164E63),
    background = Color(0xFFEAF6FF),
    onBackground = Color(0xFF0A2A44),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0A2A44),
    surfaceVariant = Color(0xFFDCEBFA),
    onSurfaceVariant = Color(0xFF44607A),
    surfaceTint = Color(0xFF0369A1),
    inverseSurface = Color(0xFF103450),
    inverseOnSurface = Color(0xFFEAF6FF),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    outline = Color(0xFFA9CCE8),
    outlineVariant = Color(0xFFCFE4F6),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4FAFF),
    surfaceContainer = Color(0xFFE7F3FF),
    surfaceContainerHigh = Color(0xFFDCEEFF),
    surfaceContainerHighest = Color(0xFFCFE7FC),
    surfaceDim = Color(0xFFC4E0F6),
)

private val SpaceColors = darkColorScheme(
    primary = Color(0xFF9AA8FF),
    onPrimary = Color(0xFF0A1035),
    primaryContainer = Color(0xFF2A327A),
    onPrimaryContainer = Color(0xFFDDE2FF),
    inversePrimary = Color(0xFF4F56C8),
    secondary = Color(0xFF4CE0F5),
    onSecondary = Color(0xFF002B36),
    secondaryContainer = Color(0xFF0E3A56),
    onSecondaryContainer = Color(0xFFC7F4FF),
    tertiary = Color(0xFFC9A7FF),
    onTertiary = Color(0xFF2C0B5E),
    tertiaryContainer = Color(0xFF44258A),
    onTertiaryContainer = Color(0xFFEBDDFF),
    background = Color(0xFF050817),
    onBackground = Color(0xFFE7EBFF),
    surface = Color(0xFF0C1230),
    onSurface = Color(0xFFE7EBFF),
    surfaceVariant = Color(0xFF161E48),
    onSurfaceVariant = Color(0xFF9FAADB),
    surfaceTint = Color(0xFF9AA8FF),
    inverseSurface = Color(0xFFDDE3FF),
    inverseOnSurface = Color(0xFF1A2148),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF35427E),
    outlineVariant = Color(0xFF222B5B),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF222C60),
    surfaceContainerLowest = Color(0xFF040614),
    surfaceContainerLow = Color(0xFF0A0F28),
    surfaceContainer = Color(0xFF101737),
    surfaceContainerHigh = Color(0xFF161F47),
    surfaceContainerHighest = Color(0xFF1C2757),
    surfaceDim = Color(0xFF050817),
)

// ---------------------------------------------------------------------------
// Style builder
// ---------------------------------------------------------------------------

private fun buildHarmoniaStyle(
    mode: ThemeMode,
    systemDark: Boolean,
    dynamicScheme: ColorScheme?,
): HarmoniaStyle {
    val isDark = when (mode) {
        ThemeMode.DARK, ThemeMode.SPACE -> true
        ThemeMode.LIGHT, ThemeMode.CREAM, ThemeMode.AZURE -> false
        ThemeMode.DEVICE -> systemDark
    }
    val scheme: ColorScheme = when (mode) {
        ThemeMode.DEVICE -> dynamicScheme ?: if (systemDark) DarkColors else LightColors
        ThemeMode.LIGHT -> LightColors
        ThemeMode.DARK -> DarkColors
        ThemeMode.CREAM -> CreamColors
        ThemeMode.AZURE -> AzureColors
        ThemeMode.SPACE -> SpaceColors
    }

    return when (mode) {
        ThemeMode.LIGHT -> HarmoniaStyle(
            mode = mode,
            isDark = false,
            scheme = scheme,
            background = Brush.verticalGradient(
                listOf(Color(0xFFF9FAFF), Color(0xFFF1F3FC), Color(0xFFF6F7FC))
            ),
            glowA = Color(0xFF818CF8),
            glowB = Color(0xFF38BDF8),
            stars = false,
            cardAlpha = 0.96f,
            cardBorder = Color(0xFFE2E6F1),
            headingFont = FontFamily.SansSerif,
        )
        ThemeMode.DARK -> HarmoniaStyle(
            mode = mode,
            isDark = true,
            scheme = scheme,
            background = Brush.verticalGradient(
                listOf(Color(0xFF0A0C12), Color(0xFF0E121B), Color(0xFF090B10))
            ),
            glowA = Color(0xFF6366F1),
            glowB = Color(0xFF2DD4BF),
            stars = false,
            cardAlpha = 0.82f,
            cardBorder = Color(0x1FFFFFFF),
            headingFont = FontFamily.SansSerif,
        )
        ThemeMode.DEVICE -> HarmoniaStyle(
            mode = mode,
            isDark = isDark,
            scheme = scheme,
            background = Brush.verticalGradient(
                listOf(
                    scheme.background,
                    lerp(scheme.background, scheme.primaryContainer, 0.45f),
                )
            ),
            glowA = scheme.primary,
            glowB = scheme.tertiary,
            stars = false,
            cardAlpha = 0.94f,
            cardBorder = scheme.outlineVariant.copy(alpha = 0.8f),
            headingFont = FontFamily.SansSerif,
        )
        ThemeMode.CREAM -> HarmoniaStyle(
            mode = mode,
            isDark = false,
            scheme = scheme,
            background = Brush.verticalGradient(
                listOf(Color(0xFFFFFAF1), Color(0xFFFBF0DF), Color(0xFFF5E4CD))
            ),
            glowA = Color(0xFFE8B58A),
            glowB = Color(0xFFC5D2B2),
            stars = false,
            cardAlpha = 0.9f,
            cardBorder = Color(0xFFE9D7C1),
            headingFont = FontFamily.Serif,
        )
        ThemeMode.AZURE -> HarmoniaStyle(
            mode = mode,
            isDark = false,
            scheme = scheme,
            background = Brush.verticalGradient(
                listOf(Color(0xFFF3FAFF), Color(0xFFD8EFFF), Color(0xFFB9E1FF))
            ),
            glowA = Color(0xFF7DD3FC),
            glowB = Color(0xFF38BDF8),
            stars = false,
            cardAlpha = 0.84f,
            cardBorder = Color(0x99FFFFFF),
            headingFont = FontFamily.SansSerif,
        )
        ThemeMode.SPACE -> HarmoniaStyle(
            mode = mode,
            isDark = true,
            scheme = scheme,
            background = Brush.verticalGradient(
                listOf(Color(0xFF080C24), Color(0xFF0B1238), Color(0xFF040614))
            ),
            glowA = Color(0xFF6D5BFF),
            glowB = Color(0xFF22D3EE),
            stars = true,
            cardAlpha = 0.72f,
            cardBorder = Color(0x33A5B4FC),
            headingFont = FontFamily.SansSerif,
        )
    }
}

private fun buildTypography(headingFont: FontFamily): Typography {
    val base = Typography()
    return base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = headingFont, fontWeight = FontWeight.ExtraBold),
        displayMedium = base.displayMedium.copy(fontFamily = headingFont, fontWeight = FontWeight.ExtraBold),
        displaySmall = base.displaySmall.copy(fontFamily = headingFont, fontWeight = FontWeight.Bold),
        headlineLarge = base.headlineLarge.copy(fontFamily = headingFont, fontWeight = FontWeight.Bold),
        headlineMedium = base.headlineMedium.copy(fontFamily = headingFont, fontWeight = FontWeight.Bold),
        headlineSmall = base.headlineSmall.copy(fontFamily = headingFont, fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.copy(fontFamily = headingFont, fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontFamily = headingFont, fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun rememberHarmoniaStyle(mode: ThemeMode): HarmoniaStyle {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val dynamicScheme: ColorScheme? = if (mode == ThemeMode.DEVICE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        null
    }
    return remember(mode, systemDark, dynamicScheme) {
        buildHarmoniaStyle(mode, systemDark, dynamicScheme)
    }
}

@Composable
fun HarmoniaTheme(
    mode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val style = rememberHarmoniaStyle(mode)
    val scheme: ColorScheme = when (mode) {
        ThemeMode.DEVICE -> {
            val context = LocalContext.current
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (style.isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (style.isDark) DarkColors else LightColors
            }
        }
        ThemeMode.LIGHT -> LightColors
        ThemeMode.DARK -> DarkColors
        ThemeMode.CREAM -> CreamColors
        ThemeMode.AZURE -> AzureColors
        ThemeMode.SPACE -> SpaceColors
    }
    val typography = remember(style.headingFont) { buildTypography(style.headingFont) }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !style.isDark
                isAppearanceLightNavigationBars = !style.isDark
            }
        }
    }
    CompositionLocalProvider(LocalHarmoniaStyle provides style) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
            shapes = HarmoniaShapes,
            content = content,
        )
    }
}
