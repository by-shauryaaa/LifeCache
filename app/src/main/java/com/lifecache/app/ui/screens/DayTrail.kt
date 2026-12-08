package com.lifecache.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifecache.app.data.db.EventEntity
import com.lifecache.app.data.repo.DayView
import com.lifecache.app.data.repo.OpenConflict
import com.lifecache.app.designsystem.LcTheme
import com.lifecache.app.designsystem.components.Stamp
import com.lifecache.app.designsystem.components.Thumbnail
import com.lifecache.app.designsystem.components.mediaOf
import com.lifecache.app.engine.Clusterer
import com.lifecache.app.ui.Fmt

/** The map the trail is drawn on. */
internal class TrailMap(val paper: Color, val land: Color, val river: Color, val words: Color)

@Composable
internal fun trailMap(): TrailMap =
    if (LcTheme.colors.isDark) TrailMap(Color(0xFF14150F), Color(0xFF1D2417), Color(0xFF15262E), Color(0xFFB4AE9B))
    else TrailMap(Color(0xFFF4F0E3), Color(0xFFE4ECD3), Color(0xFFCDE2EA), Color(0xFF544E3C))

private sealed interface Stop {
    val time: Long
    data class Place(val m: Moment) : Stop { override val time = m.time }
    data class Fork(val m: Moment, val x: OpenConflict) : Stop { override val time = m.time }
    data class Phone(val e: EventEntity) : Stop { override val time = e.start }
}

/** Short phone use would only be clutter between the day's stops. */
private const val PHONE_STOP_MIN_MS = 10 * 60_000L

private fun stopsOf(d: DayView, labels: Map<String, String>, conflicts: List<OpenConflict>): List<Stop> {
    val forks = conflicts.associateBy { it.event.id }
    val stops = momentsOf(d, labels, conflicts).map { m -> forks[m.id]?.let { Stop.Fork(m, it) } ?: Stop.Place(m) }
    val phone = d.events.filter { Clusterer.isPhoneUse(it.id) && it.end - it.start >= PHONE_STOP_MIN_MS }.map { Stop.Phone(it) }
    return (stops + phone).sortedBy { it.time }
}

/** How the path looks on the way to a stop: solid when recorded, dotted when worked out. */
private class Track(val color: Color, val dotted: Boolean)

/**
 * A day as a walk (`DayTrail.dc.html`), morning at the top. Recorded stops are joined by a solid path,
 * guesses by a dotted one, and a conflict splits the path until the user picks a side.
 */
@Composable
internal fun DayTrail(
    d: DayView,
    labels: Map<String, String>,
    conflicts: List<OpenConflict>,
    onOpenEvent: (String) -> Unit,
    onOpenItem: (String) -> Unit,
) {
    val c = LcTheme.colors
    val map = trailMap()
    val stops = remember(d, labels, conflicts) { stopsOf(d, labels, conflicts) }
    val walked = Track(c.evidence, dotted = false)
    val guessed = Track(c.inferenceBorder, dotted = true)
    fun into(s: Stop) = if (s is Stop.Place && s.m.kind == Tone.INFERRED) guessed else walked
    // Pictures take turns on the right and the left.
    val left = remember(stops) {
        var n = 0
        stops.map { it is Stop.Place && n++ % 2 == 1 }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).drawBehind { terrain(map) }.padding(bottom = 28.dp),
    ) {
        stops.forEachIndexed { i, s ->
            val arrive = into(s)
            val leave = stops.getOrNull(i + 1)?.let { into(it) }
            when (s) {
                is Stop.Place -> {
                    val open = { if (s.m.loose) onOpenItem(s.m.id) else onOpenEvent(s.m.id) }
                    if (leave == null && i > 0 && s.m.kind == Tone.RECORDED) LastStop(s.m, arrive, map, open)
                    else PlaceStop(s.m, left[i], arrive, leave, map, open)
                }
                is Stop.Fork -> ForkStop(s.m, s.x, labels, arrive, leave, map) { onOpenEvent(s.m.id) }
                is Stop.Phone -> PhoneStop(s.e, arrive, leave, map) { onOpenEvent(s.e.id) }
            }
        }
    }
}

