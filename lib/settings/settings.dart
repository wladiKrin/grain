import 'package:flutter/foundation.dart';
import 'package:shared_preferences/shared_preferences.dart';

/// Which palette the app wears: the system's, or one fixed.
enum ThemeChoice { system, light, dark }

/// How the map of logged locations is drawn: the basemap built into Grain
/// alone, or one of the online tile styles over it.
enum MapStyle {
  offline,
  streets,
  minimal,
  muted,
  standard,
  topographic;

  /// Whether this style loads tiles from the network.
  bool get online => this != offline;
}

/// Persisted preferences: calibration offset, haptics and the viewfinder and
/// histogram defaults (the app opens the way they were left).
class Settings extends ChangeNotifier {
  Settings._(
    this._prefs, {
    required int thirds,
    required this._haptics,
    required bool vf,
    required this._snapshots,
    required this._location,
    required this._histogram,
    required this._frameLandscape,
    required this._phoneAe,
    required this._shakeWarning,
    required this._clickSound,
    required this._theme,
    required this._mapStyle,
    required this._shootingRollId,
    required this._lockScreenLocation,
  }) : _calibrationThirds = thirds,
       _viewfinderOn = vf;

  /// Non-persistent settings for tests.
  Settings.inMemory() : _prefs = null;

  static const _kCalibration = 'calibrationThirds';
  static const _kHaptics = 'haptics';
  static const _kViewfinder = 'viewfinderOn';
  static const _kSnapshots = 'snapshots';
  static const _kLocation = 'location';
  static const _kHistogram = 'histogram';
  static const _kFrameLandscape = 'frameLandscape';
  static const _kPhoneAe = 'phoneAe';
  static const _kShake = 'shakeWarning';
  static const _kClick = 'clickSound';
  static const _kTheme = 'themeChoice';
  static const _kMapStyle = 'mapStyle';
  static const _kShootingRoll = 'quicklogShootingRoll';
  static const _kLockScreenLocation = 'quicklogLockScreenLocation';

  /// The switch [_kMapStyle] replaced: on was OpenStreetMap as it draws.
  static const _kOnlineMap = 'onlineMap';

  /// Calibration range in thirds of a stop (±3 EV).
  static const maxThirds = 9;

  static Future<Settings> load() async {
    final p = await SharedPreferences.getInstance();
    return Settings._(
      p,
      thirds: (p.getInt(_kCalibration) ?? 0).clamp(-maxThirds, maxThirds),
      haptics: p.getBool(_kHaptics) ?? true,
      vf: p.getBool(_kViewfinder) ?? true,
      snapshots: p.getBool(_kSnapshots) ?? true,
      location: p.getBool(_kLocation) ?? false,
      histogram: p.getBool(_kHistogram) ?? false,
      frameLandscape: p.getBool(_kFrameLandscape) ?? true,
      phoneAe: p.getBool(_kPhoneAe) ?? false,
      shakeWarning: p.getBool(_kShake) ?? false,
      clickSound: p.getBool(_kClick) ?? false,
      theme:
          ThemeChoice.values.asNameMap()[p.getString(_kTheme)] ??
          ThemeChoice.system,
      mapStyle: switch (p.getString(_kMapStyle)) {
        // Saved before there were styles: the old switch.
        null =>
          p.getBool(_kOnlineMap) ?? false
              ? MapStyle.standard
              : MapStyle.offline,
        // A style this version does not know: nothing goes online.
        final name => MapStyle.values.asNameMap()[name] ?? MapStyle.offline,
      },
      shootingRollId: p.getString(_kShootingRoll),
      lockScreenLocation: p.getBool(_kLockScreenLocation) ?? false,
    );
  }

  final SharedPreferences? _prefs;

  int _calibrationThirds = 0;
  bool _haptics = true;
  bool _viewfinderOn = true;
  bool _snapshots = true;
  bool _location = false;
  bool _histogram = false;
  bool _frameLandscape = true;
  bool _phoneAe = false;
  bool _shakeWarning = false;
  bool _clickSound = false;
  ThemeChoice _theme = ThemeChoice.system;
  MapStyle _mapStyle = MapStyle.offline;
  String? _shootingRollId;
  bool _lockScreenLocation = false;

  /// -9..9.
  int get calibrationThirds => _calibrationThirds;
  double get calibrationEv => _calibrationThirds / 3;
  bool get haptics => _haptics;
  bool get viewfinderOn => _viewfinderOn;

  /// Take a snapshot with every logged frame or saved reading.
  bool get snapshots => _snapshots;

  /// Attach the location to every logged frame or saved reading.
  bool get location => _location;

  /// Show the histogram over the viewfinder.
  bool get histogram => _histogram;

  /// Draw the lens frame sideways (landscape) in the viewfinder.
  bool get frameLandscape => _frameLandscape;

  /// Meter on the phone's auto-exposure instead of Grain's own exposure
  /// loop, for comparison. Belongs to this phone: not in backups.
  bool get phoneAe => _phoneAe;

  /// Mark shutter speeds slower than 1/focal length (35 mm equivalent).
  bool get shakeWarning => _shakeWarning;

