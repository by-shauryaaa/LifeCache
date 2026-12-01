package com.lifecache.app.data.db

// Plain Kotlin enums (no Android imports) so engine/ and query/ can use them in JVM tests.
// Room stores enums as their name (TEXT).

/** Which world a row belongs to. DEMO = seeded synthetic data, REAL = this phone's data. */
enum class Dataset { DEMO, REAL }

/** Where a piece of raw evidence came from. */
enum class Source { PHOTO, SCREENSHOT, AUDIO, CALENDAR, APP_USAGE, LOCATION, MESSAGE }

/** Coarse app category, used by inference/contradiction rules instead of display names. */
enum class AppCategory { SLIDES, DOCS, MESSAGING, MAIL, VIDEO, SOCIAL, CAMERA, BROWSER, OTHER }

/** Typed edges of the experience graph (GUIDE §8). */
enum class EdgeType { SUPPORTS, CONTRADICTS, DERIVED_FROM, DURING, FOLLOWED_BY }
