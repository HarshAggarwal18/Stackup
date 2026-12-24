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

## 2026-12-19 — Phases C, D, E (complete feature set, 1.0.0)
Done
- Phase C: records (12 kinds, recomputed from history), Epley e1RM, exercise charts, "vs last time" in the workout,
  weekly/monthly summaries, consistency, muscle sets + front/back body map, cardio pace/speed, plate calculator.
- Phase D: body weight + measurements (custom types, kg/lb, cm/in, charts), private progress photos (camera +
  Photo Picker, EXIF stripped, compare), Health Connect steps (READ_STEPS only, local-day aggregates, cached,
  no-data ≠ 0), file backup/restore (validated zip, replace or merge, optional photos), CSV export,
  Google Drive appDataFolder backup (needs the owner's Cloud project), plan import (xlsx/csv/AI text →
  routines + "Next in your plan") and routine export to the same Excel format. docs/PLAN_IMPORT.md.
- Phase E: release build (R8, 14 MB, debug-key signed so it updates earlier installs), version 1.0.0 (code 3),
  CI uploads `StackUp-<run>` (release) and `StackUp-debug-<run>`. README: features, permissions, Health Connect,
  Drive setup, limitations.
Verified
- `./gradlew testDebugUnitTest` → 68 tests, 0 failures (adds analytics, plates, plan parser, backup round trip and
  rejection, steps states/cache/date range, photo delete, plan import/advance/export, summaries).
- `./gradlew lintDebug assembleDebug assembleRelease` → success; release cert SHA-256 15c3c751…3d0671.
Not verified (needs a phone): rest notification timing, vibration/sound, Health Connect + Samsung Health, camera,
Google sign-in/Drive, release build at run time, large-font layouts of the new screens.
Next
- Owner: install 1.0.0, run one workout, try plan import; set up the Google Cloud project for Drive (README).

## 2026-12-20 — 1.1.0 (final feature set, permanent signing key)
Done
- Steps: 7-day, 30-day and 12-week (average per day, Monday–Sunday) views; cache keeps 84 days.
- Design check of the Phase C/D screens via new screenshots (`MoreScreensScreenshotTest`: progress light/dark,
  exercise, summary light/dark, plates, body, steps, plan import, backup). Fixed: dark-mode text on tinted cards
  (onBright → ink on *L tints, 16 places), equal-width segmented switches, duplicate equipment chip.
- `LongHistoryTest`: 208 workouts / 3,328 sets over two years. Exercise records 19 ms, year summary 60 ms,
  month summary 29 ms, search under 1 ms, logged list 35 ms (Robolectric, JVM).
- Signing: CI decodes secret `DEBUG_KEYSTORE_B642` to a file and passes it in STACKUP_KEYSTORE (AGP on the runner
  ignored ~/.android/debug.keystore and made random keys: 1d0d6525…, 946feb48…). The secret holds the original key,
  cert SHA-256 15c3c751…3d0671, so 1.1.0 updates 0.2.0/1.0.0 in place. Release checks APK cert == secret's cert;
  optional pin via repository variable STACKUP_CERT_SHA256.
- Version 1.1.0 (code 4); release notes in docs/releases/v1.1.0.md.
Verified
- `./gradlew lintDebug testDebugUnitTest` → 79 tests, 0 failures; lint clean.
Not verified (needs a phone): as for 1.0.0.

## 2026-12-20 — 1.2.0 (first run, UX pass, icon choice)
Done
- First-run setup (`ui/setup`): place → days → units → ready; creates starter routines (`domain/start/StarterPlans`,
  `data/start/StarterRepository`) and starts them as the active plan. Skippable; "I already have a plan" → Import.
  People with existing data skip setup (`MetaDao.hasUserData`, checked in `AppActivity` before the first frame).
- Today: plan card with training/rest-day context, new-user choices, getting-started checklist (ticks from data),
  weekly goal against training days. Routines: starter routines + import entries. One-time `CoachTip`s in workout,
  routine editor, exercise picker and Progress. Settings: You (name, training days), App icon picker + background
  switch (activity-aliases), Help (features page, show tips again).
- Features page from `assets/help/features.txt`; docs/FEATURES.md generated by `tools/help/build_features_md.py`.
- `MainActivity` renamed `AppActivity` (not exported); `.MainActivity` is now the default launcher alias, so
  existing home-screen shortcuts keep working. Version 1.2.0 (code 5).
Verified
- `./gradlew lintDebug testDebugUnitTest assembleRelease` → 91 tests, 0 failures; lint clean.
- Screenshots checked: setup steps, Today (rest day, new user light/dark), features, settings.
Not verified (needs a phone): launcher icon switching on Samsung One UI (launchers can take a moment or drop the
home-screen shortcut), plus the 1.0.0 list.
Next
- Owner: install 1.2.0, try one full workout from a starter routine; report anything confusing.

## 2026-12-20 — 1.2.1 (step sources, reduced motion)
Done
- Steps: `StepsSource.dailySteps` returns `DailySteps(totals, origins)`; origins are Health Connect's
  `AggregationResult.dataOrigins`. The last good refresh stores them in app_meta `step_sources` (no schema change);
  the Steps screen shows app names (`StepApps.label`: PackageManager label, then a known-name map, else the package).
  Manifest `<queries>` adds Samsung Health and the Health Connect rationale intent so names can be resolved.
- Motion: Compose already scales its animations by Android's animator duration scale (checked in
  ui-android 1.13.1, `WindowRecomposer`). Added `LocalReducedMotion` (ContentObserver on that setting) and use it to
  drop navigation transitions and the button press movement; default navigation fades shortened to 180/120 ms.
