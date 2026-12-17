# Grain on-device test script

One ordered session for the first run on a real phone.

- Device: Pixel 10.
- Build: the release APK, built with the release command below.
- Record each result in the last column as `✓` or `✗` plus a note, and tick the
  box. Numbers to fill in are marked `____`.
- Rows with `—` as the expected result are notes to read, not checks.

## Setup

1. On the phone: Settings > About phone, tap Build number seven times, then
   Settings > System > Developer options > turn on USB debugging.
2. Connect the phone by USB and accept the "Allow USB debugging" prompt.
3. On the computer (with `~/.grain-env.sh` or your own environment sourced):

```
adb devices            # the phone is listed as "device", not "unauthorized"
flutter build apk --release --split-per-abi
adb install -r build/app/outputs/flutter-apk/app-arm64-v8a-release.apk
```

Logs. Native camera code logs under the tag `GrainCamera`; Dart logs via
`debugPrint`, which shows under the tag `flutter`:

```
adb logcat -c
adb logcat -s flutter GrainCamera
```

Package name: `io.github.wladikrin.grain`.

## Build facts (recorded on the build host, 2026-11-21)

| Fact | Value |
|---|---|
| Release APK size with MapLibre (2026-11-25; `--split-per-abi --target-platform android-arm64 --split-debug-info=build/symbols --obfuscate`) | arm64-v8a 34,439,530 bytes (34.4 MB), up from 23,119,523 (23.1 MB) with flutter_map: +11.3 MB, of it `libmaplibre.so` 11,042,072 bytes (stored uncompressed, as all native libraries here), 155 KB of glyphs (about 80 KB compressed) and the rest OkHttp and MapLibre's Java side (`classes.dex` 1.8 MB); flutter_map, vector_map_tiles and the tile code are gone. The offline basemap is written to the cache as GeoJSON on first use (about 4.6 MB there, nothing in the APK) |
| Release APK size with compressed native libraries (2026-11-25, `useLegacyPackaging = true`) | arm64-v8a 15,915,322 bytes (15.9 MB), down from 34.4 MB: the native libraries (31.4 MB) are stored deflated (12.8 MB) and extracted on install, so the installed size stays about the same |
| Release APK size (final, after the final-review fixes; `--split-per-abi --target-platform android-arm64 --split-debug-info=build/symbols --obfuscate`) | arm64-v8a 21,338,033 bytes (21.3 MB). Before those fixes, with all three ABIs: arm64-v8a 21,262,803, armeabi-v7a 19,175,397 (19.2 MB), x86_64 22,592,796 (22.6 MB); the fixes add about 75 KB (licence texts, the Licences page, fraction spans) |
| arm64 size history | plan 2: 20,475,232 bytes (20.5 MB; 21,524,542 bytes without `--split-debug-info --obfuscate` and cupertino_icons dropped; 19.1 MB before share_plus / file_selector / qr_flutter); plan 3: 22,262,896 bytes (22.3 MB); plan 4 before Task 8: 22,345,232; after Task 8: 21,265,732; after Task 10: 21,262,803; final: 21,338,033 |
| Size limit | Plan target "< 20 MB" (~20): the total stays above it, accepted: what remains is `libflutter.so` (11.3 MB) and `libapp.so` (7.0 MB) |
| Task 8 size levers | `libsqlite3.so` 1,749,952 → 1,153,752 bytes (vendored 3.54.1, `-Os`, gc-sections); 4 × `InterTight-*.ttf` 1,231,268 → 294,756 bytes stored (subsets) |
| Permissions (`aapt2 dump permissions`) | `CAMERA`, `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`, plus the app's own non-network `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; no `INTERNET` (before the map; since the map, `INTERNET` too, see 12.5). MapLibre's `ACCESS_NETWORK_STATE` and `ACCESS_WIFI_STATE` are removed in the manifest (2026-11-25) |
| Play Services / Firebase | 0 `com/google/android/gms` or `com/google/firebase` matches in the dex files (also with MapLibre: `maplibre_gl.playServicesLocation=false`) |
| MapLibre and R8 (2026-11-25) | all 88 `org/maplibre/...` classes that `libmaplibre.so` names for JNI are in the release dex under their names; no telemetry class (the only "telemetry" strings are the plugin's no-op channel names) |
| Reproducibility | two clean builds: every APK entry byte-identical, incl. `libapp.so` and `libsqlite3.so`; see `docs/release.md` |
| Offline source build | SQLite built from source with no network (verified on the host in a network namespace) |
| Host verification (MapLibre, 2026-11-25) | `flutter test` 827 passed, `flutter analyze` clean, `./gradlew :app:testDebugUnitTest` 115 passed (JDK 21) |
| Host verification (final tree) | `flutter test` 596 passed, `flutter analyze` clean, `./gradlew :app:testDebugUnitTest` 36 passed; Drift codegen produced no diff (Task 10) |

## 1. Install and first launch

- [ ] Done: all rows of this step.

| # | Action | Expected | Result |
|---|---|---|---|
| 1.1 | Upgrade from plan 3 (the only check of the v2→v3 database migration and the switch to vendored SQLite on real data). Build and install the plan-3 app as described below the table, make a roll with a few frames, a saved reading and an own lens, then build and `adb install -r` this build and open it | The roll, its frames, the saved reading and the own lens are all there; no database error | |
| 1.2 | Open the app for the first time (`adb shell pm clear io.github.wladikrin.grain` after 1.1), allow the camera | An "Allow camera" prompt appears and works; after allowing, the preview starts. This is the R8-minified release build, so a working camera and permission flow also shows R8 stripped nothing needed (denying twice is checked in 9.1) | |
| 1.3 | Rotate the phone | The meter stays in portrait | |
| 1.4 | Switch the system to dark mode and launch (Appearance is System by default) | No white launch flash; the app is dark with light status bar icons | |
| 1.5 | Look at the viewfinder | The preview is upright (not rotated) | |
| 1.6 | Check which lens is chosen | The ~26 mm main camera | |
| 1.7 | Cold start, five times: `adb shell am force-stop io.github.wladikrin.grain && adb logcat -c && adb shell am start -W io.github.wladikrin.grain/.MainActivity`; read `TotalTime`, then `adb logcat -d -v time \| grep -E "ActivityTaskManager.*(START\|Displayed)\|GRAIN first EV"`. Time to first EV = `GRAIN first EV` timestamp minus the `START` timestamp. Record the median | Cold start to first EV value <= 1.5 s; the meter is up in 1.5 s or less with the library and database loaded. Runs (TotalTime / first EV, ms): 1 ____ / ____, 2 ____ / ____, 3 ____ / ____, 4 ____ / ____, 5 ____ / ____, median ____ / ____ | |

The plan-3 build for 1.1 (plan 3 ends at commit `b0391bf` on `main`).
Plan 3 signs its release build with the debug key. Without
`android/key.properties` this build does too, so `adb install -r` upgrades in
place; with a `key.properties`, move it aside for 1.1. If the Setup above
already installed this build, `adb uninstall io.github.wladikrin.grain` first
(an older build cannot install over a newer one). Start from a clean working
tree:

```
adb uninstall io.github.wladikrin.grain   # only if a Grain build is installed
git checkout b0391bf
flutter clean
flutter build apk --release --split-per-abi --target-platform android-arm64 --split-debug-info=build/symbols-plan3 --obfuscate
adb install build/app/outputs/flutter-apk/app-arm64-v8a-release.apk
# on the phone: make the roll, frames, saved reading and own lens
git checkout main
flutter clean
flutter build apk --release --split-per-abi
adb install -r build/app/outputs/flutter-apk/app-arm64-v8a-release.apk
```

The plan-3 build fetches its prebuilt SQLite, so it needs the network once.
The cold start with a 72-frame roll is row 7.25, after step 7 has built that
roll.

## 2. Metering accuracy and calibration against a reference meter

> **Re-check every reading here with the manual-exposure engine.** Grain now
> meters with AE off where the camera allows it (spec §5.2), so results taken
> with the AE-based builds no longer apply, and the calibration offset may need
> setting again. Watch the `GRAIN stats` line (`adb logcat -s flutter`) and
> the once-per-session `GrainCamera` line saying which engine and tone curve
> were chosen. In a debug build (`flutter run`), Settings > "Meter with the phone's
> auto-exposure" switches to the phone's AE for a comparison (the EV line ends
> in "· AE" while it is on); release builds have no such switch.

