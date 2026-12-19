# StackUp — Low-Level Design (LLD)

Version 1.0-draft · 19 Dec 2026 · Companion to HLD.md. Everything here can be built and tested without a server.

## 1. Toolchain (checked against Google Maven / Maven Central on 19 Dec 2026)

| Item | Version | Note |
|---|---|---|
| JDK | 21 (installed in cloud) | Gradle toolchain = 21 |
| Gradle wrapper | 9.9.4 | Checked on services.gradle.org |
| Android Gradle Plugin | 9.5.3 | Latest stable |
| Kotlin | 2.5.0 + Compose compiler plugin | KSP 2.3.16 for Room |
| compileSdk / targetSdk / minSdk | 37 / 36 / 28 | Target raised after testing on your phone. minSdk 28 gives `ImageDecoder` (animated WebP) and covers ~97% of active devices |
| Compose BOM | 2026.12.00 | Material 3, Navigation Compose 2.10.2 (type-safe routes) |
| Room | 2.8.5 | KSP, exported schemas, auto + manual migrations |
| DataStore Preferences | 1.3.0 | |
| Lifecycle / Activity Compose | 2.11.1 / 1.13.1 | |
| Core KTX / SplashScreen | 1.20.0 / 1.2.0 | |
| Health Connect client | 1.1.0 | Steps only |
| kotlinx-coroutines / serialization | 1.11.0 / 1.13.0 | Serialization for backup JSON and nav routes |
| Tests | JUnit 4.13.2, Truth 1.4.5, Robolectric 4.18.1, Roborazzi 1.82.0, Room testing | |
| **Not used** | Hilt, Coil, Retrofit, Firebase, analytics SDKs, chart libraries | Small graph; built-in `ImageDecoder`; Canvas charts; no network |

Versions are pinned in `gradle/libs.versions.toml`. Phase A verifies they resolve and build together; any change gets logged in `docs/PROGRESS.md`.

## 2. Source layout

```
app/src/main/java/<pkg>/
  StackUpApp.kt  AppContainer.kt  MainActivity.kt  nav/StackUpNavHost.kt  nav/Routes.kt
  core/        Units.kt  Mass.kt  Length.kt  Distance.kt  Clock.kt  LocalDates.kt  Ids.kt  Result.kt  Formatters.kt
  data/db/     StackUpDatabase.kt  Converters.kt  entity/*.kt  dao/*.kt  migration/*.kt  Callbacks.kt (partial indexes, triggers)
  data/repo/   WorkoutRepository.kt  ExerciseRepository.kt  RoutineRepository.kt  MetricsRepository.kt  StepsRepository.kt (+ *Impl)
  data/catalog/ CatalogSeeder.kt  CatalogJson.kt
  data/backup/ BackupWriter.kt  BackupReader.kt  BackupValidator.kt  RestoreEngine.kt  CsvExporter.kt  BackupModels.kt
  data/health/ HealthConnectGateway.kt  StepsMapper.kt
  data/media/  PhotoStore.kt  AssetImageLoader.kt  AnimatedAsset.kt
  data/prefs/  SettingsStore.kt  Settings.kt
  domain/units/ UnitConverter.kt
  domain/analytics/ Volume.kt  OneRepMax.kt  PersonalRecords.kt  MuscleDistribution.kt  Summaries.kt  Cardio.kt
  domain/plates/ PlateCalculator.kt
  domain/timer/ TimerMath.kt  RestTimerState.kt
  domain/templates/ RoutineDiff.kt
  domain/validation/ Ranges.kt
  notify/      RestTimerNotifier.kt
  ui/theme/    Color.kt  Type.kt  Shape.kt  Spacing.kt  Motion.kt  Theme.kt
  ui/components/ SetRow.kt  NumberField.kt  StackCard.kt  Chips.kt  LineChart.kt  BarChart.kt  BodyMap.kt  MascotImage.kt  ExerciseImage.kt  EmptyState.kt  ConfirmDialog.kt  UndoSnackbar.kt
  ui/<feature>/ <Feature>Screen.kt  <Feature>ViewModel.kt  <Feature>UiState.kt   (today, workout, library, routines, history, progress, body, steps, settings, onboarding, summary, plates)
app/src/main/assets/  catalog/catalog-v1.json  exercises/<id>[_a|_b].webp  anim/<id>.webp  mascots/*.webp  muscles/*.webp
app/src/main/res/     mipmap-anydpi/ic_launcher.xml (adaptive + monochrome)  xml/data_extraction_rules.xml  xml/backup_rules.xml  xml/file_paths.xml  font/*.ttf
app/schemas/          Room schema JSON per version (migration tests)
app/src/test/         unit + Robolectric + Roborazzi tests;  fakes/FakeHealthConnectGateway.kt (test-only)
tools/assets/normalize_assets.py   tools/catalog/build_catalog.py   tools/catalog/muscle_map.csv
```

