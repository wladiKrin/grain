import 'package:flutter_test/flutter_test.dart';
import 'package:grain/gear/gear_controller.dart';
import 'package:grain/meter/meter_controller.dart';
import 'package:grain/meter/meter_screen.dart';
import 'package:grain/rolls/model.dart';
import 'package:grain/rolls/roll_controller.dart';
import 'package:grain/settings/settings.dart';
import 'package:grain/ui/haptics.dart';
import 'package:grain/ui/permissions.dart';
import 'package:grain/ui/theme.dart';
import 'package:material_ui/material_ui.dart';

import '../support/fake_source.dart';
import '../support/gear_fixtures.dart';
import '../support/rolls_fixtures.dart';

class _NoHaptics implements Haptics {
  @override
  void tick({required bool strong}) {}
}

void main() {
  late GearController gear;
  late MeterController c;
  late RollController rolls;
  late Settings settings;
  late int asked;
  late PermissionOutcome outcome;

  setUp(() {
    gear = GearController.inMemory(library: fixtureLibrary());
    c = MeterController(source: FakeMeterSource(), gear: gear.setup);
    settings = Settings.inMemory();
    rolls = inMemoryRolls(settings: settings);
    rolls.followGear(gear);
    asked = 0;
    outcome = PermissionOutcome.granted;
  });
  tearDown(() {
    rolls.dispose();
    c.dispose();
    gear.dispose();
  });

  Future<void> settle(WidgetTester t) async {
    await t.runAsync(() => Future<void>.delayed(Duration.zero));
    await t.pump();
  }

  Future<void> pumpScreen(WidgetTester t, {bool withSettings = true}) async {
    t.view.physicalSize = const Size(390, 844);
    t.view.devicePixelRatio = 1;
    addTearDown(t.view.reset);
    await t.pumpWidget(
      MaterialApp(
        theme: grainTheme(),
        home: MeterScreen(
          controller: c,
          rolls: rolls,
          gear: gear,
          haptics: _NoHaptics(),
          settings: withSettings ? settings : null,
          requestNotifications: () async {
            asked++;
            return outcome;
          },
        ),
      ),
    );
    await t.pump();
  }

  Future<Roll> startIn(WidgetTester t, String bodyId) => t
      .runAsync(() async {
        await gear.selectBody(libBody(bodyId));
        return rolls.startRoll(
          filmStock: 'Ilford HP5 Plus',
          filmType: FilmType.bwNeg,
          boxIso: 400,
          pushThirds: 0,
          body: libBody(bodyId),
          size: 36,
          startFrame: StartFrame.one,
        );
      })
      .then((r) => r!);

  Finder shooting() => find.bySemanticsLabel('Shooting');

  testWidgets('no roll in the camera, no Shooting button', (t) async {
    await pumpScreen(t);
    expect(shooting(), findsNothing);
  });

  testWidgets('one tap turns Shooting on for the current roll and off again', (
    t,
  ) async {
    final roll = await startIn(t, 'canon-a1');
    await pumpScreen(t);
    expect(shooting(), findsOneWidget);
    await t.tap(shooting());
    await settle(t);
    expect(asked, 1);
    expect(settings.shootingRollId, roll.id);
    expect(t.getSemantics(shooting()), isSemantics(isToggled: true));
    await t.tap(shooting());
    await settle(t);
    expect(settings.shootingRollId, isNull);
    expect(asked, 1);
  });

  testWidgets('refused permission leaves it off and says why', (t) async {
    outcome = PermissionOutcome.denied;
    await startIn(t, 'canon-a1');
    await pumpScreen(t);
    await t.tap(shooting());
    await settle(t);
    await t.pump();
    expect(settings.shootingRollId, isNull);
    expect(
      find.text('Grain needs the notification permission for this.'),
      findsOneWidget,
    );
  });

  testWidgets('it shows as off while Shooting is on for another roll', (
    t,
  ) async {
    final a = await startIn(t, 'canon-a1');
    await startIn(t, 'canon-ae1');
    await t.runAsync(() => settings.setShootingRollId(a.id));
    await pumpScreen(t);
    expect(
      t.getSemantics(shooting()),
      isSemantics(hasToggledState: true, isToggled: false),
    );
  });

  testWidgets('without settings there is no button', (t) async {
    await startIn(t, 'canon-a1');
    await pumpScreen(t, withSettings: false);
    expect(shooting(), findsNothing);
  });
}
