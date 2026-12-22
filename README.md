# osu!Arc droid

osu!Arc droid is a customized offline practice/cheat build of [osu!droid](https://github.com/osudroid/osu-droid) for Android.

- **Debug package:** `com.notfrost.arcdroid.debug` — `osu!Arc droid-debug`
- **Release package:** `com.notfrost.arcdroid` — `osu!Arc droid`

## Features

### Offline practice client
- Forced offline practice mode: blocks online play, multiplayer, and score submission while keeping local beatmaps, scores, and replays working.
- Online account/server settings are removed from the settings screen.
- A **Local Player → Player name** setting labels new local scores and replay metadata; it is not an online login and is never used to authenticate.
- **Settings → Render optimization** groups frame pacing, cursor/input, and render-related visual controls. The GL redraw cap is separate from the gameplay logic rate (200/500/1000 Hz, default 500 Hz); the on-screen counter shows `latency(ms)|fps(fps)|logic update(ups)`, for example `2.0ms|120fps|500ups`.
- Aggressive thread priority, sustained-performance mode, separate update/draw scheduling, and unbuffered touch are opt-in. **Refresh cursor before drawing** uses the latest raw touch coordinates for display-only placement on the GLES render thread; hit detection and replay data still use the normal update/input path.
- Vulkan Lab-only controls are shown as unavailable in this build. A device/system layer may translate GLES to Vulkan, but this app does not expose its own Vulkan backend selector.

### Arc cheats
Cheats are configured with sliders and enable toggles in **Settings → General → Arc Cheats** or from the floating overlay:

- **Maple Aim Assist** — Off / V1 / V2 / V3
- **Aim Correction** — `0%` to `100%` slider (two-decimal-ready slider values, disabled at 0)
- **Relax Hack** — toggle; Relax is treated as ranked
- **Timewarp** — enable toggle plus `0.50x` to `3.00x` slider in `0.01x` steps
- **AR Changer** — enable toggle plus `0.00` to `11.00` slider with two-decimal display
- **CS Changer** — enable toggle plus `0.00` to `11.00` slider with two-decimal display
- **HD Remover** and **FL Remover** — toggles

Cheat overrides are applied to a separate **effective mod set** used for gameplay, beatmap conversion, rate, PP calculation, and hit-object flags. The player's selected mods, mod icons, replay metadata, and stats remain untouched. Replay playback and the HUD editor do not apply cheats.

### Floating cheat menu
When enabled from settings (and after granting the overlay permission), a draggable **ARC** button appears over the game. Tapping it opens a compact panel with live controls for all cheats. Settings changes from the panel are written to preferences immediately. The overlay is hidden whenever a valid license key is not present.

### License and key flow
Cheats require a locally stored 30-day key; ordinary gameplay remains available without one.

- The client creates a persistent device ID in the format `ARC-XXXX-XXXX-XXXX-XXXX` and keeps it in app-private preferences.
- When **Generate 30-day key** is tapped, the client generates a random key in the format `ARC-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX`, stores it with its expiry in app-private preferences, and sends the key, device ID, and expiry to the configured Discord webhook.
- The key is valid for 30 days from generation. After expiry, the cheat features are disabled until a new key is generated from the button. The device ID remains unchanged.
- The license screen displays the generated key and its current status. No key is requested on startup, and no Discord bot/API validation is used.
- Without a current key, the prompt shows **No key detected — cheat menu disabled**; the player can continue playing normally.

> **Security and privacy note:** This is a client-generated local practice-mode gate, not server-enforced licensing: anyone using the client can generate a key from the button, and changing the device clock or app data may affect local expiry. The webhook receives and stores the device ID and full key. A Discord webhook URL embedded in an APK can be extracted, so rotate it if it is exposed and use a secured backend if server-side authorization is required.

## Webhook key event

The client sends a Discord embed only when the user generates a key. The embed contains the permanent device ID, full temporary key, and UTC expiry. If delivery fails, the key remains stored locally; webhook logging is best-effort and does not block practice play.

## Building

Requirements:
- Java 17
- Android NDK `30.0.16248370`
- CMake `4.1.2`
- Android SDK platform 36 and build-tools `37.0.0`

```bash
# Assemble debug APK
./gradlew assembleDebug

# Run unit tests
./gradlew test

# Run debug-unit tests only
./gradlew testDebugUnitTest

# Run a single test class
./gradlew testDebugUnitTest --tests "com.osudroid.license.LicenseKeysTest"
```

The debug APK is written under `build/outputs/apk/debug/`. GitHub Actions also builds it on manual dispatch via `.github/workflows/android.yml` (artifact name: `osu-droid-practice-debug`).

## Repository notes
- Main gameplay/cheat logic: `src/com/osudroid/cheats/`
- License and device identity: `src/com/osudroid/license/`
- License UI and floating overlay: `src/com/osudroid/ui/`, `src/com/osudroid/cheats/ArcFloatingMenu.kt`
- Client-side key generation and webhook logging: `src/com/osudroid/license/`
- Unit tests: `tests/test/kotlin/`

## License
The original osu!droid project is licensed under the [Apache-2.0 License](LICENSE.md). This modified build retains that license and adds the Arc practice/cheat and license components.