## 3. Database schema (Room, version 1)

Conventions:
- IDs are `TEXT` UUIDv7 (time-sortable). Seeded exercises use their stable catalog ID (`BB01`).
- All timestamps are `INTEGER` epoch milliseconds UTC. Every session/measurement also stores `zone_id` and a precomputed `local_date` (`yyyy-MM-dd`) so calendar buckets never shift when the user travels.
- Foreign keys are on. Indexes cover every FK and every common filter.

### 3.1 Catalog (seeded, updatable) and user state (never overwritten by seeding)

| Table | Columns (type, constraint) |
|---|---|
| `exercise` | `id` TEXT PK · `name` TEXT NOT NULL · `group_key` TEXT (barbell, dumbbell, …, yoga, indian_traditional, sports) · `equipment` TEXT · `tracking` TEXT NOT NULL (enum §5) · `load_convention` TEXT NOT NULL (`TOTAL`, `PER_IMPLEMENT`, `BODYWEIGHT_PLUS`, `ASSISTED`, `NONE`) · `implements` INT NOT NULL DEFAULT 1 (2 for paired dumbbells/clubs) · `counts_for_muscle_sets` INT 0/1 · `caution` TEXT NULL (`ADVANCED`, `NECK`, `KNEE`, `COACH_ONLY`) · `image_key` TEXT NULL · `image_b_key` TEXT NULL · `anim_key` TEXT NULL · `instructions` TEXT NULL (licensed text only) · `source` TEXT (`STACKUP`,`WGER`,`USER`) · `license` TEXT NULL · `author` TEXT NULL · `source_url` TEXT NULL · `default_rest_s` INT NULL · `is_custom` INT 0/1 · `archived` INT 0/1 · `seed_version` INT · `created_at`, `updated_at` |
| `exercise_alias` | `exercise_id` FK→exercise CASCADE · `alias` TEXT · `lang` TEXT · PK(exercise_id, alias) |
| `exercise_muscle` | `exercise_id` FK CASCADE · `muscle` TEXT (15-value enum §6.4) · `role` TEXT (`PRIMARY`,`SECONDARY`) · PK(exercise_id, muscle) |
| `exercise_fts` | FTS4 (`unicode61 remove_diacritics 2`) virtual table: `exercise_id` UNINDEXED, `text` = name + aliases + equipment + group. Rebuilt for one exercise whenever it or its aliases change |
| `exercise_user` | `exercise_id` PK FK CASCADE · `favorite` INT · `note` TEXT (**persistent exercise note**) · `rest_s` INT NULL (override) · `last_used_at` INT NULL · `use_count` INT · `bar_kg_override` NULL |

### 3.2 Routines (templates)

