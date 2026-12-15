import '../rolls/model.dart';

/// Ids of the frames without a location in a roll where another frame has
/// one: quick-logged frames that got no fix, to be placed later. A roll
/// logged without locations marks nothing.
Set<String> framesMissingLocation(List<Frame> frames) {
  if (!frames.any((f) => f.location != null)) return const {};
  return {
    for (final f in frames)
      if (f.location == null) f.id,
  };
}
