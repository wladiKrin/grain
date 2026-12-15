import 'package:flutter_test/flutter_test.dart';
import 'package:grain/quicklog/next_settings.dart';
import 'package:grain/quicklog/queue.dart';
import 'package:grain/rolls/model.dart';

void main() {
  test('parses each op kind', () {
    final ops = parseQueue([
      '{"op":"add","id":"a","rollId":"r","takenAtMs":1767225600000,'
          '"utcOffsetMinutes":60,"iso":50,"settings":{"aperture":8,'
          '"shutter":"1/125","exposureTime":0.008,"lensId":null,'
          '"lensMake":null,"lensName":null,"focal":null}}',
      '{"op":"fix","id":"a","lat":38.7,"lon":-9.1,"accuracy":12.5}',
      '{"op":"fix","id":"b","lat":1,"lon":2}',
      '{"op":"remove","id":"a"}',
    ]);
    expect(ops, hasLength(4));
    final add = ops[0] as QuickAdd;
    expect(add.id, 'a');
    expect(add.rollId, 'r');
    expect(add.utcOffsetMinutes, 60);
    expect(add.iso, 50);
    expect(
      add.settings,
      const NextSettings(aperture: 8, shutter: '1/125', exposureTime: 0.008),
    );
    final fix = ops[1] as QuickFix;
    expect(
      fix.fix,
      const GeoFix(latitude: 38.7, longitude: -9.1, accuracy: 12.5),
    );
    expect((ops[2] as QuickFix).fix.accuracy, isNull);
    expect((ops[3] as QuickRemove).id, 'a');
  });

  test('skips garbage and unknown op', () {
    final ops = parseQueue([
      '',
      'not json',
      '[]',
      '{"op":"teleport","id":"x"}',
      '{"op":"add","id":"a"}',
      '{"op":"remove","id":"ok"}',
    ]);
    expect(ops.single, isA<QuickRemove>());
  });

  test('takenAt is UTC and at the second, like logged frames', () {
    final add =
        parseQueue([
              '{"op":"add","id":"a","rollId":"r","takenAtMs":1767225600999,'
                  '"utcOffsetMinutes":0,"iso":400,"settings":{}}',
            ]).single
            as QuickAdd;
    expect(add.takenAt.isUtc, isTrue);
    expect(
      add.takenAt,
      DateTime.fromMillisecondsSinceEpoch(1767225600000, isUtc: true),
    );
  });
}
