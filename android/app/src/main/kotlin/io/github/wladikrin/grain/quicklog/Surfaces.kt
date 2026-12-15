package io.github.wladikrin.grain.quicklog

import android.content.Context

/** Redraws everything that shows the quick-log state: notification, widgets and tile. */
object Surfaces {
    fun refresh(context: Context) {
        val app = context.applicationContext
        ShootingNotification.update(app)
        LogWidgets.refresh(app)
        LogTileService.refresh(app)
    }
}
