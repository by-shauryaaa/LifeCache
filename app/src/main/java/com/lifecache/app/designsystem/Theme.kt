package com.lifecache.app.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/** Access tokens anywhere: `LcTheme.colors.evidence`, `LcTheme.spacing.md`, ... */
object LcTheme {
    val colors: LcColors @Composable @ReadOnlyComposable get() = LocalLcColors.current
    val type: LcType @Composable @ReadOnlyComposable get() = LocalLcType.current
    val spacing: LcSpacing @Composable @ReadOnlyComposable get() = LocalLcSpacing.current
    val shapes: LcShapes @Composable @ReadOnlyComposable get() = LocalLcShapes.current
}

/**
 * App theme. Provides our tokens, and maps them onto Material 3 so stock Material
 * components (buttons, switches, top bars) pick up the same palette.
 */
@Composable
fun LifeCacheTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkLcColors else LightLcColors
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.accent, background = colors.background, surface = colors.surface,
            surfaceVariant = colors.surfaceMuted, onBackground = colors.text, onSurface = colors.text,
            onSurfaceVariant = colors.textMuted, outline = colors.outline, error = colors.conflict,
        )
    } else {
        lightColorScheme(
            primary = colors.accent, background = colors.background, surface = colors.surface,
            surfaceVariant = colors.surfaceMuted, onBackground = colors.text, onSurface = colors.text,
            onSurfaceVariant = colors.textMuted, outline = colors.outline, error = colors.conflict,
        )
    }
    CompositionLocalProvider(
        LocalLcColors provides colors,
        LocalLcType provides DefaultLcType,
        LocalLcSpacing provides LcSpacing(),
        LocalLcShapes provides LcShapes(),
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
