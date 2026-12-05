package com.lifecache.app.ingest

import com.lifecache.app.data.db.AppCategory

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

    /** Hard-coded package → category map that drives the rules (GUIDE §9.1). */
    fun category(pkg: String): AppCategory = CATEGORIES[pkg] ?: when {
        "camera" in pkg -> AppCategory.CAMERA
        "browser" in pkg -> AppCategory.BROWSER
        else -> AppCategory.OTHER
    }

    private val CATEGORIES: Map<String, AppCategory> = buildMap {
        listOf(
            "com.microsoft.office.powerpoint", "com.google.android.apps.docs.editors.slides",
            "com.keynote.android", "com.zoho.show", "com.canva.editor",
        ).forEach { put(it, AppCategory.SLIDES) }
        listOf(
            "com.microsoft.office.word", "com.microsoft.office.excel", "com.microsoft.office.officehubrow",
            "com.google.android.apps.docs.editors.docs", "com.google.android.apps.docs.editors.sheets",
            "com.google.android.apps.docs", "cn.wps.moffice_eng", "com.adobe.reader",
            "com.google.android.keep", "com.microsoft.office.onenote", "notion.id",
        ).forEach { put(it, AppCategory.DOCS) }
        listOf(
            "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "com.google.android.apps.messaging",
            "com.discord", "com.Slack", "com.microsoft.teams", "com.facebook.orca", "org.thoughtcrime.securesms",
        ).forEach { put(it, AppCategory.MESSAGING) }
        listOf("com.google.android.gm", "com.microsoft.office.outlook").forEach { put(it, AppCategory.MAIL) }
        listOf(
            "com.google.android.youtube", "com.netflix.mediaclient", "in.startv.hotstar",
            "com.amazon.avod.thirdpartyclient", "com.jio.media.ondemand",
        ).forEach { put(it, AppCategory.VIDEO) }
        listOf(
            "com.instagram.android", "com.facebook.katana", "com.twitter.android", "com.snapchat.android",
            "com.linkedin.android", "com.reddit.frontpage", "com.instagram.barcelona",
        ).forEach { put(it, AppCategory.SOCIAL) }
        listOf(
            "com.oplus.camera", "com.oppo.camera", "com.android.camera", "com.google.android.GoogleCamera",
        ).forEach { put(it, AppCategory.CAMERA) }
        listOf(
            "com.android.chrome", "org.mozilla.firefox", "com.heytap.browser", "com.microsoft.emmx",
            "com.brave.browser", "com.opera.browser",
        ).forEach { put(it, AppCategory.BROWSER) }
    }
}
