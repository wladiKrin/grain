import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:grain/gear/model.dart';
import 'package:grain/quicklog/mirror.dart';
import 'package:grain/quicklog/next_settings.dart';
import 'package:grain/rolls/model.dart';

import '../rolls/support.dart';
import '../support/gear_fixtures.dart';

void main() {
  final body = libBody('canon-a1');
  final f50 = libLens('canon-fd-50-1.8');
  final f135 = libLens('canon-fd-135-3.5');
  final zoom = libLens('canon-fd-35-70-3.5-4.5');

  Map<String, Object?> build({
    Roll? r,
    List<Frame> fs = const [],
    List<Lens> favourites = const [],
  }) => buildMirror(
    roll: r,
    frames: fs,
    body: body,
    favouriteLenses: favourites,
    saveLocation: true,
    shooting: false,
    lensById: (id) => {
      for (final l in [f50, f135, zoom]) l.id: l,
    }[id],
  );

  Frame withLens(Frame f, Lens l, {double? focal, double? aperture}) =>
      f.copyWith(
        exposure: Exposure(
          aperture: aperture,
          lensId: l.id,
          lensMake: l.make,
          lensName: l.name,
          focal: focal ?? l.focalMin,
        ),
      );

  List<Map<String, Object?>> lensesOf(Map<String, Object?> m) =>
      (m['lenses']! as List).cast<Map<String, Object?>>();

  List<String> labels(Object? steps) => [
    for (final s in (steps! as List).cast<Map<String, Object?>>())
      s['label']! as String,
  ];

  test('no roll gives roll null and empty scales', () {
    final m = buildMirror(
      roll: null,
      frames: const [],
      body: null,
      favouriteLenses: [f50],
      saveLocation: false,
      shooting: true,
    );
    expect(m['v'], 1);
    expect(m['roll'], isNull);
    expect(m['shutters'], isEmpty);
    expect(m['lenses'], isEmpty);
    expect(m['next'], const NextSettings().toJson());
    expect(m['saveLocation'], false);
    expect(m['shooting'], true);
    expect(m.containsKey('lockScreenLocation'), isFalse);
  });

  test('next number and last frame id follow the frames', () {
    final r00 = roll(startFrame: StartFrame.doubleZero, number: 3, size: 10);
    final empty = build(r: r00)['roll']! as Map<String, Object?>;
    expect(empty['nextNumber'], -1);
    expect(empty['lastFrameId'], isNull);
    expect(empty['frameCount'], 0);
    expect(empty['id'], 'r');
    expect(empty['number'], 3);
    expect(empty['size'], 10);
    expect(empty['film'], r00.filmStock);
    expect(empty['camera'], r00.bodyName);
    expect(empty['iso'], r00.exposedIso);

    final m =
        build(r: r00, fs: frames([-1, 0, 1]))['roll']! as Map<String, Object?>;
    expect(m['nextNumber'], 2);
    expect(m['lastFrameId'], 'f2');
    expect(m['frameCount'], 3);
  });

  test('shutters exclude B and T', () {
    final s = labels(build(r: roll())['shutters']);
    expect(s, isNotEmpty);
    expect(s, isNot(contains('B')));
    expect(s, isNot(contains('T')));
    expect(s, contains('1/125'));
    final m = (build(r: roll())['shutters']! as List).first as Map;
    expect(m.keys, ['label', 'seconds']);
  });

  test('lenses are favourites with their own aperture range', () {
    final ls = lensesOf(build(r: roll(), favourites: [f50, f135]));
    expect(ls.map((l) => l['id']), [f50.id, f135.id]);
    expect(labels(ls[1]['apertures']).first, 'f/3.5');
    expect(labels(ls[0]['apertures']).first, 'f/1.8');
    expect(ls[0]['focal'], 50.0);
    expect(ls[0].keys, ['id', 'make', 'name', 'focal', 'apertures']);
    final step = (ls[0]['apertures']! as List).first as Map;
    expect(step['value'], 1.8);
  });

  test('apertures without a lens are the app\'s third-stop scale', () {
    final m = build(r: roll());
    final a = labels(m['apertures']);
    expect(a, contains('f/8'));
    expect(a, contains('f/9'));
    expect(((m['apertures']! as List).first as Map).keys, ['label', 'value']);
  });

  test('a non-favourite lens in next comes first', () {
    final fs = [
      withLens(frames([1]).single, f135),
    ];
    final ls = lensesOf(build(r: roll(), fs: fs, favourites: [f50]));
    expect(ls.map((l) => l['id']), [f135.id, f50.id]);
  });

  test('zoom apertures at the next focal', () {
    final fs = [
      withLens(frames([1]).single, zoom, focal: 70),
    ];
    final ls = lensesOf(build(r: roll(), fs: fs, favourites: [zoom]));
    expect(ls, hasLength(1));
    expect(ls.single['focal'], 70.0);
    expect(labels(ls.single['apertures']).first, 'f/4.5');
  });

  test('next carries the last frame settings', () {
    final fs = [
      withLens(frames([1]).single, f50, aperture: 8),
    ];
    final m = build(r: roll(), fs: fs, favourites: [f50]);
    expect((m['next']! as Map)['aperture'], 8.0);
    expect((m['next']! as Map)['lensId'], f50.id);
  });

  test('the whole map is JSON-encodable', () {
    expect(
      () => jsonEncode(build(r: roll(), fs: frames([1, 2]), favourites: [f50])),
      returnsNormally,
    );
  });
}
