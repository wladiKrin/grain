# Quick log: logging frames without the meter

Design, 2026-12-15. Mockups (interactive):
https://claude.ai/artifact/275zXdNseG6vPw9XH86zNj

## Why

Many film cameras meter for themselves. Their owners still want Grain's roll
log (the time, place and settings of each frame), but getting the phone out,
opening Grain and waiting for the meter for every frame is too slow, so the
log goes unkept. Quick log adds three ways to log the next frame of the
active roll in one tap, without opening the app:

1. a notification while a roll is being shot,
2. a home-screen widget, in two sizes,
3. a Quick Settings tile and a long-press app shortcut.

All three exist so people can pick the one that suits them; none replaces
the others.

## Goals

- Logging a frame from any of the three takes one tap and well under a second,
  with the app closed, the phone locked (notification, tile) or on the home
  screen (widget).
- The frame gets the time of the tap, the location (if Save location is on),
  the roll's current camera, and the "next settings" (below).
- The widget can change the next settings with steppers that follow the
  user's gear, as the meter's dials do.
- Quick-logged frames become ordinary frames: they show in the roll, are
  editable, exported and backed up like any other.

## Non-goals

- No automatic shutter detection (microphone, motion), no watch app, no
  volume-key or Bluetooth-remote logging, no GPS track recorded in the
  background.
- No snapshot for quick-logged frames (the camera is not opened).
- No ISO stepper: ISO comes from the roll.
- No way to start, switch or finish a roll from the widget, tile or
  notification; that stays in the app.

## Anti-goals (a failure even if it works)

- A frame lost or logged twice, or frames numbered wrongly.
- The background-location permission, any location access while nothing
  was tapped, or anything that drains the battery while idle.
- The lock screen showing the film, the roll's notes or any place.
- A new proprietary or Play-Services dependency, or anything that breaks the
  reproducible F-Droid build.
- A notification the user did not ask for.

## The behaviour

### Next settings

One shared value, "the next settings": aperture, shutter (label and
seconds), lens (id, make, name) and focal length. ISO is the roll's
exposed ISO.

- After any frame is logged (meter, Skip frame, quick log) the next settings
  become that frame's settings.
- The widget's steppers and lens chip change the next settings; the change
  holds until the next log. The notification and tile show and use the same
  value.
- The meter's dials do not change the next settings; only a log does.
- A roll with no frames yet: aperture and shutter empty (like Skip frame),
  lens the first favourite lens that fits the roll's camera, else none. A
  stepper touched while empty starts from the middle of its scale. _(my call)_

### Shooting toggle and notification

- A "Shooting" switch on the active roll (roll screen), off by default.
  Turning it on asks for the notification permission on Android 13+ the
  first time; if refused, the switch goes back off with a short explanation.
- While on: a silent, low-importance, ongoing notification.
  - Title "Roll 3 · next 7/10"; text the next settings
    ("f/8 · 1/125 · 105mm").
  - After a quick log: title "Frame 7 logged 14:32", text
    "Next 8/10 · f/8 · 1/125 · 105mm".
  - Past the roll's length the count reads "13/10"; logging is not blocked.
  - Actions: Log, Undo, Stop. Stop turns Shooting off.
  - The lock-screen (public) version shows the frame count and settings
    only, no film name. Log and Undo work without unlocking.
  - Where Android lets the user swipe it away (Android 14+), that turns
    Shooting off.
- Shooting turns off by itself when the roll is finished, deleted, or
  another roll is loaded.
- After a reboot the notification is re-posted when the app is next opened,
  not at boot (no boot permission). _(my call)_
- The switch's state is per roll, kept in shared preferences, not in the
  database or backups. _(my call)_

### Widget

Two widgets ("Grain: log frame" small, "Grain: log frame with settings"
large), following the system light/dark theme, in Grain's colours and
font. Layout as in the mockup.

- Large (4×2): roll and film, camera, "next 7/10"; lens chip (tap cycles
  the favourite lenses fitting the roll's camera, like the meter's chip);
  steppers ‹ f/8 › and ‹ 1/125 ›; "Log frame 7" button; status line ("Frame
  7 logged 14:32", or "Same as frame 6") with Undo.
- Small (4×1): "Roll 3 · next 7", the settings in one line, a Log button.
- Steppers move one value of the camera's own scale (full, half or third
  stops) and stop at the lens's and body's limits; the aperture limit
  follows the lens and focal length. Changing the lens clamps the aperture
  to the new lens's range.
- Tapping the roll text opens the app on the roll.
- No active roll: "No roll loaded"; a tap opens the app.
- The widgets work whether or not Shooting is on.

### Tile and shortcut

- Quick Settings tile "Log frame", subtitle "Roll 3 · next 7" (after a log,
  "Frame 7 logged"). Inactive with no roll; a tap then opens the app. Works
  from the lock screen without unlocking.
- Long-press shortcuts on the app icon: "Log frame" (logs, shows a short
  toast "Frame 7 logged", no app UI) and "Open meter".

### Undo

Undo (notification, widget) removes the last quick-logged frame, only while
it is still the roll's last frame. It is not offered otherwise. One level
only.

### Location

Only if Save location is on and a location permission is granted, as in
the app now. The frame is recorded at the tap; the fix is attached when it
arrives (within the same timeout the app uses), or never. No background
location permission is ever requested.

## How it is built (decided)

- **All three triggers are native Kotlin**: a broadcast receiver for the
  notification and widget actions, an `AppWidgetProvider` per widget
  (RemoteViews), a `TileService`, and a no-UI activity for the shortcut.
  No Flutter engine starts for a quick log. No new third-party dependency.