@Composable
private fun PlaceStop(m: Moment, pictureLeft: Boolean, arrive: Track, leave: Track?, map: TrailMap, onOpen: () -> Unit) {
    val c = LcTheme.colors
    val at = if (pictureLeft) 0.41f else 0.6f
    val ring = if (m.kind == Tone.INFERRED) c.inferenceBorder else c.evidence
    val fill = c.surface
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 152.dp)
            .drawBehind {
                val node = Offset(size.width * at, size.height / 2)
                path(Offset(size.width / 2, 0f), node, arrive, map)
                if (leave != null) path(node, Offset(size.width / 2, size.height), leave, map)
                node(node, fill, ring)
            }
            .clickable(onClick = onOpen)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(at).padding(start = 18.dp, end = 24.dp), contentAlignment = if (pictureLeft) Alignment.Center else Alignment.CenterStart) {
            if (pictureLeft) StopPicture(m, -6f) else StopWords(m, map)
        }
        Box(Modifier.weight(1f - at).padding(start = 26.dp, end = 18.dp), contentAlignment = if (pictureLeft) Alignment.CenterStart else Alignment.Center) {
            if (pictureLeft) StopWords(m, map) else StopPicture(m, 6f)
        }
    }
}

@Composable
private fun StopWords(m: Moment, map: TrailMap) {
    val c = LcTheme.colors
    val tone = when (m.tone) { Tone.CONFLICT -> c.conflict; Tone.INFERRED -> c.inference; Tone.RECORDED -> map.words }
    Column {
        Text(Fmt.time(m.time), style = LcTheme.type.mono.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold), color = tone)
        Text(
            m.title,
            style = LcTheme.type.title.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
            color = c.text, maxLines = 3, overflow = TextOverflow.Ellipsis,
        )
        Text(m.detail, style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.SemiBold), color = tone, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

/** The stop's best pictures on stamps, or its icon printed on one. */
@Composable
private fun StopPicture(m: Moment, rotation: Float) {
    val media = m.pictures.mapNotNull(::mediaOf)
    if (media.isNotEmpty()) {
        Box(contentAlignment = Alignment.Center) {
            media.getOrNull(1)?.let { Thumbnail(it, size = 84.dp, height = 100.dp, edge = 6.dp, rotation = -rotation * 1.6f) }
            Thumbnail(media.first(), size = 92.dp, height = 110.dp, edge = 6.dp, hole = 2.4.dp, rotation = rotation)
        }
    } else {
        // Printed paper keeps its colours in the dark.
        val guess = m.kind == Tone.INFERRED
        Stamp(Modifier.size(88.dp, 104.dp), edge = 6.dp, rotation = rotation) {
            Box(Modifier.fillMaxSize().background(if (guess) Color(0xFFF2C777) else Color(0xFFBFE0D4)), contentAlignment = Alignment.Center) {
                Icon(m.icon, contentDescription = null, tint = if (guess) Color(0xFF8A5000) else Color(0xFF0B4F44), modifier = Modifier.size(40.dp))
            }
        }
    }
}

@Composable
private fun PhoneStop(e: EventEntity, arrive: Track, leave: Track?, map: TrailMap, onOpen: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .drawBehind {
                val node = Offset(size.width / 2, size.height / 2)
                path(Offset(size.width / 2, 0f), node, arrive, map)
                if (leave != null) path(node, Offset(size.width / 2, size.height), leave, map)
                drawCircle(map.paper, 6.dp.toPx(), node)
                drawCircle(Color(0xFF8B8674), 6.dp.toPx(), node, style = Stroke(4.dp.toPx()))
            }
            .clickable(onClick = onOpen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.weight(1f))
        Text(
            "${Fmt.time(e.start)} Phone use, ${duration(e.end - e.start)}",
            style = LcTheme.type.bodyMuted.copy(fontWeight = FontWeight.Bold),
            color = map.words,
            modifier = Modifier.weight(1f).padding(start = 22.dp, end = 14.dp),
        )
    }
}

/** A conflict: the path splits in two, and tapping a side settles it. */
@Composable
private fun ForkStop(m: Moment, x: OpenConflict, labels: Map<String, String>, arrive: Track, leave: Track?, map: TrailMap, onOpen: () -> Unit) {
    val c = LcTheme.colors
    val settle = rememberSettle()
    val red = Track(c.conflict, dotted = true)
    val fill = c.surface
    val ring = c.evidence
    Column(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(34.dp)) { path(Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), arrive, map) }
        Row(
            Modifier.padding(horizontal = 20.dp).fillMaxWidth().heightIn(min = 108.dp)
                .clip(RoundedCornerShape(24.dp)).background(c.surface).border(2.dp, c.conflict, RoundedCornerShape(24.dp))
                .clickable(onClick = onOpen).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val picture = m.pictures.firstOrNull()?.let(::mediaOf)
            if (picture != null) Thumbnail(picture, size = 68.dp, height = 82.dp, edge = 5.dp, rotation = -6f)
            else Box(Modifier.size(48.dp).background(c.conflictContainer, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                Icon(m.icon, contentDescription = null, tint = c.conflict, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("${Fmt.time(m.time)}, sources disagree", style = LcTheme.type.mono.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold), color = c.conflict)
                Text(
                    questionOf(x),
                    style = LcTheme.type.title.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
                    color = c.text,
                )
            }
        }
        Canvas(Modifier.fillMaxWidth().height(50.dp)) { buttonCenters().forEach { path(Offset(size.width / 2, 8.dp.toPx()), Offset(it, size.height), red, map) } }
        Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            x.sides.forEach { o ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().heightIn(min = 50.dp).clip(RoundedCornerShape(25.dp)).background(c.surface)
                        .border(2.dp, c.conflict, RoundedCornerShape(25.dp))
                        .clickable { settle(x, o) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(sideLabel(x, o, labels), style = LcTheme.type.title.copy(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold), color = c.text, textAlign = TextAlign.Center) }
            }
        }
        Canvas(Modifier.fillMaxWidth().height(84.dp)) {
            val node = Offset(size.width / 2, 62.dp.toPx())
            buttonCenters().forEach { path(Offset(it, 4.dp.toPx()), node, red, map) }
            if (leave != null) path(node, Offset(size.width / 2, size.height), leave, map)
            node(node, fill, ring)
        }
    }
}

