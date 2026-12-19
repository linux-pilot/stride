# Stride

A personal, single-user Android fitness tracker in the "Soft Volt" style: tonal lavender surfaces, one loud accent, big lowercase type.
The screens follow the approved design canvas ("Stride app screens" artifact).

Stride is for one person only: no accounts, followers, clubs, kudos or feeds. Every activity, goal and stat is your own.

## Build and run

```bash
./gradlew :app:installDebug
```

Debug builds install as "Stride dev" (`app.stride.debug`) next to the release app and don't self-update.

### Release

```bash
./gradlew :app:assembleRelease
```

The version comes from `versionName` in `app/build.gradle.kts` (the version code is derived from it). Release builds are signed with the key described by `~/.stride-release/signing.properties` (or the file named in `STRIDE_SIGNING`); without it they come out unsigned. Updates only install over a build signed with the same key, so keep that key safe. Publish by tagging `v<version>` and attaching the APK to a GitHub release.

Kotlin, Jetpack Compose + Material 3, Navigation Compose, Room. minSdk 26, compileSdk 37.1.

## Layout

```
app/src/main/java/app/stride/
  MainActivity.kt          edge-to-edge host
  StrideApplication.kt     app singletons: Room database, repository and the Recorder
  recording/
    Track.kt               pure logic: GPS fix filter, auto-pause, haversine, splits, elevation
    BodyMotion.kt          pure logic: accelerometer "moving or still" for runs
    Recorder.kt            recording state machine, three clocks, writes every fix to Room, crash recovery
    RecordingService.kt    foreground location service: GPS, accelerometer, sea-level altitude, wake lock, notification
    AudioCues.kt           spoken per-km splits (text-to-speech, ducks your music)
    Format.kt              clock / pace / date formatting
  data/
    Stats.kt               pure logic: week/month/year totals, streaks, records, best efforts, goal progress
    StrideRepository.kt    saved activities, overview stats, goals and profile as flows
    GoalText.kt            goal titles, progress text and the editor's number format
    Gpx.kt                 GPX 1.1 export
    db/                    Room: activities, waypoints, pause_events, lap_events, goals, profile
  ui/StrideApp.kt          routes, nav graph, bottom bar with the centre Record button
  ui/theme/                colors, accent options, Bricolage Grotesque type scale, icons
  ui/components/           pills, segmented control, stats, MapSketch (route on a metre grid), projection
  ui/screens/              Welcome, Home, Record, Live, Save, Activity, Maps, Goals, You
  update/                  self-update from GitHub releases: check, download, verify, install
app/schemas/               exported Room schemas (for migrations)
app/src/test/              unit tests: recording engine, stats, goals, GPX, release parsing
app/src/androidTest/       database upgrade test (runs on a device or emulator)
```

## Recording

Tap Record, then **start**. The app asks for location (and, on Android 13+, notification) access the first time.

- **Every fix is written to Room as it arrives**, including rejected ones (`isFiltered = 1` plus the reason), so a track can be reprocessed later.
- **Filter**, in order: wall clock before 2020, manual pause, accuracy worse than 150 m (or missing), duplicate timestamp, auto-paused, implausible jump (faster than 12 m/s running, 30 m/s riding, 8 m/s walking), and jitter under 3 m. The first fix after a start or resume always reconnects the track. After 5 jumps in a row the filter starts over from the new position.
- **Three clocks** per fix: wall time, monotonic elapsed time, and moving time (elapsed minus pauses).
- **Auto-pause** (toggle on the Record screen): pauses after 10 s without movement and resumes on the first moving fix. Movement means reported GPS speed above 0.33 m/s, or the position moving more than the GPS accuracy over the last 4 s. The second test covers receivers that report speed 0. A fix that would need an impossible speed to get there doesn't count as moving.
- **Runs also use the accelerometer:** while it says you're moving, the run never auto-pauses; when it says you've started again, the run resumes at once instead of waiting for GPS.
- **Altitude** is converted to height above sea level where the phone can do it (one datum per activity).
- **Audio cues** (toggle on Record, Live or in settings) announce each kilometre: split time and total time.
- **Pause and lap events** are stored as separate rows.
- **Distance** uses haversine (R = 6,371 km). **Elevation gain** uses a 3 m dead band.
- **Foreground service** (`location` type) with a partial wake lock and a notification with Pause/Resume. It survives the UI being closed.
- **Crash recovery:** if the process dies mid-recording, the app reopens on the live screen with the recording paused and nothing lost. If the system restarts the service it tries to carry on recording. Recent Android versions refuse that from the background; then the recording waits, paused, and a notification says so.

## Your data

- **Home:** this week against your weekly distance goal, your streak, and your activities with route thumbnails.
- **You:** week / month / year totals with a comparison to the same stretch of the previous period, active days, moving time, run pace trend, sport mix, best 1 / 5 / 10 km and personal records. Settings: your name, accent colour, audio cues.
- **Goals:** distance, climb, number of activities or moving time, per week, month or year, for one sport or all. Progress is always worked out from your saved activities.
- **Maps:** your own routes, one at a time, with your other routes drawn faintly at the same scale. No map tiles are downloaded.
- **Activity:** route, totals, best efforts and per-km splits rebuilt from the stored track. Export as GPX or delete.

Everything is stored in a local database. Android's own backup may include the database. The only network use is the update check below.

## Install and updates

Download `stride-<version>.apk` from [Releases](https://github.com/linux-pilot/stride/releases) and open it on your phone (allow your browser to install apps when Android asks).

Stride updates itself from those releases. With **Update automatically** on (settings on the You tab, on by default) it asks GitHub once a day for the latest release, downloads a newer APK, checks its size and SHA-256, and installs it the next time you leave the app. It never installs during a recording. Android 12+ updates it without asking once Stride may install apps; older versions show the usual "update this app?" prompt. Turn it off and use **Check now** instead if you prefer. GitHub sees your IP address when the app checks.

### Testing with the emulator

```bash
adb emu geo fix 72.8777 19.0760 10
```

Send a fix like this once a second with a changing latitude to simulate a run. The emulator reports speed 0, which the auto-pause detector handles.

## Tests

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest   # needs a device or emulator; uninstalls the app afterwards
```

## Next steps

1. BLE heart-rate straps.
2. Import, and a full-archive export (GPX already works per activity).
3. Optional real maps (MapLibre) behind a setting, since tiles would reveal where you are to a tile server.

No backend or social features are planned.

## License

MIT, see `LICENSE`. Bricolage Grotesque is used under the SIL Open Font License (`licenses/BricolageGrotesque-OFL.txt`).
