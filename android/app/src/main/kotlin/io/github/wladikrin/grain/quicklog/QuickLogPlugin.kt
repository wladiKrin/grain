package io.github.wladikrin.grain.quicklog

import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel

/**
 * `grain/quicklog` method channel: `writeMirror {json}` stores the app's mirror and redraws the
 * surfaces; `readQueue` returns the queued lines and `ackQueue {count}` drops the ones the app has saved; `takeShootingOff` says whether Stop
 * was pressed in the notification (the flag ends when a mirror with Shooting off arrives). Calls `queueChanged` on
 * the app when a quick log happens while it runs.
 */
class QuickLogPlugin : FlutterPlugin, MethodChannel.MethodCallHandler {
    private var channel: MethodChannel? = null
    private lateinit var store: QuickLogStore
    private lateinit var binding: FlutterPlugin.FlutterPluginBinding

    override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        this.binding = binding
        store = QuickLogStore(binding.applicationContext)
        val c = MethodChannel(binding.binaryMessenger, "grain/quicklog").also { it.setMethodCallHandler(this) }
        channel = c
        QuickLogger.queueChanged = { c.invokeMethod("queueChanged", null) }
    }

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        channel?.setMethodCallHandler(null)
        channel = null
        QuickLogger.queueChanged = null
    }

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "writeMirror" -> {
                val json = call.argument<String>("json")
                if (json == null) {
                    result.error("args", "json missing", null)
                    return
                }
                store.writeMirror(json)
                Surfaces.refresh(binding.applicationContext)
                result.success(null)
            }
            "readQueue" -> result.success(store.readQueue())
            "ackQueue" -> {
                store.ackQueue(call.argument<Int>("count") ?: 0)
                result.success(null)
            }
            "takeShootingOff" -> result.success(store.takeShootingOff())
            else -> result.notImplemented()
        }
    }
}
