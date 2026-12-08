package com.lifecache.app.ingest.location

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.lifecache.app.LifeCacheApp
import com.lifecache.app.MainActivity
import com.lifecache.app.data.db.LocationSampleEntity
import com.lifecache.app.widget.LifeCacheWidget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Manual location tracker (GUIDE §9.1): a foreground service of type "location" using the
 * platform LocationManager (no Play services, no network calls from this app).
 *
 * - Started only from the screen ("Start tracking"), never from the background.
 * - Saves every raw fix to `location_sample`; stay points are computed from them on stop/sync.
 * - The notification shows the fix count and last fix time, so you can see it's alive.
 */
class LocationTrackerService : Service(), LocationListener {

    private lateinit var locationManager: LocationManager
    private var fixCount = 0
    private var lastFix: Long? = null
    private var startedAt = 0L
    private var lastWidgetRefreshElapsed = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        locationManager = getSystemService(LocationManager::class.java)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTracking()
            return START_NOT_STICKY
        }
        if (!hasLocationPermission(this)) {
            Log.w(TAG, "No location permission; not starting")
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, buildNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
            )
        } catch (e: Exception) {
            // e.g. restarted by the system from the background, where a location FGS isn't allowed.
            Log.e(TAG, "startForeground failed", e)
            setRunning(this, false)
            stopSelf()
            return START_NOT_STICKY
        }
        if (startedAt == 0L) {
            startedAt = System.currentTimeMillis()
            requestUpdates()
        }
        setRunning(this, true)
        return START_STICKY
    }

    @Suppress("MissingPermission") // checked in onStartCommand
    private fun requestUpdates() {
        val providers = locationManager.getProviders(true)
        // GPS for outdoors; the platform network provider for indoors, where GPS gets no fix.
        if (LocationManager.GPS_PROVIDER in providers) {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, GPS_INTERVAL_MS, 0f, this, Looper.getMainLooper())
        }
        if (LocationManager.NETWORK_PROVIDER in providers) {
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, NETWORK_INTERVAL_MS, 0f, this, Looper.getMainLooper())
        }
        Log.i(TAG, "Tracking started with providers=$providers")
    }

    override fun onLocationChanged(location: Location) {
        fixCount++
        lastFix = location.time
        val sample = LocationSampleEntity(
            time = location.time,
            lat = location.latitude,
            lng = location.longitude,
            accuracyM = if (location.hasAccuracy()) location.accuracy else null,
            provider = location.provider ?: "unknown",
        )
        val container = (application as LifeCacheApp).container
        val elapsed = SystemClock.elapsedRealtime()
        val refreshWidget = lastWidgetRefreshElapsed == 0L || elapsed - lastWidgetRefreshElapsed >= WIDGET_REFRESH_INTERVAL_MS
        if (refreshWidget) lastWidgetRefreshElapsed = elapsed
        container.appScope.launch {
            container.database.locationSampleDao().insert(sample)
            if (refreshWidget) LifeCacheWidget.refresh(applicationContext)
        }
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification())
    }

    // Older Android versions call these; keep them as no-ops so nothing crashes.
    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}

    private fun stopTracking() {
        val from = startedAt
        locationManager.removeUpdates(this)
        setRunning(this, false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
        // Turn the fixes into stay points right away (covers the whole tracked period).
        val container = (application as LifeCacheApp).container
        container.appScope.launch {
            runCatching {
                val to = System.currentTimeMillis() + 1
                container.locationIngestor.rebuild(from = (if (from > 0) from else to) - REBUILD_LOOKBACK_MS, to = to)
            }.onFailure { Log.e(TAG, "Stay point rebuild failed", it) }
            LifeCacheWidget.refresh(applicationContext)
        }
    }

    override fun onDestroy() {
        locationManager.removeUpdates(this)
        setRunning(this, false)
        super.onDestroy()
    }

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "Location tracking", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Shown while LifeCache is recording where you are. Data stays on this phone."
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, LocationTrackerService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val text = lastFix?.let { "$fixCount fixes · last at ${TIME.format(Instant.ofEpochMilli(it))}" }
            ?: "Waiting for the first location fix…"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("LifeCache is tracking location")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, "Stop", stop)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        private const val TAG = "LifeCache"
        private const val CHANNEL_ID = "tracking"
        private const val NOTIFICATION_ID = 42
        private const val ACTION_STOP = "com.lifecache.app.STOP_TRACKING"
        private const val GPS_INTERVAL_MS = 30_000L
        private const val NETWORK_INTERVAL_MS = 60_000L
        private const val REBUILD_LOOKBACK_MS = 60 * 60_000L
        private const val WIDGET_REFRESH_INTERVAL_MS = 10 * 60_000L
        private val TIME = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())

        private val _running = MutableStateFlow(false)
        /** Whether the tracker is currently running, for the Sources screen. */
        val running: StateFlow<Boolean> = _running.asStateFlow()

        private fun setRunning(context: Context, on: Boolean) {
            _running.value = on
        }

        fun hasLocationPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        /** Call only from a visible screen (foreground-service start rules). */
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, LocationTrackerService::class.java))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, LocationTrackerService::class.java).setAction(ACTION_STOP))
        }
    }
}
