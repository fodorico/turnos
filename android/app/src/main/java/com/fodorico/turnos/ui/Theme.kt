package com.fodorico.turnos.ui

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The brand's green, the same as the booking web's, with warm neutrals around it. */
private val LightColors = lightColorScheme(
    primary = Color(0xFF2F6F5E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCDE8DE),
    onPrimaryContainer = Color(0xFF0B2A22),
    secondary = Color(0xFF4D635B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3F0EB),
    onSecondaryContainer = Color(0xFF1F4E41),
    tertiary = Color(0xFF8A5A00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFDF1D8),
    onTertiaryContainer = Color(0xFF3D2800),
    error = Color(0xFFB03A2B),
    errorContainer = Color(0xFFFBE9E6),
    onErrorContainer = Color(0xFF5C1A12),
    background = Color(0xFFF6F5F1),
    onBackground = Color(0xFF1B1C1A),
    surface = Color(0xFFF6F5F1),
    onSurface = Color(0xFF1B1C1A),
    surfaceVariant = Color(0xFFF0EFE9),
    onSurfaceVariant = Color(0xFF686A64),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF0EFE9),
    surfaceContainerHigh = Color(0xFFEAE9E2),
    // What a card is filled with: white on the warm background, as on the web.
    surfaceContainerHighest = Color(0xFFFFFFFF),
    outline = Color(0xFFCFCDC3),
    outlineVariant = Color(0xFFE3E2DA),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6FC2A8),
    onPrimary = Color(0xFF0B1F19),
    primaryContainer = Color(0xFF1B3F34),
    onPrimaryContainer = Color(0xFFA6E0CD),
    secondary = Color(0xFFB3CCC2),
    onSecondary = Color(0xFF1E352D),
    secondaryContainer = Color(0xFF1B3029),
    onSecondaryContainer = Color(0xFFA6E0CD),
    tertiary = Color(0xFFF0C060),
    onTertiary = Color(0xFF3D2800),
    tertiaryContainer = Color(0xFF33290F),
    onTertiaryContainer = Color(0xFFFDDFA0),
    error = Color(0xFFEF8A7A),
    errorContainer = Color(0xFF3A201C),
    onErrorContainer = Color(0xFFFFDAD4),
    background = Color(0xFF111312),
    onBackground = Color(0xFFECEDE8),
    surface = Color(0xFF111312),
    onSurface = Color(0xFFECEDE8),
    surfaceVariant = Color(0xFF232725),
    onSurfaceVariant = Color(0xFFA4A69E),
    surfaceContainerLowest = Color(0xFF0C0E0D),
    surfaceContainerLow = Color(0xFF1A1D1B),
    surfaceContainer = Color(0xFF1E2220),
    surfaceContainerHigh = Color(0xFF232725),
    surfaceContainerHighest = Color(0xFF1A1D1B),
    outline = Color(0xFF3A3F3B),
    outlineVariant = Color(0xFF2B2F2C),
)

/** Rounder than the default, as on the web: cards at 16, sheets and dialogs at 28. */
private val TurnosShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Bolder titles with tighter letters; the body as Material's. */
private val TurnosType = Typography().let { base ->
    base.copy(
        headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Bold),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.Bold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        labelMedium = base.labelMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

/** A small, spaced heading over a group, like the morning's times. */
val SectionLabel: TextStyle
    @Composable get() = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.8.sp, fontWeight = FontWeight.Bold)

/** The brand's green by default; the wallpaper's colors on Android 12+ when [phoneColors] is on. */
@Composable
fun TurnosTheme(dark: Boolean = isSystemInDarkTheme(), phoneColors: Boolean = false, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colors = when {
        phoneColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, shapes = TurnosShapes, typography = TurnosType, content = content)
}
