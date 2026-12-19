# Progress log

## 2026-12-19 — Phase A (foundation)
Done
- Gradle 9.9.4 wrapper (checksum pinned), AGP 9.5.3 (built-in Kotlin), Kotlin 2.5.0, KSP 2.3.16, Compose BOM 2026.12.00,
  Room 2.8.5, compileSdk 37.2 (Compose UI 1.13 requires ≥ 37.1), targetSdk 36, minSdk 28.
- Room schema v1 (`app/schemas/.../1.json`): catalog + FTS4 search, routines, sessions (snapshots), active-workout slot,
  body measurements, photos, step cache, rest timer, app meta.
- Units core (mg/µm/mm, exact lb/in/mi), number parsing, UUIDv7 ids, local-date helper.
- Theme tokens and components ported from the design canvas: plate buttons/cards, tags, speech bubble, header with
  standing character, 4-tab bottom bar with Start plate, segmented control, switch rows, empty state.
- 35 mascot cut-outs as WebP (1.4 MB), adaptive launcher icon (Plate Buddy, N1 cream) with themed monochrome layer.
- Settings screen: units and theme (DataStore). Backup rules: cloud backup only when end-to-end encrypted; photos never.
- CI workflow with pinned actions; stable signing key from the `DEBUG_KEYSTORE_B64` repository secret.
Verified
- `./gradlew testDebugUnitTest` → 23 tests, 0 failures (units, parsing, ids/dates, database, screenshots).
- `./gradlew assembleDebug` → success.
Next
- Phase B: catalog seed from the exercise list, library search, routines, active workout.

## 2026-12-19 — Phase B (workout core)
Done
- Catalog: 304 exercises (303 with pictures; Ski Erg has none) from `tools/catalog/catalog_v1.txt` →
  `python3 tools/catalog/build_catalog.py` → `assets/catalog/exercises.json`. Tracking type, load rule, primary/secondary
  muscles, rest and aliases per exercise; Indian names as aliases. Pictures: 309 trimmed WebP (440 px, 7.2 MB).
  Seeder is versioned and idempotent; never touches custom exercises, favourites or notes; archives removed rows.
- Library: FTS prefix search over names/aliases/equipment, filters (muscle, equipment, type, favourites), recent list,
  multi-select picker, exercise details (pictures, muscles, caution, persistent note, rest, history), custom exercises.
- Routines: list (tinted cards, start, duplicate, reorder, delete), editor (name, colour, note, exercises, goal
  weight and rep ranges per set).
- Workout: idempotent start (token per tap, one active slot), empty / routine / repeat; set rows with last time, goal,
  greyed hints (goal → last time → set above), tick fills empty fields from the hint, set types, RPE/RIR, duplicate,
  delete, add set, exercise menu (details, note for today, rest, move, superset, remove), workout note, rename,
  discard, finish (drops untouched sets). Every edit is saved immediately through one ordered write lane.
- Rest timer: DB-backed, monotonic clock within a boot and wall clock after reboot, pause/resume/±15 s/skip,
  vibrate/sound in app, inexact alarm + notification in background (no exact-alarm permission).
- Finish summary with explicit "update routine" and "save as routine"; history list with month calendar;
  workout detail with edit, repeat, save as routine, delete. Today: continue, start, week plate stack, routines, last.
- docs/ANALYTICS.md: counting rules (volume, warm-ups, dumbbells, bodyweight, assisted).
Verified
- `./gradlew testDebugUnitTest` → 40 tests, 0 failures (adds catalog seeding, search, full session flow, editing,
  repeat, deletion, set maths, rest timer maths, formats, 6 data-backed screenshots).
- `./gradlew lintDebug assembleDebug` → success (warnings only: ConstantLocale, ModifierParameter, OldTargetApi).
Not verified (needs a phone): notification delivery timing, vibration/sound, keyboard behaviour, real scrolling.
Next
- Phase C: PRs and e1RM, exercise charts, weekly muscle sets + body map, cardio pace, plate calculator, summaries.
