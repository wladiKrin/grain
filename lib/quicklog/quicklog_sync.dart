import 'dart:async';
import 'dart:convert';

import 'package:flutter/foundation.dart';

import '../gear/gear_controller.dart';
import '../gear/model.dart';
import '../rolls/roll_controller.dart';
import '../settings/settings.dart';
import 'mirror.dart';
import 'queue.dart';
import 'quicklog_channel.dart';

/// Keeps the native quick-log side in step with the app: writes the mirror
/// of the current roll (the one in the selected camera) whenever it, the
/// gear or the settings change, and applies the native queue on [drain].
class QuickLogSync {
  QuickLogSync({
    required this._rolls,
    required this._gear,
    required this._settings,
    required this._channel,
    this.onDropped,
  });

  final RollController _rolls;
  final GearController _gear;
  final Settings _settings;
  final QuickLogChannel _channel;

  /// Told how many queued frames were for a roll that no longer exists.
  void Function(int dropped)? onDropped;

  String? _written;
  Future<void> _draining = Future.value();
  bool _started = false;

  /// Applies the queued quick logs (and a Stop from the notification), one
  /// drain after another. Lines are dropped from the native queue only after
  /// their frames are saved, so a failure loses nothing: the next drain
  /// applies them again (adds are skipped by id). A failure never stops
  /// later drains.
  Future<void> drain() => _draining = _draining.then((_) async {
    try {
      if (await _channel.takeShootingOff()) {
        await _settings.setShootingRollId(null);
      }
      final lines = await _channel.readQueue();
      if (lines.isEmpty) return;
      final dropped = await _rolls.applyQuickLog(parseQueue(lines));
      await _channel.ackQueue(lines.length);
      if (dropped > 0) onDropped?.call(dropped);
    } on Object catch (e, s) {
      FlutterError.reportError(
        FlutterErrorDetails(exception: e, stack: s, library: 'quick log'),
      );
    }
  });

  void start() {
    if (_started) return;
    _started = true;
    _rolls.addListener(_changed);
    _gear.addListener(_changed);
    _settings.addListener(_changed);
    _channel.onQueueChanged = () => unawaited(drain());
    _changed();
  }

  void dispose() {
    if (!_started) return;
    _rolls.removeListener(_changed);
    _gear.removeListener(_changed);
    _settings.removeListener(_changed);
    _channel.onQueueChanged = null;
  }

  void _changed() {
    final roll = _rolls.active;
    final shooting = _settings.shootingRollId;
    if (shooting != null && shooting != roll?.id) {
      final loaded = _rolls.loaded.any((r) => r.id == shooting);
      // Finished or deleted: Shooting ends. Another loaded roll became
      // current: Shooting moves to it. The settings listener writes the
      // mirror. With no roll in the camera Shooting stays with its roll (the
      // roll may be continued there); the notification waits meanwhile.
      if (!loaded || roll != null) {
        unawaited(_settings.setShootingRollId(loaded ? roll!.id : null));
        return;
      }
    }
    final body = roll?.bodyId == null ? null : _gear.bodyById(roll!.bodyId!);
    final favourites = body == null
        ? const <Lens>[]
        : _gear.favoriteLensesFor(body.mount);
    final m = buildMirror(
      roll: roll,
      frames: _rolls.activeFrames,
      body: body,
      favouriteLenses: favourites,
      // No favourites: the widget cycles every lens for the camera.
      cycleLenses: favourites.isEmpty && body != null
          ? _gear.lensesFor(body.mount)
          : favourites,
      saveLocation: _settings.location,
      shooting: roll != null && shooting == roll.id,
      lensById: _gear.lensById,
    );
    final json = jsonEncode(m);
    if (json == _written) return;
    _written = json;
    unawaited(_channel.writeMirror(m));
  }
}
