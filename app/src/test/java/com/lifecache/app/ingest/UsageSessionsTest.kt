package com.lifecache.app.ingest

import com.lifecache.app.data.db.AppCategory
import com.lifecache.app.ingest.UsageEvt.Kind.PAUSED
import com.lifecache.app.ingest.UsageEvt.Kind.RESUMED
import com.lifecache.app.ingest.UsageEvt.Kind.SCREEN_OFF
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageSessionsTest {
    private val s = 1_000L
    private fun ev(t: Long, pkg: String?, k: UsageEvt.Kind) = UsageEvt(t * s, pkg, k)

    @Test
    fun slidesThenWhatsapp_withMissingPause_closesAtNextResume() {
        val sessions = UsageSessions.build(
            listOf(
                ev(0, "ppt", RESUMED),
                ev(600, "wa", RESUMED),   // ppt's pause is missing
                ev(840, "wa", PAUSED),
            ),
            windowEnd = 10_000 * s,
        )
        assertEquals(listOf(AppSession("ppt", 0, 600 * s), AppSession("wa", 600 * s, 840 * s)), sessions)
    }

    @Test
    fun screenOff_closesTheOpenApp_andOpenSessionEndsAtWindowEnd() {
        val sessions = UsageSessions.build(
            listOf(ev(0, "yt", RESUMED), ev(100, null, SCREEN_OFF), ev(200, "ig", RESUMED)),
            windowEnd = 260 * s,
        )
        assertEquals(listOf(AppSession("yt", 0, 100 * s), AppSession("ig", 200 * s, 260 * s)), sessions)
    }

    @Test
    fun quickPauseResumeOfSameApp_isOneSession_andTinySessionsDrop() {
        val sessions = UsageSessions.build(
            listOf(
                ev(0, "ppt", RESUMED), ev(60, "ppt", PAUSED), ev(65, "ppt", RESUMED), ev(120, "ppt", PAUSED),
                ev(130, "x", RESUMED), ev(132, "x", PAUSED), // 2 s: noise
            ),
            windowEnd = 1_000 * s,
        )
        assertEquals(listOf(AppSession("ppt", 0, 120 * s)), sessions)
    }

    @Test
    fun categories() {
        assertEquals(AppCategory.SLIDES, UsageSessions.category("com.microsoft.office.powerpoint"))
        assertEquals(AppCategory.SLIDES, UsageSessions.category("com.canva.editor"))
        assertEquals(AppCategory.MESSAGING, UsageSessions.category("com.whatsapp"))
        assertEquals(AppCategory.CAMERA, UsageSessions.category("com.vendor.camera2"))
        assertEquals(AppCategory.OTHER, UsageSessions.category("com.example"))
    }
}
