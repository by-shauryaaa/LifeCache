package com.lifecache.app.ingest

import com.lifecache.app.data.db.AppCategory
import com.lifecache.app.engine.AppPurposes

// PURE KOTLIN (no android.*), unit-tested on the JVM.

/** A simplified UsageEvents.Event. */
data class UsageEvt(val time: Long, val pkg: String?, val kind: Kind) {
    enum class Kind { RESUMED, PAUSED, SCREEN_OFF }
}

data class AppSession(val pkg: String, val start: Long, val end: Long)

object UsageSessions {
    /** Pause→resume of the same app within this gap is one session (activity switches inside an app). */
    const val MERGE_GAP_MS = 15_000L
    /** Shorter sessions are noise (e.g. flicking through the app switcher). */
    const val MIN_SESSION_MS = 5_000L

    /**
     * Pairs RESUMED/PAUSED into sessions (GUIDE §9.1). A missing pause is closed by the next
     * app's RESUMED or by screen-off / lock. A session still open at [windowEnd] ends there.
     */
    fun build(events: List<UsageEvt>, windowEnd: Long): List<AppSession> {
        val raw = mutableListOf<AppSession>()
        var openPkg: String? = null
        var openStart = 0L
        fun close(at: Long) {
            openPkg?.let { if (at > openStart) raw += AppSession(it, openStart, at) }
            openPkg = null
        }
        for (e in events.sortedBy { it.time }) {
            when (e.kind) {
                UsageEvt.Kind.RESUMED -> {
                    if (e.pkg == null) continue
                    if (openPkg == e.pkg) continue // already open: a second activity of the same app
                    close(e.time)
                    openPkg = e.pkg
                    openStart = e.time
                }
                UsageEvt.Kind.PAUSED -> if (e.pkg == openPkg) close(e.time)
                UsageEvt.Kind.SCREEN_OFF -> close(e.time)
            }
        }
        close(windowEnd)

        val merged = mutableListOf<AppSession>()
        for (s in raw) {
            val last = merged.lastOrNull()
            if (last != null && last.pkg == s.pkg && s.start - last.end <= MERGE_GAP_MS) {
                merged[merged.lastIndex] = last.copy(end = maxOf(last.end, s.end))
            } else merged += s
        }
        return merged.filter { it.end - it.start >= MIN_SESSION_MS }
    }

    /** What the app is for, from the shared resolver (GUIDE §22.3 D6.A). */
    fun category(pkg: String, stored: AppCategory? = null): AppCategory =
        AppPurposes.categoryOf("package:$pkg", "", stored).let {
            if (it == AppCategory.OTHER) when {
                "camera" in pkg -> AppCategory.CAMERA
                "browser" in pkg -> AppCategory.BROWSER
                else -> it
            } else it
        }
}
