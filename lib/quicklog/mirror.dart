import '../exposure/scales.dart';
import '../gear/gear_scales.dart';
import '../gear/model.dart';
import '../rolls/model.dart';
import '../rolls/numbering.dart' as numbering;
import 'next_settings.dart';

/// The active roll as the native quick-log side reads it (version 1): the
/// next number, the next settings and the values the widget's steppers may
/// take. The native side never computes gear scales itself.
Map<String, Object?> buildMirror({
  required Roll? roll,
  required List<Frame> frames,
  required Body? body,
  required List<Lens> favouriteLenses,
  required bool saveLocation,
  required bool shooting,
  required bool lockScreenLocation,
  Lens? Function(String id)? lensById,
}) {
  final flags = {
    'saveLocation': saveLocation,
    'shooting': shooting,
    'lockScreenLocation': lockScreenLocation,
  };
  if (roll == null) {
    return {
      'v': 1,
      'roll': null,
      ...flags,
      'next': const NextSettings().toJson(),
      'shutters': const [],
      'lenses': const [],
    };
  }
  final next = baselineFor(frames, favouriteLenses: favouriteLenses);
  final nextLens = _known(next.lensId, favouriteLenses, lensById);
  final lenses = [
    if (nextLens != null && !favouriteLenses.any((l) => l.id == nextLens.id))
      nextLens,
    ...favouriteLenses,
  ];
  final shutters = (scalesFor(
    GearSetup(body: body),
  ).shutters).where((s) => s.label != 'B' && s.label != 'T');
  return {
    'v': 1,
    'roll': {
      'id': roll.id,
      'number': roll.number,
      'film': roll.filmStock,
      'camera': roll.bodyName,
      'size': roll.size,
      'nextNumber': numbering.nextNumber(roll, frames),
      'iso': roll.exposedIso,
      'lastFrameId': frames.lastOrNull?.id,
    },
    ...flags,
    'next': next.toJson(),
    'shutters': [
      for (final s in shutters)
        {'label': s.label, 'seconds': nominalValue(s.label)},
    ],
    'lenses': [
      for (final l in lenses)
        _lens(
          body,
          l,
          l.id == next.lensId && next.focal != null ? next.focal! : l.focalMin,
        ),
    ],
  };
}

/// The lens the next settings name: a favourite, else what [lensById]
/// finds (a deleted profile gives null, and the widget then offers only the
/// favourites).
Lens? _known(
  String? id,
  List<Lens> favourites,
  Lens? Function(String id)? lensById,
) {
  if (id == null) return null;
  for (final l in favourites) {
    if (l.id == id) return l;
  }
  return lensById?.call(id);
}

Map<String, Object?> _lens(Body? body, Lens l, double focal) => {
  'id': l.id,
  'make': l.make,
  'name': l.name,
  'focal': focal,
  'apertures': [
    for (final a in scalesFor(
      GearSetup(body: body, lens: l, focal: focal),
    ).apertures)
      {'label': 'f/${a.label}', 'value': nominalValue(a.label)},
  ],
};
