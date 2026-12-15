import 'dart:convert';

import 'package:flutter/services.dart';

/// The native quick-log side (`grain/quicklog`): it keeps the mirror and the
/// queue; the app writes one and empties the other.
class QuickLogChannel {
  QuickLogChannel({MethodChannel? channel})
    : _channel = channel ?? const MethodChannel('grain/quicklog') {
    _channel.setMethodCallHandler((call) async {
      if (call.method == 'queueChanged') onQueueChanged?.call();
    });
  }

  final MethodChannel _channel;

  /// Called when the native side logged while the app runs.
  void Function()? onQueueChanged;

  Future<void> writeMirror(Map<String, Object?> m) async {
    try {
      await _channel.invokeMethod<void>('writeMirror', {'json': jsonEncode(m)});
    } on MissingPluginException {
      // Tests and platforms without the native side.
    }
  }

  /// The queued lines, oldest first; the native queue is empty afterwards.
  Future<List<String>> takeQueue() async {
    try {
      return await _channel.invokeListMethod<String>('takeQueue') ?? const [];
    } on MissingPluginException {
      return const [];
    }
  }
}
