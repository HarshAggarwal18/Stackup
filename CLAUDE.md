# StackUp — notes for Claude Code sessions

Offline-first Android workout journal. Personal/open-source (Apache-2.0). Not for the Play Store.
Package `io.github.harshaggarwal18.stackup`. Single `:app` module, Kotlin + Jetpack Compose + Room.

## Scope lock (do not add features beyond this list)
- P0: workouts (empty/routine/repeat), fast set logging, last-session values, exercise library + custom,
  routines, rest timer, exercise/routine/session notes, history + calendar, PRs + charts,
  process-death recovery, file backup/restore, CSV export.
- P1: set types, RPE/RIR, supersets, muscle distribution + heatmap, exercise pictures, body weight,
  e1RM, basic cardio, plate calculator, weekly/monthly summaries.
- P2 (only): body measurements, private progress photos, Health Connect steps (READ_STEPS only).
- Added by the owner: first-run setup + starter routines, app icon choice, features page (docs/UX_FIRST_RUN.md);
  plan import (Excel/CSV/AI reply, see docs/PLAN_IMPORT.md) and optional
  Google Drive backup (appDataFolder; needs the owner's Google Cloud project, phase D).
- Out of scope: food/water/sleep/mood, AI coach, social, ads, payments, widgets, GPS, watch app.

## Commands (JDK 21; SDK at /opt/android-sdk via local.properties)
- Build APK: `./gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk` (signed with this machine's
  debug key; official APKs come only from the Release workflow, signed with secret DEBUG_KEYSTORE_B642)
  or `./gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`
- Unit + Robolectric tests: `./gradlew testDebugUnitTest`
- Screenshots: `./gradlew testDebugUnitTest --tests '*ScreenshotTest*' -Proborazzi.test.record=true` → `app/build/screenshots/`
- Lint: `./gradlew lintDebug`
- CI: `.github/workflows/android.yml` (lint, tests, APK artifacts). Releases: `.github/workflows/release.yml`
  (Actions → Release → Run workflow, tag `v<versionName>`; signs from STACKUP_KEYSTORE and refuses APKs not signed with the secret's key, cert SHA-256 15c3c751…3d0671).

- Launcher icons: `AppActivity` is not exported; launcher entries are `<activity-alias>`es (`.MainActivity` = default,
  `.Icon{Buddy,Flex,Coach,Thumbs}[Clear]`), switched by `data/prefs/AppIcons.kt`. Regenerate icon images: `python3 tools/icons/build_icons.py`.
- Features list: edit `app/src/main/assets/help/features.txt`, then `python3 tools/help/build_features_md.py` (writes docs/FEATURES.md).
- Rebuild the exercise seed after editing `tools/catalog/catalog_v1.txt`: `python3 tools/catalog/build_catalog.py`
  (bump VERSION in the script so installed apps re-seed).

## Invariants (break none of these)
1. Room is the single source of truth; every user edit writes through immediately, in a transaction.
2. Units: mass in mg, length in µm, distance in mm, time in ms, all `Long`. Keep the typed value + unit
   (`entered_*`) so the same unit shows it back exactly. Never store `Double`.
3. History is a snapshot: sessions copy names/settings; routine or exercise edits never change history.
4. Only completed sets count in analytics; warm-ups are excluded from volume and PRs.
5. One active workout at a time (`active_workout` slot) and Start is idempotent (`client_token`).
6. Never destructive migrations. Bump the DB version + add a migration + test for any schema change
   once an APK has been shared. Schemas are exported to `app/schemas/`.
7. No network in normal operation (INTERNET is only for a user-started Drive backup); no analytics SDKs. Photos never leave app storage unless the person
   explicitly includes them in a backup.
8. Every touch target ≥ 48 dp; text ≥ 12 sp; icon buttons have content descriptions.
9. Design tokens come from the signed-off "C final" canvas (`ui/theme`): dark-first, no shadows, lime only for the main
   action and "more than last time", cyan = last time/info, coral = less/problem, white fill = a choice made.
   Characters are transparent cut-outs, never boxed.

## Conventions
- Packages: `core/` (units, ids, time), `data/` (db, prefs, repos), `domain/` (pure Kotlin logic, JVM-tested),
  `ui/` (theme, components, one package per screen), `nav/`.
- Dependencies are wired by hand in `AppContainer`; no DI framework.
- No placeholder features in shipped builds; if a flow is not built yet, its entry point is disabled and says so.
- Keep docs/PROGRESS.md updated at each checkpoint (what changed, commands run, results, next step).