  /// Play a soft click with every dial detent.
  bool get clickSound => _clickSound;

  /// Light, dark, or follow the system.
  ThemeChoice get theme => _theme;

  /// How the map is drawn. Any style but [MapStyle.offline] loads tiles
  /// over the built-in basemap, the only thing in Grain that goes online;
  /// this phone's choice, not in backups.
  MapStyle get mapStyle => _mapStyle;

  /// Whether the map loads online tiles ([mapStyle] is not offline).
  bool get onlineMap => _mapStyle.online;

  /// The roll whose Shooting notification is on (quick log), or null.
  String? get shootingRollId => _shootingRollId;

  /// Whether a quick log from the lock screen gets a location through a
  /// short foreground service.
  bool get lockScreenLocation => _lockScreenLocation;

  Future<void> setCalibrationThirds(int v) async {
    v = v.clamp(-maxThirds, maxThirds);
    if (v == _calibrationThirds) return;
    _calibrationThirds = v;
    notifyListeners();
    await _prefs?.setInt(_kCalibration, v);
  }

  Future<void> setHaptics(bool v) async {
    if (v == _haptics) return;
    _haptics = v;
    notifyListeners();
    await _prefs?.setBool(_kHaptics, v);
  }

  Future<void> setViewfinderOn(bool v) async {
    if (v == _viewfinderOn) return;
    _viewfinderOn = v;
    notifyListeners();
    await _prefs?.setBool(_kViewfinder, v);
  }

  Future<void> setSnapshots(bool v) async {
    if (v == _snapshots) return;
    _snapshots = v;
    notifyListeners();
    await _prefs?.setBool(_kSnapshots, v);
  }

  Future<void> setLocation(bool v) async {
    if (v == _location) return;
    _location = v;
    notifyListeners();
    await _prefs?.setBool(_kLocation, v);
  }

  Future<void> setHistogram(bool v) async {
    if (v == _histogram) return;
    _histogram = v;
    notifyListeners();
    await _prefs?.setBool(_kHistogram, v);
  }

  Future<void> setFrameLandscape(bool v) async {
    if (v == _frameLandscape) return;
    _frameLandscape = v;
    notifyListeners();
    await _prefs?.setBool(_kFrameLandscape, v);
  }

  Future<void> setPhoneAe(bool v) async {
    if (v == _phoneAe) return;
    _phoneAe = v;
    notifyListeners();
    await _prefs?.setBool(_kPhoneAe, v);
  }

  Future<void> setShakeWarning(bool v) async {
    if (v == _shakeWarning) return;
    _shakeWarning = v;
    notifyListeners();
    await _prefs?.setBool(_kShake, v);
  }

  Future<void> setClickSound(bool v) async {
    if (v == _clickSound) return;
    _clickSound = v;
    notifyListeners();
    await _prefs?.setBool(_kClick, v);
  }

  Future<void> setTheme(ThemeChoice v) async {
    if (v == _theme) return;
    _theme = v;
    notifyListeners();
    await _prefs?.setString(_kTheme, v.name);
  }

  Future<void> setMapStyle(MapStyle v) async {
    if (v == _mapStyle) return;
    _mapStyle = v;
    notifyListeners();
    await _prefs?.setString(_kMapStyle, v.name);
    await _prefs?.remove(_kOnlineMap);
  }

  Future<void> setShootingRollId(String? v) async {
    if (v == _shootingRollId) return;
    _shootingRollId = v;
    notifyListeners();
    if (v == null) {
      await _prefs?.remove(_kShootingRoll);
    } else {
      await _prefs?.setString(_kShootingRoll, v);
    }
  }

  Future<void> setLockScreenLocation(bool v) async {
    if (v == _lockScreenLocation) return;
    _lockScreenLocation = v;
    notifyListeners();
    await _prefs?.setBool(_kLockScreenLocation, v);
  }

  /// The settings a backup carries. Calibration belongs to this phone's
  /// sensor, location and the online map to its owner's choice: none
  /// travels.
  Map<String, Object?> backupMap() => {
    _kHaptics: _haptics,
    _kViewfinder: _viewfinderOn,
    _kSnapshots: _snapshots,
    _kHistogram: _histogram,
    _kFrameLandscape: _frameLandscape,
    _kShake: _shakeWarning,
    _kClick: _clickSound,
  };

  /// Applies [m] from a backup: only the keys of [backupMap]; a value of the
  /// wrong type is ignored.
  Future<void> applyBackupMap(Map<String, Object?> m) async {
    if (m[_kHaptics] case final bool v) await setHaptics(v);
    if (m[_kViewfinder] case final bool v) await setViewfinderOn(v);
    if (m[_kSnapshots] case final bool v) await setSnapshots(v);
    if (m[_kHistogram] case final bool v) await setHistogram(v);
    if (m[_kFrameLandscape] case final bool v) await setFrameLandscape(v);
    if (m[_kShake] case final bool v) await setShakeWarning(v);
    if (m[_kClick] case final bool v) await setClickSound(v);
  }
}
