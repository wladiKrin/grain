package io.github.wladikrin.grain.quicklog

import android.content.Context
import android.os.Handler
import android.os.Looper
import io.github.wladikrin.grain.location.LocationFetcher
import java.util.TimeZone
import java.util.UUID

/** Logs, undoes and steps for the notification, widgets, tile and shortcut. Main thread. */
object QuickLogger {
    /** Set by [QuickLogPlugin] while the app runs: tells it to apply the queue now. */
    @Volatile var queueChanged: (() -> Unit)? = null

    /** What the surfaces show. [lastLogged] is the last quick-logged frame while it can be undone. */
    data class View(
        val mirror: Mirror?,
        val nextLabel: String?,
        val logged: Int?,
        val next: Next,
        val canUndo: Boolean,
        val lastLogged: QuickLogStore.Last?,
    ) {
        val roll: RollInfo? get() = mirror?.roll
    }

    private val blank = Next(null, null, null, null, null, null, null, null)

    fun state(context: Context): View {
        val store = QuickLogStore(context)
        val m = store.mirror() ?: return View(null, null, null, blank, false, null)
        val ops = store.ops()
        val last = store.last()
        val canUndo = QuickLogCore.canUndo(m, ops, last?.id)
        return View(
            mirror = m,
            nextLabel = QuickLogCore.nextNumber(m, ops)?.let(QuickLogCore::frameLabel),
            logged = QuickLogCore.loggedCount(m, ops),
            next = QuickLogCore.effectiveNext(m, ops, store.override()),
            canUndo = canUndo,
            lastLogged = if (canUndo) last else null,
        )
    }

    /** Logs the next frame; returns its label, or null without a roll. [visible]: from a Grain screen in view. */
    fun log(context: Context, visible: Boolean): String? {
        val store = QuickLogStore(context)
        val m = store.mirror() ?: return null
        val roll = m.roll ?: return null
        val ops = store.ops()
        val number = QuickLogCore.nextNumber(m, ops) ?: return null
        val now = System.currentTimeMillis()
        val add = Add(
            id = UUID.randomUUID().toString(),
            rollId = roll.id,
            takenAtMs = now,
            utcOffsetMinutes = TimeZone.getDefault().getOffset(now) / 60_000,
            iso = roll.iso,
            settings = QuickLogCore.effectiveNext(m, ops, store.override()),
        )
        store.append(add)
        val label = QuickLogCore.frameLabel(number)
        store.setLast(QuickLogStore.Last(add.id, label, now))
        store.setOverride(null)
        changed(context)
        locate(context, add.id, m, visible)
        return label
    }

    fun undo(context: Context) {
        val store = QuickLogStore(context)
        val m = store.mirror() ?: return
        val last = store.last() ?: return
        if (!QuickLogCore.canUndo(m, store.ops(), last.id)) return
        store.append(Remove(last.id))
        store.setLast(null)
        store.setOverride(null)
        changed(context)
    }

    /** [what]: `aperture`, `shutter` or `lens`; [dir]: -1 or 1 (ignored for the lens). */
    fun step(context: Context, what: String, dir: Int) {
        val store = QuickLogStore(context)
        val m = store.mirror() ?: return
        val roll = m.roll ?: return
        val ops = store.ops()
        val n = QuickLogCore.effectiveNext(m, ops, store.override())
        val stepped = when (what) {
            "aperture" -> QuickLogCore.stepAperture(m, n, dir)
            "shutter" -> QuickLogCore.stepShutter(m, n, dir)
            "lens" -> QuickLogCore.cycleLens(m, n)
            else -> return
        }
        store.setOverride(Override(roll.id, QuickLogCore.lastFrameId(m, ops), stepped))
        Surfaces.refresh(context)
    }

    /** A fix for [id], queued for the app whenever it arrives. */
    fun fixArrived(context: Context, id: String, lat: Double, lon: Double, accuracy: Float?) {
        QuickLogStore(context).append(Fix(id, lat, lon, accuracy))
        notifyApp()
    }

    /** A recent or fresh fix only: a 30-minute-old one could put the frame far off. */
    private fun locate(context: Context, id: String, m: Mirror, visible: Boolean) {
        val app = context.applicationContext
        val fetcher = LocationFetcher(app)
        when (QuickLogCore.locate(m.saveLocation, fetcher.granted(), visible)) {
            Locate.NONE -> {}
            Locate.SERVICE -> FixService.start(app, id)
            Locate.DIRECT -> fetcher.fetch(FIX_TIMEOUT_MS, allowStale = false) { fix ->
                if (fix != null) fixArrived(app, id, fix.lat, fix.lon, fix.accuracy)
            }
        }
    }

    private fun changed(context: Context) {
        Surfaces.refresh(context)
        notifyApp()
    }

    /** Tells the running app (if any) to apply the queue and the Stop flag now. */
    fun notifyApp() {
        queueChanged?.let { f -> main.post { f() } }
    }

    private val main = Handler(Looper.getMainLooper())

    const val FIX_TIMEOUT_MS = 10_000L
}