| Table | Columns |
|---|---|
| `routine` | `id` PK · `name` NOT NULL · `note` TEXT (**routine note**) · `position` INT · `archived` · `created_at`, `updated_at` |
| `routine_exercise` | `id` PK · `routine_id` FK CASCADE · `exercise_id` FK RESTRICT · `position` INT · `superset_key` TEXT NULL · `rest_s` INT NULL · `note` TEXT · UNIQUE(routine_id, position) DEFERRABLE via rewrite-on-reorder |
| `routine_set` | `id` PK · `routine_exercise_id` FK CASCADE · `position` · `set_type` · `target_reps_min` INT NULL · `target_reps_max` INT NULL · `target_load_mg` INT NULL · `target_duration_ms` NULL · `target_distance_mm` NULL · `target_rpe_x10` NULL |

### 3.3 Sessions (history — snapshots, independent of templates)

| Table | Columns |
|---|---|
| `session` | `id` PK · `client_token` TEXT **UNIQUE** (idempotency) · `routine_id` FK SET NULL · `name` TEXT (snapshot) · `status` TEXT (`ACTIVE`,`FINISHED`,`DISCARDED`) · `started_at` · `ended_at` NULL · `zone_id` · `local_date` · `note` TEXT (**session note**) · `created_at`, `updated_at` |
| `session_exercise` | `id` PK · `session_id` FK CASCADE · `exercise_id` FK **SET NULL** · `name_snapshot` NOT NULL · `tracking_snapshot` · `load_convention_snapshot` · `muscles_snapshot` TEXT (JSON, for analytics if the exercise is later edited/deleted) · `position` · `superset_key` NULL · `rest_s` NULL · `note` TEXT (this-session note) |
| `session_set` | `id` PK · `session_exercise_id` FK CASCADE · `position` · `set_type` (`NORMAL`,`WARMUP`,`DROP`,`FAILURE`) · `completed` INT 0/1 · `completed_at` NULL · `load_mg` INT NULL · `assist_mg` INT NULL · `reps` INT NULL · `duration_ms` INT NULL · `distance_mm` INT NULL · `rpe_x10` INT NULL (10–100) · `rir` INT NULL (0–10) · `entered_unit` TEXT NULL (`KG`,`LB`) · `entered_value_x100` INT NULL · `target_*` (copied from the routine at start, for "planned" display) |

**Partial unique index** (created in `Callbacks.onCreate` and in migrations): `CREATE UNIQUE INDEX one_active_session ON session(status) WHERE status='ACTIVE'`. This makes a second active workout impossible, even with a double-tap race.

**Indexes:** `session(local_date)`, `session(status)`, `session_exercise(session_id, position)`, `session_exercise(exercise_id)`, `session_set(session_exercise_id, position)`, `routine_exercise(routine_id, position)`, `exercise(group_key)`, `exercise_muscle(muscle)`, `exercise_user(favorite)`, `exercise_user(last_used_at)`.

### 3.4 Body, photos, steps, timer

| Table | Columns |
|---|---|
| `measurement` | `id` PK · `kind` (`BODY_WEIGHT`,`WAIST`,`CHEST`,`HIPS`,`ARM_L`,`ARM_R`,`THIGH_L`,`THIGH_R`,`CALF_L`,`CALF_R`,`CUSTOM`) · `custom_type_id` FK NULL · `value_canonical` INT (mg for weight, µm for length) · `entered_unit` · `entered_value_x100` · `measured_at` · `zone_id` · `local_date` · `note` |
| `custom_measurement_type` | `id` PK · `name` UNIQUE · `unit_kind` (`LENGTH`,`NUMBER`) · `archived` |
| `progress_photo` | `id` PK · `file_name` (UUID.jpg in `filesDir/photos`) · `taken_at` · `zone_id` · `local_date` · `note` · `pose` NULL (`FRONT`,`SIDE`,`BACK`) · `width` · `height` · `bytes` · `sha256` |
| `step_day` | `local_date` PK · `steps` INT · `fetched_at` · `complete` INT (0 = today/partial) |
| `rest_timer` | singleton `id`=1 · `session_id` NULL · `session_set_id` NULL · `state` (`IDLE`,`RUNNING`,`PAUSED`,`DONE`) · `duration_ms` · `started_wall_ms` · `started_elapsed_ms` · `boot_count` · `paused_remaining_ms` NULL |
| `app_meta` | `key` PK · `value` (catalog seed version, last backup time, …) |

