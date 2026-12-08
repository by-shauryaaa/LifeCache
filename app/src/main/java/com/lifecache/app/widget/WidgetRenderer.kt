package com.lifecache.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.util.Size
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import com.lifecache.app.R
import com.lifecache.app.designsystem.components.DEMO_PICTURES
import com.lifecache.app.ui.screens.Sky
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Draws the Sky widget background (gradient sky, stars/cloud, sun/moon, hills, and perforated
 * tilted stamps) at the exact widget dp size, capped at 2 px/dp so RemoteViews bitmaps stay light.
 */
internal object WidgetRenderer {
    private const val CORNER_DP = 26f
    private const val STAMP_EDGE_DP = 5f
    private const val HOLE_RADIUS_DP = 2.2f
    private const val HOLE_STEP_DP = 8f
    private const val STAMP_PAPER = 0xFFEBD9A9.toInt()
    private const val LOCK_BG = 0xFFCFE3D6.toInt()
    private const val LOCK_INK = 0xFF0B4F44.toInt()
    private const val DATE_INK = 0xFF16181D.toInt()
    private val DATE_PAPERS = intArrayOf(
        0xFFDCE9E5.toInt(),
        0xFFE4E6F3.toInt(),
        0xFFF3E1DB.toInt(),
        0xFFE6EBD6.toInt(),
        0xFFE9DFEE.toInt(),
    )

    private val STARS = listOf(
        30f to 60f,
        112f to 22f,
        180f to 44f,
        210f to 14f,
        290f to 30f,
        330f to 12f,
    )

    fun loadStampPhotos(context: Context, uris: List<String>): List<Bitmap> {
        val density = context.resources.displayMetrics.density.coerceIn(1f, 2f)
        // Largest stamp in the layouts is 80x96 dp; decode at most 2 px/dp.
        val maxW = (80f * density).roundToInt()
        val maxH = (96f * density).roundToInt()
        return uris.take(2).mapNotNull { uri -> loadOnePhoto(context, uri, maxW, maxH) }
    }

