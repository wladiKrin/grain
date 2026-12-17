import 'dart:convert';
import 'dart:io';

import 'package:flutter_test/flutter_test.dart';
import 'package:grain/gear/gear_controller.dart';
import 'package:grain/quicklog/quicklog_channel.dart';
import 'package:grain/quicklog/quicklog_sync.dart';
import 'package:grain/rolls/model.dart';
import 'package:grain/rolls/roll_controller.dart';
import 'package:grain/rolls/snapshot_store.dart';
import 'package:grain/settings/settings.dart';

import '../support/gear_fixtures.dart';

/// Records mirrors and serves queued lines.
class FakeQuickLogChannel implements QuickLogChannel {
  final mirrors = <Map<String, Object?>>[];
  final queue = <String>[];
  bool shootingOff = false;
  @override
  void Function()? onQueueChanged;

  @override
  Future<void> writeMirror(Map<String, Object?> m) async =>
      mirrors.add(jsonDecode(jsonEncode(m)) as Map<String, Object?>);

  @override
  Future<bool> takeShootingOff() async {
    final v = shootingOff;
    shootingOff = false;
    return v;
  }

  int failReads = 0;

  @override
  Future<List<String>> readQueue() async {
    if (failReads > 0) {
      failReads--;
      throw StateError('channel down');
    }
    return [...queue];
  }

  @override
  Future<void> ackQueue(int count) async => queue.removeRange(0, count);
}

String addLine(String id, String rollId) => jsonEncode({
  'op': 'add',
  'id': id,
  'rollId': rollId,
  'takenAtMs': 1765809125000,
  'utcOffsetMinutes': 60,
  'iso': 400,
  'settings': {'aperture': 8, 'shutter': '1/125', 'exposureTime': 0.008},
});

