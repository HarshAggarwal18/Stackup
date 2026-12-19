# StackUp — High-Level Design (HLD)

Version 1.0-draft · 19 Dec 2026 · Status: **for your sign-off**. Nothing is built yet.

## 1. Product in one paragraph

StackUp is a private, offline Android workout journal. It shows what you did last time, lets you log today's sets in seconds, and shows your progress. It covers gym lifting, home workouts, yoga, Indian traditional training and basic cardio. It has no account, no server, no ads and no AI. All data stays on the phone, and the user can export or back it up at any time. Two mascots give it personality: the **Plate Buddy** (brand) and the **Coach** (exercise guide). Its numbers stay honest: no invented calories, scores or streak pressure.

### Who it is for
- Gym-goers who repeat routines and want "last time vs today" at a glance.
- Home and calisthenics trainees, yoga and Surya Namaskar practitioners, akhada and sports trainees in India.
- People who want their training data to stay on their own phone.

### How we will know it works (measurable)
| Goal | Measure | How verified |
|---|---|---|
| Fast logging | Repeating last session's set = **1 tap** (✓ accepts the shown values) | UI test |
| No data loss | Every edit survives process death and reopen | Robolectric kill/restore test, device check |
| Quick start | Cold start to Today **< 1 s** on a mid-range phone | Device check (unverified until run on your phone) |
| Correct numbers | Volume, e1RM, PRs and summaries match hand-calculated fixtures, including after edits/deletes | Unit tests |
| Accessible | 48 dp targets, 4.5:1 text contrast in both themes, labels on icon buttons, 200% font scale usable | Screenshot + semantics tests |

## 2. Scope (locked)

| Tier | Features |
|---|---|
| **P0** | Start empty/routine/repeat workout with elapsed time · fast set logging for weighted, bodyweight, assisted, timed, distance/time · last-session values beside today's with one-tap reuse · edit/reorder/duplicate/delete · exercise library (search, filters, aliases, favorites, recents, unlimited custom) · unlimited routines · rest timer (auto-start, pause/resume/skip/±) · three kinds of notes (exercise, routine, session) · history + calendar + exercise history + safe edits · PRs and progress charts · offline-first auto-save + process-death recovery · local backup/restore + CSV export |
| **P1** | Last-vs-current comparison (no auto-progression) · set types (normal, warm-up, drop, failure), RPE/RIR, supersets · weekly muscle distribution + body heatmap · exercise visual guidance (your pictures, animations, muscles, equipment) · body-weight journal · e1RM, best weight/reps/volume · basic cardio (distance, time, pace) · plate calculator · weekly/monthly summaries |
| **P2 (only these 3)** | Body measurements · private progress photos · step counts from Health Connect |

**Out of scope:** sleep, water, food/calories, recovery/mood, habits, medical advice, AI coach, social, leaderboards, cloud sync/login, widgets, overlays, watch app, GPS, 3D animation, unrelated notifications, payments, ads.

## 3. Architecture

```
┌──────────────────────────── :app (single Gradle module) ────────────────────────────┐
│ UI layer  (Jetpack Compose, Material 3, Navigation)                                  │
│   Screens ──observe──▶ ViewModel (immutable UiState: StateFlow) ──calls──▶ use cases │
├──────────────────────────────────────────────────────────────────────────────────────┤
│ Domain layer (pure Kotlin, no Android imports → fast JVM unit tests)                 │
│   Units & precision · Analytics (volume, e1RM, PRs, muscle sets, summaries)          │
│   Plate calculator · Timer math · Validation · Template-vs-session rules             │
├──────────────────────────────────────────────────────────────────────────────────────┤
│ Data layer  (repository interfaces → implementations)                                │
│   WorkoutRepo  ExerciseRepo  RoutineRepo  MetricsRepo  StepsRepo  BackupRepo         │
│      │            │             │             │           │           │              │
│   Room/SQLite (single source of truth)   DataStore(prefs)  Health Connect  Files/SAF │
└──────────────────────────────────────────────────────────────────────────────────────┘
        ▲ build time only: tools/assets (picture normalizer) · tools/catalog (seed builder)
```

