package io.github.wladikrin.grain.quicklog

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.wladikrin.grain.MainActivity
import io.github.wladikrin.grain.R

/** Quick Settings tile "Log frame": logs in one tap, also from the lock screen without unlocking. */
class LogTileService : TileService() {
    override fun onStartListening() = draw()

    override fun onClick() {
        if (QuickLogger.state(this).roll == null) {
            openApp()
            return
        }
        QuickLogger.log(this, locked = isLocked)
        draw()
    }

    private fun draw() {
        val tile = qsTile ?: return
        val v = QuickLogger.state(this)
        val roll = v.roll
        val next = v.nextLabel
        tile.icon = Icon.createWithResource(this, R.drawable.ic_quicklog)
        tile.label = getString(R.string.ql_tile)
        if (roll == null || next == null) {
            tile.state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= 29) tile.subtitle = getString(R.string.ql_no_roll)
        } else {
            tile.state = Tile.STATE_ACTIVE
            if (Build.VERSION.SDK_INT >= 29) {
                tile.subtitle = v.lastLogged?.let { "Frame ${it.label} logged" } ?: QuickLogText.compactTitle(roll, next)
            }
        }
        tile.updateTile()
    }

    @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE),
            )
        } else {
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        /** Asks the system to redraw the tile. */
        fun refresh(context: Context) {
            try {
                requestListeningState(context, ComponentName(context, LogTileService::class.java))
            } catch (_: Exception) {
                // Not added to Quick Settings, or the system refuses: nothing to redraw.
            }
        }
    }
}
