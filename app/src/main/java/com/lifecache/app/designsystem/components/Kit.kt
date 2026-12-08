package com.lifecache.app.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifecache.app.designsystem.LcTheme

// The v2 design canvas's shared pieces: top bar, white/dashed/hero cards, list cards with divided rows, switches, buttons, facts.

/** Canvas top bar (`height = 52.dp`), 44x44 back button + title (+ optional subtitle). */
@Composable
fun LcTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    quietTitle: Boolean = false,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val c = LcTheme.colors
    Row(
        Modifier.fillMaxWidth().height(52.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (onBack != null) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(LcIcons.ArrowBack, contentDescription = "Back", tint = c.text, modifier = Modifier.size(20.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = if (quietTitle) LcTheme.type.body.copy(fontWeight = FontWeight.Bold)
                else LcTheme.type.title.copy(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
                color = if (quietTitle) c.textMuted else c.text,
                maxLines = 1,
            )
            if (subtitle != null) {
                Text(subtitle, style = LcTheme.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.textMuted, maxLines = 1)
            }
        }
        trailing()
    }
}

/** A white card with a hairline border (canvas: 18–22 dp corners). */
@Composable
fun LcCard(
    modifier: Modifier = Modifier,
    radius: Dp = 20.dp,
    color: Color = LcTheme.colors.surface,
    border: Color = LcTheme.colors.outline,
    elevation: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    if (onClick != null) Surface(onClick = onClick, shape = shape, color = color, border = BorderStroke(1.dp, border), shadowElevation = elevation, modifier = modifier.fillMaxWidth()) { Column(content = content) }
    else Surface(shape = shape, color = color, border = BorderStroke(1.dp, border), shadowElevation = elevation, modifier = modifier.fillMaxWidth()) { Column(content = content) }
}

/** Dark hero card (`Ask.dc.html`, `Sources.dc.html`, 22 dp corners, 18 dp padding). */
@Composable
fun HeroBannerCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LcTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = c.heroSurface,
        border = if (c.isDark) BorderStroke(1.dp, c.outline) else null,
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** Dashed warm amber inference card (`Timeline`, `Event`, `WhyInference`). */
@Composable
fun DashedCard(
    modifier: Modifier = Modifier,
    radius: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LcTheme.colors
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(radius))
            .background(c.inferenceSurface)
            .dashedBorder(c.inferenceBorder, radius)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content,
    )
}

/** Rows inside one card, divided by hairlines. */
@Composable
fun ListCard(modifier: Modifier = Modifier, radius: Dp = 20.dp, rows: List<@Composable () -> Unit>) {
    LcCard(modifier, radius = radius) {
        rows.forEachIndexed { i, row ->
            if (i > 0) HorizontalDivider(color = LcTheme.colors.divider)
            row()
        }
    }
}

/** Custom crisp pill switch matching `Sources.dc.html` (`40x24` or `48x28`). */
@Composable
fun LcSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    large: Boolean = false,
) {
    val c = LcTheme.colors
    val w = if (large) 48.dp else 40.dp
    val h = if (large) 28.dp else 24.dp
    val thumb = if (large) 22.dp else 18.dp
    val pad = 3.dp
    Box(
        modifier
            .size(width = w, height = h)
            .clip(RoundedCornerShape(h / 2))
            .background(if (checked) c.accent else c.toggleOff)
            .clickable { onCheckedChange(!checked) }
            .padding(pad),
    ) {
        Box(
            Modifier
                .size(thumb)
                .offset(x = if (checked) w - thumb - pad * 2 else 0.dp)
                .shadow(1.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

/** One list row: icon tile, title, small subtitle, something on the right. */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = LcTheme.colors.evidence,
    iconBackground: Color = LcTheme.colors.evidenceContainer,
    titleSuffix: String? = null,
    titleColor: Color = LcTheme.colors.text,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = { if (onClick != null) Chevron() },
) {
    val c = LcTheme.colors
    Row(
        modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) IconTile(icon, tint = iconTint, background = iconBackground)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = titleColor, maxLines = 2)
                if (titleSuffix != null) Text(" $titleSuffix", style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = c.textMuted)
            }
            if (subtitle != null) Text(subtitle, style = LcTheme.type.mono, color = c.textMuted, maxLines = 2)
        }
        trailing?.invoke(this)
    }
}

@Composable
fun Chevron() = Icon(LcIcons.KeyboardArrowRight, null, tint = LcTheme.colors.textSubtle, modifier = Modifier.size(20.dp))

/** "Taken · Thu 3 Dec, 10:14": a label column (`110.dp`) and a bold value. */
@Composable
fun FactRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.SemiBold), color = LcTheme.colors.textMuted, modifier = Modifier.width(110.dp))
        Text(value, style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.Bold), color = LcTheme.colors.text, modifier = Modifier.weight(1f))
    }
}

/** Full-width filled button (canvas: 52 dp, 16 dp corners, accent). */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    val c = LcTheme.colors
    Row(
        modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(16.dp))
            .background(if (enabled) c.accent else c.surfaceMuted).clickable(enabled = enabled, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Text(text, style = LcTheme.type.body.copy(fontWeight = FontWeight.ExtraBold), color = if (enabled) Color.White else c.textMuted)
        if (icon != null) Icon(icon, null, tint = Color.White, modifier = Modifier.padding(start = 8.dp).size(18.dp))
    }
}

/** Outlined button (canvas: 46–48 dp, 14 dp corners). */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, height: Dp = 46.dp, filledDark: Boolean = false) {
    val c = LcTheme.colors
    val bg = if (filledDark) c.heroSurface else c.surface
    val fg = if (filledDark) c.heroText else c.text
    Row(
        modifier.height(height).clip(RoundedCornerShape(14.dp)).background(bg)
            .clickable(onClick = onClick)
            .then(if (filledDark && !c.isDark) Modifier else Modifier.borderHairline(14.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.padding(end = 8.dp).size(18.dp))
        Text(text, style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = fg)
    }
}

@Composable
private fun Modifier.borderHairline(radius: Dp = 14.dp): Modifier = this.border(1.dp, LcTheme.colors.outline, RoundedCornerShape(radius))

/** A rounded "pill" status: "● On", "Real". */
@Composable
fun StatusPill(text: String, color: Color, background: Color, modifier: Modifier = Modifier, icon: ImageVector? = null, dot: Boolean = false) {
    Row(
        modifier.background(background, RoundedCornerShape(999.dp)).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (dot) Box(Modifier.size(6.dp).background(color, RoundedCornerShape(3.dp)))
        if (icon != null) Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
        Text(text, style = LcTheme.type.label, color = color)
    }
}
