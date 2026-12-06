package com.lifecache.app.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.lifecache.app.designsystem.LcTheme

/**
 * One row of the timeline: time on the left, a vertical rail with a node, content on the right.
 *
 * Visual grammar (GUIDE §12.2): evidence uses a SOLID rail and filled node;
 * inference passes `dashed = true` for a dashed rail and hollow node.
 */
@Composable
fun TimelineRow(
    time: String,
    modifier: Modifier = Modifier,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    dashed: Boolean = false,
    railColor: Color = LcTheme.colors.evidence,
    content: @Composable () -> Unit,
) {
    val spacing = LcTheme.spacing
    val stroke = LcTheme.shapes.railStroke
    val lineColor = LcTheme.colors.outline
    Row(modifier.height(IntrinsicSize.Min)) {
        Text(
            text = time,
            style = LcTheme.type.mono,
            color = LcTheme.colors.textMuted,
            modifier = Modifier.width(LcTheme.shapes.timeColumn).padding(top = 14.dp),
        )
        Canvas(Modifier.width(16.dp).fillMaxHeight()) {
            val x = size.width / 2
            val nodeY = 20.dp.toPx()
            val r = 5.dp.toPx()
            val effect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) else null
            if (!isFirst) drawLine(lineColor, Offset(x, 0f), Offset(x, nodeY), stroke.toPx(), pathEffect = effect)
            if (!isLast) drawLine(lineColor, Offset(x, nodeY), Offset(x, size.height), stroke.toPx(), pathEffect = effect)
            if (dashed) {
                drawCircle(railColor, radius = r - 1.dp.toPx(), center = Offset(x, nodeY), style = Stroke(2.dp.toPx()))
            } else {
                drawCircle(railColor, radius = r, center = Offset(x, nodeY))
            }
        }
        Box(Modifier.padding(start = 10.dp, bottom = spacing.md)) { content() }
    }
}
