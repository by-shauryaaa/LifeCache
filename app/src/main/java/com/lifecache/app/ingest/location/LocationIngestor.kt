package com.lifecache.app.ingest.location

import androidx.room.withTransaction
import com.lifecache.app.data.db.Dataset
import com.lifecache.app.data.db.DayKey
import com.lifecache.app.data.db.KnownPlaceEntity
import com.lifecache.app.data.db.LifeCacheDatabase
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import com.lifecache.app.data.repo.GraphRebuilder
import com.lifecache.app.ingest.seed.toFts
import java.time.ZoneId

/**
 * Turns raw tracker fixes into LOCATION observations (stay points) for dataset = REAL.
 * Stay points are recomputed from the raw fixes every time, so naming a place or tuning
 * the detector later re-labels old days too.
 */
class LocationIngestor(private val db: LifeCacheDatabase, private val graph: GraphRebuilder) {

    /**
     * Recompute stay points for fixes in [from, to), then rebuild the timeline of every day that
     * changed. Returns how many stay points exist there.
     */
    suspend fun rebuild(from: Long, to: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
        val fixes = db.locationSampleDao().between(from, to)
            .map { Fix(it.time, it.lat, it.lng, it.accuracyM) }
        val places = db.knownPlaceDao().all(Dataset.REAL)
        val stays = StayPoints.detect(fixes)
        val observations = stays.map { it.toObservation(places, zone) }
        val labels = places.associate { it.id to it.label }

        val dirty = db.observationDao().daysInRange(Dataset.REAL, Source.LOCATION, from, to).toMutableSet()
        dirty += observations.map { it.dayKey }
        db.withTransaction {
            val old = db.observationDao().idsInRange(Dataset.REAL, Source.LOCATION, from, to)
            if (old.isNotEmpty()) {
                db.observationFtsDao().deleteByObsIds(old)
                db.observationDao().deleteByIds(old)
            }
            db.observationDao().upsertAll(observations)
            db.observationFtsDao().insertAll(observations.map { it.toFts(labels) })
        }
        graph.rebuildDays(Dataset.REAL, dirty)
        return observations.size
    }

    /**
     * "Name this place" (D2.5): saves a REAL KnownPlace at a stay point and re-labels every
     * stay point inside it. Places are the only source of names (no Geocoder).
     */
    suspend fun namePlace(label: String, lat: Double, lng: Double, radiusM: Double = DEFAULT_RADIUS_M) {
        val clean = label.trim()
        require(clean.isNotEmpty())
        val slug = clean.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        db.knownPlaceDao().upsertAll(
            listOf(KnownPlaceEntity("REAL:PLACE:$slug", Dataset.REAL, clean, lat, lng, radiusM))
        )
        val now = System.currentTimeMillis()
        rebuild(from = now - RENAME_LOOKBACK_MS, to = now + 1)
    }

    companion object {
        const val DEFAULT_RADIUS_M = 150.0
        private const val RENAME_LOOKBACK_MS = 30 * 24 * 3_600_000L
        const val RELIABILITY = 0.80 // GUIDE §10.3: stay point

        /** The KnownPlace whose circle contains the point (closest centre wins). */
        fun snap(lat: Double, lng: Double, places: List<KnownPlaceEntity>): KnownPlaceEntity? =
            places
                .map { it to StayPoints.distanceM(lat, lng, it.lat, it.lng) }
                .filter { (p, d) -> d <= p.radiusM }
                .minByOrNull { it.second }
                ?.first
    }

    private fun StayPoint.toObservation(places: List<KnownPlaceEntity>, zone: ZoneId): ObservationEntity {
        val place = snap(lat, lng, places)
        return ObservationEntity(
            id = "REAL:LOCATION:stay:$start",
            dataset = Dataset.REAL,
            source = Source.LOCATION,
            startTime = start,
            endTime = end,
            dayKey = DayKey.of(start, zone),
            timeUncertaintySec = 60,
            lat = lat,
            lng = lng,
            accuracyM = accuracyM,
            placeId = place?.id,
            title = place?.label ?: "Unnamed place",
            text = "Stay point from $fixCount location fixes",
            appCategory = null,
            sourceUri = "tracker:stay:$start",
            reliability = RELIABILITY,
        )
    }
}
