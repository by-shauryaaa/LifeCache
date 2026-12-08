package com.lifecache.app.ingest.seed

import kotlinx.serialization.Serializable

// Shape of the synthetic seed files in assets/seed/ (GUIDE §9.3).
// Each file is a weekday plus clock times, so the demo is always the seven days before today
// (which include "last Thursday"), and today itself.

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
    /** "MONDAY".."SUNDAY", or null for today. */
    val weekday: String? = null,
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
