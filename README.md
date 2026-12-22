# Mochi Music

A Spotify-style music app for Android, built with Jetpack Compose and the
[Mochi](https://github.com/feice11/mochi-compose) component library. Working
name only; the app has not been named yet.

## What is here

- Home, Search, Library, Now Playing, a floating mini player and a queue sheet.
- All UI components come from Mochi 0.6.6. No Material widgets on the screens.
- Tap sound plus haptic on every interactive element. The sound is a bundled
  click asset played through SoundPool, so it works even when the phone's
  "touch sounds" setting is off.
- Cover art is drawn in code (seeded gradients), not shipped as images.

## Audio

`app/src/main/java/com/youssef/mochimusic/audio/Playback.kt` contains one
interface, `TrackResolver`, which is the only seam between the UI and any audio
source. The app ships with `BundledSampleResolver`: every track resolves to a
single generated 23-second loop in `res/raw`, so the player, the scrubber and
the queue are demonstrable end to end. A real resolver (for example a
YouTube-backed one) replaces it and nothing above the interface changes.

No API keys, tokens or endpoints live in this repository.

## Build

GitHub Actions builds a signed release APK on every push to `main` and renders
every screen to PNG on the JVM with Robolectric and Roborazzi. Renders are
published with each release.

Toolchain: AGP 8.9.1, Gradle 8.11.1, Kotlin 2.3.21, compileSdk 36, minSdk 26,
JVM target 17. Versions are pinned in `gradle/libs.versions.toml`.

## Updates

The app checks the newest GitHub release on launch and shows a floating update
banner when a newer version exists.
