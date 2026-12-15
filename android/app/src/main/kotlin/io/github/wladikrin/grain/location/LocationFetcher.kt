package io.github.wladikrin.grain.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import io.github.wladikrin.grain.location.LocationPick.Fix

/**
 * One location fix from the platform LocationManager (no Play Services), for the
 * `grain/location` channel and for quick logs made outside the app. Everything runs on the
 * main thread.
 */
class LocationFetcher(private val context: Context) {
    private val handler = Handler(Looper.getMainLooper())

    /** Finishers (with null) of the fresh-fix requests in flight, run by [cancelAll]. */
    private val cancels = mutableSetOf<(Location?) -> Unit>()

    fun granted(): Boolean =
        granted(Manifest.permission.ACCESS_COARSE_LOCATION) || granted(Manifest.permission.ACCESS_FINE_LOCATION)

    private fun granted(p: String) =
        context.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    /**
     * A recent known fix at once, else a fresh one within [timeoutMs], else (with [allowStale]) a
     * known one up to 30 minutes old, else null. [done] runs exactly once.
     */
    fun fetch(timeoutMs: Long, allowStale: Boolean = true, done: (Fix?) -> Unit) {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            done(null)
            return
        }
        val now = System.currentTimeMillis()
        val known = lastKnown(lm)
        val recent = LocationPick.freshest(known.map { it.toFix() }, now, RECENT_MS)
        if (recent != null) {
            done(recent)
            return
        }
        val providers = freshProviders().filter { enabled(lm, it) }
        val answer = { fresh: Location? ->
            done(
                fresh?.toFix()
                    ?: if (allowStale) {
                        LocationPick.freshest(known.map { it.toFix() }, System.currentTimeMillis(), STALE_MS)
                    } else {
                        null
                    },
            )
        }
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        // Each provider gets what is left of the one timeout budget; a failure or an empty
        // answer moves on to the next enabled provider.
        fun attempt(i: Int) {
            val left = deadline - SystemClock.elapsedRealtime()
            if (i >= providers.size || left <= 0) return answer(null)
            requestFresh(lm, providers[i], left) { loc -> if (loc != null) answer(loc) else attempt(i + 1) }
        }
        attempt(0)
    }

    /** Ends every request in flight with null. */
    fun cancelAll() {
        cancels.toList().forEach { it(null) }
        cancels.clear()
    }

    private fun freshProviders(): List<String> = buildList {
        if (Build.VERSION.SDK_INT >= 31) add(LocationManager.FUSED_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        add(LocationManager.GPS_PROVIDER)
    }

    private fun enabled(lm: LocationManager, p: String) = try {
        lm.isProviderEnabled(p)
    } catch (_: Exception) {
        false
    }

    private fun lastKnown(lm: LocationManager): List<Location> {
        val providers = freshProviders() + LocationManager.PASSIVE_PROVIDER
        return providers.mapNotNull { p ->
            try {
                if (enabled(lm, p) || p == LocationManager.PASSIVE_PROVIDER) lm.getLastKnownLocation(p) else null
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    }

    /**
     * Delivers one fix, or null on timeout / failure / detach; [done] runs exactly once. Every
     * way out cancels the system request and the timeout.
     */
    @Suppress("DEPRECATION")
    private fun requestFresh(lm: LocationManager, provider: String, timeoutMs: Long, done: (Location?) -> Unit) {
        var finished = false
        var cancel: () -> Unit = {}
        lateinit var finishRef: (Location?) -> Unit
        val timeout = Runnable { finishRef(null) }
        finishRef = fun(loc: Location?) {
            if (finished) return
            finished = true
            handler.removeCallbacks(timeout)
            cancel()
            cancels.remove(finishRef)
            done(loc)
        }
        val finish = finishRef
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                val signal = CancellationSignal()
                cancel = { signal.cancel() }
                lm.getCurrentLocation(provider, signal, context.mainExecutor) { loc -> finish(loc) }
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) = finish(location)
                    override fun onProviderDisabled(p: String) = finish(null)
                    override fun onProviderEnabled(p: String) {}
                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
                }
                cancel = { lm.removeUpdates(listener) }
                lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            }
        } catch (_: SecurityException) {
            finish(null)
            return
        } catch (_: IllegalArgumentException) {
            finish(null)
            return
        }
        if (finished) return
        cancels.add(finish)
        handler.postDelayed(timeout, timeoutMs)
    }

    /** Time from the monotonic clock's age, so a skewed wall-clock stamp can't make it look new. */
    private fun Location.toFix() = Fix(
        latitude,
        longitude,
        if (hasAccuracy()) accuracy else null,
        System.currentTimeMillis() - (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos) / 1_000_000,
    )

    private companion object {
        const val RECENT_MS = 2 * 60_000L
        const val STALE_MS = 30 * 60_000L
    }
}