    private fun loadOnePhoto(context: Context, uri: String, maxW: Int, maxH: Int): Bitmap? {
        if (uri.startsWith("content://")) {
            return runCatching {
                context.contentResolver.loadThumbnail(Uri.parse(uri), Size(maxW, maxH), null)
            }.getOrNull()
        }
        val key = uri.removePrefix("seed:").substringBefore('/')
        val resId = DEMO_PICTURES[key] ?: R.drawable.demo_campus
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, resId, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxW && bounds.outHeight / (sample * 2) >= maxH) {
            sample *= 2
        }
        return runCatching {
            BitmapFactory.decodeResource(
                context.resources,
                resId,
                BitmapFactory.Options().apply { inSampleSize = sample },
            )
        }.getOrNull()
    }

    fun renderHeader(
        context: Context,
        sizeBucket: WidgetSize,
        widthDp: Float,
        heightDp: Float,
        sky: Sky,
        state: WidgetUiState,
        photos: List<Bitmap>,
    ): Bitmap {
        val scale = context.resources.displayMetrics.density.coerceIn(1f, 2f)
        val w = widthDp.coerceAtLeast(110f)
        val h = if (sizeBucket == WidgetSize.LARGE) 168f else heightDp.coerceAtLeast(110f)
        val wPx = (w * scale).roundToInt().coerceAtLeast(1)
        val hPx = (h * scale).roundToInt().coerceAtLeast(1)

        val out = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.scale(scale, scale)

        val clipPath = Path().apply {
            val rect = RectF(0f, 0f, w, h)
            if (sizeBucket == WidgetSize.LARGE) {
                addRoundRect(
                    rect,
                    floatArrayOf(CORNER_DP, CORNER_DP, CORNER_DP, CORNER_DP, 0f, 0f, 0f, 0f),
                    Path.Direction.CW,
                )
            } else {
                addRoundRect(rect, CORNER_DP, CORNER_DP, Path.Direction.CW)
            }
        }
        canvas.save()
        canvas.clipPath(clipPath)

        drawSkyAndHills(canvas, sizeBucket, w, h, sky)
        drawStamps(context, canvas, sizeBucket, w, state, photos)

        canvas.restore()
        return out
    }

    private fun drawSkyAndHills(
        canvas: Canvas,
        sizeBucket: WidgetSize,
        w: Float,
        h: Float,
        sky: Sky,
    ) {
        val hy = when (sizeBucket) {
            WidgetSize.SMALL -> min(76f, h - 84f).coerceAtLeast(36f)
            WidgetSize.WIDE -> min(80f, h - 86f).coerceAtLeast(38f)
            WidgetSize.LARGE -> 66f
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f,
            0f,
            0f,
            h,
            intArrayOf(sky.top.toArgb(), sky.middle.toArgb(), sky.low.toArgb()),
            floatArrayOf(0f, 0.45f, 0.7f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        if (sky == Sky.NIGHT) {
            paint.color = 0xFFFFFFFF.toInt()
            val xScale = w / 352f
            val yScale = h / 168f
            STARS.forEach { (sx, sy) ->
                canvas.drawCircle(sx * xScale, sy * yScale, 1.3f, paint)
            }
        } else {
            val cloudAlpha = if (sky == Sky.EVENING) 115 else 217
            paint.color = (cloudAlpha shl 24) or 0x00FFFFFF
            val cloudX = if (w < 200f) w * (20f / 168f) else w * (160f / 352f)
            val cloudY = (hy - 34f).coerceAtLeast(16f)
            canvas.save()
            canvas.translate(cloudX, cloudY)
            canvas.scale(0.55f, 0.55f)
            val base = Path().apply { addRoundRect(RectF(0f, 16f, 84f, 38f), 11f, 11f, Path.Direction.CW) }
            val c1 = Path().apply { addCircle(30f, 18f, 16f, Path.Direction.CW) }
            val c2 = Path().apply { addCircle(52f, 20f, 12f, Path.Direction.CW) }
            base.op(c1, Path.Op.UNION)
            base.op(c2, Path.Op.UNION)
            canvas.drawPath(base, paint)
            canvas.restore()
        }

        val sunX = if (w < 200f) w * (106f / 168f) else w * (138f / 352f)
        val sunY = (hy - 38f).coerceAtLeast(22f)
        val sunR = if (sky == Sky.NIGHT) 13f else 18f
        paint.color = sky.sun.toArgb()
        canvas.drawCircle(sunX, sunY, sunR, paint)

        drawHill(canvas, w, h, hy - 20f, 18f, 4f, sky.far.toArgb(), paint)
        drawHill(canvas, w, h, hy - 8f, 12f, 18f, sky.near.toArgb(), paint)
        drawHill(canvas, w, h, hy + 4f, -8f, 6f, sky.hill.toArgb(), paint)
    }

    private fun drawHill(
        canvas: Canvas,
        w: Float,
        h: Float,
        y: Float,
        a: Float,
        b: Float,
        color: Int,
        paint: Paint,
    ) {
        val path = Path().apply {
            moveTo(0f, y)
            quadTo(w * 0.25f, y - a, w * 0.5f, y - 4f)
            quadTo(w * 0.75f, y - 8f + a, w, y - b)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        paint.color = color
        canvas.drawPath(path, paint)
    }

    private data class StampSpot(
        val rightDp: Float,
        val topDp: Float,
        val wDp: Float,
        val hDp: Float,
        val rotDeg: Float,
    )

    private fun drawStamps(
        context: Context,
        canvas: Canvas,
        sizeBucket: WidgetSize,
        w: Float,
        state: WidgetUiState,
        photos: List<Bitmap>,
    ) {
        if (state.kind == WidgetKind.EMPTY || state.kind == WidgetKind.LOADING) return

        val frontSpot: StampSpot
        val backSpot: StampSpot?
        when (sizeBucket) {
            WidgetSize.SMALL -> {
                backSpot = null
                frontSpot = StampSpot(rightDp = 12f, topDp = 30f, wDp = 56f, hDp = 64f, rotDeg = 7f)
            }
            WidgetSize.WIDE -> {
                backSpot = StampSpot(rightDp = 88f, topDp = 24f, wDp = 64f, hDp = 72f, rotDeg = -9f)
                frontSpot = StampSpot(rightDp = 30f, topDp = 14f, wDp = 72f, hDp = 80f, rotDeg = 6f)
            }
            WidgetSize.LARGE -> {
                backSpot = StampSpot(rightDp = 92f, topDp = 40f, wDp = 64f, hDp = 80f, rotDeg = -9f)
                frontSpot = StampSpot(rightDp = 24f, topDp = 40f, wDp = 80f, hDp = 96f, rotDeg = 6f)
            }
        }

        if (state.kind == WidgetKind.HIDDEN) {
            if (backSpot != null) drawStamp(canvas, w, backSpot) { innerW, innerH -> drawLockInner(context, this, innerW, innerH) }
            drawStamp(canvas, w, frontSpot) { innerW, innerH -> drawLockInner(context, this, innerW, innerH) }
            return
        }

        if (photos.isNotEmpty()) {
            if (backSpot != null && photos.size >= 2) {
                drawStamp(canvas, w, backSpot) { innerW, innerH -> drawPhotoInner(this, photos[1], innerW, innerH) }
            }
            drawStamp(canvas, w, frontSpot) { innerW, innerH -> drawPhotoInner(this, photos[0], innerW, innerH) }
        } else if (state.dateForStamp != null) {
            val date = state.dateForStamp
            drawStamp(canvas, w, frontSpot) { innerW, innerH -> drawDateInner(this, date, innerW, innerH) }
        }
    }

    private fun drawStamp(
        canvas: Canvas,
        widgetW: Float,
        spot: StampSpot,
        drawInner: Canvas.(innerW: Float, innerH: Float) -> Unit,
    ) {
        val left = widgetW - spot.rightDp - spot.wDp
        val top = spot.topDp
        val sw = spot.wDp
        val sh = spot.hDp

        canvas.save()
        canvas.translate(left, top)
        canvas.rotate(spot.rotDeg, sw / 2f, sh / 2f)

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x3A14161C
            maskFilter = BlurMaskFilter(3f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawRect(0f, 1.5f, sw, sh + 1.5f, shadowPaint)

        val layer = canvas.saveLayer(0f, 0f, sw, sh, null)
        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = STAMP_PAPER }
        canvas.drawRect(0f, 0f, sw, sh, paperPaint)

        val innerW = sw - STAMP_EDGE_DP * 2f
        val innerH = sh - STAMP_EDGE_DP * 2f
        canvas.save()
        canvas.translate(STAMP_EDGE_DP, STAMP_EDGE_DP)
        canvas.clipRect(0f, 0f, innerW, innerH)
        canvas.drawInner(innerW, innerH)
        canvas.restore()

        val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        for ((hx, hy) in holes(sw, sh, HOLE_STEP_DP)) {
            canvas.drawCircle(hx, hy, HOLE_RADIUS_DP, clearPaint)
        }
        canvas.restoreToCount(layer)
        canvas.restore()
    }

    private fun drawPhotoInner(canvas: Canvas, bmp: Bitmap, innerW: Float, innerH: Float) {
        val srcW = bmp.width.toFloat().coerceAtLeast(1f)
        val srcH = bmp.height.toFloat().coerceAtLeast(1f)
        val scale = max(innerW / srcW, innerH / srcH)
        val drawW = srcW * scale
        val drawH = srcH * scale
        val dx = (innerW - drawW) / 2f
        val dy = (innerH - drawH) / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bmp, null, RectF(dx, dy, dx + drawW, dy + drawH), paint)
    }

    private fun drawLockInner(context: Context, canvas: Canvas, innerW: Float, innerH: Float) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LOCK_BG }
        canvas.drawRect(0f, 0f, innerW, innerH, bgPaint)
        val icon = ContextCompat.getDrawable(context, R.drawable.ic_widget_lock)?.mutate() ?: return
        icon.setTint(LOCK_INK)
        val size = min(22f, min(innerW, innerH) * 0.45f)
        val cx = innerW / 2f
        val cy = innerH / 2f
        // VectorDrawable draws in integer canvas bounds; scale down from px or set bounds in dp space.
        icon.setBounds(
            (cx - size / 2f).roundToInt(),
            (cy - size / 2f).roundToInt(),
            (cx + size / 2f).roundToInt(),
            (cy + size / 2f).roundToInt(),
        )
        icon.draw(canvas)
    }

    private fun drawDateInner(canvas: Canvas, date: LocalDate, innerW: Float, innerH: Float) {
        val idx = ((date.toEpochDay() % DATE_PAPERS.size) + DATE_PAPERS.size) % DATE_PAPERS.size
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DATE_PAPERS[idx.toInt()] }
        canvas.drawRect(0f, 0f, innerW, innerH, bgPaint)

        val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = DATE_INK
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textSize = innerW * 0.44f
        }
        val weekdayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = DATE_INK
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textSize = innerW * 0.19f
        }

        val dayText = date.dayOfMonth.toString()
        val weekText = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).uppercase(Locale.ENGLISH)
        val dayFm = dayPaint.fontMetrics
        val weekFm = weekdayPaint.fontMetrics
        val dayH = dayFm.descent - dayFm.ascent
        val weekH = weekFm.descent - weekFm.ascent
        val gap = innerH * 0.03f
        val totalH = dayH + gap + weekH
        val startY = (innerH - totalH) / 2f

        canvas.drawText(dayText, innerW / 2f, startY - dayFm.ascent, dayPaint)
        canvas.drawText(weekText, innerW / 2f, startY + dayH + gap - weekFm.ascent, weekdayPaint)
    }

    /** Exact hole spacing from `Thumbnail.kt`: evenly spaced along all four edges. */
    private fun holes(width: Float, height: Float, step: Float): List<Pair<Float, Float>> = buildList {
        fun along(length: Float, at: (Float) -> Unit) {
            val n = max(1, (length / step).roundToInt())
            val gap = length / n
            for (i in 0 until n) at(gap / 2f + i * gap)
        }
        along(width) { x -> add(x to 0f); add(x to height) }
        along(height) { y -> add(0f to y); add(width to y) }
    }
}
