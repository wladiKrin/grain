import '../gear/model.dart';
import '../rolls/model.dart';

/// The settings the next quick-logged frame gets: the last frame's, until
/// the widget's steppers change them (native side).
class NextSettings {
  const NextSettings({
    this.aperture,
    this.shutter,
    this.exposureTime,
    this.lensId,
    this.lensMake,
    this.lensName,
    this.focal,
  });

  /// Nominal f-number.
  final double? aperture;

  /// Dial label, e.g. `1/125`.
  final String? shutter;

  /// Nominal seconds.
  final double? exposureTime;
  final String? lensId, lensMake, lensName;
  final double? focal;

  /// A frame's exposure without a reading, at the roll's [iso].
  Exposure toExposure(int iso) => Exposure(
    aperture: aperture,
    shutter: shutter,
    exposureTime: exposureTime,
    iso: iso,
    lensId: lensId,
    lensMake: lensMake,
    lensName: lensName,
    focal: focal,
  );

  Map<String, Object?> toJson() => {
    'aperture': aperture,
    'shutter': shutter,
    'exposureTime': exposureTime,
    'lensId': lensId,
    'lensMake': lensMake,
    'lensName': lensName,
    'focal': focal,
  };

  static NextSettings fromJson(Map<String, Object?> m) => NextSettings(
    aperture: (m['aperture'] as num?)?.toDouble(),
    shutter: m['shutter'] as String?,
    exposureTime: (m['exposureTime'] as num?)?.toDouble(),
    lensId: m['lensId'] as String?,
    lensMake: m['lensMake'] as String?,
    lensName: m['lensName'] as String?,
    focal: (m['focal'] as num?)?.toDouble(),
  );

  List<Object?> get _fields => [
    aperture,
    shutter,
    exposureTime,
    lensId,
    lensMake,
    lensName,
    focal,
  ];

  @override
  bool operator ==(Object other) =>
      other is NextSettings && _listEquals(other._fields, _fields);

  @override
  int get hashCode => Object.hashAll(_fields);
}

bool _listEquals(List<Object?> a, List<Object?> b) {
  for (var i = 0; i < a.length; i++) {
    if (a[i] != b[i]) return false;
  }
  return true;
}

/// The last frame's settings; with no frames, no aperture or shutter and the
/// first of [favouriteLenses] (the roll camera's favourites), if any.
NextSettings baselineFor(
  List<Frame> frames, {
  required List<Lens> favouriteLenses,
}) {
  if (frames.isNotEmpty) {
    final e = frames.last.exposure;
    return NextSettings(
      aperture: e.aperture,
      shutter: e.shutter,
      exposureTime: e.exposureTime,
      lensId: e.lensId,
      lensMake: e.lensMake,
      lensName: e.lensName,
      focal: e.focal,
    );
  }
  if (favouriteLenses.isEmpty) return const NextSettings();
  final l = favouriteLenses.first;
  return NextSettings(
    lensId: l.id,
    lensMake: l.make,
    lensName: l.name,
    focal: l.focalMin,
  );
}
