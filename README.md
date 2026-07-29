# Cursor Control

Turns your phone into a virtual mouse: drag a small floating "physical mouse"
icon like a trackpad, and a separate on-screen cursor moves (faster than your
finger, based on your speed setting) and can click into whatever app is
underneath.

## How to build (same GitHub Actions process as before)

1. New GitHub repo, upload everything here keeping folder structure.
2. Push to `main`, check the **Actions** tab for "Build APK".
3. Download the `CursorControl-debug-apk` artifact, install `app-debug.apk`.

## First-time setup (two permissions, same pattern as Desktop Controls)

1. **Draw over other apps** - lets the mouse icon and cursor float on top of
   anything.
2. **Accessibility service** ("Cursor Control" under Settings > Accessibility)
   - this is what actually performs the click/tap at the cursor's position in
   whatever app is on screen. Tapping the toggle in-app walks you to both
   settings screens in order if either is missing.

## Using it

- **Toggle ON** on the main screen (after granting both permissions above).
- A small white circle (the physical mouse icon) and your cursor (default
  arrow, or your uploaded image) appear on screen.
- **Drag the white icon** like a trackpad - the cursor moves by your drag
  distance times your speed setting, so small drags can move the cursor a
  long way across the screen. The icon stays wherever you release it; drag
  again to keep moving the cursor further (lift and re-drag, just like a
  laptop trackpad when you run out of room).
- **Tap the icon once** (without dragging) = left click at the cursor's
  current position.
- **Tap it twice quickly** (within ~180ms) = right-click equivalent. Since
  Android has no native "right-click" gesture for touch, this is implemented
  as a long-press at that position - the closest real equivalent, and what
  most apps interpret as a secondary/context action.
- Both the icon and the cursor are clamped to the screen edges - they can't
  go off-screen, they just stop at the edge.

## Settings (main screen)

- **Custom cursor image**: upload any image to use as the cursor; "Use
  Default" reverts to the built-in arrow.
- **Cursor speed**: 50%-500%, how many pixels the cursor moves per pixel you
  drag the icon.
- **Cursor size**: 16dp-120dp.

Changing these takes effect the next time you toggle the cursor on (they're
read once when the overlay service starts).

## Known limitations

- The right-click "long-press" trick works for apps/UIs that treat long-press
  as a secondary action (most Android UIs do) - it's not a literal mouse
  right-click event, since touchscreens don't have one.
- Some apps or system UI elements may not respond to gesture-dispatched taps
  the same way they respond to a finger directly on the glass (this is an
  Android accessibility-gesture limitation, not specific to this app).
- Requires Android 8.0 (API 26) or newer.
