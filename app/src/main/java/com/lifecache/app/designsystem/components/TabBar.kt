package com.lifecache.app.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

/** The app's three main screens. Ask is a button beside them, not a tab. */
enum class LcTab(val label: String) { TODAY("Today"), DAYS("Days"), SOURCES("Sources") }

private fun LcTab.icon(): ImageVector = when (this) {
    LcTab.TODAY -> LcIcons.Today
    LcTab.DAYS -> LcIcons.CalendarMonth
    LcTab.SOURCES -> LcIcons.Storage
}

/** How much room a screen leaves at its end, so nothing hides behind the floating [LcTabBar]. */
@Composable
fun tabBarSpace(): Dp = 108.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/** The floating tab bar (`Home2.dc.html`): a white pill of tabs, and the Ask button. [alert] puts a dot on a tab. */
@Composable
fun LcTabBar(selected: LcTab, onSelect: (LcTab) -> Unit, onAsk: () -> Unit, modifier: Modifier = Modifier, alert: LcTab? = null) {
    val c = LcTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(0f to c.background.copy(alpha = 0f), 0.6f to c.background.copy(alpha = 0.92f)))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = c.surface,
            border = if (c.isDark) BorderStroke(1.dp, c.outline) else null,
            shadowElevation = 8.dp,
            modifier = Modifier.weight(1f).height(66.dp),
        ) {
            Row(Modifier.padding(horizontal = 8.dp)) {
                LcTab.entries.forEach { tab ->
                    val on = tab == selected
                    val tint = if (on) c.evidenceText else c.textMuted
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clip(CircleShape).selectable(selected = on, role = Role.Tab) { onSelect(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                    ) {
                        Box {
                            Icon(tab.icon(), contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
                            if (tab == alert) Box(Modifier.align(Alignment.TopEnd).size(8.dp).background(c.inferenceBorder, CircleShape))
                        }
                        Text(
                            tab.label,
                            style = LcTheme.type.label.copy(fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Bold, letterSpacing = 0.sp),
                            color = tint,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        val onAccent = if (c.isDark) c.background else Color.White
        Surface(onClick = onAsk, shape = CircleShape, color = c.accent, shadowElevation = 8.dp, modifier = Modifier.height(66.dp)) {
            Row(
                Modifier.padding(start = 20.dp, end = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(LcIcons.Forum, contentDescription = null, tint = onAccent, modifier = Modifier.size(22.dp))
                Text("Ask", style = LcTheme.type.title.copy(fontWeight = FontWeight.ExtraBold), color = onAccent)
            }
        }
    }
}
