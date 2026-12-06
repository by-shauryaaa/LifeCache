package com.lifecache.app.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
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
 * D4.7 mini experience graph (GUIDE §12.3 #4, Compose Canvas). The event sits in the middle,
 * its evidence around it in time order (solid), inferences inside (dashed, linked to the
 * signals they came from) and conflicts in red. Tap a node to open it.
 */
@Composable
fun MiniGraph(
    nodes: List<GraphNode>,
    links: List<GraphLink>,
    onTap: (GraphNode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LcTheme.colors
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 10.sp, color = c.textMuted)
    val titleStyle = TextStyle(fontSize = 11.sp, color = c.text)

    fun layout(w: Float, h: Float): Map<String, Offset> {
        val center = Offset(w / 2, h / 2)
        val out = mutableMapOf<String, Offset>()
        nodes.filter { it.kind == NodeKind.EVENT }.forEach { out[it.id] = center }
        val evidence = nodes.filter { it.kind == NodeKind.EVIDENCE }
        evidence.forEachIndexed { i, n ->
            val a = -PI / 2 + 2 * PI * i / evidence.size.coerceAtLeast(1)
            // A narrower ring leaves room for the labels outside it.
            out[n.id] = Offset(center.x + (w * 0.24f) * cos(a).toFloat(), center.y + (h * 0.38f) * sin(a).toFloat())
        }
        // Inferences and conflicts sit between the centre and the evidence they point at.
        nodes.filter { it.kind == NodeKind.INFERENCE || it.kind == NodeKind.CONFLICT }.forEachIndexed { i, n ->
            val targets = links.filter { it.from == n.id }.mapNotNull { out[it.to] }.filter { it != center }
            val p = if (targets.isEmpty()) {
                val a = -PI / 2 + 2 * PI * i / 6
                Offset(center.x + w * 0.2f * cos(a).toFloat(), center.y + h * 0.2f * sin(a).toFloat())
            } else {
                val mx = targets.map { it.x }.average().toFloat()
                val my = targets.map { it.y }.average().toFloat()
                val f = if (n.kind == NodeKind.CONFLICT) 0.72f else 0.5f
                Offset(center.x + (mx - center.x) * f, center.y + (my - center.y) * f)
            }
            // Nudge apart nodes that land on top of each other.
            var q = p
            while (out.values.any { hypot(it.x - q.x, it.y - q.y) < 26f }) q = Offset(q.x + 18f, q.y + 14f)
            out[n.id] = q
        }
        return out
    }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(300.dp)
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
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 7f))
        links.forEach { l ->
            val a = pos[l.from] ?: return@forEach
            val b = pos[l.to] ?: return@forEach
            when (l.kind) {
                NodeKind.EVIDENCE -> drawLine(c.outline, a, b, 1.5.dp.toPx())
                NodeKind.INFERENCE -> drawLine(c.inference.copy(alpha = 0.8f), a, b, 1.5.dp.toPx(), pathEffect = dash)
                NodeKind.CONFLICT -> drawLine(c.conflict.copy(alpha = 0.8f), a, b, 1.5.dp.toPx())
                NodeKind.EVENT -> drawLine(c.outline, a, b, 1.dp.toPx())
            }
        }
        nodes.forEach { n ->
            val p = pos[n.id] ?: return@forEach
            when (n.kind) {
                NodeKind.EVENT -> drawCircle(c.accent, 14.dp.toPx(), p)
                NodeKind.EVIDENCE -> drawCircle(c.evidence, 7.dp.toPx(), p)
                NodeKind.INFERENCE -> {
                    drawCircle(c.inferenceContainer, 8.dp.toPx(), p)
                    drawCircle(c.inference, 8.dp.toPx(), p, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))))
                }
                NodeKind.CONFLICT -> drawCircle(c.conflict, 7.dp.toPx(), p)
            }
            val style = if (n.kind == NodeKind.EVENT) titleStyle else labelStyle
            val maxW = (if (n.kind == NodeKind.EVENT) 160.dp else 110.dp).toPx().toInt()
            val text = measurer.measure(n.label, style, overflow = TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = maxW))
            val gap = 10.dp.toPx()
            val (left, top) = when (n.kind) {
                // The event's name under it; evidence labels outside the ring, away from the centre.
                NodeKind.EVENT -> (p.x - text.size.width / 2) to (p.y + 18.dp.toPx())
                NodeKind.EVIDENCE -> (if (p.x < size.width / 2) p.x - gap - text.size.width else p.x + gap) to (p.y - text.size.height / 2)
                else -> (p.x - text.size.width / 2) to (p.y + 10.dp.toPx())
            }
            drawText(
                text,
                topLeft = Offset(left.coerceIn(0f, size.width - text.size.width), top.coerceIn(0f, size.height - text.size.height)),
            )
        }
    }
}
