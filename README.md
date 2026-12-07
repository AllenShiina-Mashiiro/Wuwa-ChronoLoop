# ChronoLoop

**循时 · 周期提醒计时器**

ChronoLoop is a native Android interval-reminder timer built with Kotlin and Jetpack Compose.

## Product direction

- Three bottom destinations: Reminder, Presets, Settings.
- A vertical cycle timeline is the primary timer visualization.
- Completed, active, and upcoming cycles have distinct visual states.
- Example: 150 seconds total with a 12-second cycle produces twelve 12-second cycles and one final 6-second cycle.
- Sound and vibration cues fire once per cycle, a configurable number of seconds before that cycle ends.
- A final partial cycle is measured using its actual duration; a cue is skipped if that cycle is not longer than the configured lead time.
- Timer controls: start, pause, resume, and stop.
- Light, dark, and system theme options.

## Technology

- Kotlin
- Jetpack Compose + Material 3
- Android SDK 36
- DataStore (planned for persistent preferences)
- Android foreground service (planned for reliable background timing)

## Status

Initial project scaffold is being built. The first milestone focuses on the interactive Compose UI and foreground timer behavior. Background execution, notification permission flows, and persistent storage will be implemented and tested as separate milestones.

## Build

### Build locally

Requirements:
- Android Studio (a recent stable version)
- JDK 17
- Android SDK Platform 36 and Android SDK Build-Tools 36.0.0

The repository currently does not include the Gradle Wrapper JAR/scripts. For the first local build, install Gradle 8.11.1 and run these commands from the repository root:

```powershell
gradle testDebugUnitTest
gradle assembleDebug
```

The debug APK is generated at:

`app/build/outputs/apk/debug/app-debug.apk`

You can also open the project in Android Studio, set the Gradle JDK to 17, and sync/build after Gradle 8.11.1 is available.

### GitHub Actions

Every push or pull request to `main` runs timer unit tests and builds a debug APK. Download the `ChronoLoop-debug` artifact from the successful workflow run.
