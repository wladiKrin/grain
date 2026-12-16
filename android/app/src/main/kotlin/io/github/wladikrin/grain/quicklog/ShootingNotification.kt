package io.github.wladikrin.grain.quicklog

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.text.format.DateFormat
import io.github.wladikrin.grain.MainActivity
import io.github.wladikrin.grain.R
import java.util.Date

/**
 * The roll notification while Shooting is on: silent, ongoing, with Log, Undo and Stop. The
 * lock-screen version shows the count and settings only, never the film or a place.
 */
object ShootingNotification {
    private const val CHANNEL = "shooting"
    private const val ID = 1

    fun update(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val v = QuickLogger.state(context)
        val m = v.mirror
        val roll = v.roll
        val off = QuickLogStore(context).shootingOff()
        if (m == null || roll == null || !m.shooting || off || !allowed(context)) {
            nm.cancel(ID)
            return
        }
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Shooting", NotificationManager.IMPORTANCE_LOW).apply {
                description = "The active roll, with Log and Undo, while Shooting is on"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
        val next = v.nextLabel ?: return
        val last = v.lastLogged?.let { it to DateFormat.getTimeFormat(context).format(Date(it.atMs)) }
        val title = QuickLogText.title(roll, next, last)
        val text = QuickLogText.text(roll, next, v.next, last)
        val actions = buildList {
            add(action(context, "Log", QuickLogReceiver.LOG))
            if (v.canUndo) add(action(context, "Undo", QuickLogReceiver.UNDO))
            add(action(context, "Stop", QuickLogReceiver.STOP))
        }
        // Public, so its buttons work on the lock screen even with "hide sensitive content" (Android
        // draws a private notification's public version there without buttons); it holds nothing
        // private: no film, camera or place.
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_quicklog)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_STATUS)
            .setContentIntent(openApp(context))
            .setDeleteIntent(QuickLogReceiver.pending(context, QuickLogReceiver.DISMISSED))
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .also { b -> actions.forEach { b.addAction(it) } }
            .build()
        nm.notify(ID, notification)
    }

    private fun allowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun action(context: Context, label: String, what: String) =
        Notification.Action.Builder(
            Icon.createWithResource(context, R.drawable.ic_quicklog),
            label,
            QuickLogReceiver.pending(context, what),
        ).build()

    fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
