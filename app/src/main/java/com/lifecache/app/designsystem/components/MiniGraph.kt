package com.lifecache.app.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifecache.app.designsystem.LcTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class NodeKind { EVENT, EVIDENCE, INFERENCE, CONFLICT }

data class GraphNode(val id: String, val label: String, val kind: NodeKind)

/** A typed link: evidence → event, inference → evidence, conflict → evidence. */
data class GraphLink(val from: String, val to: String, val kind: NodeKind)

/**
 * D4.7 mini experience graph (`Event.dc.html`): white card (`260.dp`, `20.dp` radius), orbit ring,
 * dark center event node with icon, teal evidence dots, dashed amber inference dots, red conflict square.
 */
@Composable
fun MiniGraph(
    nodes: List<GraphNode>,
    links: List<GraphLink>,
    centerIcon: ImageVector = LcIcons.Event,
    onTap: (GraphNode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LcTheme.colors
    val measurer = rememberTextMeasurer()
    val labelStyle = LcTheme.type.label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
    val conflictStyle = LcTheme.type.label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = c.conflict)

    fun layout(w: Float, h: Float): Map<String, Offset> {
        val center = Offset(w / 2f, h / 2f)
        val out = mutableMapOf<String, Offset>()
        nodes.filter { it.kind == NodeKind.EVENT }.forEach { out[it.id] = center }
        val ring = nodes.filter { it.kind == NodeKind.EVIDENCE || it.kind == NodeKind.CONFLICT }
        val rx = (w * 0.25f).coerceAtMost(h * 0.34f)
        val ry = (h * 0.33f).coerceAtMost(rx)
        ring.forEachIndexed { i, n ->
            val a = -PI / 2 + 2 * PI * i / ring.size.coerceAtLeast(1)
            out[n.id] = Offset(center.x + rx * cos(a).toFloat(), center.y + ry * sin(a).toFloat())
        }
        nodes.filter { it.kind == NodeKind.INFERENCE }.forEachIndexed { i, n ->
            val targets = links.filter { it.from == n.id }.mapNotNull { out[it.to] }.filter { it != center }
            val p = if (targets.isEmpty()) {
                val a = -PI / 2 + 2 * PI * i / 6
                Offset(center.x + rx * 0.55f * cos(a).toFloat(), center.y + ry * 0.55f * sin(a).toFloat())
            } else {
                val mx = targets.map { it.x }.average().toFloat()
                val my = targets.map { it.y }.average().toFloat()
                Offset(center.x + (mx - center.x) * 0.54f, center.y + (my - center.y) * 0.54f)
            }
            var q = p
            while (out.values.any { hypot(it.x - q.x, it.y - q.y) < 28f }) q = Offset(q.x + 18f, q.y + 14f)
            out[n.id] = q
        }
        return out
    }

    Surface(
        modifier = modifier.fillMaxWidth().height(260.dp),
        shape = RoundedCornerShape(20.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.outline),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .pointerInput(nodes, links) {
                        detectTapGestures { tap ->
                            val pos = layout(size.width.toFloat(), size.height.toFloat())
                            nodes.minByOrNull { n -> pos[n.id]?.let { hypot(it.x - tap.x, it.y - tap.y) } ?: Float.MAX_VALUE }
                                ?.takeIf { n -> pos[n.id]?.let { hypot(it.x - tap.x, it.y - tap.y) < 36.dp.toPx() } == true }
                                ?.let(onTap)
                        }
                    },
            ) {
                val pos = layout(size.width, size.height)
                val center = Offset(size.width / 2f, size.height / 2f)
                val ringR = (size.width * 0.25f).coerceAtMost(size.height * 0.33f)
                drawCircle(c.divider, ringR, center, style = Stroke(1.dp.toPx()))

                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 7f))
                val dotDash = PathEffect.dashPathEffect(floatArrayOf(4f, 6f))
                links.forEachIndexed { idx, l ->
                    val a = pos[l.from] ?: return@forEachIndexed
                    val b = pos[l.to] ?: return@forEachIndexed
                    when (l.kind) {
                        NodeKind.EVIDENCE -> drawLine(c.evidence, a, b, 1.5.dp.toPx())
                        NodeKind.INFERENCE -> drawLine(c.inference, a, b, 1.5.dp.toPx(), pathEffect = dash)
                        NodeKind.CONFLICT -> drawLine(c.conflict, a, b, 1.5.dp.toPx(), pathEffect = if (idx % 2 == 1) dotDash else null)
                        NodeKind.EVENT -> drawLine(c.outline, a, b, 1.dp.toPx())
                    }
                }
                nodes.forEach { n ->
                    val p = pos[n.id] ?: return@forEach
                    when (n.kind) {
                        NodeKind.EVENT -> drawCircle(c.text, 22.dp.toPx(), p)
                        NodeKind.EVIDENCE -> drawCircle(c.evidence, 9.dp.toPx(), p)
                        NodeKind.INFERENCE -> {
                            drawCircle(c.inferenceSurface, 9.dp.toPx(), p)
                            drawCircle(c.inference, 9.dp.toPx(), p, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))))
                        }
                        NodeKind.CONFLICT -> {
                            val box = 18.dp.toPx()
                            drawRoundRect(
                                c.conflict,
                                topLeft = Offset(p.x - box / 2, p.y - box / 2),
                                size = Size(box, box),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                            )
                        }
                    }
                    if (n.kind != NodeKind.EVENT) {
                        val style = if (n.kind == NodeKind.CONFLICT) conflictStyle else labelStyle
                        val maxW = 96.dp.toPx().toInt()
                        val text = measurer.measure(n.label, style, overflow = TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = maxW))
                        val gap = 13.dp.toPx()
                        val (left, top) = when {
                            p.y < size.height * 0.28f -> (p.x + gap) to (p.y - text.size.height / 2f)
                            p.x < size.width / 2f -> (p.x - gap - text.size.width) to (p.y - text.size.height / 2f)
                            else -> (p.x + gap) to (p.y - text.size.height / 2f)
                        }
                        drawText(
                            text,
                            topLeft = Offset(left.coerceIn(8.dp.toPx(), size.width - text.size.width - 8.dp.toPx()), top.coerceIn(6.dp.toPx(), size.height - text.size.height - 6.dp.toPx())),
                        )
                    }
                }
            }
            Icon(centerIcon, contentDescription = null, tint = c.background, modifier = Modifier.size(22.dp))
        }
    }
}
