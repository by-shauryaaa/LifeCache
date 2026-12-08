package com.lifecache.app.designsystem.components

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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lifecache.app.designsystem.LcTheme

/** A one-tap question: what the chip says, and what it asks. */
data class Example(val label: String, val question: String, val icon: ImageVector)

/**
 * The Ask box, always at the bottom of the screen (`Main.dc.html`). Sits above the navigation bar
 * and rises with the keyboard. Use it as a Scaffold's bottomBar.
 */
@Composable
fun AskDock(
    onAsk: (String) -> Unit,
    examples: List<Example> = emptyList(),
    placeholder: String = "Ask about your days…",
) {
    val c = LcTheme.colors
    val focus = LocalFocusManager.current
    var question by rememberSaveable { mutableStateOf("") }
    fun send(q: String) {
        if (q.isBlank()) return
        focus.clearFocus()
        question = ""
        onAsk(q)
    }
    Surface(
        color = c.surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        border = BorderStroke(1.dp, c.outline),
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(top = 12.dp, bottom = 10.dp),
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
                modifier = Modifier.padding(horizontal = 16.dp),
                placeholder = placeholder,
                showSearchIcon = false,
                container = c.background,
            )
        }
    }
}