- **Roll mirror (Dart → Kotlin)**: whenever the active roll, its frames, the
  gear, the favourites or the settings change, the app writes a small JSON
  file the native side reads: roll id, number, film, camera, size, next
  frame number, exposed ISO, Save location, Shooting on/off, the next
  settings, and the allowed values (aperture scale per favourite lens and
  focal length, shutter scale, favourite lenses). Kotlin never computes
  gear scales itself. Writing it also refreshes the widgets, tile and
  notification.
- **Quick-log queue (Kotlin → Dart)**: a quick log appends an "add" entry to
  a queue file (id, roll id, frame number, time and UTC offset, settings,
  location when it arrives); Undo of a queued frame removes it, Undo of a
  merged one appends a "remove id" entry. The app drains the queue in order
  at start and on resume, before anything is shown, and immediately when a
  native log happens while the app is running (method-channel event).
  Draining is idempotent by frame id; a queued "add" for a roll that is no
  longer active is still added to that roll.
- **Numbers belong to the app.** The native side's next number (the mirror's
  plus queued adds minus queued removes) is for display only. At drain, each
  queued add is appended at the end of its roll with
  `numbering.nextNumber` at that moment, so app-side inserts, deletes or
  number edits since the mirror was written can never produce a wrong or
  duplicate number. _(my call)_
- The mirror is rewritten after every change to the active roll or its
  frames (each `notifyListeners` of the roll controller that touches them),
  and every rewrite re-renders the widgets, tile and notification. It
  carries the id of the roll's last frame; Undo is offered only while that
  id is the last quick-logged frame, so it disappears as soon as the app
  logs, inserts, deletes or skips a frame. _(my call)_
- A queued add for a roll that was finished is still added to it; for a
  roll that no longer exists (deleted, replaced by a restore) it is dropped
  and the app says once how many quick-logged frames were not kept.
  _(my call)_
- No mirror or an unreadable one (fresh install, data wipe): the triggers
  show "No roll loaded" and do not log. _(my call)_
- Rolls are only finished, loaded, deleted or restored inside the app, so
  the app clears Shooting and the notification when that happens.
- The next settings belong to the active roll and are reset (rule above)
  when another roll is loaded.
- A quick-logged frame's `Exposure`: aperture, shutter label,
  `exposureTime` in seconds, `iso` = the roll's exposed ISO, lens id, make,
  name and focal; `mode`, `meteredEv`, `offset` and `area` empty, as for a
  frame without a reading. _(my call)_
- Android 10+ (`minSdk` 29), as the app.
- New permissions: `POST_NOTIFICATIONS`, and for the lock-screen location
  option `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_LOCATION`.

## Location from the lock screen (decided with the user)

Android may refuse a location fix to a tap from the lock screen (notification
or tile) while the app is closed.

- **Default:** log at once without location. The roll view marks frames
  that have no location in a roll whose other frames have one ("no
  location"), so they can be placed later. Unlocked taps and the widget
  still get the location when Android allows. _(the mark's rule is my call)_
- **Option:** a setting under Settings > Location, "Location for lock-screen
  logs", off by default. When on, a lock-screen log starts a short location
  foreground service (`FOREGROUND_SERVICE`,
  `FOREGROUND_SERVICE_LOCATION`, declared in the manifest; Android lists
  them for every install) that gets one fix, attaches it to the queued
  frame and stops. The setting explains that it shows a brief "Getting
  location" notification.

**Changed after the device test (15 Dec, Pixel 10, Android 17):** a
notification tap with the phone unlocked and the app closed got no fix
either: the receiver runs in the background, where "while using the app"
location is refused. A foreground service started by the tap did get one.
So the service is no longer an option: every quick log from the
notification, a widget or the tile gets its location through it (with Save
location on and a location permission), with the brief "Getting location"
notification; the "Location for lock-screen logs" setting is gone. The app
icon's Log frame shortcut fetches directly, as its own screen is in view.

**Also from the device test:** with "hide sensitive content" on the lock
screen, Android shows a private notification's public version there
without buttons. The Shooting notification is therefore public and holds
only what may be seen locked (roll number, count, settings); the film and
camera are no longer in it, unlocked either. The widgets still show the
film.

## Spike first

Before building the rest, test on the user's phone which taps (notification
action, widget button, tile; locked and unlocked; app closed) get a fix
directly, and that the foreground service gets one when started from a
locked-screen tap. If the service cannot get a fix from the lock screen on
Android 14+, the option is left out and the design says so; the default
stays.

## Left to the builder

- File formats and locations of the mirror and queue, and how writes are
  made atomic between Dart and Kotlin.
- Exact widget sizes in cells, resources and previews.
- Code layout (a `quicklog` package on both sides, like `location`).
- Notification channel id and name.

## Done means

- Dart tests: mirror contents (incl. scales and limits), queue draining
  (order, idempotence, undo, inactive roll, overrun numbering).
- Kotlin unit tests: queue and next-number logic, stepper clamping, without
  the Android framework (as `LocationPick`).
- `docs/testing/device-test-script.md` gains the device steps (lock screen,
  reboot, permission refused, location on and off, app open while logging).
- README, fastlane description and Settings > Licences unchanged except the
  feature text; the anti-features note in `docs/fdroid/merge-request.md`
  mentions the notification permission.
- `flutter analyze` and all tests pass; the reproducible release build still
  matches.