void main() {
  late Directory tmp;
  late Settings settings;
  late GearController gear;
  late RollController rolls;
  late FakeQuickLogChannel channel;
  late List<int> dropped;
  late QuickLogSync sync;
  final body = libBody('canon-a1');

  Future<Roll> start() => rolls.startRoll(
    filmStock: 'HP5',
    filmType: FilmType.bwNeg,
    boxIso: 400,
    pushThirds: 0,
    body: body,
    size: 36,
    startFrame: StartFrame.one,
  );

  setUp(() async {
    tmp = Directory.systemTemp.createTempSync('grain_sync');
    settings = Settings.inMemory();
    gear = GearController.inMemory(library: fixtureLibrary());
    await gear.load();
    rolls = RollController.inMemory(
      settings: settings,
      snapshots: SnapshotStore(tmp),
    );
    await rolls.load();
    channel = FakeQuickLogChannel();
    dropped = [];
    sync = QuickLogSync(
      rolls: rolls,
      gear: gear,
      settings: settings,
      channel: channel,
      onDropped: dropped.add,
    );
  });
  tearDown(() {
    sync.dispose();
    tmp.deleteSync(recursive: true);
  });

  test('drain applies queued adds', () async {
    final r = await start();
    channel.queue.addAll([addLine('q1', r.id), addLine('q2', r.id)]);
    await sync.drain();
    expect(rolls.activeFrames.map((f) => f.id), ['q1', 'q2']);
    expect(channel.queue, isEmpty);
  });

  test('mirror is written on start and after a log', () async {
    final r = await start();
    sync.start();
    await pumpEventQueue();
    expect((channel.mirrors.last['roll']! as Map)['id'], r.id);
    expect((channel.mirrors.last['roll']! as Map)['nextNumber'], 1);
    await rolls.logFrame(const Exposure(aperture: 4));
    await pumpEventQueue();
    expect((channel.mirrors.last['roll']! as Map)['nextNumber'], 2);
    expect((channel.mirrors.last['next']! as Map)['aperture'], 4.0);
  });

  test('the same mirror is not written twice', () async {
    await start();
    sync.start();
    await pumpEventQueue();
    final n = channel.mirrors.length;
    await settings.setHaptics(false);
    await pumpEventQueue();
    expect(channel.mirrors, hasLength(n));
  });

  test('shooting follows the setting for the active roll', () async {
    final r = await start();
    sync.start();
    await settings.setShootingRollId(r.id);
    await pumpEventQueue();
    expect(channel.mirrors.last['shooting'], isTrue);
  });

  test('shooting is cleared when the roll is finished', () async {
    final r = await start();
    sync.start();
    await settings.setShootingRollId(r.id);
    await rolls.finishRoll(r.id);
    await pumpEventQueue();
    expect(settings.shootingRollId, isNull);
    expect(channel.mirrors.last['shooting'], isFalse);
    expect(channel.mirrors.last['roll'], isNull);
  });

  test('the mirror and Shooting follow the current roll', () async {
    final a = await start();
    final b = await rolls.startRoll(
      filmStock: 'Portra 400',
      filmType: FilmType.colorNeg,
      boxIso: 400,
      pushThirds: 0,
      body: libBody('canon-ae1'),
      size: 36,
      startFrame: StartFrame.one,
    );
    sync.start();
    await settings.setShootingRollId(b.id);
    await pumpEventQueue();
    expect((channel.mirrors.last['roll']! as Map)['id'], b.id);
    rolls.selectCamera(body.id);
    await pumpEventQueue();
    expect(settings.shootingRollId, a.id);
    expect((channel.mirrors.last['roll']! as Map)['id'], a.id);
    expect(channel.mirrors.last['shooting'], isTrue);
    // A camera without a roll: nothing to log to, the notification goes,
    // but Shooting stays with the roll (it may be continued there).
    rolls.selectCamera('nikon-fm2');
    await pumpEventQueue();
    expect(settings.shootingRollId, a.id);
    expect(channel.mirrors.last['roll'], isNull);
    expect(channel.mirrors.last['shooting'], isFalse);
    await rolls.continueRoll(a.id, libBody('nikon-fm2'));
    await pumpEventQueue();
    expect(settings.shootingRollId, a.id);
    expect((channel.mirrors.last['roll']! as Map)['id'], a.id);
    expect(channel.mirrors.last['shooting'], isTrue);
  });

  test(
    'Stop in the notification turns Shooting off on the next drain',
    () async {
      final r = await start();
      sync.start();
      await settings.setShootingRollId(r.id);
      channel.shootingOff = true;
      await sync.drain();
      expect(settings.shootingRollId, isNull);
      await pumpEventQueue();
      expect(channel.mirrors.last['shooting'], isFalse);
    },
  );

  test('a failed drain keeps the lines and later drains still work', () async {
    final r = await start();
    channel.queue.add(addLine('q1', r.id));
    channel.failReads = 1;
    await sync.drain();
    expect(rolls.activeFrames, isEmpty);
    expect(channel.queue, hasLength(1));
    await sync.drain();
    expect(rolls.activeFrames.single.id, 'q1');
    expect(channel.queue, isEmpty);
  });

  test('dropped adds are reported', () async {
    final r = await start();
    await rolls.deleteRoll(r.id);
    channel.queue.add(addLine('q1', r.id));
    await sync.drain();
    expect(dropped, [1]);
  });

  test('queueChanged drains', () async {
    final r = await start();
    sync.start();
    channel.queue.add(addLine('q1', r.id));
    channel.onQueueChanged!();
    await pumpEventQueue();
    expect(rolls.activeFrames.single.id, 'q1');
  });

  test('the mirror lists the roll camera favourite lenses', () async {
    final lens = gear.lensesFor(body.mount).first;
    await gear.toggleFavorite(lens);
    await start();
    sync.start();
    await pumpEventQueue();
    final lenses = channel.mirrors.last['lenses']! as List;
    expect((lenses.first as Map)['id'], lens.id);
  });

  test(
    'without favourites the mirror lists every lens for the camera',
    () async {
      await start();
      sync.start();
      await pumpEventQueue();
      final ids = [
        for (final l in channel.mirrors.last['lenses']! as List)
          (l as Map)['id'],
      ];
      expect(ids, [for (final l in gear.lensesFor(body.mount)) l.id]);
      // The first frame's lens stays the app's choice, not the first listed.
      expect((channel.mirrors.last['next']! as Map)['lensId'], isNull);
    },
  );
}
