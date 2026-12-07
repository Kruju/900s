# 900s — project guide for Claude

900s (900 seconds = 15 minutes) is a personal Android app for timing and logging focus blocks.
It will be updated and extended almost entirely by an LLM, so keep the code explicit, small, tested and documented.

## Product spec (agreed with the owner)

Core loop:
1. Home: one big button starts a timer. Default length 15 min, adjustable (−/+ 5 min stepper and presets 10/15/20/30/45/60). The chosen length is remembered.
2. Optional "Working on" field before starting, so logging can be one tap.
3. When the timer ends the phone rings and/or vibrates (user setting), then asks:
   - **Log**: name (REQUIRED) + project (OPTIONAL), then save.
   - **Keep going**: adds another block the same length as the first (a setting can switch this to a fixed 15 min). Blocks in one session are logged as ONE entry with the total time.
4. A big counter of total time spent (all-time large, today small). Tap to switch units: seconds / minutes / hours / "× 900s". Later: counter per project (a project filter on the counter).
5. History list with one-tap **Export CSV** (Android share sheet).

Decisions already made (do not re-ask):
- Data stays **on the phone only** (Room/SQLite). No server. Cloud sync may come later, so use UUID ids and created/updated timestamps.
- **Android only, Kotlin + Jetpack Compose + Material 3.**
- If the user answers the alarm late, log the **planned** time. The next block starts when they tap Keep going.
- **Finish now** (early stop) logs the real elapsed time. Pause/resume exists. **Discard session** exists (with confirm).
- Rings about 60 s, then auto-silences (notification stays). Silence button. Option "Ring even on silent" (alarm audio stream), off by default.
- Edit/delete entries with Undo; add an entry by hand (forgot to start the timer).
- Re-arm the alarm after reboot and after app update (alarms are cleared on both).
- Dark mode follows the system. Pastel UI with DARK text on pastel colors (contrast).
- Owner's phone: **Samsung Galaxy S24** (Android 14+, One UI). Samsung is aggressive with background apps: use `AlarmManager.setAlarmClock`, and offer a Settings row to allow unrestricted battery use.

## Build and distribution

- The owner's PC CANNOT install a JDK or the Android SDK. **All builds run on GitHub Actions.** You usually cannot compile locally either, so:
  - use well-known, mutually compatible library versions (see below), avoid experimental APIs,
  - keep pure logic in plain Kotlin with JUnit tests (`gradle testDebugUnitTest` runs in CI).
- No Gradle wrapper jar in the repo (binary). CI uses `gradle/actions/setup-gradle` with `gradle-version: 8.10.2`.
- CI builds a release APK on every push to `main` and publishes it as a GitHub Release; the owner downloads the APK on the phone (optionally via the Obtainium app).
- **Signing:** every release must be signed with the SAME key or Android refuses the update (uninstall = data loss).
  The key comes from repo secrets `SIGNING_KEYSTORE_BASE64` and `SIGNING_PASSWORD` (alias `900s`, PKCS12, same store/key password).
  Never commit a keystore. Without the secrets, CI may build but must NOT publish a release.
- `versionCode` = `github.run_number` (env `VERSION_CODE`), `versionName` = `0.1.<run>`.

Known-good versions (late 2024 set, chosen because nothing can be compiled locally):
AGP 8.7.3, Gradle 8.10.2, Kotlin 2.0.21 (+ `org.jetbrains.kotlin.plugin.compose` 2.0.21), KSP 2.0.21-1.0.28,
Compose BOM 2024.12.01 (+ `material-icons-core` explicitly; Pause/Remove icons are NOT in core, draw them as ImageVectors),
core-ktx 1.15.0, activity-compose 1.9.3, lifecycle 2.8.7, Room 2.6.1, DataStore Preferences 1.1.1, JUnit 4.13.2.
compileSdk/targetSdk 35, **minSdk 33** (Android 13+, removes most API-level branches), JDK 17, applicationId `app.ninehundreds`.

## Architecture (planned)

