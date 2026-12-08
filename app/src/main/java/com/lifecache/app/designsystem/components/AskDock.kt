package com.lifecache.app.designsystem.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lifecache.app.designsystem.LcTheme

/** A one-tap question: what the chip says, and what it asks. */
data class Example(val label: String, val question: String, val icon: ImageVector)

/**
 * The Ask box, always at the bottom of the screen (`Main.dc.html`). Floats cleanly above the
 * [LcTabBar] when [aboveTabBar] is true, and drops seamlessly onto the keyboard when typing.
 */
@Composable
fun AskDock(
    onAsk: (String) -> Unit,
    examples: List<Example> = emptyList(),
    placeholder: String = "Ask about your days…",
    aboveTabBar: Boolean = false,
) {
    val c = LcTheme.colors
    val focus = LocalFocusManager.current
    var question by rememberSaveable { mutableStateOf("") }
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val floatOverBar = aboveTabBar && !typing
    val bottomGap by animateDpAsState(if (floatOverBar) 84.dp else 0.dp, tween(180), label = "askDockBottom")
    val sidePad by animateDpAsState(if (floatOverBar) 12.dp else 0.dp, tween(180), label = "askDockSide")
    val bottomCorner by animateDpAsState(if (floatOverBar) 24.dp else 0.dp, tween(180), label = "askDockCorner")

    fun send(q: String) {
        if (q.isBlank()) return
        focus.clearFocus()
        question = ""
        onAsk(q)
    }
    Surface(
        color = c.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = bottomCorner, bottomEnd = bottomCorner),
        border = BorderStroke(1.dp, c.outline),
        shadowElevation = 10.dp,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(start = sidePad, end = sidePad, bottom = bottomGap),
    ) {
        Column(
            Modifier.padding(top = 10.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (examples.isNotEmpty() && question.isBlank()) {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(examples, key = { it.label }) { e ->
                        Row(
                            Modifier.height(40.dp).clip(CircleShape).background(c.surfaceMuted).clickable { send(e.question) }.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(e.icon, null, tint = c.accent, modifier = Modifier.size(16.dp))
                            Text(e.label, style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.SemiBold), color = c.text, maxLines = 1)
                        }
                    }
                }
            }
            AskBar(
                value = question,
                onValueChange = { question = it },
                onAsk = { send(question.trim()) },
                modifier = Modifier.padding(horizontal = if (floatOverBar) 10.dp else 16.dp),
                placeholder = placeholder,
                showSearchIcon = false,
                container = c.background,
            )
        }
    }
}
