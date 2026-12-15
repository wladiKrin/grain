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

  /// Whether Shooting was stopped from the notification since the last
  /// call; the native flag is cleared.
  Future<bool> takeShootingOff() async {
    try {
      return await _channel.invokeMethod<bool>('takeShootingOff') ?? false;
    } on MissingPluginException {
      return false;
    }
  }

  /// The queued lines, oldest first; they stay queued until [ackQueue].
  Future<List<String>> readQueue() async {
    try {
      return await _channel.invokeListMethod<String>('readQueue') ?? const [];
    } on MissingPluginException {
      return const [];
    }
  }

  /// Drops the first [count] queued lines, once they are applied and saved.
  Future<void> ackQueue(int count) async {
    try {
      await _channel.invokeMethod<void>('ackQueue', {'count': count});
    } on MissingPluginException {
      // Tests and platforms without the native side.
    }
  }
}