Single module `app`, package by feature under `app.ninehundreds`:
- `session/` `Session` data class + `SessionLogic` (PURE state machine: IDLE → RUNNING ⇄ PAUSED → FINISHED → keepGoing/RUNNING or log/discard → IDLE). Store wall-clock timestamps (startedAt, runningSince, targetMillis, elapsedBeforeRun, finishedAt, blockMillis, blocks), never a ticking counter. `SessionRepository` persists it in DataStore and after every change calls one `sync()` that makes alarms + notifications match the state.
- `alarm/` `AlarmScheduler` (setAlarmClock for time-up, setExactAndAllowWhileIdle for auto-silence), `AlarmReceiver` (time up, silence, keep going from notification), `BootReceiver` (BOOT_COMPLETED + MY_PACKAGE_REPLACED → reconcile), `Notifier`.
- Notifications: a low-importance "running" notification with a system-rendered countdown (`setUsesChronometer` + `setChronometerCountDown`, `setWhen(endsAt)`); a high-importance "time's up" notification (CATEGORY_ALARM, FLAG_INSISTENT) with actions Keep going / Log / Silence. Channel sound/vibration cannot change after creation, so there is ONE CHANNEL PER ALERT CONFIG (ring+vibrate, ring, vibrate, silent × alarm-stream for "ring on silent") and the setting picks the channel. Silence = cancel and re-post on the silent channel.
- Permissions: POST_NOTIFICATIONS (ask at first Start; without it the app cannot ring → show a banner), USE_EXACT_ALARM, RECEIVE_BOOT_COMPLETED, VIBRATE, REQUEST_IGNORE_BATTERY_OPTIMIZATIONS.
- `data/` Room: `projects` (id UUID, name NOCASE unique, colorIndex, createdAt) and `entries` (id UUID, name, projectId FK SET NULL, startedAt, endedAt, durationSeconds, blocks, zoneId, createdAt, updatedAt). Store SECONDS, not minutes.
- `settings/` DataStore: blockMinutes, keepGoing mode, alert mode (RING/VIBRATE/BOTH/SILENT), ringOnSilent, counterUnit, csvSeparator.
- `export/` pure `Csv.build()` + exporter writing to cache and sharing via FileProvider.
  CSV: UTF-8 with BOM, CRLF, RFC 4180 quoting, columns `date,start,end,name,project,minutes,seconds`, ISO dates, 24 h times; separator comma (default) or semicolon (then decimal comma).
- `ui/` one file per screen (Home, Timer, TimesUp, Log, History, Settings) + `theme/Theme.kt` (ALL colors live there, light + dark) + `components/`. Single activity, simple screen switching (no navigation library), edge-to-edge with `WindowInsets.safeDrawing`.

## Rules

- NEVER use `fallbackToDestructiveMigration`. Any schema change: bump the Room version and write an explicit `Migration`. Losing the owner's history is the worst possible bug.
- Timer logic stays pure and unit-tested; Android side effects only in repositories/receivers.
- Colors only from `ui/theme/Theme.kt`. Touch targets ≥ 48 dp. Dark text on pastel backgrounds.
- User-facing strings are inline English for now; move to strings.xml when a second language is added.
- Keep files small and focused; comment the "why" of Android quirks (alarms, channels, permissions).
- Never commit keystores, passwords or `local.properties`.

## Design reference

Sketch of the 6 screens (Home, Timer running, Time's up, Log it, History + CSV export, Settings):
https://claude.ai/artifact/4imCkmoUavPkD61TGiykJE
Palette (light): background #F6F4FB, surface #FFFFFF, ink #26233A, ink-soft #5C5872, chip #F0EDF8,
lavender #E3DCFA / #D6CCF8, mint #CFF0E0 / #A8E3C8 (ring #7FD3AE), peach #FFE1D2 (time's up screen),
sky #CFE4FA, butter #FFE7A0 (export). Selected chips = ink fill with white text.
Project dot colors: #8FC3F0, #B6A6F2, #86D5B0, #F7B49A, #F2A7C3, #F2D479, #8ED4D0, #D0A8E8.
