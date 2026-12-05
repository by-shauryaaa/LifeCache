package com.lifecache.app.ingest

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import com.lifecache.app.data.db.Dataset
import com.lifecache.app.data.db.DayKey
import com.lifecache.app.data.db.KnownPlaceEntity
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import com.lifecache.app.engine.Aligner
import com.lifecache.app.engine.EngineConfig
import com.lifecache.app.ingest.location.LocationIngestor
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Photos, screenshots and voice recordings from MediaStore (D2.2, GUIDE §9.1).
 * Reads only metadata: times, EXIF GPS, file names. Never pixels or audio.
 *
 * Units trap (GUIDE §16): DATE_ADDED / DATE_MODIFIED are SECONDS, DATE_TAKEN is MILLIS.
 */
class MediaStoreIngestor(private val context: Context) {

    /** Images changed after their respective watermarks. */
    fun images(
        sincePhotos: Long,
        places: List<KnownPlaceEntity>,
        zone: ZoneId = ZoneId.systemDefault(),
        includePhotos: Boolean = true,
        includeScreenshots: Boolean = true,
        sinceScreenshots: Long = sincePhotos,
    ): List<ObservationEntity> {
        if (!includePhotos && !includeScreenshots) return emptyList()
        if (Permissions.photos(context) == Permissions.Access.DENIED) return emptyList()
        val querySince = when {
            includePhotos && includeScreenshots -> minOf(sincePhotos, sinceScreenshots)
            includePhotos -> sincePhotos
            else -> sinceScreenshots
        }
        val canReadGps = Permissions.mediaLocation(context)
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.RELATIVE_PATH,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
        )
        val out = mutableListOf<ObservationEntity>()
        query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, querySince)?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val takenCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val modCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            val pathCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.RELATIVE_PATH)
            val bucketCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            while (c.moveToNext()) {
                // One bad item must never stop the whole sync.
                runCatching {
                    val where = "${c.getString(pathCol).orEmpty()} ${c.getString(bucketCol).orEmpty()}"
                    val isScreenshot = where.contains("screenshot", ignoreCase = true)
                    if (isScreenshot && !includeScreenshots) return@runCatching
                    if (!isScreenshot && !includePhotos) return@runCatching

                    val modSec = c.getLong(modCol)
                    val sourceSince = if (isScreenshot) sinceScreenshots else sincePhotos
                    if (modSec <= sourceSince / 1000) return@runCatching

                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(idCol))
                    val name = c.getString(nameCol) ?: "Image"
                    // Images that arrived in a chat (EXIF stripped) say nothing about where YOU were.
                    val isReceived = !isScreenshot && (where.contains("whatsapp", ignoreCase = true) || RECEIVED_NAME.matches(name))
                    val exif = if (isScreenshot || isReceived) null else readExif(uri, canReadGps, zone)

                    val takenMs = c.getLong(takenCol).takeIf { it > 0 }
                    val modifiedMs = modSec * 1000 // seconds -> millis
                    // One priority order for every image (GUIDE §10.1), kept in the engine's Aligner.
                    val picked = Aligner.pickTimestamp(exif?.time, exifHasOffset = false, takenMillis = takenMs, modifiedMillis = modifiedMs)
                    val start = picked.millis
                    val uncertainty = picked.uncertaintySec
                    val skew = Aligner.clockSkewMin(exif?.time, takenMs)?.takeIf { it >= EngineConfig.CLOCK_MISMATCH_MIN }
                    val place = exif?.latLng?.let { (lat, lng) -> LocationIngestor.snap(lat, lng, places) }
                    val source = if (isScreenshot) Source.SCREENSHOT else Source.PHOTO
                    out += ObservationEntity(
                        id = "REAL:$source:$uri:$start",
                        dataset = Dataset.REAL,
                        source = source,
                        startTime = start,
                        endTime = null,
                        dayKey = DayKey.of(start, zone),
                        timeUncertaintySec = uncertainty,
                        lat = exif?.latLng?.first,
                        lng = exif?.latLng?.second,
                        accuracyM = null,
                        placeId = place?.id,
                        title = name,
                        text = when {
                            isScreenshot -> "Screenshot"
                            isReceived -> RECEIVED_TEXT
                            exif?.latLng != null -> "Photo with location"
                            else -> "Photo"
                        } + (skew?.let { " · clock differs by $it min" } ?: ""),
                        appCategory = null,
                        sourceUri = uri.toString(),
                        // GUIDE §10.3: 0.85 with GPS, 0.65 without. A received image only proves the
                        // phone got a file, so it's weak evidence (deviation, see PROGRESS).
                        reliability = when {
                            isReceived -> RECEIVED_RELIABILITY
                            exif?.latLng != null -> 0.85
                            else -> 0.65
                        },
                    )
                }.onFailure { Log.w(TAG, "Skipped one image", it) }
            }
        }
        return out
    }

    /** Voice recordings changed after [sinceMillis]. Music, ringtones etc. are skipped. */
    fun audio(sinceMillis: Long, zone: ZoneId = ZoneId.systemDefault()): List<ObservationEntity> {
        if (!Permissions.audio(context)) return emptyList()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DATE_TAKEN,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.RELATIVE_PATH,
            MediaStore.Audio.Media.IS_MUSIC,
        )
        val out = mutableListOf<ObservationEntity>()
        query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, sinceMillis)?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val takenCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_TAKEN)
            val modCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val pathCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH)
            val musicCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_MUSIC)
            while (c.moveToNext()) {
                runCatching {
                    val path = c.getString(pathCol).orEmpty()
                    val looksRecorded = path.contains("record", ignoreCase = true) || path.contains("voice", ignoreCase = true)
                    if (!looksRecorded && c.getInt(musicCol) != 0) return@runCatching
                    if (path.contains("ringtone", true) || path.contains("notification", true) || path.contains("alarm", true)) return@runCatching

                    val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, c.getLong(idCol))
                    val duration = c.getLong(durCol).coerceAtLeast(0)
                    val takenMs = c.getLong(takenCol).takeIf { it > 0 }
                    // A recorder writes the file as it records, so "modified" ≈ the end of the recording.
                    val endGuess = c.getLong(modCol) * 1000
                    val start = takenMs ?: (endGuess - duration)
                    out += ObservationEntity(
                        id = "REAL:AUDIO:$uri:$start",
                        dataset = Dataset.REAL,
                        source = Source.AUDIO,
                        startTime = start,
                        endTime = start + duration,
                        dayKey = DayKey.of(start, zone),
                        timeUncertaintySec = if (takenMs != null) 30 else 120,
                        lat = null, lng = null, accuracyM = null, placeId = null,
                        title = c.getString(nameCol) ?: "Recording",
                        text = "Voice recording, ${duration / 60_000} min ${duration / 1000 % 60} s",
                        appCategory = null,
                        sourceUri = uri.toString(),
                        reliability = 0.75, // GUIDE §10.3
                    )
                }.onFailure { Log.w(TAG, "Skipped one recording", it) }
            }
        }
        return out
    }

    private fun query(uri: Uri, projection: Array<String>, sinceMillis: Long): Cursor? =
        context.contentResolver.query(
            uri, projection,
            "${MediaStore.MediaColumns.DATE_MODIFIED} > ?",
            arrayOf((sinceMillis / 1000).toString()), // column is in SECONDS
            "${MediaStore.MediaColumns.DATE_MODIFIED} ASC",
        )

    private class ExifFacts(val time: Long?, val latLng: Pair<Double, Double>?)

    private fun readExif(uri: Uri, canReadGps: Boolean, zone: ZoneId): ExifFacts? {
        // Without setRequireOriginal, Android hands us a copy with GPS stripped (GUIDE §9.1).
        val source = if (canReadGps) {
            try { MediaStore.setRequireOriginal(uri) } catch (e: SecurityException) { uri } catch (e: UnsupportedOperationException) { uri }
        } else uri
        return context.contentResolver.openInputStream(source)?.use { stream ->
            val exif = ExifInterface(stream)
            val latLng = exif.latLong?.let { it[0] to it[1] }?.takeIf { (a, b) -> a != 0.0 || b != 0.0 }
            ExifFacts(exifTime(exif, zone), latLng)
        }
    }

    private fun exifTime(exif: ExifInterface, zone: ZoneId): Long? {
        val raw = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) ?: return null
        return runCatching {
            val local = LocalDateTime.parse(raw.trim(), EXIF_FORMAT)
            val offset = exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL)
            if (offset != null) OffsetDateTime.of(local, java.time.ZoneOffset.of(offset.trim())).toInstant().toEpochMilli()
            else local.atZone(zone).toInstant().toEpochMilli()
        }.getOrNull()
    }

    companion object {
        /** Marks images received in a chat; the engine must not treat them as "I was here". */
        const val RECEIVED_TEXT = "Received image (chat)"
        const val RECEIVED_RELIABILITY = 0.30
        private val RECEIVED_NAME = Regex("""IMG-\d{8}-WA\d+.*""", RegexOption.IGNORE_CASE)
        private const val TAG = "LifeCache"
        private val EXIF_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss")
    }
}