**Principles**
1. **Room is the single source of truth.** Every user action writes through to the database immediately, in a transaction. Screens only observe `Flow`s, so data on screen is always what is saved.
2. **Unidirectional data flow.** Events go up to the ViewModel, immutable state comes down. There is no business logic in composables and no database access on the main thread.
3. **Pure domain.** All calculations live in plain Kotlin with no Android imports and are tested on the JVM.
4. **Simple dependency injection.** One `AppContainer` built in `Application`; ViewModels get dependencies through factories. No Hilt: the dependency graph is small and annotation processing would slow builds.
5. **No network.** The app declares **no INTERNET permission**. Privacy is enforced by the platform, not by a promise.
6. **History is immutable to templates.** A finished workout keeps snapshots of names and settings. Later edits to routines or exercises never change it.

## 4. Components

| Package | Responsibility |
|---|---|
| `app` | `StackUpApp`, `AppContainer`, `MainActivity` (single activity), navigation host |
| `core` | Units, clock/time-zone provider, `Result`/error types, formatters, ID generation |
| `data.db` | Room database, entities, DAOs, migrations, FTS search table |
| `data.repo` | Repository interfaces + implementations (workouts, exercises, routines, metrics, steps) |
| `data.catalog` | Seed loader: reads bundled catalog JSON, idempotent upsert, keeps user data untouched |
| `data.backup` | Backup zip writer/reader, validator, restore, CSV exporter |
| `data.health` | Health Connect client wrapper (availability, permission, daily aggregates) |
| `data.media` | Progress photos in app-private storage, asset picture/animation loader |
| `data.prefs` | DataStore settings (units, theme, timer, plates, week start) |
| `domain.*` | `units`, `analytics`, `plates`, `timer`, `validation`, `templates` |
| `ui.theme` | Design tokens: colour, type, shape, spacing, motion |
| `ui.components` | Shared composables: set row, number field, chips, charts, body map, avatar views |
| `ui.<feature>` | `today`, `workout`, `library`, `routines`, `history`, `progress`, `body`, `steps`, `settings`, `onboarding` |
| `notify` | Rest-timer notification channel and countdown notification |

## 5. Key runtime flows

**5.1 Start a workout.**
1. The user taps *Start empty*, *Start routine* or *Repeat*. The ViewModel calls `StartWorkout(clientToken)`.
2. In one transaction: if an ACTIVE session exists, return it (no duplicates). Otherwise insert the session, copy the routine's exercises and targets as snapshots, and return the new id.
3. The UI navigates to Active Workout. The elapsed time is `now − startedAt` and survives restarts.

