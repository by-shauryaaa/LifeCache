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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifecache.app.designsystem.LcTheme

enum class RailKind { RECORDED, INFERRED, PHONE }

/**
 * One row of the timeline: time on the left (`42.dp`), vertical `16.dp` rail with a dot,
 * content on the right (`10.dp` spacing between columns, matching `Timeline.dc.html` & `Ask.dc.html`).
 */
@Composable
fun TimelineRow(
    time: String,
    modifier: Modifier = Modifier,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    kind: RailKind = RailKind.RECORDED,
    dashed: Boolean = kind == RailKind.INFERRED,
    railColor: Color = when {
        kind == RailKind.PHONE -> LcTheme.colors.textSubtle
        dashed || kind == RailKind.INFERRED -> LcTheme.colors.inference
        else -> LcTheme.colors.evidence
    },
    nodeTop: Dp = if (kind == RailKind.PHONE) 12.dp else 21.dp,
    bottomPadding: Dp = 12.dp,
    content: @Composable () -> Unit,
) {
    val c = LcTheme.colors
    val stroke = LcTheme.shapes.railStroke
    val effectiveKind = if (dashed && kind == RailKind.RECORDED) RailKind.INFERRED else kind
    val lineColor = when (effectiveKind) {
        RailKind.RECORDED -> c.outline
        RailKind.INFERRED -> c.inferenceBorder.copy(alpha = 0.55f)
        RailKind.PHONE -> c.textSubtle.copy(alpha = 0.55f)
    }
    Row(modifier.height(IntrinsicSize.Min)) {
        Text(
            text = time,
            style = LcTheme.type.mono.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
            color = c.textMuted,
            modifier = Modifier.width(42.dp).padding(top = if (effectiveKind == RailKind.PHONE) 8.dp else 16.dp),
        )
        Canvas(Modifier.padding(start = 10.dp).width(16.dp).fillMaxHeight()) {
            val x = size.width / 2
            val nodeY = nodeTop.toPx()
            val r = if (effectiveKind == RailKind.PHONE) 4.dp.toPx() else 5.dp.toPx()
            val effect = when (effectiveKind) {
                RailKind.RECORDED -> null
                RailKind.INFERRED -> PathEffect.dashPathEffect(floatArrayOf(10f, 7f))
                RailKind.PHONE -> PathEffect.dashPathEffect(floatArrayOf(4f, 6f))
            }
            if (!isFirst) drawLine(lineColor, Offset(x, 0f), Offset(x, nodeY - r), stroke.toPx(), pathEffect = effect)
            if (!isLast) drawLine(lineColor, Offset(x, nodeY + r), Offset(x, size.height), stroke.toPx(), pathEffect = effect)
            if (effectiveKind == RailKind.RECORDED) {
                drawCircle(railColor, radius = r, center = Offset(x, nodeY))
            } else {
                drawCircle(railColor, radius = r - 1.dp.toPx(), center = Offset(x, nodeY), style = Stroke(2.dp.toPx()))
            }
        }
        Box(Modifier.weight(1f).padding(start = 10.dp, bottom = if (isLast) 0.dp else bottomPadding)) { content() }
    }
}
