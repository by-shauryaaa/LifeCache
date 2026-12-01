package com.lifecache.app.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// DESIGN TOKENS (GUIDE §12.1): the ONLY place colors, type, spacing and shapes are defined.
// Plain placeholder look for now. When the Figma frames arrive, change values HERE first,
// then component internals. Screens should never hard-code a color, size or font.

@Immutable
data class LcColors(
    val background: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val text: Color,
    val textMuted: Color,
    val outline: Color,
    val accent: Color,
    /** Direct evidence: solid look. */
    val evidence: Color,
    val evidenceContainer: Color,
    /** Inference: dashed look. */
    val inference: Color,
    val inferenceContainer: Color,
    /** Contradiction / conflict. */
    val conflict: Color,
    val conflictContainer: Color,
    /** On-device AI output. */
    val ai: Color,
    val aiContainer: Color,
    val isDark: Boolean,
)

val LightLcColors = LcColors(
    background = Color(0xFFF4F5F7),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFEDEFF3),
    text = Color(0xFF161A22),
    textMuted = Color(0xFF586070),
    outline = Color(0xFFD3D8E0),
    accent = Color(0xFF2F5BD3),
    evidence = Color(0xFF0D7A6A),
    evidenceContainer = Color(0xFFDDF1EC),
    inference = Color(0xFFB0670A),
    inferenceContainer = Color(0xFFFBEBD5),
    conflict = Color(0xFFC03A26),
    conflictContainer = Color(0xFFF9DFDA),
    ai = Color(0xFF6A4CD6),
    aiContainer = Color(0xFFE9E4FB),
    isDark = false,
)

val DarkLcColors = LcColors(
    background = Color(0xFF0E1015),
    surface = Color(0xFF171A21),
    surfaceMuted = Color(0xFF20242D),
    text = Color(0xFFE6E8EE),
    textMuted = Color(0xFF9BA2B0),
    outline = Color(0xFF2D323D),
    accent = Color(0xFF7FA0FF),
    evidence = Color(0xFF3CC2AD),
    evidenceContainer = Color(0xFF12322D),
    inference = Color(0xFFF0A53A),
    inferenceContainer = Color(0xFF3A2A12),
    conflict = Color(0xFFF2785F),
    conflictContainer = Color(0xFF3D1C16),
    ai = Color(0xFFA891FF),
    aiContainer = Color(0xFF2A2347),
    isDark = true,
)

@Immutable
data class LcType(
    val display: TextStyle,
    val title: TextStyle,
    val body: TextStyle,
    val bodyMuted: TextStyle,
    val label: TextStyle,
    /** Times and numbers that line up. */
    val mono: TextStyle,
)

val DefaultLcType = LcType(
    display = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp),
    title = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
    body = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp),
    bodyMuted = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    label = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.3.sp),
    mono = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
)

@Immutable
data class LcSpacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
)

@Immutable
data class LcShapes(
    val card: Dp = 12.dp,
    val chip: Dp = 8.dp,
    val small: Dp = 6.dp,
    /** Width of the timeline rail line. */
    val railStroke: Dp = 2.dp,
    /** Width of the left time column on the timeline. */
    val timeColumn: Dp = 52.dp,
)

val LocalLcColors = staticCompositionLocalOf { LightLcColors }
val LocalLcType = staticCompositionLocalOf { DefaultLcType }
val LocalLcSpacing = staticCompositionLocalOf { LcSpacing() }
val LocalLcShapes = staticCompositionLocalOf { LcShapes() }
