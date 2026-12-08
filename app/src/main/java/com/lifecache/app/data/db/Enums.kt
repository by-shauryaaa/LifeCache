package com.lifecache.app.data.db

// Plain Kotlin enums (no Android imports) so engine/ and query/ can use them in JVM tests.
// Room stores enums as their name (TEXT).

/** Which world a row belongs to. DEMO = seeded synthetic data, REAL = this phone's data. */
enum class Dataset { DEMO, REAL }

/** Where a piece of raw evidence came from. */
enum class Source { PHOTO, SCREENSHOT, AUDIO, CALENDAR, APP_USAGE, LOCATION, MESSAGE }

/**
 * What an app is for, used by inference/contradiction rules instead of display names.
 * Resolved by engine/AppPurposes (GUIDE §22.3 D6.A). SYSTEM apps are noise the engine drops.
 */
enum class AppCategory {
    SLIDES, DOCS, MESSAGING, MAIL, VIDEO, SOCIAL, CAMERA, BROWSER,
    PAYMENT, RIDE, FOOD, SHOPPING, TICKET, SERVICE, NAVIGATION, ALARM, CALLS, MEETING, MUSIC, FITNESS,
    SYSTEM, OTHER,
}

/** Typed edges of the experience graph (GUIDE §8). */
enum class EdgeType { SUPPORTS, CONTRADICTS, DERIVED_FROM, DURING, FOLLOWED_BY }