**Settings (DataStore):**
- units: mass kg/lb, length cm/in, distance km/mi
- theme: system/light/dark
- week start: locale default or Mon/Sun
- timer: default rest seconds, sound, vibration, notifications on/off
- bar weights and plate inventory per unit
- show coach pictures, onboarding done

## 4. Units and precision

| Quantity | Stored as | Input precision | Conversion |
|---|---|---|---|
| Mass (load, body weight) | `Long` **milligrams** | 0.01 of the entered unit | 1 lb = 0.45359237 kg exactly; `mg = round(value × 453592.37)` for lb |
| Length (measurements) | `Long` **micrometres** | 0.1 cm / 0.1 in | 1 in = 25.4 mm exactly |
| Distance | `Long` **millimetres** | 0.01 km / 0.01 mi / 1 m | 1 mi = 1609.344 m exactly |
| Duration | `Long` **milliseconds** | 1 s | — |

**Display rule:**
- If the display unit equals the entered unit, show the entered value exactly (no round-trip drift).
- Otherwise convert from canonical and round half-even to 0.1 (mass) or 0.1 (length).

Weights use `BigDecimal` at the input edge; `Double` is never used for storage.

**Validation ranges** (soft, neutral messages, e.g. "That looks unusual — save anyway?"):

| Field | Range |
|---|---|
| Load | 0–1,000 kg |
| Reps | 0–1,000 |
| Duration | 0–24 h |
| Distance | 0–1,000 km |
| Body weight | 20–400 kg |
| Lengths | 1–300 cm |
| RPE | 1–10 in steps of 0.5 |
| RIR | 0–10 |

Values that are NaN, infinite or negative are rejected.

## 5. Tracking types

| `tracking` | Fields shown | Counts in **weighted volume**? | Examples |
|---|---|---|---|
| `WEIGHT_REPS` | load, reps | Yes: load × reps | Bench press, leg press |
| `BODYWEIGHT_REPS` | reps, optional added load | Only the added load × reps → "added-load volume"; reps tracked separately | Push-up, Dand, Baithak, weighted pull-up |
| `ASSISTED_REPS` | assist load, reps | No (assistance is not lifting volume) | Assisted pull-up machine |
| `DURATION` | time, optional added load | No (time under tension tracked as total time) | Plank, wall sit, yoga holds, mallakhamb session |
| `DISTANCE_DURATION` | distance, time | No (cardio: distance, time, pace) | Running, cycling, rowing |
| `DISTANCE` | distance per attempt | No | Long jump, shot put, Yo-Yo test (total distance) |
| `REPS_ONLY` | reps (rounds) | No | Surya Namaskar rounds, skipping counts |

**Dumbbell convention:**
- `PER_IMPLEMENT` exercises take the load of **one** dumbbell or kettlebell, which is how people say it ("2 × 20 kg dumbbells" → enter 20).
- Volume = load × reps × **implement count** (2 for paired-dumbbell exercises, 1 for one-arm work), stored in the catalog as `implements`. Volume therefore reflects the total weight moved, and the convention is shown in the help screen.
- PRs compare entered per-implement loads, so they're never doubled.

## 6. Analytics (domain/analytics — pure functions, unit-tested)

**6.1 Eligible set.** `completed == true` and `set_type != WARMUP`. Drop and failure sets **count** toward volume and set counts. They are excluded from e1RM/heaviest-weight PRs only when a toggle says so (default: included).

**6.2 Volume.** `Σ load_kg × reps × implements` over eligible `WEIGHT_REPS` sets, plus added-load volume shown separately for `BODYWEIGHT_REPS`. Units follow the user's mass unit; values over 10,000 show as "12.4 t" (or "27.3k lb").

