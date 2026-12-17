import 'package:material_ui/material_ui.dart';
import 'package:permission_handler/permission_handler.dart';

import '../ui/permissions.dart';

/// Asks for the notification permission Shooting needs. False, with a
/// message, when it is refused.
Future<bool> allowShooting(
  BuildContext context, [
  Future<PermissionOutcome> Function()? request,
]) async {
  final outcome =
      await (request ??
          () async => outcomeOf(await Permission.notification.request()))();
  if (outcome == PermissionOutcome.granted) return true;
  if (context.mounted) {
    ScaffoldMessenger.of(context).showSnackBar(
      const SnackBar(
        content: Text('Grain needs the notification permission for this.'),
      ),
    );
  }
  return false;
}
