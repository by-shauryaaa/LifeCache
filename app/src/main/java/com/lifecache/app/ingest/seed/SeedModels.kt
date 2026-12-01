package com.lifecache.app.ingest.seed

import kotlinx.serialization.Serializable

// Shape of the synthetic seed files in assets/seed/ (GUIDE §9.3).
// Times are written as a day offset from the "anchor Thursday" plus a clock time,
// so the demo days always land on last Thursday / the Wednesday before it.

@Serializable
data class SeedPlaces(val places: List<SeedPlace>)

@Serializable
data class SeedPlace(
    val id: String,
    val label: String,
    val lat: Double,
    val lng: Double,
    val radiusM: Double,
)

@Serializable
data class SeedDay(
    val name: String,
    /** Days relative to the anchor Thursday: 0 = that Thursday, -1 = the Wednesday before. */
    val dayOffset: Int,
    val observations: List<SeedObservation>,
)

@Serializable
data class SeedObservation(
    val id: String,
    val source: String,
    /** "HH:mm" local time. */
    val start: String,
    /** "HH:mm" local time, or null for instant items such as a photo. */
    val end: String? = null,
    val title: String,
    val text: String? = null,
    val place: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val accuracyM: Float? = null,
    val appCategory: String? = null,
    val uri: String? = null,
    val reliability: Double,
    val uncertaintySec: Int = 0,
)