**6.3 e1RM (estimated).** Epley: `e1RM = w × (1 + r/30)` for 2 ≤ r ≤ 12, and `e1RM = w` for r = 1. Not computed for r > 12, non-`WEIGHT_REPS` types or `PER_IMPLEMENT` loads with mixed implement counts. Always labelled "estimated", with help text stating the formula and its limits.

**6.4 Muscle distribution.** Vocabulary (15 values): chest, shoulders, biceps, triceps, forearms, back_lats, traps_neck, lower_back, abs, obliques, glutes, quadriceps, hamstrings, calves, hips_adductors.
- Each eligible set counts **1** for every PRIMARY muscle of its exercise. Secondary muscles are shown as a separate, lighter "also worked" count and are **never added to the total**.
- Exercises with `counts_for_muscle_sets = false` (cardio, sports, stretches) are excluded and listed as "Other activity".
- The heatmap colours the 15 regions by primary-set count, in 5 steps with a legend. It is a training-volume map, not muscle activation or recovery, and the screen says so.

**6.5 Personal records.** For each exercise and metric: heaviest load (any reps ≥ 1), best e1RM, most reps at a given load (±0 tolerance), best set volume, best session volume. For bodyweight types the metric is most reps; for duration types, longest time; for distance, longest distance or fastest pace for the same distance band.
- **Chronological evaluation:** sort eligible sets by `completed_at` (then session start, then position) and mark a set as a PR if it beats the best *strictly earlier* value.
- **Recomputed from scratch per exercise** whenever that exercise's sets change (a Flow over its sets), so edits and deletes always give correct, consistent PR flags. The cost is small (O(n) per exercise); histories with up to 10k sets per exercise are tested.

**6.6 Summaries.**
- Weekly and monthly buckets use `local_date` and the week-start setting.
- Each bucket shows: sessions, total time (Σ ended − started), weighted volume, sets per primary muscle, PR count, cardio distance and time, and active days on a calendar strip.
- No calories, body-fat or "readiness" numbers.

**6.7 Cardio.** `pace = duration / distance` (min per km or mi) and `speed = distance / duration`, computed only when both are > 0. Otherwise "—".

## 7. Plate calculator (domain/plates)

- **Input:** target total, bar weight, plate inventory per side (denomination → pairs available), unit.
- **Algorithm:** `perSide = (target − bar) / 2`. Search plate combinations up to that value, using the available counts (bounded subset sum over integer milligrams). Return the **exact** combination using the fewest plates.
- **If the target can't be made exactly:** say so, and show the nearest achievable weights below and above (e.g. "Closest: 61.25 kg or 63.75 kg"). Never round silently.
- **Edge cases:** target < bar → "Bar alone is 20 kg"; fractional plates (0.25 kg, 1.25 lb) supported; per-side output sorted heavy to light.

## 8. Timers (domain/timer + notify)

**Elapsed workout time** = `now_wall − started_at`, displayed only and recomputed every second. Device time changes affect only the display, never stored data.

**Rest timer reconstruction:**
```
remaining =
  if state == PAUSED                          -> paused_remaining_ms
  if state == RUNNING and bootCount == stored -> duration − (elapsedRealtime() − started_elapsed_ms)   // monotonic
  if state == RUNNING and rebooted            -> duration − (now_wall − started_wall_ms)           // fallback
  clamp to [0, duration];  0 ⇒ DONE
```
- Completing a set and starting the timer happen in **one transaction**. Pause, resume, skip and ±15 s rewrite the row.
- **Alert:** while the app is in the foreground, a coroutine counts down and plays sound/vibration at 0. In the background, a notification with a system **chronometer countdown** (`setUsesChronometer(true)` + `setChronometerCountDown(true)`) shows the exact time with no app work, plus an inexact alarm for the end alert, which may be late in Doze; this is disclosed.
- No exact alarms, no foreground service.

