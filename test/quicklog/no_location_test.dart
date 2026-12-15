import 'package:flutter_test/flutter_test.dart';
import 'package:grain/quicklog/no_location.dart';
import 'package:grain/rolls/model.dart';

import '../rolls/support.dart';

void main() {
  const here = GeoFix(latitude: 38.7, longitude: -9.1);

  test('none marked when no frame has a location', () {
    expect(framesMissingLocation(frames([1, 2, 3])), isEmpty);
  });

  test('only the missing ones are marked otherwise', () {
    final fs = frames([1, 2, 3]);
    final mixed = [fs[0].copyWith(location: () => here), fs[1], fs[2]];
    expect(framesMissingLocation(mixed), {'f1', 'f2'});
  });

  test('none marked when every frame has one', () {
    final fs = [
      for (final f in frames([1, 2])) f.copyWith(location: () => here),
    ];
    expect(framesMissingLocation(fs), isEmpty);
  });
}
