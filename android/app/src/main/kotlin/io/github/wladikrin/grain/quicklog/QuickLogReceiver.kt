package io.github.wladikrin.grain.quicklog

import android.app.KeyguardManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Log, Undo, Stop and the widget steppers, from the notification and the widgets. */
class QuickLogReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            LOG -> QuickLogger.log(context, locked = locked(context))
            UNDO -> QuickLogger.undo(context)
            STEP -> QuickLogger.step(context, intent.getStringExtra(EXTRA_WHAT) ?: return, intent.getIntExtra(EXTRA_DIR, 1))
            STOP, DISMISSED -> {
                QuickLogStore(context).setShootingOff()
                Surfaces.refresh(context)
                QuickLogger.notifyApp()
            }
        }
    }

    companion object {
        const val LOG = "io.github.wladikrin.grain.quicklog.LOG"
        const val UNDO = "io.github.wladikrin.grain.quicklog.UNDO"
        const val STOP = "io.github.wladikrin.grain.quicklog.STOP"
        const val STEP = "io.github.wladikrin.grain.quicklog.STEP"
        const val DISMISSED = "io.github.wladikrin.grain.quicklog.DISMISSED"
        const val EXTRA_WHAT = "what"
        const val EXTRA_DIR = "dir"

        fun locked(context: Context): Boolean =
            context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true

        /** A distinct request code per action and step, so the PendingIntents don't replace each other. */
        fun pending(context: Context, action: String, what: String? = null, dir: Int = 0): PendingIntent {
            val i = Intent(context, QuickLogReceiver::class.java).setAction(action)
            if (what != null) i.putExtra(EXTRA_WHAT, what).putExtra(EXTRA_DIR, dir)
            return PendingIntent.getBroadcast(
                context,
                (action + what + dir).hashCode(),
                i,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
    }
}
