package io.github.wladikrin.grain.quicklog

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import io.github.wladikrin.grain.R
import io.github.wladikrin.grain.location.LocationFetcher

/**
 * Settings > Location > "Location for lock-screen logs": one location fix for a frame logged from
 * the lock screen, as a short foreground service with a "Getting location" notification. Stops
 * when the fix arrives or times out.
 */
class LockFixService : Service() {
    private var pending = 0
    private var fetcher: LocationFetcher? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getStringExtra(EXTRA_ID)
        try {
            startForeground(ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } catch (_: Exception) {
            // Android refused a location service now (e.g. no while-in-use access from the lock
            // screen): the frame stays without a place.
            stopSelf()
            return START_NOT_STICKY
        }
        if (id == null) {
            stopIfDone()
            return START_NOT_STICKY
        }
        pending++
        val f = fetcher ?: LocationFetcher(applicationContext).also { fetcher = it }
        f.fetch(QuickLogger.FIX_TIMEOUT_MS, allowStale = false) { fix ->
            if (fix != null) QuickLogger.fixArrived(applicationContext, id, fix.lat, fix.lon, fix.accuracy)
            pending--
            stopIfDone()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        fetcher?.cancelAll()
        super.onDestroy()
    }

    private fun stopIfDone() {
        if (pending > 0) return
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun notification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(
            NotificationChannel(CHANNEL, "Getting location", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shown while a frame logged from the lock screen gets its location"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_quicklog)
            .setContentTitle("Getting location")
            .setContentText("For the frame you just logged")
            .setOngoing(true)
            .setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .build()
    }

    companion object {
        private const val CHANNEL = "quicklog_location"
        private const val ID = 2
        private const val EXTRA_ID = "id"

        /** Starts the service for frame [id]; Android may refuse it, and the frame stays without a place. */
        fun start(context: Context, id: String) {
            try {
                context.startForegroundService(
                    Intent(context, LockFixService::class.java).putExtra(EXTRA_ID, id),
                )
            } catch (_: Exception) {
                // ForegroundServiceStartNotAllowedException and friends: no location this time.
            }
        }
    }
}
