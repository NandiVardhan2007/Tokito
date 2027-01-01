package com.teamtokito.tokito.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

/**
 * Material 3 color scheme projection of Tokito's colours.
 */
private fun TokitoColors.toScheme(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accentFill,
        onPrimary = onAccent,
        primaryContainer = accentWash,
        onPrimaryContainer = textHigh,
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = fill,
        onSecondaryContainer = textHigh,
        tertiary = accentText,
        background = background,
        onBackground = textHigh,
        surface = surface,
        onSurface = textHigh,
        surfaceVariant = surfaceRaised,
        onSurfaceVariant = textMid,
        surfaceContainerLowest = background,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceRaised,
        surfaceContainerHighest = surfaceRaised,
        surfaceTint = surface,
        outline = separator,
        outlineVariant = cardBorder,
        error = danger,
        onError = onAccent,
        scrim = scrim
    )
}

/** Soft, generous corners: 28dp rows and cards, 32dp dialogs. */
val TokitoShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun TokitoTheme(
    config: TokitoThemeConfig = LocalThemeConfig.current,
    darkTheme: Boolean = when (config.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    },
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkTokitoColors else LightTokitoColors
    val typography = tokitoTypography(config.fontPreset)
    val view = LocalView.current
    val window = (view.context as? Activity)?.window
    if (window != null) SideEffect {
        WindowCompat.getInsetsController(window, view).run { isAppearanceLightStatusBars = !darkTheme; isAppearanceLightNavigationBars = !darkTheme }
    }
    CompositionLocalProvider(
        LocalTokitoColors provides colors,
        LocalThemeConfig provides config
    ) {
        MaterialTheme(
            colorScheme = colors.toScheme(),
            typography = typography,
            shapes = TokitoShapes,
            content = content
        )
    }
}
