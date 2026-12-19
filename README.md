# Stride

A personal, single-user Android fitness tracker in the "Soft Volt" style: tonal lavender surfaces, one loud accent, big lowercase type.
The screens follow the approved design canvas ("Stride app screens" artifact).

Stride is for one person only: no accounts, followers, clubs, kudos or feeds. Every activity, goal and stat is your own.

## Build and run

```bash
./gradlew :app:installDebug
```

Kotlin, Jetpack Compose + Material 3, Navigation Compose, Room. minSdk 26, compileSdk 37.1.

## Layout

```
app/src/main/java/app/stride/
  MainActivity.kt          edge-to-edge host
  StrideApplication.kt     app singletons: Room database and the Recorder
  recording/
    Track.kt               pure logic: GPS fix filter, auto-pause, haversine, splits, elevation
    Recorder.kt            recording state machine, three clocks, writes every fix to Room, crash recovery
    RecordingService.kt    foreground location service: GPS, wake lock, notification with pause/resume
    Format.kt              clock / pace / date formatting
  data/db/                 Room: activities, waypoints, pause_events, lap_events
  data/SampleData.kt       placeholder content for screens that aren't wired to data yet
  ui/StrideApp.kt          routes, nav graph, bottom bar with the centre Record button
  ui/theme/                colors, accent options, Bricolage Grotesque type scale, icons
  ui/components/           pills, segmented control, stats, MapSketch (map placeholder), route projection
  ui/screens/              Welcome, Home, Record, Live, Save, Activity, Maps, Goals, You
app/schemas/               exported Room schema (for migrations)
app/src/test/              unit tests for the recording engine
```

## Recording

Tap Record, then **start**. The app asks for location (and, on Android 13+, notification) access the first time.

- **Every fix is written to Room as it arrives**, including rejected ones (`isFiltered = 1` plus the reason), so a track can be reprocessed later.
- **Filter**, in order: wall clock before 2020, manual pause, accuracy worse than 150 m (or missing), duplicate timestamp, auto-paused, implausible jump (faster than 12 m/s running, 30 m/s riding, 8 m/s walking), and jitter under 3 m. The first fix after a start or resume always reconnects the track. After 5 jumps in a row the filter starts over from the new position.
- **Three clocks** per fix: wall time, monotonic elapsed time, and moving time (elapsed minus pauses).
- **Auto-pause** (toggle on the Record screen): pauses after 10 s without movement and resumes on the first moving fix. Movement means reported GPS speed above 0.33 m/s, or the position moving more than the GPS accuracy over the last 4 s. The second test covers receivers that report speed 0.
- **Pause and lap events** are stored as separate rows.
- **Distance** uses haversine (R = 6,371 km). **Elevation gain** uses a 3 m dead band.
- **Foreground service** (`location` type) with a partial wake lock and a notification with Pause/Resume. It survives the UI being closed.
- **Crash recovery:** if the process dies mid-recording, the app reopens on the live screen with the recording paused and nothing lost. If the system restarts the service it tries to carry on recording (Android may refuse a background start; then the recording waits, paused). A finished-but-unsaved activity reopens on the save form.

Home lists your saved activities (sample cards are shown until the first one is saved), and an activity's page shows its route, totals and per-km splits rebuilt from the stored track.

### Testing with the emulator

```bash
adb emu geo fix 72.8777 19.0760 10
```

Send a fix like this once a second with a changing latitude to simulate a run. The emulator reports speed 0, which the auto-pause detector handles.

## Tests

```bash
./gradlew :app:testDebugUnitTest
```

## Next steps

1. Stats from the database: the This Week card, You analytics and Goals still show sample numbers.
2. Accelerometer-based auto-pause for runs (phone on the body) and BLE heart-rate straps.
3. Altitude to MSL via the AndroidX altitude converter (gain isn't affected, absolute height is).
4. Real maps: swap `MapSketch` for MapLibre with your own style.
5. Local backup: export/import your data (GPX/FIT files and a full archive). No backend or social features are planned.

## Licenses

Bricolage Grotesque is used under the SIL Open Font License (`licenses/BricolageGrotesque-OFL.txt`).
