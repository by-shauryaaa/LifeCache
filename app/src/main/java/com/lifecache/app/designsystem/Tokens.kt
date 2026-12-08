package com.lifecache.app.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import com.lifecache.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// DESIGN TOKENS (GUIDE §12.1): the ONLY place colors, type, spacing and shapes are defined.
// Look: "LifeCache Screens v2" design canvas (Manrope, Material Symbols-style rounded icons,
// perforated stamps for photos). Screens should never hard-code a color, size or font.

@Immutable
data class LcColors(
    val background: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val pill: Color,
    val divider: Color,
    val text: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textSubtle: Color,
    val outline: Color,
    val accent: Color,
    val accentContainer: Color,
    /** Direct evidence: solid look. */
    val evidence: Color,
    val evidenceContainer: Color,
    val evidenceText: Color,
    /** Inference: dashed look. */
    val inference: Color,
    val inferenceContainer: Color,
    val inferenceSurface: Color,
    val inferenceBorder: Color,
    /** Contradiction / conflict. */
    val conflict: Color,
    val conflictContainer: Color,
    val conflictBorder: Color,
    /** Inverted dark hero surface (Ask answer card, Sources sync card). */
    val heroSurface: Color,
    val heroText: Color,
    val heroMuted: Color,
    val heroHighlight: Color,
    val toggleOff: Color,
    /** The perforated paper around every photo: tinted, so it stands out from white cards and the page. */
    val stampPaper: Color,
    /** The deep page the Home stamps are stuck on. */
    val album: Color,
    val albumMuted: Color,
    /** On-device AI output. */
    val ai: Color,
    val aiContainer: Color,
    val isDark: Boolean,
)

val LightLcColors = LcColors(
    background = Color(0xFFF7F7F5),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFF0F0EC),
    pill = Color(0xFFEBEBE6),
    divider = Color(0xFFF0F0EC),
    text = Color(0xFF16181D),
    textSecondary = Color(0xFF3B3F48),
    textMuted = Color(0xFF5E636E),
    textSubtle = Color(0xFF9A9EA8),
    outline = Color(0xFFE4E4DF),
    accent = Color(0xFF2B4FD8),
    accentContainer = Color(0xFFE8ECFB),
    evidence = Color(0xFF0A7564),
    evidenceContainer = Color(0xFFE1F2EE),
    evidenceText = Color(0xFF0B4F44),
    inference = Color(0xFF9A5A00),
    inferenceContainer = Color(0xFFFBF0DC),
    inferenceSurface = Color(0xFFFDF7EC),
    inferenceBorder = Color(0xFFC98A2E),
    conflict = Color(0xFFC0341D),
    conflictContainer = Color(0xFFFBE6E1),
    conflictBorder = Color(0xFFE7A597),
    heroSurface = Color(0xFF16181D),
    heroText = Color(0xFFFFFFFF),
    heroMuted = Color(0xFFC9CBD1),
    heroHighlight = Color(0xFF7FD8C6),
    toggleOff = Color(0xFFD9DAD5),
    stampPaper = Color(0xFFEBD9A9),
    album = Color(0xFF0B4F44),
    albumMuted = Color(0xFFB9DDD4),
    ai = Color(0xFF6346D0),
    aiContainer = Color(0xFFECE7FB),
    isDark = false,
)

val DarkLcColors = LcColors(
    background = Color(0xFF0F1013),
    surface = Color(0xFF17191E),
    surfaceMuted = Color(0xFF22252C),
    pill = Color(0xFF22252C),
    divider = Color(0xFF1C1E24),
    text = Color(0xFFECEDEF),
    textSecondary = Color(0xFFC9CBD1),
    textMuted = Color(0xFFA0A5B0),
    textSubtle = Color(0xFF7C818C),
    outline = Color(0xFF2A2D35),
    accent = Color(0xFF8AA2FF),
    accentContainer = Color(0xFF1E284B),
    evidence = Color(0xFF45C7B1),
    evidenceContainer = Color(0xFF123530),
    evidenceText = Color(0xFF7FD8C6),
    inference = Color(0xFFF2AE4A),
    inferenceContainer = Color(0xFF3A2A12),
    inferenceSurface = Color(0xFF251D10),
    inferenceBorder = Color(0xFFD4973B),
    conflict = Color(0xFFF47C64),
    conflictContainer = Color(0xFF3D1C16),
    conflictBorder = Color(0xFF7A3A2E),
    heroSurface = Color(0xFF17191E),
    heroText = Color(0xFFECEDEF),
    heroMuted = Color(0xFFA0A5B0),
    heroHighlight = Color(0xFF45C7B1),
    toggleOff = Color(0xFF323640),
    stampPaper = Color(0xFFE6D6AC),
    album = Color(0xFF103B34),
    albumMuted = Color(0xFFA6CFC5),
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

/** Manrope, bundled as one variable font (res/font/manrope.ttf, SIL OFL). No downloadable fonts: no network. */
@OptIn(ExperimentalTextApi::class)
private fun manrope(weight: Int) = Font(
    R.font.manrope, FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Manrope = FontFamily(manrope(400), manrope(500), manrope(600), manrope(700), manrope(800))

private val TabularNums = "tnum"

val DefaultLcType = LcType(
    display = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.6).sp),
    title = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 21.sp, letterSpacing = (-0.1).sp),
    body = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 21.sp),
    bodyMuted = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
    label = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp),
    mono = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 17.sp, fontFeatureSettings = TabularNums),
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
    val card: Dp = 18.dp,
    val chip: Dp = 8.dp,
    /** Big hero cards (latest day, answer headline). */
    val hero: Dp = 22.dp,
    val small: Dp = 6.dp,
    /** Width of the timeline rail line. */
    val railStroke: Dp = 2.dp,
    /** Width of the left time column on the timeline. */
    val timeColumn: Dp = 44.dp,
)

val LocalLcColors = staticCompositionLocalOf { LightLcColors }
val LocalLcType = staticCompositionLocalOf { DefaultLcType }
val LocalLcSpacing = staticCompositionLocalOf { LcSpacing() }
val LocalLcShapes = staticCompositionLocalOf { LcShapes() }
