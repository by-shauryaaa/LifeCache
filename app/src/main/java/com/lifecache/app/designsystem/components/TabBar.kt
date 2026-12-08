package com.lifecache.app.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifecache.app.designsystem.LcTheme

/** The app's three main tabs. */
enum class LcTab(val label: String) { HOME("Home"), DAYS("Days"), ASK("Ask") }

private fun LcTab.icon(): ImageVector = when (this) {
    LcTab.HOME -> LcIcons.Home
    LcTab.DAYS -> LcIcons.CalendarMonth
    LcTab.ASK -> LcIcons.Forum
}

/** How much room a screen leaves at its end, so nothing hides behind the floating [LcTabBar]. */
@Composable
fun tabBarSpace(): Dp = 104.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

private const val ANIM_MS = 220

/**
 * Floating pill navigation bar: unselected tabs sit as circular icon buttons; the active tab
 * expands into a pill with an app-tinted icon badge and its label.
 */
@Composable
fun LcTabBar(
    selected: LcTab,
    onSelect: (LcTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LcTheme.colors
    Box(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(0f to c.background.copy(alpha = 0f), 0.58f to c.background.copy(alpha = 0.92f)))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = c.surface,
            border = BorderStroke(1.dp, c.outline),
            shadowElevation = 10.dp,
        ) {
            Row(
                Modifier.padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LcTab.entries.forEach { tab ->
                    TabPillItem(
                        tab = tab,
                        selected = tab == selected,
                        onClick = { onSelect(tab) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TabPillItem(
    tab: LcTab,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val c = LcTheme.colors
    val onBadge = if (c.isDark) c.background else Color.White
    val animSpecDp = tween<Dp>(durationMillis = ANIM_MS, easing = FastOutSlowInEasing)
    val animSpecColor = tween<Color>(durationMillis = ANIM_MS, easing = FastOutSlowInEasing)

    val startPad by animateDpAsState(if (selected) 4.dp else 0.dp, animSpecDp, label = "tabStartPad")
    val endPad by animateDpAsState(if (selected) 18.dp else 0.dp, animSpecDp, label = "tabEndPad")
    val badgeSize by animateDpAsState(if (selected) 42.dp else 50.dp, animSpecDp, label = "tabBadgeSize")
    val badgeColor by animateColorAsState(if (selected) c.evidence else Color.Transparent, animSpecColor, label = "tabBadgeColor")
    val iconTint by animateColorAsState(if (selected) onBadge else c.textMuted, animSpecColor, label = "tabIconTint")
    val iconSize by animateDpAsState(if (selected) 20.dp else 22.dp, animSpecDp, label = "tabIconSize")

    Row(
        Modifier
            .height(50.dp)
            .defaultMinSize(minWidth = 50.dp)
            .clip(CircleShape)
            .background(c.surfaceMuted)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(start = startPad, end = endPad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(badgeSize).background(badgeColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = tab.icon(),
                contentDescription = if (selected) null else tab.label,
                tint = iconTint,
                modifier = Modifier.size(iconSize),
            )
        }
        AnimatedVisibility(
            visible = selected,
            enter = fadeIn(tween(180)) + expandHorizontally(tween(ANIM_MS, easing = FastOutSlowInEasing), expandFrom = Alignment.Start),
            exit = fadeOut(tween(120)) + shrinkHorizontally(tween(180, easing = FastOutSlowInEasing), shrinkTowards = Alignment.Start),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(10.dp))
                Text(
                    text = tab.label,
                    style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    color = c.text,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
