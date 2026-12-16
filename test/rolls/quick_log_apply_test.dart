import 'dart:io';

import 'package:flutter_test/flutter_test.dart';
import 'package:grain/gear/model.dart';
import 'package:grain/quicklog/next_settings.dart';
import 'package:grain/quicklog/queue.dart';
import 'package:grain/rolls/model.dart';
import 'package:grain/rolls/roll_controller.dart';
import 'package:grain/rolls/roll_repository.dart';
import 'package:grain/rolls/snapshot_store.dart';
import 'package:grain/settings/settings.dart';

const body = Body(
  id: 'a1',
  make: 'Canon',
  model: 'A-1',
  mount: 'FD',
  format: FilmFormat.f135,
  frames: 36,
  shutter: ['1/125'],
);

void main() {
  late Directory tmp;
  late MemoryRollRepository repo;
  late RollController rolls;
  var ids = 0;

  QuickAdd add(String id, String rollId, {double aperture = 8}) => QuickAdd(
    id: id,
    rollId: rollId,
    takenAt: DateTime(2026, 12, 15, 14, 32, 5),
    utcOffsetMinutes: 60,
    settings: NextSettings(
      aperture: aperture,
      shutter: '1/125',
      exposureTime: 1 / 125,
      lensId: 'l50',
      lensMake: 'Canon',
      lensName: 'FD 50mm f/1.8',
      focal: 50,
    ),
    iso: 400,
  );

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
    ids = 0;
    tmp = Directory.systemTemp.createTempSync('grain_quick');
    repo = MemoryRollRepository();
    rolls = RollController(
      repository: repo,
      snapshots: SnapshotStore(tmp),
      settings: Settings.inMemory(),
      now: () => DateTime.utc(2026, 12, 15, 13, 40),
      newId: () => 'id${ids++}',
    );
    await rolls.load();
  });
  tearDown(() => tmp.deleteSync(recursive: true));

  test('adds get the next numbers in order', () async {
    final r = await start();
    await rolls.logFrame(const Exposure(aperture: 4));
    final dropped = await rolls.applyQuickLog([
      add('q1', r.id),
      add('q2', r.id),
    ]);
    expect(dropped, 0);
    final fs = rolls.activeFrames;
    expect(fs.map((f) => f.number), [1, 2, 3]);
    expect(fs.map((f) => f.id).skip(1), ['q1', 'q2']);
    final q = fs[1];
    expect(q.takenAt, DateTime(2026, 12, 15, 14, 32, 5));
    expect(q.utcOffsetMinutes, 60);
    expect(q.bodyId, 'a1');
    expect(q.snapshot, isNull);
    expect(q.exposure, add('q1', r.id).settings.toExposure(400));
    expect((await repo.frames(r.id)).map((f) => f.id), [fs[0].id, 'q1', 'q2']);
  });

  test('the same add twice is one frame', () async {
    final r = await start();
    await rolls.applyQuickLog([add('q1', r.id)]);
    await rolls.applyQuickLog([add('q1', r.id), add('q1', r.id)]);
    expect(rolls.activeFrames.map((f) => f.id), ['q1']);
  });

  test('add then remove in one batch leaves nothing', () async {
    final r = await start();
    await rolls.applyQuickLog([add('q1', r.id), QuickRemove(id: 'q1')]);
    expect(rolls.activeFrames, isEmpty);
    expect(await repo.frames(r.id), isEmpty);
  });

  test('remove of a frame that is no longer last is ignored', () async {
    final r = await start();
    await rolls.applyQuickLog([add('q1', r.id)]);
    await rolls.logFrame(const Exposure(aperture: 4));
    await rolls.applyQuickLog([QuickRemove(id: 'q1')]);
    expect(rolls.activeFrames.first.id, 'q1');
    expect(rolls.activeFrames, hasLength(2));
  });

  test('remove of the last frame deletes it', () async {
    final r = await start();
    await rolls.applyQuickLog([add('q1', r.id), add('q2', r.id)]);
    await rolls.applyQuickLog([QuickRemove(id: 'q2')]);
    expect(rolls.activeFrames.map((f) => f.id), ['q1']);
    expect((await repo.frames(r.id)).map((f) => f.id), ['q1']);
  });

  test('fix after the add was applied earlier attaches', () async {
    final r = await start();
    await rolls.applyQuickLog([add('q1', r.id)]);
    const fix = GeoFix(latitude: 38.7, longitude: -9.1, accuracy: 10);
    await rolls.applyQuickLog([QuickFix(id: 'q1', fix: fix)]);
    expect(rolls.activeFrames.single.location, fix);
    await pumpEventQueue();
    expect((await repo.frames(r.id)).single.location, fix);
  });

  test('fix in the same batch as its add attaches', () async {
    final r = await start();
    const fix = GeoFix(latitude: 1, longitude: 2);
    await rolls.applyQuickLog([add('q1', r.id), QuickFix(id: 'q1', fix: fix)]);
    expect(rolls.activeFrames.single.location, fix);
  });

  test('add for a finished roll lands in it', () async {
    final a = await start();
    await start();
    await rolls.applyQuickLog([add('q1', a.id)]);
    expect((await rolls.framesOf(a.id)).map((f) => f.id), ['q1']);
    expect(rolls.activeFrames, isEmpty);
  });

  test('add for a deleted roll is dropped and counted', () async {
    final a = await start();
    await rolls.deleteRoll(a.id);
    expect(await rolls.applyQuickLog([add('q1', a.id), add('q2', a.id)]), 2);
    expect(await repo.frames(a.id), isEmpty);
  });

  test('numbers follow an insert made since the native side counted', () async {
    final r = await start();
    await rolls.logFrame(const Exposure(aperture: 4));
    await rolls.insertBlank(r.id, 0);
    await rolls.applyQuickLog([add('q1', r.id)]);
    expect(rolls.activeFrames.map((f) => f.number), [1, 2, 3]);
    expect(rolls.activeFrames.last.id, 'q1');
  });
}
