package com.haqinpro.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haqinpro.app.R

private val Terracotta = Color(0xFFD9733B)
private val TerracottaSoft = Color(0xFFF6DCCB)
private val Olive = Color(0xFF6B7F4E)
private val OliveSoft = Color(0xFFE4EBD8)
private val Earth = Color(0xFFB3402F)
private val EarthSoft = Color(0xFFF7DCD6)
private val Ink = Color(0xFF2B2118)
private val InkSoft = Color(0xFF6B5B4B)
private val Cream = Color(0xFFFBF6EC)
private val Paper = Color(0xFFFFFFFF)
private val Sand = Color(0xFFF3EBDD)
private val Line = Color(0xFFE7DCC9)

private val NightBg = Color(0xFF191410)
private val NightSurface = Color(0xFF241D16)
private val NightSurfaceVariant = Color(0xFF312820)
private val NightInk = Color(0xFFF3E9DA)
private val NightInkSoft = Color(0xFFC4B4A1)
private val NightLine = Color(0xFF3C3128)

@Immutable
data class HaqinPalette(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val accentSoft: Color,
    val glass: Color,
)

private val LightPalette = HaqinPalette(
    success = Olive,
    successContainer = OliveSoft,
    onSuccessContainer = Color(0xFF35421F),
    warning = Color(0xFFB07B1E),
    warningContainer = Color(0xFFF8EACB),
    onWarningContainer = Color(0xFF4A3407),
    accentSoft = TerracottaSoft,
    glass = Color(0xF2FBF6EC),
)

private val DarkPalette = HaqinPalette(
    success = Color(0xFF9DB877),
    successContainer = Color(0xFF2C3720),
    onSuccessContainer = Color(0xFFD6E5BC),
    warning = Color(0xFFE0B45C),
    warningContainer = Color(0xFF3B2E12),
    onWarningContainer = Color(0xFFF5E2B8),
    accentSoft = Color(0xFF43281A),
    glass = Color(0xF2191410),
)

val LocalHaqinPalette = staticCompositionLocalOf { LightPalette }

private val LightColors = lightColorScheme(
    primary = Terracotta,
    onPrimary = Color.White,
    primaryContainer = TerracottaSoft,
    onPrimaryContainer = Color(0xFF5A2A10),
    secondary = Olive,
    onSecondary = Color.White,
    secondaryContainer = OliveSoft,
    onSecondaryContainer = Color(0xFF2C3818),
    tertiary = Color(0xFF8C6A4A),
    background = Cream,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Sand,
    onSurfaceVariant = InkSoft,
    outline = Line,
    outlineVariant = Color(0xFFF0E6D4),
    error = Earth,
    onError = Color.White,
    errorContainer = EarthSoft,
    onErrorContainer = Color(0xFF5A1508),
    inverseSurface = Ink,
    inverseOnSurface = Cream,
    scrim = Color(0x99000000),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE8894F),
    onPrimary = Color(0xFF3A1A08),
    primaryContainer = Color(0xFF4A2A16),
    onPrimaryContainer = Color(0xFFFFDCC6),
    secondary = Color(0xFFA9C281),
    onSecondary = Color(0xFF23300F),
    secondaryContainer = Color(0xFF33401F),
    onSecondaryContainer = Color(0xFFD9E9BC),
    tertiary = Color(0xFFD3AE86),
    background = NightBg,
    onBackground = NightInk,
    surface = NightSurface,
    onSurface = NightInk,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = NightInkSoft,
    outline = NightLine,
    outlineVariant = Color(0xFF2E261F),
    error = Color(0xFFE88C7A),
    onError = Color(0xFF3B0F07),
    errorContainer = Color(0xFF4A1C13),
    onErrorContainer = Color(0xFFFFD9D0),
    inverseSurface = NightInk,
    inverseOnSurface = NightBg,
    scrim = Color(0xBB000000),
)

val ArabicFontFamily = FontFamily(
    Font(R.font.ibm_plex_sans_arabic_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_arabic_semibold, FontWeight.SemiBold),
    Font(R.font.ibm_plex_sans_arabic_bold, FontWeight.Bold),
)

private val comfortable = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

private fun style(size: Int, lineHeight: Int, weight: FontWeight, spacing: Double = 0.0) = TextStyle(
    fontFamily = ArabicFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = spacing.sp,
    lineHeightStyle = comfortable,
)

private val HaqinTypography = Typography(
    displayLarge = style(46, 56, FontWeight.Bold, -0.5),
    displayMedium = style(38, 48, FontWeight.Bold, -0.4),
    displaySmall = style(32, 42, FontWeight.Bold, -0.3),
    headlineLarge = style(28, 38, FontWeight.Bold),
    headlineMedium = style(24, 34, FontWeight.SemiBold),
    headlineSmall = style(21, 30, FontWeight.SemiBold),
    titleLarge = style(19, 28, FontWeight.SemiBold),
    titleMedium = style(16, 24, FontWeight.SemiBold),
    titleSmall = style(14, 22, FontWeight.Medium),
    bodyLarge = style(16, 26, FontWeight.Normal),
    bodyMedium = style(14, 24, FontWeight.Normal),
    bodySmall = style(12, 20, FontWeight.Normal),
    labelLarge = style(15, 22, FontWeight.SemiBold),
    labelMedium = style(13, 20, FontWeight.Medium),
    labelSmall = style(11, 16, FontWeight.Medium, 0.2),
)

private val HaqinShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun HaqinTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    CompositionLocalProvider(LocalHaqinPalette provides palette) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = HaqinTypography,
            shapes = HaqinShapes,
            content = content,
        )
    }
}

object Space {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
    val huge = 72.dp
    val screen = 20.dp
    val buttonHeight = 52.dp
}

@Composable
@ReadOnlyComposable
fun haqinPalette(): HaqinPalette = LocalHaqinPalette.current