**5.2 Log a set.**
1. Input fields show greyed "ghost" values (today's target, else last time).
2. Typing stores real values instantly.
3. Tapping ✓ marks the set completed. Empty fields take the displayed ghost values, which is an explicit action, never a silent default. The rest timer then starts with a stored deadline, all in one transaction.
4. A countdown notification appears only if notifications are allowed.

**5.3 Process death / reopen.**
1. On launch, `ActiveSessionGuard` finds the ACTIVE session and shows *Continue workout*.
2. Timers are rebuilt from the stored start times and deadlines (monotonic clock when the device hasn't rebooted, wall clock otherwise).
3. Nothing is held only in memory.

**5.4 Finish.**
1. In one transaction: drop sets that are empty and not completed (after a confirm if any have values), set `endedAt`, and set status FINISHED.
2. The summary shows duration, volume, PRs (with a Plate Buddy celebration if any) and last-vs-today deltas.
3. If the workout came from a routine and differs from it, an **"Update routine?"** card shows the exact changes. Nothing changes unless the user taps it.

**5.5 Edit history.** Edits run in transactions. Analytics are computed from Flows, so PRs, charts and summaries recompute automatically after edits or deletes. Deletes ask for confirmation and offer *Undo* for 5 s.

**5.6 Backup / restore.**
1. Backup writes a versioned zip through the system file picker: JSON data with checksums, plus photos only if the user opts in, with a sensitivity warning.
2. Restore validates everything first (size, schema, paths, checksums), loads it into a staging database, then swaps it in atomically. On any error nothing changes.

**5.7 Steps.**
1. On entering the Steps or Today screen, or on *Refresh*, the app checks Health Connect availability and READ_STEPS permission.
2. It reads daily totals with the official aggregate API over local-day buckets and caches them for offline display.
3. Every state has its own message: not installed, needs update, not permitted, no data, data, error.

## 6. Privacy and permissions

| Permission | Why | When asked |
|---|---|---|
| `POST_NOTIFICATIONS` (Android 13+) | Rest-timer countdown in the notification shade | First time the user turns on timer notifications; the app works fully without it |
| `health.READ_STEPS` | Show steps | Only from the Steps screen, after an explanation |
| `VIBRATE` | Timer done vibration | Normal permission, never prompts |
| *none* for camera or photos | The camera is launched through the system camera app; photos are chosen in the system Photo Picker | — |

- **Not requested:** INTERNET, location, exact alarms, foreground service, broad storage or media access, any health permission other than steps.
- **Android cloud backup:** the database, photos and settings are **excluded** from Google cloud and device-transfer backup by default. Users back up with StackUp's own backup.
- **Photos** are copied into app-private storage and never leave the phone unless the user exports them.

## 7. Assets (from your four packs)

| Pack | Content | Used how |
|---|---|---|
| Exercise pictures | 308 pictures for 289 exercises | Cropped to the figure, uniform cream background, 640 px WebP (**92 MB → 5.7 MB**). Exercise list thumbnails + detail hero |
| Animations | 19 start→finish loops + 3 mascot loops | Animated WebP only (GIFs dropped), played with Android's built-in decoder on the detail screen; "reduce motion" shows the still picture |
| Avatars v2 | Plate Buddy ×9, Coach ×9 | Brand, celebrations and empty states (see §9) |
| Muscle pack | 16 muscle pictures + 308 muscle cards | 16 pictures = muscle filter tiles. **Cards are not shipped:** their text is baked into the image, which screen readers can't read and font scaling can't enlarge. The app shows muscles as native, accessible chips instead |

**Exercise data:** the bundled catalog merges your 289-exercise list (IDs, names, aliases, groups) with the wger open dataset (pinned commit `44761f1`, CC-BY-SA/CC0) where names match. It also carries a reviewed primary/secondary muscle map, built because the generated pack tags 127 exercises only as "full body", which can't be counted.

**Picture licence:** the pictures are yours (AI-generated). We record the generator and your chosen licence in `ASSETS_LICENSE.md`. The dataset text keeps CC-BY-SA attribution in *About → Attribution*.

## 8. Screen map

```
Bottom navigation (4):  Today │ Routines │ History │ Progress        (Settings: gear, top-right)

Today ─┬─ Start empty workout ──────────────┐
       ├─ Continue workout (if active) ─────┤
       ├─ Start / repeat routine ───────────┼──▶ ACTIVE WORKOUT ─┬─ Add exercise ▶ Exercise picker
       ├─ This week card ▶ Weekly summary   │    (full screen,    ├─ Exercise menu ▶ Exercise detail
       └─ Steps card ▶ Steps                │     resume bar on   ├─ Plate calculator (sheet)
Routines ─┬─ Routine detail ▶ Editor ───────┘     other tabs)     ├─ Rest timer (bottom bar)
          └─ Exercise library ▶ Exercise detail (About · History · Records · Chart)
                                                                  └─ Finish ▶ Summary ▶ Update routine?
History ─┬─ List by month / Calendar ▶ Workout detail ▶ Edit
         └─ Exercise history
Progress ─┬─ Overview (week/month summary, muscle heatmap, recent PRs)
          ├─ Exercises (trend charts, PRs, e1RM)
          ├─ Body (weight, measurements, photos ▶ compare)
          └─ Steps (daily / weekly / monthly)
Settings ─ Units · Theme · Timer · Plates & bars · Steps (Health Connect) · Backup/Restore/Export · Coach on/off · About & attribution
Onboarding ─ one screen: welcome + units (kg/lb) + optional "show coach pictures"
```

## 9. Mascot and avatar system

| Role | Character | Where |
|---|---|---|
| **Brand** | Plate Buddy (stacked plates + sprout + flag) | App icon, splash, About |
| **Celebration** | Plate Buddy `excited_pr`, `celebrating_trophy`, `flexing_strong`; animated `celebration` | New PR on the finish summary only, at most once per workout |
| **Progress tools** | Plate Buddy `adding_plate` | Plate calculator header, "beat last time" comparison card |
| **Exercise guide** | Coach (308 exercise pictures + 19 animations) | Library, picker, detail |
| **Empty and helper states** | Coach S01–S18 | Exactly the screens listed in the picture-list doc (welcome, rest timer, no results, empty history, permissions, …) |
| **Not used in v1** | `sad_missed_day` (both), Coach `flexing_strong`, `tired` (both) | Missed-day sadness is a guilt mechanic. Human flexing pushes a body ideal. Tired has no honest trigger. The files stay in the repo for later |

Rules: at most one mascot per screen; never during active set entry (the workout screen stays clean); every image has a text label or is marked decorative; *Settings → Show coach pictures* can turn them off.

## 10. Visual design (summary; full tokens in LLD §19 and the design page)
- **Colours from your mascots.** Teal (primary actions), coral (accent and destructive-adjacent highlights), amber (PR gold), leaf green (success), cream background (#FFF8EE, matching every picture), deep ink text. A dark theme uses teal-tinted near-black; exercise pictures sit on cream rounded tiles in both themes.
- **Type.** *Barlow Condensed* for numbers and headings, with tabular digits so columns don't jump. *Nunito* for text. Both are OFL and bundled, so no network font downloads.
- **Shape and space.** 8 dp grid, 16 dp cards, 12 dp inputs, pill chips; one icon family (Material Symbols Rounded).
- **Motion.** Only to show change (set completed, timer, PR). It respects the system's "remove animations" setting.

## 11. Health Connect (steps only)
The official `androidx.health.connect:connect-client` library (1.1.0) is used to:
- check SDK status
- request only `READ_STEPS`
- read daily step totals with `aggregateGroupByPeriod` over local dates, which Health Connect deduplicates across Samsung Health, phone and other sources.

Rules:
- No background reads, no history permission (Health Connect allows 30 days before the first grant; trends fill forward from there), no write access.
- Samsung Health setup steps are shown in the app.
- Physical-device behaviour stays **unverified** until tested on your phone.

## 12. Build and delivery (all in the cloud)
- **Local build:** the cloud machine installs the Android SDK command-line tools, then runs `./gradlew lint testDebugUnitTest assembleDebug`.
- **GitHub Actions:** the same steps run on every push and upload the APK as a downloadable artifact. The signing key is stored as a GitHub secret, so updates install over the previous version without data loss. No key is ever committed.
- **Getting the APK:** you download it from Actions on your phone, or I send it here. Nothing is published anywhere.

## 13. Quality strategy
- **Unit tests (JVM):** units, analytics, PRs, plate calculator, timers, validation, backup round-trip, invalid-import rejection, date buckets, search.
- **Robolectric + Compose tests:** key flows (start → log → finish → history, process death, reorder/delete, edit history), permission states, large font.
- **Screenshot tests (Roborazzi):** critical screens in light/dark and at 200% font.
- **Review gates:** an independent multi-agent review after each milestone (data integrity, analytics, platform/privacy, release audit).
- **Verified vs unverified:** anything needing a real phone (Health Connect with Samsung Health, notifications, camera, real process kill, performance) is listed as *unverified* until you test it.

## 14. Risks and mitigations
| Risk | Mitigation |
|---|---|
| Some AI-generated exercise pictures show wrong or unsafe form | Independent review (in progress); flagged pictures get a regenerate list; the app shows "Illustration — check form with a qualified coach" on detail screens |
| Chibi proportions make some movements less readable | Animations for the 19 hardest moves; plain-language step names; muscle chips |
| Half the pictures were drawn small inside the canvas (soft when enlarged) | Normalized crop; detail hero capped at the source resolution; regenerate Wave-1 pictures at full size if they look soft on your phone |
| Rest-timer alert may arrive late when the phone is idle | Countdown notification (shown by the system clock), plus a correct remaining time on reopen; disclosed in Settings |
| Health Connect differences between phones | Explicit states plus manual refresh; device check on your phone |
| No emulator in the cloud | Robolectric/screenshot tests plus your phone for final checks |

## 15. Decisions for your sign-off
1. Mascot roles in §9, including **not using** the sad, tired and human-flex pictures.
2. App icon: **A** Plate Buddy artwork on cream, or **B** a simplified vector badge (stacked plates + sprout) with a matching one-colour themed icon. See the design page.
3. Muscle cards not shipped; native muscle chips instead.
4. No INTERNET permission at all.
5. Fonts: Barlow Condensed + Nunito.
6. Licence for your pictures (e.g. CC BY 4.0) and for the code (Apache-2.0 recommended).
7. Package ID: `io.github.<your-github-username>.stackup`. Needed before the first install.
