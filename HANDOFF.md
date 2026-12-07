# Handoff — where the 900s project stands (2026-12-07)

This file sums up the first session (done in Claude Code in VS Code) so the work can continue in Claude Code on the web.
The durable spec and rules are in `CLAUDE.md`. Delete this file once the first build works.

## Done
- Reviewed the idea, listed the missing pieces and agreed on defaults (all recorded in `CLAUDE.md`).
- Made a clickable 6-screen design sketch: https://claude.ai/artifact/4imCkmoUavPkD61TGiykJE
- Chose the stack, library versions, architecture, data model, CSV format and GitHub-based build and signing plan.

## Not done yet (next steps, in order)
1. Create the Android project skeleton: Gradle files (version catalog, no wrapper jar), manifest, theme, launcher icon (vector: a clock face with a mint quarter = 15 min), `.github/workflows/build.yml`.
2. Write the pure logic first, with tests: `SessionLogic`, `Csv`, time formatting.
3. Data layer: Room database, DataStore settings and session, repositories.
4. Alarms + notifications + receivers (see `CLAUDE.md`, Architecture).
5. Screens following the sketch: Home, Timer, Time's up, Log, History (+ edit, delete, add by hand, export), Settings.
6. Push, let GitHub Actions build, fix compile errors from the CI log, repeat until green.
7. Signing: create a PKCS12 keystore (alias `900s`) once, add the repo secrets `SIGNING_KEYSTORE_BASE64` and `SIGNING_PASSWORD`, back up the keystore outside the repo, then publish the first Release.
8. On the Samsung S24: install the APK from the Release page (allow "Install unknown apps" for the browser), allow notifications, set battery to Unrestricted, then test the timer with the screen off for a full block.

## Notes
- The owner's PC has Git and Java 8 (keytool is available at `C:\Program Files\Java\jre1.8.0_513\bin\keytool.exe`), but no JDK 17, no Android SDK and no `gh` CLI. Builds happen only on GitHub.
- Git identity (user.name and user.email) is not set on that PC.
