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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** As the known booking apps: a calm grey page, white cards with a thin line, black for the main
 *  action (primary) and the brand's violet for what is chosen (secondary), as on the booking web. */
private val LightColors = lightColorScheme(
    primary = Color(0xFF0F1115),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF1F1F4),
    onPrimaryContainer = Color(0xFF0F1115),
    secondary = Color(0xFF5B4CF5),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEFEDFF),
    onSecondaryContainer = Color(0xFF3A2CBF),
    tertiary = Color(0xFF8A5200),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFF3DC),
    onTertiaryContainer = Color(0xFF3D2800),
    error = Color(0xFFC62F2F),
    errorContainer = Color(0xFFFDECEB),
    onErrorContainer = Color(0xFF5C1414),
    background = Color(0xFFF6F6F8),
    onBackground = Color(0xFF0F1115),
    surface = Color(0xFFF6F6F8),
    onSurface = Color(0xFF0F1115),
    surfaceVariant = Color(0xFFF1F1F4),
    onSurfaceVariant = Color(0xFF6B6E7B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF1F1F4),
    surfaceContainerHigh = Color(0xFFEBEBEF),
    surfaceContainerHighest = Color(0xFFFFFFFF),
    outline = Color(0xFFD6D6DE),
    outlineVariant = Color(0xFFE7E7EC),
)

private val DarkColors = darkColorScheme(
    // White for the main action on a dark grey page, the violet lighter and softer; surfaces get
    // lighter the higher they sit.
    primary = Color(0xFFF3F3F5),
    onPrimary = Color(0xFF0F1013),
    primaryContainer = Color(0xFF1E2025),
    onPrimaryContainer = Color(0xFFF3F3F5),
    secondary = Color(0xFFA29BFA),
    onSecondary = Color(0xFF13102E),
    secondaryContainer = Color(0xFF25224A),
    onSecondaryContainer = Color(0xFFCBC6FF),
    tertiary = Color(0xFFF5C15C),
    onTertiary = Color(0xFF3D2800),
    tertiaryContainer = Color(0xFF33270E),
    onTertiaryContainer = Color(0xFFFDDFA0),
    error = Color(0xFFFF8A80),
    errorContainer = Color(0xFF3A1C1C),
    onErrorContainer = Color(0xFFFFDAD4),
    background = Color(0xFF0F1013),
    onBackground = Color(0xFFF3F3F5),
    surface = Color(0xFF0F1013),
    onSurface = Color(0xFFF3F3F5),
    surfaceVariant = Color(0xFF1E2025),
    onSurfaceVariant = Color(0xFFA2A5B0),
    surfaceContainerLowest = Color(0xFF0B0C0F),
    surfaceContainerLow = Color(0xFF131418),
    surfaceContainer = Color(0xFF17181C),
    surfaceContainerHigh = Color(0xFF1B1C21),
    surfaceContainerHighest = Color(0xFF17181C),
    outline = Color(0xFF34363D),
    outlineVariant = Color(0xFF26282E),
)

/** A booking's state and other small signals: green for done well, amber for waiting, red for
 *  a problem, blue for news, grey for what ended; each with a soft background, as on the web. */
data class StatusColors(
    val ok: Color, val okSoft: Color,
    val warn: Color, val warnSoft: Color,
    val danger: Color, val dangerSoft: Color,
    val info: Color, val infoSoft: Color,
    val idle: Color, val idleSoft: Color,
)

private val LightStatus = StatusColors(
    Color(0xFF138A52), Color(0xFFE2F6EC), Color(0xFF8A5200), Color(0xFFFFF3DC),
    Color(0xFFC62F2F), Color(0xFFFDECEB), Color(0xFF2563C9), Color(0xFFE7EFFD),
    Color(0xFF5F6378), Color(0xFFEEF0F4),
)

private val DarkStatus = StatusColors(
    Color(0xFF5AD69A), Color(0xFF10301F), Color(0xFFF5C15C), Color(0xFF33270E),
    Color(0xFFFF8A80), Color(0xFF3A1C1C), Color(0xFF8DB4FF), Color(0xFF172440),
    Color(0xFFA3A6BA), Color(0xFF23253A),
)

val LocalStatusColors = staticCompositionLocalOf { LightStatus }

/** Rounder than the default, as on the web: cards at 20, sheets and dialogs at 32. */
private val TurnosShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Bolder titles with tighter letters; the body as Material's. */
private val TurnosType = Typography().let { base ->
    base.copy(
        headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.9).sp),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.8).sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Bold),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.Bold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        labelMedium = base.labelMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

/** A small, spaced heading over a group, like the morning's times. */
val SectionLabel: TextStyle
    @Composable get() = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.8.sp, fontWeight = FontWeight.Bold)

/** The brand's violet by default; the wallpaper's colors on Android 12+ when [phoneColors] is on. */
@Composable
fun TurnosTheme(dark: Boolean = isSystemInDarkTheme(), phoneColors: Boolean = false, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colors = when {
        phoneColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    CompositionLocalProvider(LocalStatusColors provides if (dark) DarkStatus else LightStatus) {
        MaterialTheme(colorScheme = colors, shapes = TurnosShapes, typography = TurnosType, content = content)
    }
}
