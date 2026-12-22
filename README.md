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
Cheats are configured with sliders and enable toggles in **Settings → General → Arc Cheats**:

- **Maple Aim Assist** — Off / V1 / V2 / V3
- **Aim Correction** — `0%` to `100%` slider (two-decimal-ready slider values, disabled at 0)
- **Relax Hack** — toggle; Relax is treated as ranked
- **Timewarp** — enable toggle plus `0.50x` to `3.00x` slider in `0.01x` steps
- **AR Changer** — enable toggle plus `0.00` to `11.00` slider with two-decimal display
- **CS Changer** — enable toggle plus `0.00` to `11.00` slider with two-decimal display
- **HD Remover** and **FL Remover** — toggles

Cheat overrides are applied to a separate **effective mod set** used for gameplay, beatmap conversion, rate, PP calculation, and hit-object flags. The player's selected mods, mod icons, replay metadata, and stats remain untouched. Replay playback and the HUD editor do not apply cheats.

## Building

Requirements:
- Java 17
- Android NDK `30.0.16248370`
- CMake `4.1.2`
- Android SDK platform 36 and build-tools `37.0.0`

```bash
# Assemble debug APK
./gradlew assembleDebug

# Assemble pre-release APK
./gradlew assemblePre_release

# Assemble release APK
./gradlew assembleRelease

# Run all unit tests
./gradlew test

# Run a single test class
./gradlew test --tests "com.osudroid.beatmaps.BeatmapTest"

# Run Android Lint
./gradlew lint
```

The debug APK is written under `build/outputs/apk/debug/`. GitHub Actions also builds it on manual dispatch via `.github/workflows/android.yml` (artifact name: `osu-droid-practice-debug`).

## Repository notes
- Client cheat logic: `src/com/osudroid/cheats/`
- Client settings: `src/com/osudroid/ui/`
- Repository notes: `README.md`

## License
The original osu!droid project is licensed under the [Apache-2.0 License](LICENSE.md). This modified build retains that license.