/** The middles of a fork's two buttons: 20 dp at the sides, 12 dp between. */
private fun DrawScope.buttonCenters(): List<Float> = ((size.width - 52.dp.toPx()) / 4 + 20.dp.toPx()).let { listOf(it, size.width - it) }

/** Where the day's trail ends. */
@Composable
private fun LastStop(m: Moment, arrive: Track, map: TrailMap, onOpen: () -> Unit) {
    val c = LcTheme.colors
    Canvas(Modifier.fillMaxWidth().height(40.dp)) { path(Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), arrive, map) }
    Box(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().heightIn(min = 140.dp).clip(RoundedCornerShape(26.dp)).background(c.album).clickable(onClick = onOpen),
    ) {
        PictureFan(m.pictures, 0.82f, 14.dp, emptyDate = null)
        Column(Modifier.align(Alignment.CenterStart).padding(start = 20.dp, end = if (m.pictures.isEmpty()) 20.dp else 146.dp, top = 16.dp, bottom = 16.dp)) {
            MintPill(Fmt.time(m.time))
            Text(
                m.title,
                style = LcTheme.type.display.copy(fontSize = if (m.title.length > 14) 19.sp else 24.sp, lineHeight = if (m.title.length > 14) 23.sp else 28.sp),
                color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 12.dp),
            )
            Text(
                if (m.end > m.time) "Until ${Fmt.time(m.end)}, ${duration(m.end - m.time)}" else m.detail,
                style = LcTheme.type.bodyMuted.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), color = c.albumMuted,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

private fun DrawScope.node(at: Offset, fill: Color, ring: Color) {
    drawCircle(fill, 10.dp.toPx(), at)
    drawCircle(ring, 10.dp.toPx(), at, style = Stroke(5.dp.toPx()))
}

/** A stretch of the path. It leaves and arrives straight up and down, so stretches join smoothly. */
private fun DrawScope.path(from: Offset, to: Offset, track: Track, map: TrailMap) {
    val middle = (from.y + to.y) / 2
    val line = Path().apply {
        moveTo(from.x, from.y)
        cubicTo(from.x, middle, to.x, middle, to.x, to.y)
    }
    drawPath(line, map.paper, style = Stroke(13.dp.toPx()))
    drawPath(
        line, track.color,
        style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, pathEffect = if (track.dotted) PathEffect.dashPathEffect(floatArrayOf(1f, 12.dp.toPx())) else null),
    )
}

private fun land(d: String): Path = PathParser().parsePathString(d).toPath()
private val LAND by lazy {
    listOf(
        land("M-20 60 C70 0 160 50 170 130 S60 260 -30 220 Z"),
        land("M240 520 C330 460 420 520 420 620 S330 730 260 680 S180 570 240 520 Z"),
        land("M-30 760 C40 710 130 760 120 840 S20 940 -30 900 Z"),
    )
}
private val RIVER by lazy { land("M410 390 C330 430 300 470 210 470 S40 430 -20 490") }
private const val MAP_HEIGHT = 1000f

/** Land and water behind the path, repeated down the page (drawn on a 390-wide map). */
private fun DrawScope.terrain(map: TrailMap) {
    drawRect(map.paper)
    val s = size.width / 390f
    var y = 0f
    while (y < size.height) {
        withTransform({ translate(0f, y); scale(s, s, Offset.Zero) }) {
            LAND.forEach { drawPath(it, map.land) }
            drawPath(RIVER, map.river, style = Stroke(30f))
        }
        y += MAP_HEIGHT * s
    }
}