## 9. Active workout: state and idempotency
- `StartWorkout(clientToken)`: `INSERT OR IGNORE` on `client_token`, plus the one-active partial index. A retry or double-tap returns the same session.
- Every field edit triggers a debounced 300 ms write through `upsertSet`. ✓, add, remove and reorder are immediate. Reorder rewrites positions in one transaction.
- `Finish`: one transaction (validate → remove untouched empty sets → status FINISHED → `ended_at`), then compute the summary.
- `Discard`: confirm → status DISCARDED (kept 7 days for undo, then purged).
- **UiState** (immutable): `session header · List<ExerciseBlock(exercise, previousSets, sets, supersetKey, note, expandedAdvanced)> · restTimer · pendingPrs · validationMessages · isSaving`.

**Previous values ("last time"):** for each exercise, take the most recent FINISHED session's sets for that `exercise_id` (by `started_at`), matched by set position. Query: `session_set ⋈ session_exercise ⋈ session WHERE exercise_id=? AND status='FINISHED' ORDER BY started_at DESC LIMIT 1 session`.

## 10. Routine vs history
- Starting from a routine **copies** exercises and targets into the session. The session never references routine rows after that.
- `RoutineDiff(session, routine)` reports added or removed exercises, changed order, changed set counts, and new targets (= last completed values). The "Update routine" card lists these as checkboxes; only checked items are applied, in one transaction.
- Renaming or archiving an exercise never changes past sessions (`name_snapshot`). Deleting a custom exercise is allowed only after confirmation; history keeps its snapshot name, and `exercise_id` becomes NULL.

## 11. Catalog seeding
- `catalog-v1.json` holds exercises, aliases, muscles, `image_key`/`anim_key`, licence and author fields, plus `seedVersion`.
- **On first run** (and when `seedVersion` > `app_meta.catalog_seed`): in one transaction, upsert seed rows (`source != USER`) by ID, replace their aliases and muscles, rebuild their FTS rows, and archive seed exercises that were removed from the catalog. **Never** touch `exercise_user`, custom exercises or sessions.
- Seeding is idempotent, so running it twice changes nothing (tested).

## 12. Search
- **Query:** normalize (lower-case, strip diacritics), split into terms, FTS4 `MATCH 'term1* term2*'`.
- **Ranking:** exact name > name prefix > alias match > other. Favourites get +1 and recently used +1.
- **Filters** (muscle, equipment, group, tracking) are SQL `WHERE` clauses joined to the FTS result. **Paging:** `LIMIT 60`, then more on scroll.
- **Empty state:** S06 "No exercise found" plus *Create custom exercise "<query>"*.

## 13. Backup, restore, CSV

**Backup** (`stackup-backup-<date>.zip`, written through `ACTION_CREATE_DOCUMENT`):
```
manifest.json   { format:"stackup-backup", formatVersion:1, dbSchema:1, appVersion, createdAt,
                  counts:{…}, files:[{path, bytes, sha256}], includesPhotos:bool }
data/*.json     one file per table (ordered, stable IDs)
photos/<uuid>.jpg   only if the user ticks "include photos" (warning: sensitive file)
```

**Restore** (`ACTION_OPEN_DOCUMENT`):
1. Size limits: zip ≤ 2 GB, entries ≤ 10k, each JSON file ≤ 100 MB, compression ratio ≤ 100×.
2. Entry names: reject absolute paths, `..`, backslashes and anything outside `data/` or `photos/`.
3. Validate manifest, version and checksums.
4. Parse JSON with the strict kotlinx schema (unknown required fields fail).
5. Check foreign keys and ranges.
6. Write into a **staging database file**.
7. Replace the live database by closing Room, renaming files atomically and reopening. Photos are copied to staging first.

Any failure → the staging data is deleted and the live data is untouched, with an exact error message.

