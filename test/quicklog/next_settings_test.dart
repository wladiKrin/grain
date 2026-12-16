import 'package:flutter_test/flutter_test.dart';
import 'package:grain/quicklog/next_settings.dart';
import 'package:grain/rolls/model.dart';

import '../rolls/support.dart';
import '../support/gear_fixtures.dart';

void main() {
  test('baseline from the last frame', () {
    final fs = frames([1, 2]);
    final last = fs[1].copyWith(
      exposure: const Exposure(
        aperture: 8,
        shutter: '1/125',
        exposureTime: 1 / 125,
        iso: 50,
        lensId: 'l105',
        lensMake: 'Pentax',
        lensName: 'SMC 105mm f/2.4',
        focal: 105,
        meteredEv: 12,
      ),
    );
    final n = baselineFor([fs[0], last], favouriteLenses: const []);
    expect(
      n,
      const NextSettings(
        aperture: 8,
        shutter: '1/125',
        exposureTime: 1 / 125,
        lensId: 'l105',
        lensMake: 'Pentax',
        lensName: 'SMC 105mm f/2.4',
        focal: 105,
      ),
    );
  });

  test('baseline with no frames takes the first favourite lens', () {
    final lens = libLens('pentax-67-105-2.4');
    final n = baselineFor(const [], favouriteLenses: [lens]);
    expect(n.aperture, isNull);
    expect(n.shutter, isNull);
    expect(n.exposureTime, isNull);
    expect(n.lensId, lens.id);
    expect(n.lensMake, lens.make);
    expect(n.lensName, lens.name);
    expect(n.focal, lens.focalMin);
  });

  test('baseline with no frames and no favourites is blank', () {
    expect(
      baselineFor(const [], favouriteLenses: const []),
      const NextSettings(),
    );
  });

  test('toExposure fills iso and leaves meter fields null', () {
    const n = NextSettings(
      aperture: 8,
      shutter: '1/125',
      exposureTime: 1 / 125,
      lensId: 'l',
      focal: 105,
    );
    final e = n.toExposure(50);
    expect(e.iso, 50);
    expect(e.aperture, 8);
    expect(e.shutter, '1/125');
    expect(e.exposureTime, 1 / 125);
    expect(e.lensId, 'l');
    expect(e.focal, 105);
    expect(e.mode, isNull);
    expect(e.meteredEv, isNull);
    expect(e.offset, isNull);
    expect(e.area, isNull);
  });

  test('json round trip', () {
    const full = NextSettings(
      aperture: 5.6,
      shutter: '1"',
      exposureTime: 1,
      lensId: 'l',
      lensMake: 'M',
      lensName: 'N',
      focal: 55,
    );
    expect(NextSettings.fromJson(full.toJson()), full);
    expect(
      NextSettings.fromJson(const NextSettings().toJson()),
      const NextSettings(),
    );
    expect(const NextSettings().toJson().keys, [
      'aperture',
      'shutter',
      'exposureTime',
      'lensId',
      'lensMake',
      'lensName',
      'focal',
    ]);
  });
}
