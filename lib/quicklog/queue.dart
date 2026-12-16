import 'dart:convert';

import '../rolls/ids.dart' as ids;
import '../rolls/model.dart';
import 'next_settings.dart';

/// One entry of the native quick-log queue, applied in order by
/// `RollController.applyQuickLog`.
sealed class QuickLogOp {
  const QuickLogOp(this.id);

  /// The frame's id.
  final String id;
}

/// A frame logged from the notification, widget, tile or shortcut.
final class QuickAdd extends QuickLogOp {
  const QuickAdd({
    required String id,
    required this.rollId,
    required this.takenAt,
    required this.utcOffsetMinutes,
    required this.settings,
    required this.iso,
  }) : super(id);

  final String rollId;
  final DateTime takenAt;
  final int utcOffsetMinutes;
  final NextSettings settings;
  final int iso;
}

/// A location that arrived after its frame was queued.
final class QuickFix extends QuickLogOp {
  const QuickFix({required String id, required this.fix}) : super(id);

  final GeoFix fix;
}

/// Undo of a quick-logged frame.
final class QuickRemove extends QuickLogOp {
  const QuickRemove({required String id}) : super(id);
}

/// One JSON object per line; malformed lines and unknown ops are skipped.
List<QuickLogOp> parseQueue(List<String> lines) => [
  for (final l in lines) ?_parse(l),
];

QuickLogOp? _parse(String line) {
  try {
    final m = jsonDecode(line);
    if (m is! Map<String, Object?>) return null;
    final id = m['id'] as String;
    switch (m['op']) {
      case 'add':
        return QuickAdd(
          id: id,
          rollId: m['rollId'] as String,
          takenAt: ids.atSecond(
            DateTime.fromMillisecondsSinceEpoch(m['takenAtMs'] as int),
          ),
          utcOffsetMinutes: m['utcOffsetMinutes'] as int,
          settings: NextSettings.fromJson(
            (m['settings'] as Map).cast<String, Object?>(),
          ),
          iso: m['iso'] as int,
        );
      case 'fix':
        return QuickFix(
          id: id,
          fix: GeoFix(
            latitude: (m['lat'] as num).toDouble(),
            longitude: (m['lon'] as num).toDouble(),
            accuracy: (m['accuracy'] as num?)?.toDouble(),
          ),
        );
      case 'remove':
        return QuickRemove(id: id);
    }
    return null;
  } on Object {
    return null;
  }
}