- **Modes:** "Replace all" (default) or "Merge" (insert missing IDs, skip existing, report counts).
- **CSV export** (portability, not restore): `workouts.csv` (one row per set: date, workout, exercise, set #, type, completed, weight, unit, reps, time, distance, RPE, RIR, notes), plus `body.csv` and `steps.csv`. UTF-8 with BOM, RFC 4180 quoting, and formula-injection guard (prefix `'` to cells starting with `= + - @`).

## 14. Progress photos
- **Add:** the system camera (`TakePicture` contract into a `FileProvider` URI in `cacheDir`) or the Photo Picker (`PickVisualMedia`). Both need no permissions.
- **Then** copy into `filesDir/photos/<uuid>.jpg` (EXIF stripped except orientation; downscaled to ≤ 2560 px), insert the row and delete the cache file.
- **Delete:** removes the file and the row together (the file is deleted after the row commit; a startup sweep removes orphans).
- The original in the user's gallery is **never** touched.
- **Compare:** two dates side by side, with a slider and the same pose filter.
- The photo screen has `FLAG_SECURE` (no screenshots or recents thumbnail) and a setting to turn it off.

## 15. Health Connect
- **Manifest:** `<uses-permission android:name="android.permission.health.READ_STEPS"/>`, `<queries><package android:name="com.google.android.apps.healthdata"/></queries>`, and the rationale activity alias for `ACTION_SHOW_PERMISSIONS_RATIONALE` / `VIEW_PERMISSION_USAGE` (required on Android 14+).
- **Status:** `HealthConnectClient.getSdkStatus(ctx)` maps to `SDK_UNAVAILABLE` (show explanation), `SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED` (link to update), or `SDK_AVAILABLE` (check permissions).
- **Read:** `aggregateGroupByPeriod(AggregateGroupByPeriodRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(LocalDateTime start, LocalDateTime end), Period.ofDays(1)))`. Local date-times make each bucket a true local day, DST included.
- **States:** `Unavailable · NeedsUpdate · NotPermitted · Loading · NoData(range) · Data(days, lastSync) · Error(msg)`. Zero steps from a successful aggregate is **data**, not "no data".
- **Refresh:** on screen resume and pull-to-refresh only. The cache shows offline; it reads the last 30 days and then fills forward.
- **Tests:** `FakeHealthConnectGateway` (test source set only) covers each state, DST days, midnight boundaries and permission revocation.

## 16. Notifications
One channel, "Rest timer" (importance DEFAULT, no badge). The notification shows: exercise name, a countdown chronometer, and actions *−15 s · +15 s · Skip*. Tapping opens Active Workout. The post-workout channel is not needed.

## 17. Navigation (type-safe)
```kotlin
@Serializable object Today; @Serializable object Routines; @Serializable object History; @Serializable object Progress
@Serializable data class ActiveWorkout(val sessionId: String)
@Serializable data class ExercisePicker(val sessionId: String?, val routineId: String?)
@Serializable data class ExerciseDetail(val exerciseId: String, val tab: Int = 0)
@Serializable data class RoutineEditor(val routineId: String?)
@Serializable data class WorkoutDetail(val sessionId: String)
@Serializable data class Summary(val sessionId: String)
@Serializable object Settings; @Serializable object Body; @Serializable object Steps; @Serializable object Plates
```
When a workout is ACTIVE, a **resume bar** (workout name + elapsed time + rest timer) sits above the bottom navigation on every tab. Back from Active Workout returns to the previous tab and never discards anything.

## 18. Images and animation loading
- **Pictures:** `AssetImageLoader` decodes WebP with `ImageDecoder.createSource(assets, path)` and `setTargetSize` (thumbnail 192 px, hero 640 px) on `Dispatchers.IO`. An `LruCache` holds 1/8 of the heap. Placeholder: cream tile.
- **Animations:** `ImageDecoder.decodeDrawable` returns an `AnimatedImageDrawable`, wrapped in a small `DrawablePainter` (about 40 lines, no dependency). It starts only when visible. If **"Remove animations"** is on (`ANIMATOR_DURATION_SCALE == 0`), the `_a` still is shown with a "Show start/finish" toggle.
- **Mascots:** `MascotImage(state)` maps each state to its asset and decorative/label semantics, and respects the *Show coach pictures* setting.

## 19. Design tokens (implemented in ui/theme; contrast-checked)

| Token | Light | Dark |
|---|---|---|
| background | #FFF8EE (cream) | #0F1514 |
| surface / card | #FFFFFF | #182120 |
| surfaceVariant | #F3EADB | #22302E |
| onSurface (text) | #1B2422 | #E8F1EE |
| onSurfaceVariant (secondary text) | #4F5D59 | #B5C4C0 |
| outline (input borders, ≥3:1) | #8A7C66 | #6F837E |
| outlineVariant (dividers, decorative) | #E4D8C6 | #2C3A38 |
| primary (teal) | #0C7568 | #5FD5BF |
| onPrimary | #FFFFFF | #00382F |
| secondary (coral) | #B8452F | #FF9A82 |
| tertiary (PR amber) | #8A5A00 text / #F2B33D fill | #F7C25C |
| success (leaf) | #2E7D32 | #8BD48F |
| error | #B3261E | #FFB4AB |
| imageTile | #FFF8EE | #FFF8EE (pictures keep their cream) |

- **Type:** Display/Number = Barlow Condensed SemiBold, tabular figures (sizes 57/45/36/28 sp). Titles = Barlow Condensed Medium 22/18. Body = Nunito 16/14, line height 1.45. Label = Nunito SemiBold 14/12. Nothing below 12 sp.
- **Shape:** 4 / 8 / 12 / 16 / 28 dp. Cards 16, inputs 12, sheets 28 (top), chips full.
- **Spacing:** 4-based: 4, 8, 12, 16, 24, 32, 48. Screen gutters 16 (phone) and 24 (≥ 600 dp).
- **Motion:** 100 ms (press), 200 ms (small state), 300 ms (sheets), emphasized-decelerate in and accelerate out. Zero when animations are disabled.
- **Touch:** ≥ 48 dp. The set-row ✓ button is 56 dp; number fields are 56 dp tall.

## 20. Errors and empty states
- Every repository call returns `Result<T, StackUpError>` (`Validation`, `NotFound`, `Conflict`, `Storage`, `Io`, `Integrity`).
- UI copy is calm and specific ("Couldn't save — storage is full. Free space and try again.").
- Empty states use the Coach states from the asset list and always offer one clear next action.

## 21. Test plan (minimum)

| Area | Tests |
|---|---|
| Units | kg↔lb round trips (0.01 steps 0–500), cm↔in, mi↔km, no drift when display unit = entered unit |
| Analytics | Volume with per-implement loads; warm-ups excluded; drop/failure included; e1RM eligibility (r = 1, 2–12, > 12); chronological PRs before and after edit/delete; muscle primary-only totals; DST-safe weekly buckets; cardio pace guards |
| Persistence | Set write-through; double-tap start → one session; finish/discard transactions; reorder; process-death restore (Robolectric `ActivityScenario.recreate` + DB reopen) |
| Templates | Routine edit doesn't change history; RoutineDiff accuracy; apply only checked changes |
| Timers | Reconstruction: same boot, reboot, wall-clock jump, paused |
| Search | Aliases ("bethak" → Baithak), diacritics, filters, paging |
| Migrations | Schema v1 export; migration test harness ready for v2 |
| Backup | Round trip with and without photos; zip-slip, bad checksum, huge entry, wrong version, malformed JSON → rejected, live data unchanged; CSV injection guard |
| Health Connect | Each state; zero vs no-data; DST day; revoked permission |
| Plates | Symmetric exact loads; impossible targets → nearest options; fractional plates; limited inventory |
| Photos | Copy → row → delete file + row; orphan sweep; backup excludes photos unless opted in |
| UI | Robolectric Compose tests for core flows; Roborazzi screenshots (light, dark, 200% font) of Today, Active Workout, Picker, Detail, Summary, Progress |

**Performance budgets** (verified on device later):
- Library search < 50 ms on 1k exercises.
- Active Workout recomposition limited to the row being edited.
- History list paged; no full-table loads.
- Cold start < 1 s.
