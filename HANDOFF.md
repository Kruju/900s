# Handoff: where the 900s project stands

The durable spec and rules are in `CLAUDE.md`. This file tracks progress.

## Done
- Spec, decisions and design sketch (https://claude.ai/artifact/4imCkmoUavPkD61TGiykJE).
- Full first version of the app written (2026-12-07), without a local compiler:
  - Gradle setup (version catalog, no wrapper jar) and `.github/workflows/build.yml`
  - pure logic + unit tests: `session/Session.kt`, `export/Csv.kt`, `util/TimeFormat.kt`
  - Room database, DataStore settings and session, repositories
  - alarms (`setAlarmClock`), notification channels per alert mode, receivers (alarm, boot, app update)
  - screens: Home, Timer, Time's up, Log, History (edit, delete, add by hand, CSV export), Settings
- Release signing key created on the owner's PC in `%USERPROFILE%\900s-signing` (never in the repo).

## Next
1. Get the GitHub Actions build green (compile errors show up as annotations on the failed run).
2. Owner adds the repo secrets `SIGNING_KEYSTORE_BASE64` and `SIGNING_PASSWORD` (files in `%USERPROFILE%\900s-signing`), so CI publishes signed Releases.
3. On the Samsung S24: install from the Releases page, allow notifications, set battery to Unrestricted (Settings screen), test a full block with the screen off.
4. Later ideas: full-screen "time's up" over the lock screen, custom soft chime, Quick Settings tile / widget, stats, CSV import, per-project counters on more screens.
