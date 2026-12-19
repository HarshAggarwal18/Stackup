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
