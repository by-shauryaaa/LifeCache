package com.lifecache.app.ingest

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import androidx.core.content.ContextCompat

/** What each source needs, and whether we have it. Ingestors check this before reading. */
object Permissions {
    enum class Access { GRANTED, PARTIAL, DENIED }

    val PHOTOS: Array<String> = when {
        Build.VERSION.SDK_INT >= 34 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    val AUDIO: Array<String> =
        if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_AUDIO)
        else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    val MEDIA_LOCATION = arrayOf(Manifest.permission.ACCESS_MEDIA_LOCATION)
    val CALENDAR = arrayOf(Manifest.permission.READ_CALENDAR)
    val LOCATION = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    val NOTIFICATIONS: Array<String> =
        if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.POST_NOTIFICATIONS) else emptyArray()

    /** Every runtime permission at once. Usage access is separate: it lives in Android's settings. */
    val ALL: Array<String> get() = LOCATION + NOTIFICATIONS + PHOTOS + MEDIA_LOCATION + AUDIO + CALENDAR

    fun granted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /**
     * "Select photos" grants READ_MEDIA_VISUAL_USER_SELECTED but not READ_MEDIA_IMAGES (GUIDE §9.1).
     * Only full access lets us see the whole camera roll, so PARTIAL is treated as a problem.
     */
    fun photos(context: Context): Access = when {
        granted(context, PHOTOS[0]) -> Access.GRANTED
        Build.VERSION.SDK_INT >= 34 && granted(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) -> Access.PARTIAL
        else -> Access.DENIED
    }

    fun audio(context: Context) = granted(context, AUDIO[0])
    fun mediaLocation(context: Context) = granted(context, MEDIA_LOCATION[0])
    fun calendar(context: Context) = granted(context, CALENDAR[0])

    /** FINE = precise. Coarse alone (~2 km) can't tell rooms or buildings apart. */
    fun location(context: Context): Access = when {
        granted(context, Manifest.permission.ACCESS_FINE_LOCATION) -> Access.GRANTED
        granted(context, Manifest.permission.ACCESS_COARSE_LOCATION) -> Access.PARTIAL
        else -> Access.DENIED
    }

    fun notifications(context: Context) = NOTIFICATIONS.all { granted(context, it) }

    /** Usage access is an app-op the user switches on in Settings, not a runtime permission. */
    fun usageAccess(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val mode = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }
}
