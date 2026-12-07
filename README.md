# ChronoLoop

**循时 · 周期提醒计时器**

ChronoLoop is a native Android interval-reminder timer built with Kotlin and Jetpack Compose.

## Product direction

- Three bottom destinations: Reminder, Presets, Settings.
- A vertical cycle timeline is the primary timer visualization.
- Completed, active, and upcoming cycles have distinct visual states.
- Example: 150 seconds total with a 12-second cycle produces twelve 12-second cycles and one final 6-second cycle.
- Each cycle can provide configurable sound and vibration cues.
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

Open the project in Android Studio, allow Gradle sync, then run the `app` configuration on an Android 16 device or emulator.
