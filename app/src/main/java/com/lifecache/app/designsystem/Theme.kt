package com.lifecache.app.designsystem

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.unit.dp
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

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
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }
    CompositionLocalProvider(
        LocalLcColors provides colors,
        LocalLcType provides DefaultLcType,
        LocalLcSpacing provides LcSpacing(),
        LocalLcShapes provides LcShapes(),
    ) {
        MaterialTheme(colorScheme = scheme, typography = ManropeTypography, shapes = LcMaterialShapes, content = content)
    }
}

/** Stock Material text (buttons, fields, switches) in Manrope too. */
private val ManropeTypography = Typography().let { t ->
    Typography(
        displayLarge = t.displayLarge.copy(fontFamily = Manrope), displayMedium = t.displayMedium.copy(fontFamily = Manrope),
        displaySmall = t.displaySmall.copy(fontFamily = Manrope), headlineLarge = t.headlineLarge.copy(fontFamily = Manrope),
        headlineMedium = t.headlineMedium.copy(fontFamily = Manrope), headlineSmall = t.headlineSmall.copy(fontFamily = Manrope),
        titleLarge = t.titleLarge.copy(fontFamily = Manrope), titleMedium = t.titleMedium.copy(fontFamily = Manrope),
        titleSmall = t.titleSmall.copy(fontFamily = Manrope), bodyLarge = t.bodyLarge.copy(fontFamily = Manrope),
        bodyMedium = t.bodyMedium.copy(fontFamily = Manrope), bodySmall = t.bodySmall.copy(fontFamily = Manrope),
        labelLarge = t.labelLarge.copy(fontFamily = Manrope, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
        labelMedium = t.labelMedium.copy(fontFamily = Manrope), labelSmall = t.labelSmall.copy(fontFamily = Manrope),
    )
}

/** Buttons and fields get the canvas's 14 dp corners instead of Material's pills. */
private val LcMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp), extraLarge = RoundedCornerShape(22.dp),
)
