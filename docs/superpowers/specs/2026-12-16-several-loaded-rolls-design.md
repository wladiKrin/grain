# Several loaded rolls: design

## Why

From the quick-log device test (2026-12-16): "I opened another roll in the
app, but I didn't find a way to again go back to the previous one, which
might be useful when having several cameras. It would be good if one could
switch between rolls, and also 'finish' with a button, so it is marked as
done."

Today Grain has one active roll. Starting a roll finishes the one before it,
even when it is in another camera. Someone shooting two cameras loses the
first roll as soon as they load the second. "Finish roll" is in the roll
screen's overflow menu, where it is easy to miss.

The user asked us to skip the questions. Every decision below is my call
unless it is quoted.

## Goals

- Several rolls loaded at once, one per camera: "one could switch between
  rolls".
- Switching follows the camera. Picking a camera on the meter makes its roll
  the one the meter logs to. A loaded roll's screen also has a button to
  switch to it.
- "Finish with a button": a visible Finish roll button on a loaded roll's
  screen.
- A roll finished by mistake can be loaded again.

## Non-goals

- Switching rolls from the widget, notification or tile. Quick log keeps
  logging to the app's current roll. This could come later; it needs a
  multi-roll mirror on the native side.
- Two loaded rolls in one camera (film backs). Not now.
- Changes to the database schema. "Loaded" is the existing
  `RollStatus.active`.

## Anti-goals

- A roll that is still in another camera is never finished silently.
- Frames never go to a different roll than the one the meter shows.

## Behaviour

**Loaded and current.**
- A loaded roll is a `RollStatus.active` roll. At most one roll is loaded per
  camera. "No camera" (free mode) counts as one camera.
- The current roll is the one loaded in the camera selected on the meter. It
  is the roll the meter logs and skips to, the one the meter's ISO and
  latitude follow, and the one quick log uses.
- With no roll in the selected camera, the meter saves readings, as it
  already does in meter-only mode.

**Putting a roll in a camera finishes the roll that was there.** This applies
to:
- starting a roll;
- continuing a roll in another camera;
- changing a loaded roll's camera in the editor;
- loading a finished roll again.

The editor says so: "Saving finishes Roll N." It says this only when the
chosen camera really holds another loaded roll.

**Switching.**
- Choosing a camera on the meter (tap the chip to cycle favourites, or use ▾)
  switches to that camera's roll.
- A loaded roll that is not current gets a "Switch to this roll" button on its
  screen. It selects the roll's camera. If that camera is no longer in the
  gear, a message says to edit the roll and choose one.

**Body-change dialog.**
- It is asked only when you leave a camera that holds a loaded roll for one
  that holds none.
- Its options:
  - continue roll N in the new camera from frame X (same format only);
  - Meter only;
  - "Start a new roll in the <camera>". The old roll stays loaded in its own
    camera; it is no longer finished.
- Switching to a camera that has its own roll asks nothing.

**Meter status line, when the selected camera holds no roll.**
- If exactly one roll is loaded elsewhere: "Meter only · roll N is in the X",
  as now.
- If several are: "Meter only · no roll in this camera".

**Roll screen.**
- A loaded roll shows buttons under its header:
  - Switch to this roll (only when it is not current);
  - Finish roll (with the existing confirm).
- Finish roll leaves the overflow menu.
- A finished roll's menu gets "Load again". It confirms first, and the confirm
  names the roll it would finish: "Load roll N again? Roll M in the X is
  finished." Loading again makes the roll loaded in its camera, clears
  `finishedAt`, and switches to it when its camera is in the gear.

**Rolls list.**
- Loaded rolls come first, the current one at the top.
- The current roll is labelled "Current"; other loaded rolls are labelled
  "Loaded". The old label was "Active".
- Finished rolls follow, as now.

**Quick log.**
- The mirror describes the current roll.
- Shooting (the notification) follows the current roll. When the current roll
  changes to another loaded roll, Shooting moves to it.
- Shooting turns off when its roll is finished or deleted. With no roll in
  the selected camera it stays with its roll and the notification waits, so
  "Continue roll N in the <camera>" brings it back. (Changed after review:
  clearing it there lost Shooting on every continue.)
- The native side is unchanged: the notification already says "Roll N". Undo
  and steps are already tied to the mirror's roll id.

**Import.**
- An imported loaded roll is stored finished when its camera (after
  remapping) already holds a loaded roll here, or one imported before it.
- After the import, the same "one per camera" check runs against rolls
  started meanwhile. Within a camera, a roll that was here first is kept;
  among imported rolls, the newest is kept.

## How it is built

- **RollController**
  - Keeps the selected camera id. `followGear(gear)` sets it and keeps it in
    step with the gear selection. It is called in `loadStartup` and in
    `GrainApp`.
  - `active` and `activeFrames` mean the current roll.
  - New: `loaded` (all loaded rolls), `loadedIn(bodyId)`, `reopenRoll(id)`,
    `selectCamera(bodyId)`.
  - `startRoll`, `continueRoll` and the camera edit in `updateRoll` finish
    only the roll in the same camera.
  - `load` caches the frames of every loaded roll.
- **Backup merge:** the single-active flag becomes a set of cameras that
  already hold a loaded roll.
- **Native code:** no changes.

## Left to the builder

- Button styling. Match the existing outlined buttons.
- Exact test layout.