Reference: a camera's meter or a known handheld meter, same ISO, same
aperture, read as EV at ISO 100. Take both readings at the same spot, within a
minute. Set the calibration offset once (on the first scene) so the average
reading matches the reference, then keep it for all scenes.

Acceptable: difference <= 2/3 stop after the single calibration offset.

Calibration offset used: ______ EV

- [ ] Done: calibration offset set once and recorded.

| # | Action | Expected | Result |
|---|---|---|---|
| 2.1 | Sunny exterior: Reference EV ____, Grain average EV ____, Grain spot EV ____ | Average and spot differ from the reference by <= 2/3 stop (avg diff ____, spot diff ____) | |
| 2.2 | Open shade: Reference EV ____, Grain average EV ____, Grain spot EV ____ | Same, <= 2/3 stop (avg diff ____, spot diff ____) | |
| 2.3 | Bright interior: Reference EV ____, Grain average EV ____, Grain spot EV ____ | Same, <= 2/3 stop (avg diff ____, spot diff ____) | |
| 2.4 | Dim interior: Reference EV ____, Grain average EV ____, Grain spot EV ____ | Same, <= 2/3 stop (avg diff ____, spot diff ____) | |
| 2.5 | Backlit subject: Reference EV ____, Grain average EV ____, Grain spot EV ____ | Same, <= 2/3 stop (avg diff ____, spot diff ____) | |
| 2.6 | Change the scene brightness (cover the lens, point at a window) | EV values react when the scene brightness changes | |
| 2.7 | Count stats events over 10 s in the DevTools timeline (`flutter run --profile`), once in bright light and once in a dim room (the camera picks its own frame rate, usually 30 fps in dim light and up to 60 in bright light; note which it was if DevTools shows it) | <= 15 events/s in both, no stalls. Bright ____ /s, dim ____ /s | |
| 2.8 | Optional (needs a second phone, or an uninstall, because an older build cannot open this build's database): meter the same scene on this build and on the plan-2 build (commit `d0b92fa`, built as in 1.1). The METER reader is now at preview size with sparser luma sampling | Stats still ~15/s; EV unchanged within ±⅙ EV | |
| 2.9 | Tap a spot in Manual mode with the viewfinder on | The spot lands where tapped; the ring and ticks are clearly visible, not a dot | |
| 2.10 | Turn the frame upright (frame button), tap in the dimmed area outside the crop | The spot lands on the crop edge | |
| 2.10a | Look at the bottom left of the viewfinder; tap SPOT, tap the picture somewhere else, tap AVG, then SPOT again | AVG is highlighted at first; SPOT meters the centre, a tap on the picture moves the spot and highlights SPOT; AVG returns to average; SPOT goes back to where the spot was. The EV reading sits in the same pill, without a SPOT/AVG/HELD tag; the top right has only the lock. With TalkBack it reads "Average metering, selected" | |
| 2.11 | On a phone that reports no aperture (if available), read the EV line | It reads "EV ≈..." (f/1.8 assumed) | |
| 2.12 | Manual engine, against the reference, same calibration: sun ____ / ____, open shade ____ / ____, dim room ____ / ____, very dark room ____ / ____ (reference / Grain average) | Each within 2/3 stop; the dim and very dark rooms no longer read ~3 stops bright | |
| 2.13 | Same four scenes with the AE engine (debug build only: Settings > "Meter with the phone's auto-exposure" on; the EV line ends in "· AE"): sun ____, shade ____, dim ____, very dark ____ | Recorded for comparison; the manual engine is the closer one | |
| 2.13a | Meter indoors, then force-stop Grain (`adb shell am force-stop io.github.wladikrin.grain`), walk into sunlight and open it with a stopwatch | A reading (not "EV —") within 1.5 s of tapping the icon; first launch after install, from 1/60 s, may take one step longer. Time ____ s | |
| 2.13b | Long-press the EV pill | Nothing happens (the engine is only switched in Settings) | |
| 2.14 | Hold the phone still on a steady scene in normal light for 10 s | The preview does not flicker or pulse; the stats line stays `loop=steady` with the same `req=` | |
| 2.15 | Pan from a bright window to a dark corner and back | The reading settles within about 1 s each way; no lasting ▲/▼ | |
| 2.15a | Dark to light, timed: in a dark room (lights off, about EV 2–4) hold the phone face-down on your chest for 3 s, then turn it to a sunlit window or doorway. Record the screen (`adb shell screenrecord /sdcard/dl.mp4`, pull it, step through the frames) and count from the first white preview frame to the frame where the EV number jumps to the daylight value. Repeat 3 times, and once in a very dark room | Under 0.5 s from the dark room (a white preview for only a few frames, no slow staircase of brightness steps); under 1 s from the very dark room. After it settles, the preview does not pulse and the stats line stays `loop=steady`. Times ____ / ____ / ____ s, very dark ____ s | |
| 2.16 | Read the `GRAIN stats` line on the main camera, the ultra-wide and a long lens (zoomed) | It shows `engine=manual`, a `tonemap=` (gamma2.2 on a Pixel), `req=` matching `res=` when steady; `GrainCamera` logs "engine manual: ..." once per session | |
| 2.17 | Cover the lens fully; then point at the sun's reflection on a car | ▼ with the lens covered (`loopLimit=max`); ▲ only if the region is still clipped at the shortest time (`loopLimit=min`) | |
| 2.18 | Under LED or fluorescent room light (mains, not daylight), point at a plain wall lit by it in normal light (the stats line shows `t=` above 1/100 s), then at a brighter wall (`t=` near 1/50 s); watch the preview and the spot EV for 10 s each, with `adb logcat -s flutter GrainCamera` | No rolling dark bands in the preview; the spot EV stays within ±⅙ EV frame to frame. The stats line ends in `flicker=50Hz` in Europe (60Hz in the Americas); `res=` times are whole multiples of 10 ms at 50 Hz (e.g. 1/33.3 = 30 ms, 1/50, 1/100) or of 8.33 ms at 60 Hz, with the ISO raised to match. If `GrainCamera` logs `scene flicker NN Hz`, the camera detected it itself; note whether it did ____ | |
| 2.19 | Same light, a bright scene where `t=` is shorter than 1/100 s (point at the lamp's reflection or a bright window) | Bands may show at such short times (no ND to lengthen them); note how visible they are ____ | |
| 2.20 | Tap a spot on a bright window while metering average in a dim room, then on a dark corner | The EV never shows "EV —" in between: the last reading stays until the meter has re-exposed for the new spot (a few hundred ms), then changes once | |
| 2.21 | Hold a reading (lock), then tap the spot onto a window that is white in the held picture | The reading shows the window's bound with ▲ (it can only be brighter); tapping AVG returns to the held average reading | |
| 2.22 | Pan so that a bright window covers part of the crop (average): watch the EV as the window comes in | No momentary drop of more than ⅓ stop before it settles: frames with clipped highlights that the loop steps down for show no reading. A small lamp in a dark room still reads (`loop=clipped` but a number shown) | |

If spot readings look compressed (a bright or dark spot reads closer to the
average than the reference meter says), the ISP may still apply a local tone
map on top of the curve Grain sets: note the `tonemap=` value and the spot
difference.

## 3. Dials, haptics, click sound

Click sound is off by default. Rows 3.3 to 3.6 turn it on in Settings >
Click sound; 3.7 turns it off again.

- [ ] Done: all rows of this step.

| # | Action | Expected | Result |
|---|---|---|---|
| 3.1 | Turn the dials | Haptic ticks are strong on full stops | |
| 3.2 | Look at the value row with the viewfinder hidden | 92 px numerals do not overflow on the Pixel's width | |
| 3.3 | Settings > Click sound on. Back on the meter, turn the aperture dial | A soft click per detent, louder on full stops | |
| 3.4 | Click sound on: swipe the dials fast. Then Settings > Click sound off and swipe them fast again | The haptics feel the same in both runs: crisp, no lag with the click on | |
| 3.5 | Click sound off; turn it on in Settings, go back and turn a dial at once | A click from the second detent on at the latest. The first detent right after turning it on may be silent (the sound loads asynchronously); that passes. No click after several detents fails | |
| 3.6 | Click sound on. Set the ringer to vibrate or silent and turn a dial; then turn the media volume down to zero and turn it again | Vibrate/silent: still clicks (the click plays on the media volume). Media volume zero: no click. If it never clicks, run `adb logcat -s GrainClick` and note any line. Result: vibrate ____, media zero ____ | |
| 3.7 | Settings > Click sound off, then `adb shell dumpsys media.audio_flinger \| grep -i soundpool` | No Grain track (the sound pool is released) | |
| 3.8 | Drag the dials with Settings > Developer options > Profile GPU rendering > "On screen as bars" on (or `flutter run --profile` and DevTools Performance) | Bars stay under the 16 ms line; no jank frames while dragging the dials. Result: ______ | |
| 3.9 | Look at thirds and halves on the calibration dial (Settings), the push dial and the two latitude dials (Start roll), and the manual-mode OFFSET readout | ⅓, ⅔ and ½ are all drawn as small Inter Tight fractions of the same weight and size (digits around a fraction slash, e.g. 2⁄3); the whole stop beside them (the 1 in −1⅓) is a normal-size digit; −, ≈, ▲ ▼, → render | |
| 3.10 | Compare the fonts | Fonts look unchanged (Light/Regular/Medium/SemiBold); ½ stops render | |
| 3.11 | Optional, needs a 360 dp-wide phone or `adb shell wm size 1080x2400 && adb shell wm density 480` (undo with `wm size reset` / `wm density reset`): viewfinder off, shutter priority, dial the shutter to 1/1000 | The faded neighbours beside the big shutter value (1/500, 1/2000) are readable, not cut off; note it if they are clipped | |
| 3.12 | Swipe a dial fast and let go; then fling it and touch it mid-spin | It keeps spinning, slows down and stops exactly on a value, ticking per value; a touch stops it at once. A slow drag still moves one value per detent | |

## 4. Viewfinder, crops, ultra-wide, spot, hold, histogram

Look for the path the ultra-wide detection took:

```
adb logcat -c
adb logcat -s GrainCamera
```

Look for `ultra-wide: zoom ratio ...` (main logical camera zooms out with
`CONTROL_ZOOM_RATIO`), `ultra-wide: separate camera ...` (the session reopens
on another camera id) or `ultra-wide: none`.

Path that ran: ______  Main eq. focal: ______ mm  Ultra-wide eq. focal: ______ mm

- [ ] Done: all rows of this step.

| # | Action | Expected | Result |
|---|---|---|---|
| 4.1 | Set the focal dial to 50 mm and compare the crop to the real view | The crop matches a 50 mm framing | |
| 4.2 | Turn the focal dial down until the frame no longer fits the main camera's picture (sideways frame: about 1.4 × the main eq. focal, ~34 mm on a 25 mm camera; upright: about the main eq. focal) | The ultra-wide engages; the preview visibly widens | |
| 4.3 | Turn back up past that point | The main camera returns | |
| 4.4 | Cross the threshold back and forth on the focal dial | No visible stall or black frame (separate-camera path: a short reopen is acceptable, no hang) | |
| 4.5 | Separate-camera path only (no hysteresis yet): dial the focal back and forth across the switch point of 4.2 (sideways frame: e.g. 28 ↔ 35 mm on a 25 mm main camera) about ten times | Each crossing reopens the camera; the black gap and delay are tolerable and nothing hangs or ends on the wrong camera. Gap length ____ ms; if annoying, hysteresis goes into a later plan | |
| 4.6 | Set a wide focal, press Home, return | The ultra-wide is in use again | |
| 4.7 | Leave the meter screen or background the app right while the ultra-wide is switching (separate-camera path) | The camera indicator goes off and stays off | |
| 4.8 | Sunny exterior, same spot or average mode, main then ultra-wide within a minute: Main EV ____, Ultra-wide EV ____ | Difference <= 1/3 stop (diff ____) | |
| 4.9 | Bright interior, same method: Main EV ____, Ultra-wide EV ____ | Difference <= 1/3 stop (diff ____) | |
| 4.10 | Dim interior, same method: Main EV ____, Ultra-wide EV ____ | Difference <= 1/3 stop (diff ____) | |
| 4.11 | Histogram on (the histogram button in the viewfinder), pan from a window to a dark room | The bars move ~15×/s, no dial jank | |
| 4.12 | Start a slide roll first (Rolls > Start roll, type Slide, any film; see 7.1). Histogram on, mid-grey subject | The band is narrow, about a third of the panel | |
| 4.13 | Same slide roll, histogram on, tap Hold, pan away | The histogram freezes with the held reading | |
| 4.14 | `adb shell top -H -p $(adb shell pidof io.github.wladikrin.grain)` with the histogram on, then off | GrainCamera thread CPU is the same | |
| 4.15 | Optional, with the plan-2 build as in 2.8: same `top -H` while metering, this build vs the plan-2 build | GrainCamera CPU about the same (preview-size YUV reader + `samplingStep`) | |
| 4.16 | Open the app fresh, then dial 200 mm, 400 mm and 600 mm, both frame orientations, with `adb logcat -s GrainCamera` running | The viewfinder is the frame's shape (wider than tall) and the frame fills it, no dimmed bars. 200 / 400 / 600 mm stay smooth: no black viewfinder, no lag, all text stays. From about 2× zoom up the phone zooms the camera itself: each dial step logs `zoom ratio N.NN (eq NNN mm)`, and at high ratios the Pixel moves to its telephoto (the picture gets visibly sharper; the stats line of 4.19 shows `cam=tele`). Past the phone's largest ratio the frame is drawn smaller in the middle with a dimmed band (it never zooms the preview past 4× the box). Back to 50 mm logs `zoom ratio 1.00` | |
| 4.17 | Tap the frame button (top left of the viewfinder): upright, the frame is zoomed to touch the box with dimmed surroundings. Then tap again; kill and reopen the app | The frame turns upright and back; the choice survives the restart. Near the threshold (e.g. 28–35 mm on 35 mm film) turning it may switch between main and ultra-wide | |
| 4.18 | Sideways frame, log a frame on a roll | The snapshot is landscape and matches the frame | |
| 4.19 | `adb logcat -s flutter` while metering, in sunlight and in a dim room, next to a reference meter; note its reading | One `GRAIN stats` line per second (not per frame) with `t=` exposure time, `iso=`, `boost=`, `f/` aperture, `zoom=`, `cam=` (main / wide / tele), `ae=` (CONTROL_AE_STATE), `frame=` / `crop=` / `spot=` linear lumas, `ev100=`, `range=` (Grain's under/over flag) and `limits=` (exposure or ISO at the phone's limit). Copy a sunny and a dim line here with the reference reading: ______ | |
| 4.20 | At 50 mm, switch to SPOT and tap a small, distinct subject off-centre (a light switch, a picture corner). Dial 135 mm, 200 mm, then back to 50 mm and to 24 mm (ultra-wide) | The spot stays on the same subject at every zoom (it moves outward as the camera zooms in, back as it zooms out); a subject outside the new frame puts the spot on its edge. After the switch the EV is the same subject's reading | |
| 4.21 | Dial 400 mm or more until the stats line shows `cam=tele`, cover the lens in a dark room | ▼ under-range (`loopLimit=max`) within a second or two, not "EV —"; `GrainCamera` logs `physical camera N: tele, t ... ns, ISO ...` once and, if the tele's range is narrower, `loop limits ...`. Note the tele's ISO range ____ | |

## 5. Shake warning

The camera-shake warning is off by default: turn on Settings > Camera-shake
warning first. It marks shutter speeds slower than 1/(35 mm-equivalent
focal length).

- [ ] Done: all rows of this step.

| # | Action | Expected | Result |
|---|---|---|---|
| 5.1 | A 35 mm body with a 50 mm lens (or Free mode at 50 mm), shutter priority, shutter 1/30 | A quiet hand mark (secondary grey, not accent) beside SHUTTER | |
| 5.2 | Same at 1/60 | The mark is gone | |
| 5.3 | Library: pick the Pentax 67 (6×7) and its 105 mm lens (about 51 mm equivalent). Shutter 1/30, then 1/60 | The mark shows at 1/30 and is gone at 1/60 (1/60 is faster than 1/51) | |

## 6. Gear library, favorites, editors, QR and file share, import

Make a second phone show QR codes (a body, a kit with "Share with lenses", the
largest kit) for the scan rows.

- [ ] Done: all rows of this step.

| # | Action | Expected | Result |
|---|---|---|---|
| 6.1 | Tap the lens chip repeatedly | It cycles favorite lenses and feels instant | |
| 6.1b | Favorite two or three bodies, then tap the camera chip repeatedly; with a roll loaded, tap it once more; then tap each chip's ▾ | Bodies cycle like lenses; the roll question appears when the roll's body is left, with "Continue roll N in the <camera> from frame K" (K the next frame) only when the new camera takes the same format (choosing it logs frame K on there; the frames before keep their camera); the ▾ opens the camera list and the lens list; there is no camera button in the header | |
| 6.2 | At 360 px width (display size set small), look at the header and chips with the longest bundled names (e.g. "Zoom-Nikkor 35-105/3.5-4.5 AI-S") | They fit without overflow | |
| 6.3 | 360 x 800 phone, Manual mode, viewfinder on, no roll | Nothing overflows; the numerals step down to their smallest and the viewfinder is small but usable (about 90 px) | |
| 6.3a | Repeat 6.3 with the histogram on | Record whether the histogram panel (bottom right of the viewfinder) overlaps the EV pill or Hold (top right): overlap yes / no ____. An overlap that hides the EV value fails | |
| 6.4 | Open the library, a lens picker, an editor or settings | The camera indicator goes off; back on the meter the preview returns within about a second | |
| 6.5 | Library > Import > Scan QR code while the library is open | It still scans, and the meter preview comes back only after leaving the library | |
| 6.6 | Library > Share on a body | The system share sheet opens with `<id>.json`; a messaging app receives a readable JSON file | |
| 6.7 | Save the shared file to Files / Downloads | It works and the content is the pretty-printed profile | |
| 6.8 | Import > From file, pick that file; then import it again | "Import <body>?" dialog, snackbar "Imported ...", the body is listed and starred; importing again adds no duplicate | |
| 6.9 | Import > Scan QR code on a body QR shown on another phone | The code is read in <= 2 s; the confirmation appears and the preview closes | |
| 6.10 | Scan a "Share with lenses" kit QR | "Import <body> and N lenses?" | |
| 6.11 | Scan the largest kit QR the app will show (error correction L, ~2953 bytes) | The code is read | |
| 6.12 | Scan a single-body QR in a dim interior | It still reads | |
| 6.13 | Scan a URL QR (non-Grain) | "Not a Grain profile" for about 2 s and scanning continues; nothing is imported | |
| 6.14 | Leave the scan screen with back | Returns to the meter and the viewfinder preview comes back, no stuck camera indicator | |
| 6.15 | Home (or lock) while the scan screen is open, then return | The camera indicator goes off; coming back reopens the scan preview and a code still scans | |
| 6.16 | Leave the scan screen (or background) while a code is in view | The camera indicator goes off without a noticeable delay from a running decode | |

## 7. Rolls: start, log, snapshots, location, edit, body change

For rows that need a roll of 72 frames (7.25) or 40+ frames with snapshots
(7.19, 7.20), log them rapidly once here.

- [ ] Done: all rows of this step.

| # | Action | Expected | Result |
|---|---|---|---|
| 7.1 | Start a roll; log a frame | The new frame number shows with no visible delay (at most one frame); the snapshot and location arrive later without blocking | |
| 7.2 | Log a frame at 35 mm, then at 50 mm (portrait) | A snapshot appears within ~1 s, upright, matching the viewfinder crop of that lens | |
| 7.2a | Log a frame with the spot on a deep shadow, then one with the spot on a bright sky, then one on average, in the same scene | All three snapshots look like normal photos of that scene: about the same brightness, with contrast (deep blacks, bright whites, not grey and flat), colours neither washed out nor glowing; not blown out for the shadow spot nor dark for the sky spot. With the debug AE engine (2.13) snapshots look as before | |
| 7.2b | Log a frame and wait | The "Frame N logged" message with Undo disappears by itself after about 3 s | |
| 7.2c | With a roll logging for the selected camera, tap the small Skip frame button (⏭) beside Log frame; then open the roll; then select another camera; then turn TalkBack on and skip again | A light tick; "Frame N skipped" with Undo for about 3 s, the button now reads Log frame N+1 and Undo takes the frame back; in the roll view frame N reads Blank with the lens and time, has no thumbnail, and its editor fills it in; with another camera (Save reading) the Skip button is gone; TalkBack reads "Skip frame" and the message stays until dismissed | |
| 7.3 | Hide the viewfinder and log a frame | A snapshot is still saved | |
| 7.4 | `adb shell run-as io.github.wladikrin.grain ls -l files/snapshots` | Each file 60–120 KB, long edge ≤ 1000 px | |
| 7.5 | Log 10 frames rapidly | 10 snapshot files; the dial stays smooth | |
| 7.6 | Swipe the dials while a snapshot encodes | No new jank | |
| 7.7 | `adb shell top -H -p $(adb shell pidof io.github.wladikrin.grain)` after a log | GrainSnapshot is busy only briefly after a log | |
| 7.8 | Open the phone's gallery app | No Grain snapshots appear there | |
| 7.9 | Log a frame, press Home at once, return | The snapshot still attaches to that frame on return | |
| 7.10 | Note: the activity is portrait-locked; snapshots are rotated by sensor orientation only, so a frame logged with the phone held landscape is stored sideways (by design for now; device orientation/EXIF is later work) | — | |
| 7.11 | At 360 px width, with a roll at frame 37/36 +1 and a Delta 3200 · 3200 → 12800 film | "Roll 12 · frame 37/36 +1" and "Delta 3200 · 3200 → 12800" fit the header without overflow; the Log button, Skip frame button, rolls button and Start roll link fit | |
| 7.12 | Tap Log frame twice quickly | The Undo snack bar floats above the button and never covers it; both frames log | |
| 7.13 | Settings: turn Save location on | System dialog offers precise / approximate; refuse → switch stays off with "Location permission was not granted." | |
| 7.14 | Location on: log a frame | A fix is attached within 10 s (indoors: the last known fix) | |
| 7.15 | Airplane mode + GPS off, location on: log a frame | The frame logs with no location and no delay | |
| 7.16 | Revoke the location permission in system settings, log a frame | Logging still works, no location | |
| 7.17 | Roll editor: type in the film stock field with the keyboard up | The autocomplete suggestion overlay is not hidden by the keyboard and stays tappable | |
| 7.18 | Frame editor: open the date and the time pickers | The real system pickers open, accept a choice, and the frame shows the chosen wall-clock date and time | |
| 7.19 | Roll with 40 frames, each with a snapshot: scroll the roll view quickly | Thumbnails appear without stutter; no visible jank | |
| 7.20 | Rolls screen with several rolls and 40+ saved readings with snapshots: scroll both tabs | Smooth scrolling; Current and Loaded tags and frame counts (e.g. 12/36) are right | |
| 7.21 | Meter: tap the Rolls button | The Rolls screen opens; no camera indicator while it is open; the meter preview returns on going back | |
| 7.22 | Saved reading: edit the note, press back, reopen; then "Remove location" and "Delete snapshot" | The note is kept; both work and the thumbnail disappears from the list | |
| 7.23 | In a roll with frames 1 to 5: open frame 3, change its shutter speed and note, Save | Frame 3 shows the new values; the other frames are unchanged | |
| 7.23a | Same roll: insert a frame before frame 3 | The new frame is 3; the old frames 3 to 5 are now 4 to 6 | |
| 7.23b | Same roll: delete frame 2 | The frames after it move up by one; numbers have no gap | |
| 7.23c | Same roll: Edit roll, change the Camera to another of the same format, Save | A correction: the roll header shows the new camera and the frames that were on the old one are on it now (a frame set to a third camera in its editor stays there); the frames keep their other settings | |
| 7.23d | Roll in the Canon A-1 with frames 1 to 3: pick another 135 body, "Continue roll N in the <camera> from frame 4", log frame 4; open the Rolls list and the roll; export it (8.1) | The list and the header read "Canon A-1 → <camera>" ("3 cameras" with a third); each frame row names its camera (a single-camera roll names none); frame 2's editor offers a Camera field with the 135 bodies, set to Canon A-1; the CSV has camera_make / camera_model per row (Canon, A-1 for 1 to 3, the new one for 4) and the JSON a frame body per frame and roll bodies listing both | |
| 7.23e | Roll in the Canon A-1 with a few frames; pick the AE-1 (no roll in it), choose "Start a new roll in the Canon AE-1", Save | The A-1's roll stays loaded; the meter logs frame 1 of the new roll. Rolls list: the new roll first, "Current"; the A-1's roll next, "Loaded" | |
| 7.23f | Tap the camera chip (or ▾) back to the A-1, then to the AE-1 | No question either way; the header and Log button follow each camera's roll (frame numbers continue where each roll was); the ISO marker follows each roll's ISO | |
| 7.23g | Pick a third camera with no roll | No question; "Meter only · no roll in this camera"; the button saves readings | |
| 7.23h | Rolls > the A-1's roll (not current): Switch to this roll | Back on the meter the A-1 is selected and Log frame continues that roll | |
| 7.23i | On a loaded roll: Finish roll (button under the header), confirm | The roll is finished; the button goes; the menu offers Load again | |
| 7.23j | Load again on that roll while another roll is in its camera | The confirm names the roll it finishes; after Load, this roll is loaded and current, the other finished | |
| 7.23k | Library (▾ on the camera chip) with rolls loaded (7.23e) | Under each camera holding a roll, in grey: "35 mm · Roll N · frames logged/size · film" (e.g. 3/36); other cameras show the format alone; "No camera" shows its roll when one is loaded without a camera | |
| 7.23l | Library: Duplicate and edit a medium format camera, format "Pano 24×65" (frames change to 21); select it; start a roll | The meter header reads "Pano 24×65" before the roll; the viewfinder frame is a wide strip (sideways/upright toggle works); the roll counts to /21 | |
| 7.24 | Make a backup with a roll loaded in the Canon A-1 (Settings > Export everything, 8.5), then on a phone start its import (Settings > Import everything, 8.6) and, in the seconds the import runs, start a roll in the Canon A-1 from the meter | One loaded roll in the A-1 afterwards, the one started here (see 8.8) | |
| 7.25 | Cold start as in 1.7 with an active roll of 72 frames; read `TotalTime` and `adb logcat -d \| grep Displayed` (startup loads settings, gear library, snapshot dir, gear and rolls in parallel) | The meter is up in 1.5 s or less; TotalTime ____ ms | |
| 7.26 | At 360 px width (display size set small), Start roll: look at the two side-by-side Under / Over latitude dials (32 px values) on colour negative (−2 / +3) and after a few detents to −2½ / +3½ | Values and their neighbours fit; nothing overflows or overlaps; a swipe on one dial never moves the other | |
| 7.27 | Start roll on colour negative, move only the Under dial, then switch the type to Slide | Under keeps the value you set; Over follows the type (+½) | |
| 7.28 | Location on, log frames in two places and save a reading; Rolls > Map (map style Offline) | The offline map, drawn by MapLibre: paper land on a slate sea with a grey shore line and country borders (dark mode: warm grey land, clearly lighter than the near-black sea, never a black screen); place names, each with a dot, that thin out as you zoom out (capitals bold and darker; accented names such as São Paulo, Kraków or Hà Nội drawn whole, no missing or boxed letters); it opens fitted to all points; frames are filled red dots, the reading a red ring; "Natural Earth" at the bottom left; no MapLibre logo, compass or (i) button; no camera indicator while it is open. First opening after install: the map shows within about a second (the basemap is written to the cache once) | |
| 7.29 | On that map: pinch, pan, fling, double-tap; tap a frame dot, tap the card; back; tap "Show all"; use the filter to show one roll, then Saved readings | Smooth: no stutter panning, flinging or pinching from the world view to a street, with the Offline style and with each online style (`flutter run --profile`: UI frames under 16 ms while the map moves; MapLibre draws on its own thread). The map never rotates or tilts. The tapped dot grows with a dark halo; the card names the roll, frame, film, camera, date and time and opens the frame editor; a tap on the map away from the dots closes the card; Show all glides to fit the points again (a single point: a street-level zoom, not the whole world); the filter shows only that roll or the readings. A roll's Map action (roll screen) shows only that roll | |
| 7.29a | With the map open, switch the system between light and dark mode (quick settings) and back | The map follows at once: the offline palette, Minimal's Positron / Dark, Muted's light / inverted grey; the markers stay, in the theme's red, and the card stays open | |
| 7.29b | With the map of 7.28 open, TalkBack off: tap the list button (top right), use the filter, tap a row, go back, tap the map button. Then turn TalkBack on, leave the map and open Rolls > Map again; swipe right through the screen; switch to the map and swipe onto it; open an empty map (as 7.30) | TalkBack off: the map opens as before; the list button shows the same points as the map, newest first, each row "Roll N · Frame M" or "Saved reading", then film · camera, then the date and time, as in the marker card; the filter narrows the list as it does the map; a row opens the frame editor or the reading; the map button brings the map back fitted to the points. TalkBack on: the screen opens on the list, not the map; swiping goes Back, the title, "Show as map", the filter (with more than one roll or readings), then each row read whole ("Roll 1 · Frame 2, Ilford HP5 Plus · Canon A-1, <date> · <time>") and a double-tap opens it; on the map the map view reads "Map with N points" (never an unlabelled view), then the attribution and "Show all"; the empty map reads the Save location text and has no list button | |
| 7.30 | A roll with no located frame: open its Map; a phone with nothing located: Rolls > Map | A text explains turning on Settings > Save location | |
| 7.31 | Map style Offline: watch `adb shell dumpsys netstats detail` (or a firewall log such as NetGuard / GrapheneOS's) for Grain while metering, logging and using the map; also `adb logcat -s GrainMapNet` | No traffic from Grain at all, and no "refused with the Offline style" line in the log (MapLibre asks for nothing; Grain's client would refuse it) | |
| 7.31a | Airplane mode on, map style Offline; force-stop Grain, open the map, pan and zoom across a few countries | Everything draws as with the network: land, lakes, shores, borders, place names; no note, no error | |
| 7.32 | On the map, tap the layers button ("Map style" to TalkBack) | A sheet lists Offline ("Built into Grain; nothing goes online"), Streets ("Clean street map from openfreemap.org"), Minimal ("Quiet light or dark map from openfreemap.org"), Muted, Standard and Topographic, each with where its tiles come from; the current one is ticked | |
| 7.32a | Pick Streets, then Minimal, each in light and in dark mode; pan and pinch from a country to a street and back | Streets: OpenFreeMap Liberty, a Google-like street map with road colours, water, parks, icons and street names, rendered by MapLibre (crisp vector lines and labels at every zoom, labels upright and not overlapping, no grey cells). Minimal: OpenFreeMap Positron (light grey) in light mode, OpenFreeMap Dark in dark mode. "OpenFreeMap © OpenMapTiles Data from OpenStreetMap" at the bottom left; no message about an API key anywhere; Settings shows "Map: Streets" / "Map: Minimal". Smoothness (no stutter while panning and pinching, the meter not slowed after closing the map) can only be judged here, on the phone | |
| 7.32a2 | Minimal in dark mode, over a city and a country view | Place names are near-white and easy to read, roads clearly lighter than the ground, the sea darker than the land; OpenFreeMap's tiles still load (tiles.openfreemap.org) | |
| 7.32b | Pick Muted, in light and in dark mode | OSM in soft, low-contrast grey, no colour; in dark mode a dark grey map with light roads and text that sits with the dark palette (MapLibre raster paint; tune `RasterTiles.mutedLight` / `mutedDark` if it is too flat or too harsh); "© OpenStreetMap contributors" at the bottom left | |
| 7.32c | Pick Standard, in light and in dark mode | OSM in full colour as openstreetmap.org draws it, in dark mode too (not inverted), sharp (256-pixel tiles at their size); "© OpenStreetMap contributors" at the bottom left | |
| 7.32d | Pick Topographic; zoom in to a town as far as the map goes | OpenTopoMap with contour lines and relief; past zoom 17 the tiles scale up (a little soft) instead of going blank; "© OpenStreetMap contributors, SRTM · © OpenTopoMap (CC-BY-SA)" at the bottom left | |
| 7.32d2 | Muted, Standard and Topographic: on a fresh area, pinch in and out quickly two or three zoom levels, pan, then stop; repeat on mobile data | Every tile ends up loaded once the map is at rest; while tiles load, the offline land shows under them (no white or grey holes); no failure note while the network works | |
| 7.32e | Each online style: watch the firewall log (as 7.31) while panning | Grain connects only to that style's server: tiles.openfreemap.org (Streets, Minimal), tile.openstreetmap.org (Standard, Muted) or {a,b,c}.tile.opentopomap.org (Topographic); at most two connections to OSM or OpenTopoMap at a time, four to OpenFreeMap; the requests carry the `Grain/<version> (+https://github.com/wladiKrin/grain)` User-Agent (a proxy such as mitmproxy shows it, for the tiles and for the OpenFreeMap style, glyphs and sprites) | |
| 7.32f | Pick Offline in the sheet; then in Settings > Map pick Standard and open the map | Offline: the online map goes, "Natural Earth" at the bottom left, no traffic (7.31). Standard from Settings shows OSM on the map; the sheet and the Settings row always agree | |
| 7.32g | Update from a build with the old "Online map (OpenStreetMap)" switch on; then from a build with Minimal chosen (when it came from another server) | Switch on: Settings shows "Map: Standard" and the map draws OSM as before; off: "Map: Offline". Minimal stays "Map: Minimal", now drawn from OpenFreeMap | |
| 7.33 | Online style (a raster one, then Streets), airplane mode (or Wi-Fi off and no data); open the map and pan to a new area | Raster styles: the offline land and markers show where tiles are missing; Streets: tiles and the style seen before come from MapLibre's cache, an area never seen stays empty (if the style was never loaded, only the markers). After a few failed requests (Streets never loaded: at once) a note at the top says "Couldn't load the online map. Check your connection, or allow Network for Grain in its app permissions." with Open settings and a close button; no dialog, no crash. Close hides the note. Turn the network back on and pan, or leave the app and come back: the map loads and the note goes | |
| 7.34 | GrapheneOS: Grain's Network permission off (App info > Permissions; it is off after an update that added it), an online style; open the map | The note of 7.33 (no system prompt: GrapheneOS's Network toggle cannot be asked for; Grain does not hold ACCESS_NETWORK_STATE, so MapLibre is not told the network is gone and only the failed requests show it). Open settings opens Grain's App info; turn Network on and come back: the style loads again by itself and the note goes. With Network off and the Offline style the map is complete, as in 7.31a. The meter works as before | |

## 7b. Quick log: notification, widgets, tile, shortcut

Start with a roll loaded, Save location on and location allowed "while using
the app". "App closed" means swiped away from Recents.

- [ ] Done: all rows of this step.

| # | Action | Expected | Result |
|---|---|---|---|
| 7b.1 | Roll screen: turn Shooting on (first time on Android 13+: the notification permission prompt; allow) | A silent notification "Roll N · next X/size" with the settings, and Log and Stop | |
| 7b.2 | Shooting on, refuse the permission instead (clear it in App info first) | The switch stays off; snackbar "Grain needs the notification permission for this." | |
| 7b.3 | Lock the phone; on the lock screen look at the notification | Count and settings only: no film name, no camera, no place | |
| 7b.4 | Lock screen: Log twice quickly | "Frame X logged hh:mm", then the next one; the count moves on by two | |
| 7b.5 | Lock screen: Undo | The last frame goes; Undo disappears; the count goes back by one | |
| 7b.6 | Stop in the notification, app closed; open the app | The notification goes at once; the roll's Shooting switch is off; the frames from 7b.4 (minus the undone one) are in the roll with the right numbers | |
| 7b.7 | App open on the roll screen, pull down the shade and Log | The frame appears in the roll at once, once | |
| 7b.8 | Add both widgets ("Grain: log frame" and "… with settings"), light and dark mode; resize each from smallest to largest | Paper or dark ground as the app; roll, next frame, settings; the small one shows "Roll N · film" and "next X/size · settings"; the large one has "logged/size" at the top, the lens beside the camera, steppers, Log and status. Resizing never overlaps: the small one shrinks to only "Log N", the large one to a compact layout with smaller controls, and grows to larger controls with "ISO · N left" | |
| 7b.9 | Large widget: step the aperture down and up to both ends; step the shutter; tap the lens chip through every favourite (with none: every lens for the camera); without a lens, step the aperture | One value per tap in the camera's steps; stops at the lens's and body's limits; without a lens, third stops; a lens change keeps the aperture inside the new lens's range | |
| 7b.10 | Large widget: Log, then open the app | The frame has the stepped settings; the widget's status shows "Frame X logged"; Undo works until something else is logged | |
| 7b.11 | In the app log a frame with the meter, look at the widget | Undo is gone; the settings are the meter frame's | |
| 7b.12 | Add the Quick Settings tile; tap it unlocked and on the lock screen | Each tap logs (subtitle "Frame X logged"); from the lock screen without unlocking | |
| 7b.13 | Long-press the app icon: Log frame; then Open meter | A toast "Frame X logged" and no app screen; then the meter opens | |
| 7b.14 | After 7b.4, 7b.10 and 7b.12, open the roll | Each Log from the notification, widget or tile showed a brief "Getting location" notification; the frames have a location (lock-screen ones only if Android allowed it); frames without one show "No location" | |
| 7b.15 | App closed, phone unlocked: Log from the notification; then the same with Save location off | First: a brief "Getting location" notification and the frame has a location. Second: no such notification, no location, and no "No location" mark unless other frames have one | |
| 7b.16 | Finish the roll in the app | The notification goes; the widgets and tile say "No roll loaded" and a tap opens the app | |
| 7b.17 | Reboot with Shooting on; open the app | No notification after the reboot until the app is opened; then it is back | |
| 7b.18 | Two loaded rolls (7.23e). Shooting on for one; in the app pick the other roll's camera | The notification now says the other roll's number and logs to it; picking a camera without a roll hides it, and picking a roll's camera again (or continuing the roll there) brings it back | |
| 7b.19 | Meter with a roll in the selected camera: tap the bell left of the viewfinder button | Shooting turns on (permission prompt the first time), the bell fills, the notification appears; tap again: off. No bell on a camera without a roll | |

## 8. Export roll, export/import everything, auto-backup restore

- [ ] Done: all rows of this step.

| # | Action | Expected | Result |
|---|---|---|---|
| 8.1 | Export a roll with snapshots, share to Files and to a messaging app | Both receive roll-N-<film>.csv, .json and -snapshots.zip; the sheet closes after sharing | |
| 8.2 | Open the CSV in LibreOffice and in Excel | Umlauts intact; a note with commas, quotes or line breaks stays in one cell; date_time shows the time the frame was logged | |
| 8.3 | Open the snapshots zip | One JPEG per frame that has a snapshot, named frame-<number>.jpg | |
| 8.4 | Export a roll of 200+ frames with snapshots | The sheet stays responsive while the zip is built | |
| 8.5 | Settings > Export everything with >= 100 snapshots on the phone | The share sheet offers grain-backup-<date>.zip; time taken ____ s; no jank while it is built; memory stays stable (Android Studio profiler) | |
| 8.6 | Import that zip on a second phone (or after "Clear storage") | Same rolls, frames, saved readings, own gear and favorites; every thumbnail shows | |
| 8.7 | Import the same zip again | "Added 0 rolls, 0 saved readings, 0 profiles. Skipped N already on this phone." and nothing is duplicated | |
| 8.8 | Import a backup with a roll loaded in the camera that holds one here, and one in a camera that holds none | The first is listed as finished, the roll here stays loaded; the second stays loaded | |
| 8.9 | Pick a file that is not a zip (e.g. a photo or a text file) | "Can't import" with "Not a Grain backup"; nothing changes | |
| 8.10 | Import with "Use the settings from the file" ticked | Haptics, viewfinder default, snapshots, histogram, frame orientation, camera-shake warning and click sound follow the file; Appearance, calibration, location and the map style stay as they were | |
| 8.11 | Pick the backup from a cloud provider (Drive) instead of local storage | Import works (the file is copied, streamed, before reading) | |
| 8.12 | Create a roll, log and edit a frame, export the roll (CSV and backup zip) on the current build | All work | |
| 8.14 | Roll export sheet (a roll with snapshots) > Save to device; save into the Downloads root, then again into Drive | The sheet reads "Save to device puts the files in one zip, which can go anywhere, Downloads too."; the system save picker (not a folder picker) suggests roll-N-<film>.zip and accepts the Downloads root; the zip is there and unzips to the CSV, the JSON and the -snapshots.zip; the snackbar says "Saved roll-N-<film>.zip" and the sheet closes | |
| 8.15 | Settings > Export everything > Save to device; rename the file in the picker (e.g. to my-backup.zip) | The picker suggests grain-backup-<date>.zip; the file is there under the new name and opens as a zip; the snackbar names the file as saved ("Saved my-backup.zip") | |
| 8.16 | Start Save to device (roll sheet and Export everything), then back out of the picker | Nothing happens: no snackbar, the sheet stays usable | |
| 8.17 | Save the same roll to the same folder twice | The second time the provider renames it (e.g. "roll-N-<film> (1).zip") and the snackbar shows that name; nothing is overwritten | |
| 8.17a | Save to device into a third-party provider (e.g. Material Files, Nextcloud, an SD card) | Saves; a provider that rejects the "wt" write mode gets "w" instead, and the file has exactly the export's bytes (unzips cleanly) | |
| 8.17b | Save to device onto storage with less free space than the zip (e.g. a nearly full SD card), or pull the SD card while it saves | "Couldn't save: <reason>"; no empty or partial file is left in the chosen place | |
| 8.18 | Choose Share in the roll sheet and in Export everything | The share sheet opens as before | |
| 8.13 | The auto-backup restore uninstalls the app, so it is step 13, at the end | — | |

## 9. Settings and permissions (blocked flows)

- [ ] Done: all rows of this step.

| # | Action | Expected | Result |
|---|---|---|---|
| 9.1 | Deny the camera twice, then tap "Open settings"; grant the camera there and come back | The preview starts with no restart | |
| 9.2 | Block the location permission, then in Settings turn Save location on | The snackbar offers "Open settings"; grant there, return, and the Save location switch can be turned on | |
| 9.3 | Settings > Licences | A licence page headed Grain, 1.0.0, GPLv3; the list has ZXing core, Inter Tight, SQLite, Grain gear library and Natural Earth besides the Flutter packages; ZXing core opens the full Apache License 2.0 text | |
| 9.4 | Settings > Appearance: Dark, then Light, then System; with System, switch the phone's dark theme in quick settings | The whole app follows at once: near-black ground with off-white text in dark, paper in light; status and navigation bar icons stay readable; the viewfinder box stays black in both | |
| 9.5 | Dark: open every screen (meter, rolls, a roll, frame editor, gear pickers and editors, share sheet, scan, export sheet, Settings, Licences) and every dialog and snackbar | No light-mode leftovers, nothing unreadable (e.g. dark text on dark) | |
| 9.6 | Phone in dark theme, cold-start the app | No white flash before the meter appears | |

## 10. Lifecycle and the camera indicator

- [ ] Done: all rows of this step.

| # | Action | Expected | Result |
|---|---|---|---|
| 10.1 | Background the meter, then foreground it | The camera stops on background and starts on foreground | |
| 10.2 | Open the library, press Home, wait 5 s, return | No camera indicator while away; the meter preview returns after leaving the library | |
| 10.3 | Open a QR scan (library > Import > Scan QR code), press Home, wait 5 s, return | No camera indicator while away; the scan preview returns; the meter preview returns after closing the scan and the library | |

## 11. Performance

- [ ] Done: all rows of this step.

| # | Action | Expected | Result |
|---|---|---|---|
| 11.1 | Drag the dials with the histogram on | No jank (see 3.8, 4.11) | |
| 11.2 | Compare GrainCamera CPU with the histogram on and off | The same (see 4.14) | |
| 11.3 | Log frames while watching the dials | Logging feels instant (see 7.1, 7.5) | |

## 12. Icon, themed icon, version, size, release / F-Droid build

- [ ] Done: all rows of this step.

| # | Action | Expected | Result |
|---|---|---|---|
| 12.1 | Look at the launcher icon on the Pixel home screen | Paper ground, ink aperture disc, red dot in the middle | |
| 12.2 | Switch themed icons on (Settings, Wallpaper & style) | The icon becomes the monochrome aperture, tinted by the wallpaper | |
| 12.3 | App info | Shows version 1.0.0 | |
| 12.4 | `ls -l build/app/outputs/flutter-apk/app-arm64-v8a-release.apk` | About 15.9 MB (15,915,322 bytes with compressed native libraries; uncompressed it was 34,439,530 bytes with MapLibre: +11.3 MB over 23.1 MB, nearly all `libmaplibre.so`); before it, about 22.6 MB (22,593,812 bytes with the canvas-drawn basemap; 22,593,768 bytes with the first map: +~1.0 MB over 21.6 MB, of it 446 KB the compressed basemap and the rest flutter_map code; 21,405,109 bytes at 98d3bf7; accepted above the plan's ~20 MB) | |
| 12.5 | `$ANDROID_HOME/build-tools/*/aapt2 dump permissions` on the APK | CAMERA, ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION, INTERNET, POST_NOTIFICATIONS, FOREGROUND_SERVICE, FOREGROUND_SERVICE_LOCATION and DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION only (POST_NOTIFICATIONS for the Shooting notification, the two FOREGROUND_SERVICE ones for the optional lock-screen location). No ACCESS_NETWORK_STATE or ACCESS_WIFI_STATE (MapLibre's, removed). INTERNET is for the map's online styles alone (openfreemap.org, openstreetmap.org, opentopomap.org): with the map style Offline (the default) no connection is made (check with 7.31) | |
| 12.6 | `unzip -p <apk> 'classes*.dex' \| grep -a -c -e 'com/google/android/gms' -e 'com/google/firebase'` | `0` | |
| 12.7 | Unsigned F-Droid build. On a fresh clone run `flutter build apk --release` once first (it writes `android/gradlew`, which is not in the repository). Then `cd android && GRAIN_UNSIGNED=1 ./gradlew :app:assembleRelease`; sign `build/app/outputs/apk/release/app-release-unsigned.apk` with your own key (`apksigner sign --ks ~/grain-release.jks <apk>`) and install it (uninstall first if the installed app has another key) | It builds and runs like the release APK. It is one universal, unobfuscated APK, so its size and bytes are not comparable with the split release APKs (see `docs/release.md`) | |

## 13. Auto-backup restore (uninstalls the app; do it last)

- [ ] Done: all rows of this step.

| # | Action | Expected | Result |
|---|---|---|---|
| 13.1 | `adb shell bmgr backupnow io.github.wladikrin.grain`; `adb shell bmgr list sets` and note the token (the hex number of the line for this phone); uninstall, reinstall the same APK (same signing key; a build with another key cannot restore into it); if the data is not back already (Android restores on install when Settings > System > Backup is on), `adb shell bmgr restore <token> io.github.wladikrin.grain` and reopen the app | Rolls, readings, profiles and settings are back; thumbnails show placeholders | |
| 13.2 | `adb shell run-as io.github.wladikrin.grain ls files/snapshots` after the restore | Empty (snapshots are not backed up) | |
