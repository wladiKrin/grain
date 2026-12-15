package io.github.wladikrin.grain.location

import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import io.github.wladikrin.grain.location.LocationPick.Fix

/**
 * `grain/location` method channel: `current {timeoutMs}` -> {latitude, longitude, accuracy?, timeMs}
 * or null; `error("denied")` without a location permission. The fix comes from [LocationFetcher].
 */
class LocationPlugin : FlutterPlugin, MethodChannel.MethodCallHandler {
    private lateinit var fetcher: LocationFetcher
    private var channel: MethodChannel? = null

    override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        fetcher = LocationFetcher(binding.applicationContext)
        channel = MethodChannel(binding.binaryMessenger, "grain/location").also { it.setMethodCallHandler(this) }
    }

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        channel?.setMethodCallHandler(null)
        channel = null
        fetcher.cancelAll()
    }

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "current" -> current((call.argument<Number>("timeoutMs") ?: 10_000).toLong(), result)
            else -> result.notImplemented()
        }
    }

    private fun current(timeoutMs: Long, result: MethodChannel.Result) {
        if (!fetcher.granted()) {
            result.error("denied", "Location permission not granted", null)
            return
        }
        fetcher.fetch(timeoutMs) { fix -> result.success(fix?.toMap()) }
    }

    private fun Fix.toMap(): Map<String, Any?> = mapOf(
        "latitude" to lat,
        "longitude" to lon,
        "accuracy" to accuracy?.toDouble(),
        "timeMs" to timeMs,
    )
}
