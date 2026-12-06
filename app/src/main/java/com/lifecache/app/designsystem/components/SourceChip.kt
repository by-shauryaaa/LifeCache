package com.lifecache.app.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lifecache.app.data.db.Source
import com.lifecache.app.designsystem.LcTheme

/** Human name for each source, used everywhere in the UI. */
fun Source.label(): String = when (this) {
    Source.PHOTO -> "Photo"
    Source.SCREENSHOT -> "Screenshot"
    Source.AUDIO -> "Voice note"
    Source.CALENDAR -> "Calendar"
    Source.APP_USAGE -> "App"
    Source.LOCATION -> "Location"
    Source.MESSAGE -> "Message"
}

/** Small label showing which source an item came from. */
@Composable
fun SourceChip(source: Source, modifier: Modifier = Modifier) {
    val c = LcTheme.colors
    Row(
        modifier = modifier
            .background(c.surfaceMuted, RoundedCornerShape(999.dp))
            .padding(horizontal = LcTheme.spacing.sm, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Icon(sourceIcon(source), null, tint = c.evidence, modifier = Modifier.size(14.dp))
        Text(source.label(), style = LcTheme.type.label, color = c.textMuted)
    }
}