- Version 1.2.1 (code 6).
Verified
- `./gradlew lintDebug testDebugUnitTest assembleRelease` → 93 tests, 0 failures; lint clean.
- Screenshot of the Steps screen with two sources.
Not verified (needs a phone): real source names from Samsung Health; the motion setting on a device.

## 2026-12-20 — 1.3.0 (C final design)
Done
- New look from the signed-off "C final" canvas: dark-first, Barlow and Barlow Condensed (OFL), no shadows; lime only
  for the main action and "more than last time", cyan for last time, coral for less, white fill for a choice made.
  Fredoka and Nunito removed.
- Navigation: Train (Today, Routines, Exercises) / History / Stats / Body; a Resume bar above the tabs while a workout runs.
- Train → Today: week strip, plan line, "Next workout" with last time's numbers, body weight and steps tiles.
- Workout: logging panel under the thumb (weight in plate steps with barbell plates per side, reps row with last
  time marked, one Log button); rest timer takes over the panel; after a set, a tag shows what changed
  (`SetChange`); per exercise a volume bar against last time.
- Finish screen: "More than last time on X of Y lifts" (decided by top weight, then reps, time, distance; volume
  alone does not decide), per-lift tags, records grouped by lift, "Make today's numbers the goals" only on request.
- Stats: answer first ("Are you getting stronger?"), 8-week grid per lift (`domain/analytics/Overload`), e1RM chart
  with lift picker, records, muscle sets and body map, totals. Body: weight with 7-day average, photos, measurements, steps.
- Setup in four steps: you (name, kg/lb, cm/in), training (where, goal, experience, days), body and kit (weight, step
  goal, Health Connect, bar, rest), plan ready. Goal sets starter rep ranges and experience sets starter set counts
  (weighted plans only). New settings keys `train_goal`, `experience`.
- Exercise page: muscle chips (filled = main, outlined = also works).
- Start-up housekeeping now finishes before `catalogReady` (fixes a test race with the photo folder).
Verified
- `./gradlew testDebugUnitTest` → 111 tests, 0 failures (new: OverloadTest, SetChangeTest, ComparisonDirectionTest,
  goal/experience starter tests, 4-step setup flow, panel and finish screenshots).
- `./gradlew lintDebug` → 0 errors. `./gradlew assembleRelease` → success.
- Screenshots checked: workout (panel and rest, light and dark), finish, setup steps, Train, Stats, Body, Steps,
  History, Library, Settings, Features, 200% text.
Not verified
- On a phone: the panel with the keyboard, notifications at 0:00, Health Connect permission from setup.
Next
- Licensed exercise instructions; Ski Erg picture; Drive setup (owner).

## 2026-12-20 — 1.3.1 (setup fix)
Done
- First-run setup: "I already have a plan" and "I'll build my own routines" used to call `finish()`, which saved
  only the name and left setup, skipping body and kit and dropping units, days, goal and experience. Both now set a
  path and continue to body and kit; `saveAnswers()` saves everything; then Import opens PlanImport and Own shows
  "You're set" with "Build my first routine" (new `SetupExit.NewRoutine` → routine editor).
- Skip keeps answers from steps confirmed with Continue.
- Tests reset the process-wide settings store before each first-run test (it leaked between tests).
Verified
- `./gradlew testDebugUnitTest` → 114 tests, 0 failures (new: import path, own path, skip keeps answers).
- `./gradlew lintDebug` → 0 errors.

## 2026-12-24 — 1.3.2 (plan import fixes)
- Owner report: importing a new plan added routines but left the old plan's; no way to keep the old plan's place; Import button hidden; too much scrolling.
- Root causes: `PlanRepository.import` only created routines; one plan slot, so the old place was lost; the import screen had no navigation-bar inset, so its last button sat under Android's buttons; the preview listed every set of every week.
- `PlanRepository`: `impact()` (dry run), `import(replace, keepPlace)` in one transaction; Replace reuses same-name routines in place (old plan's first), deletes the old plan's others, keeps blank weight/rest/note from the reused routine; Keep both parks the old plan. Paused plans in `app_meta` key `paused_plans` (max 8): `paused`, `resume`, `forget`; `stop` and `begin` park the current plan.
- `PlanImportScreen` ("Plans"): sticky bottom bar with reason text, folded weeks/days/notes/problems, Replace / Keep both dialog with Keep my place, paused plans list, compact start page. `preload` parameter for tests.
- Tests: `PlanSwitchTest` (4), `PlanScreenTest` (2, screenshots p_*.png). The paste dialog's text field never goes idle under Robolectric, so the screen test loads the plan directly.

## 2026-12-24 — 1.4.0 (clean replace, clear all, final pass)
- Owner report: after Replace, earlier routines were still there; wants Clear all routines with a real confirmation; fix anything else left.
- Root cause: Replace only removed the followed plan's routines; leftovers from earlier imports, starters and hand-made routines stayed, and with no followed plan import never asked.
- `PlanRepository`: `layout()` (days with the same name and content share one routine), Replace removes every routine not reused (`keepOwn` keeps hand-made ones, told apart by the "From plan “" / "Starter routine" note), routines reordered to plan order, paused plans pruned; `impact()` gives both effects; `deleteRoutine()` (plan day becomes a rest day; empty plan stops); `clearAllRoutines()`.
- UI: choice dialog always shown when routines exist, lists removals, switches for keep own / keep place; Routines → Clear all routines (switch + Delete all); Exercise page Add to workout bar (watches the open workout's exercises); paste dialog shows long pastes as a summary; `StackUpRoot` pads every non-tab screen above the navigation bar.
- Tests: `PlanSwitchTest` (8), `PlanScreenTest` (4).
