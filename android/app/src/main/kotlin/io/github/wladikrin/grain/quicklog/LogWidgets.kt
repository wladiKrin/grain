package io.github.wladikrin.grain.quicklog

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.text.format.DateFormat
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import io.github.wladikrin.grain.R
import java.util.Date

/** Quick log, small (4×1): the roll, the next frame with its settings, and Log; one cell: only Log. */
class LogWidgetSmall : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        LogWidgets.render(context, manager, ids, large = false)
}

/**
 * Quick log, large: also the lens chip, aperture and shutter steppers, status and Undo, in three
 * layouts by size (compact, default, tall).
 */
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

    /**
     * Each layout with the smallest size (dp) its content needs: Android shows the largest one that
     * fits the widget, so controls never overlap. Before Android 12, the default layout only.
     */
    private val smallSizes = listOf(
        R.layout.quicklog_widget_small_tiny to SizeF(40f, 40f),
        R.layout.quicklog_widget_small to SizeF(200f, 40f),
    )
    private val largeSizes = listOf(
        R.layout.quicklog_widget_large_compact to SizeF(250f, 185f),
        R.layout.quicklog_widget_large to SizeF(250f, 250f),
        R.layout.quicklog_widget_large_tall to SizeF(250f, 320f),
    )

    fun render(context: Context, manager: AppWidgetManager, ids: IntArray, large: Boolean) {
        if (ids.isEmpty()) return
        val sizes = if (large) largeSizes else smallSizes
        val views = if (Build.VERSION.SDK_INT >= 31) {
            RemoteViews(sizes.associate { (layout, size) -> size to views(context, layout) })
        } else {
            views(context, if (large) R.layout.quicklog_widget_large else R.layout.quicklog_widget_small)
        }
        for (id in ids) manager.updateAppWidget(id, views)
    }

    private fun views(context: Context, layout: Int): RemoteViews {
        val rv = RemoteViews(context.packageName, layout)
        val large = layout in largeSizes.map { it.first }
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
        rv.setOnClickPendingIntent(R.id.ql_log, QuickLogReceiver.pending(context, QuickLogReceiver.LOG))
        if (layout == R.layout.quicklog_widget_small_tiny) {
            rv.setTextViewText(R.id.ql_log, QuickLogText.tinyLog(next))
            rv.setContentDescription(R.id.ql_log, QuickLogText.logButton(next))
            return rv
        }
        if (!large) {
            rv.setTextViewText(R.id.ql_roll, QuickLogText.rollTitle(roll))
            rv.setTextViewText(R.id.ql_settings, QuickLogText.nextLine(roll, next, v.next))
            rv.setContentDescription(R.id.ql_log, QuickLogText.logButton(next))
            return rv
        }
        val m = v.mirror!!
        val last = v.lastLogged?.let { it to DateFormat.getTimeFormat(context).format(Date(it.atMs)) }
        rv.setTextViewText(R.id.ql_roll, QuickLogText.rollTitle(roll))
        rv.setTextViewText(R.id.ql_camera, roll.camera)
        rv.setTextViewText(R.id.ql_count, QuickLogText.loggedCount(roll, v.logged ?: 0))
        rv.setTextViewText(R.id.ql_log, QuickLogText.logButton(next))
        rv.setTextViewText(R.id.ql_aperture, v.next.apertureLabel ?: "–")
        rv.setTextViewText(R.id.ql_shutter, v.next.shutter ?: "–")
        rv.setTextViewText(R.id.ql_status, QuickLogText.status(roll, last))
        rv.setTextViewText(R.id.ql_info, QuickLogText.info(roll, v.logged ?: 0))
        if (m.lenses.isEmpty()) {
            rv.setViewVisibility(R.id.ql_lens, View.GONE)
        } else {
            rv.setViewVisibility(R.id.ql_lens, View.VISIBLE)
            rv.setTextViewText(R.id.ql_lens, (v.next.lensName ?: "No lens") + "  ↻")
            rv.setContentDescription(R.id.ql_lens, "Lens ${v.next.lensName ?: "none"}, tap for the next lens")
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
