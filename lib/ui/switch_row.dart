import 'package:material_ui/material_ui.dart';

import 'theme.dart';

/// A label (and subtitle) with a switch; the whole row toggles.
class SwitchRow extends StatelessWidget {
  const SwitchRow({
    super.key,
    required this.label,
    required this.value,
    required this.onChanged,
    this.subtitle,
  });

  final String label;
  final String? subtitle;
  final bool value;
  final ValueChanged<bool> onChanged;

  @override
  Widget build(BuildContext context) {
    final g = context.grain;
    return MergeSemantics(
      child: GestureDetector(
        behavior: HitTestBehavior.opaque,
        onTap: () => onChanged(!value),
        child: Padding(
          padding: const EdgeInsets.symmetric(vertical: 8),
          child: Row(
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  spacing: 2,
                  children: [
                    Text(label, style: TextStyle(fontSize: 15, color: g.ink)),
                    if (subtitle != null)
                      Text(
                        subtitle!,
                        style: TextStyle(fontSize: 13, color: g.secondary),
                      ),
                  ],
                ),
              ),
              Switch(
                value: value,
                onChanged: onChanged,
                activeThumbColor: g.ground,
                activeTrackColor: g.ink,
                inactiveThumbColor: g.faded,
                inactiveTrackColor: g.ground,
                trackOutlineColor: WidgetStatePropertyAll(g.border),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
