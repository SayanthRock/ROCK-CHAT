package com.example.ui.theme

import android.app.Activity
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemeMode

@Immutable
data class RockSemanticColors(
    val glassSurface: Color,
    val glassBorder: Color,
    val bubbleOutgoing: Color,
    val bubbleOutgoingBorder: Color,
    val bubbleIncoming: Color,
    val bubbleIncomingBorder: Color,
    val online: Color,
    val away: Color,
    val textMuted: Color,
    val accentGlow: Color,
    val isDark: Boolean
)

val LocalRockColors = staticCompositionLocalOf {
    RockSemanticColors(
        glassSurface = DarkSurface.copy(alpha = 0.86f),
        glassBorder = DarkOutline,
        bubbleOutgoing = ElectricBlueContainerDark,
        bubbleOutgoingBorder = ElectricBlue.copy(alpha = 0.35f),
        bubbleIncoming = DarkSurfaceVariant,
        bubbleIncomingBorder = DarkOutlineSubtle,
        online = StatusOnline,
        away = StatusAway,
        textMuted = DarkTextMuted,
        accentGlow = ElectricBlueGlow,
        isDark = true
    )
}

val LocalReducedMotion = staticCompositionLocalOf { false }

private val DarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = ElectricBlueContainerDark,
    onPrimaryContainer = ElectricBlueGlow,
    secondary = ElectricBlueGlow,
    onSecondary = DarkBackground,
    secondaryContainer = DarkSurfaceHigh,
    onSecondaryContainer = DarkTextPrimary,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = Color(0xFF232934),
    outline = DarkOutline,
    outlineVariant = DarkOutlineSubtle,
    error = StatusErrorDark,
    onError = Color.White,
    errorContainer = StatusErrorContainerDark,
    onErrorContainer = StatusErrorDark
)

private val AmoledColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = ElectricBlueContainerDark,
    onPrimaryContainer = ElectricBlueGlow,
    secondary = ElectricBlueGlow,
    onSecondary = AmoledBackground,
    secondaryContainer = AmoledSurfaceHigh,
    onSecondaryContainer = DarkTextPrimary,
    background = AmoledBackground,
    onBackground = DarkTextPrimary,
    surface = AmoledSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = AmoledSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = AmoledBackground,
    surfaceContainerLow = AmoledSurface,
    surfaceContainer = AmoledSurfaceVariant,
    surfaceContainerHigh = AmoledSurfaceHigh,
    surfaceContainerHighest = Color(0xFF1D222B),
    outline = AmoledOutline,
    outlineVariant = Color(0xFF171B22),
    error = StatusErrorDark,
    onError = Color.White,
    errorContainer = StatusErrorContainerDark,
    onErrorContainer = StatusErrorDark
)

private val LightColorScheme = lightColorScheme(
    primary = ElectricBlueLight,
    onPrimary = Color.White,
    primaryContainer = ElectricBlueContainerLight,
    onPrimaryContainer = ElectricBlueLight,
    secondary = ElectricBlue,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceHigh,
    onSecondaryContainer = LightTextPrimary,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = Color(0xFFFAFBFC),
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = Color(0xFFDAE1EA),
    outline = LightOutline,
    outlineVariant = Color(0xFFE1E6EC),
    error = StatusErrorLight,
    onError = Color.White,
    errorContainer = StatusErrorContainerLight,
    onErrorContainer = StatusErrorLight
)

val RockChatShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object RockMotion {
    const val MICRO = 100
    const val QUICK = 140
    const val STANDARD = 180
    const val SMOOTH = 240
    const val PAGE = 270
}

@Composable
fun RockChatTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val effectiveMode = when (themeMode) {
        ThemeMode.SYSTEM -> if (systemDark) ThemeMode.DARK else ThemeMode.LIGHT
        else -> themeMode
    }
    val isDark = effectiveMode != ThemeMode.LIGHT

    val colorScheme = when (effectiveMode) {
        ThemeMode.AMOLED -> AmoledColorScheme
        ThemeMode.LIGHT -> LightColorScheme
        else -> DarkColorScheme
    }

    val rockColors = when (effectiveMode) {
        ThemeMode.AMOLED -> RockSemanticColors(
            glassSurface = AmoledSurface.copy(alpha = 0.90f),
            glassBorder = AmoledOutline,
            bubbleOutgoing = ElectricBlueContainerDark,
            bubbleOutgoingBorder = ElectricBlue.copy(alpha = 0.42f),
            bubbleIncoming = AmoledSurfaceVariant,
            bubbleIncomingBorder = AmoledOutline,
            online = StatusOnline,
            away = StatusAway,
            textMuted = DarkTextMuted,
            accentGlow = ElectricBlueGlow,
            isDark = true
        )
        ThemeMode.LIGHT -> RockSemanticColors(
            glassSurface = LightSurface.copy(alpha = 0.92f),
            glassBorder = LightOutline,
            bubbleOutgoing = ElectricBlueContainerLight,
            bubbleOutgoingBorder = ElectricBlueLight.copy(alpha = 0.28f),
            bubbleIncoming = LightSurface,
            bubbleIncomingBorder = LightOutline,
            online = Color(0xFF1A7F37),
            away = Color(0xFF9A6700),
            textMuted = LightTextMuted,
            accentGlow = ElectricBlueLight,
            isDark = false
        )
        else -> RockSemanticColors(
            glassSurface = DarkSurface.copy(alpha = 0.88f),
            glassBorder = DarkOutline,
            bubbleOutgoing = ElectricBlueContainerDark,
            bubbleOutgoingBorder = ElectricBlue.copy(alpha = 0.36f),
            bubbleIncoming = DarkSurfaceVariant,
            bubbleIncomingBorder = DarkOutlineSubtle,
            online = StatusOnline,
            away = StatusAway,
            textMuted = DarkTextMuted,
            accentGlow = ElectricBlueGlow,
            isDark = true
        )
    }

    val context = LocalContext.current
    val reducedMotion = remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(
        LocalRockColors provides rockColors,
        LocalReducedMotion provides reducedMotion
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RockChatTypography,
            shapes = RockChatShapes,
            content = content
        )
    }
}
