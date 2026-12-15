package io.github.wladikrin.grain.quicklog

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.text.format.DateFormat
import android.view.View
import android.widget.RemoteViews
import io.github.wladikrin.grain.R
import java.util.Date

/** Quick log, small (4×1): the roll, the next frame with its settings, and Log. */
class LogWidgetSmall : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        LogWidgets.render(context, manager, ids, large = false)
}

/** Quick log, large: also the lens chip, aperture and shutter steppers, status and Undo. */
class LogWidgetLarge : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        LogWidgets.render(context, manager, ids, large = true)
}

object LogWidgets {
    fun refresh(context: Context) {
        val m = AppWidgetManager.getInstance(context) ?: return
        render(context, m, m.getAppWidgetIds(ComponentName(context, LogWidgetSmall::class.java)), large = false)
        render(context, m, m.getAppWidgetIds(ComponentName(context, LogWidgetLarge::class.java)), large = true)
    }

    fun render(context: Context, manager: AppWidgetManager, ids: IntArray, large: Boolean) {
        if (ids.isEmpty()) return
        val views = views(context, large)
        for (id in ids) manager.updateAppWidget(id, views)
    }

    private fun views(context: Context, large: Boolean): RemoteViews {
        val rv = RemoteViews(
            context.packageName,
            if (large) R.layout.quicklog_widget_large else R.layout.quicklog_widget_small,
        )
        val v = QuickLogger.state(context)
        val roll = v.roll
        val next = v.nextLabel
        val open = ShootingNotification.openApp(context)
        if (roll == null || next == null) {
            rv.setViewVisibility(R.id.ql_content, View.GONE)
            rv.setViewVisibility(R.id.ql_no_roll, View.VISIBLE)
            rv.setOnClickPendingIntent(R.id.ql_root, open)
            return rv
        }
        rv.setViewVisibility(R.id.ql_content, View.VISIBLE)
        rv.setViewVisibility(R.id.ql_no_roll, View.GONE)
        rv.setOnClickPendingIntent(R.id.ql_header, open)
        rv.setOnClickPendingIntent(R.id.ql_log, QuickLogReceiver.pending(context, QuickLogReceiver.LOG))
        if (!large) {
            rv.setTextViewText(R.id.ql_roll, QuickLogText.compactTitle(roll, next))
            rv.setTextViewText(R.id.ql_settings, QuickLogText.settings(v.next))
            rv.setContentDescription(R.id.ql_log, QuickLogText.logButton(next))
            return rv
        }
        val m = v.mirror!!
        val last = v.lastLogged?.let { it to DateFormat.getTimeFormat(context).format(Date(it.atMs)) }
        rv.setTextViewText(R.id.ql_roll, QuickLogText.rollTitle(roll))
        rv.setTextViewText(R.id.ql_camera, roll.camera)
        rv.setTextViewText(R.id.ql_count, QuickLogText.nextCount(roll, next))
        rv.setTextViewText(R.id.ql_log, QuickLogText.logButton(next))
        rv.setTextViewText(R.id.ql_aperture, v.next.apertureLabel ?: "–")
        rv.setTextViewText(R.id.ql_shutter, v.next.shutter ?: "–")
        rv.setTextViewText(R.id.ql_status, QuickLogText.status(roll, last))
        if (m.lenses.isEmpty()) {
            rv.setViewVisibility(R.id.ql_lens, View.GONE)
        } else {
            rv.setViewVisibility(R.id.ql_lens, View.VISIBLE)
            rv.setTextViewText(R.id.ql_lens, (v.next.lensName ?: "No lens") + "  ↻")
            rv.setContentDescription(R.id.ql_lens, "Lens ${v.next.lensName ?: "none"}, tap for the next favourite")
            rv.setOnClickPendingIntent(R.id.ql_lens, step(context, "lens", 1))
        }
        rv.setOnClickPendingIntent(R.id.ql_a_down, step(context, "aperture", -1))
        rv.setOnClickPendingIntent(R.id.ql_a_up, step(context, "aperture", 1))
        rv.setOnClickPendingIntent(R.id.ql_s_down, step(context, "shutter", 1))
        rv.setOnClickPendingIntent(R.id.ql_s_up, step(context, "shutter", -1))
        rv.setViewVisibility(R.id.ql_undo, if (v.canUndo) View.VISIBLE else View.GONE)
        rv.setOnClickPendingIntent(R.id.ql_undo, QuickLogReceiver.pending(context, QuickLogReceiver.UNDO))
        return rv
    }

    /**
     * The mirror lists apertures from wide open and shutter times from the shortest, so ‹ is -1
     * for the aperture (open up) and +1 for the shutter (longer).
     */
    private fun step(context: Context, what: String, dir: Int) =
        QuickLogReceiver.pending(context, QuickLogReceiver.STEP, what, dir)
}
