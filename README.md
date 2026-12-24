# StackUp

A private, offline workout journal for Android: see what you did last time, log today in seconds, and watch
your progress. Built for gym lifting, home workouts, yoga and Indian traditional training. No account, no ads,
no server. Personal open-source project (Apache-2.0).

Status: **version 1.2.1**: all planned features built; some need checking on a real phone (listed below).
Every feature in one line: [docs/FEATURES.md](docs/FEATURES.md) (also in the app: Settings → Help).
Progress log: [docs/PROGRESS.md](docs/PROGRESS.md).

## Get the app on your phone
**Easiest:** open [Releases](https://github.com/HarshAggarwal18/Stackup/releases/latest) on your phone and tap
`StackUp-<version>.apk`.

Test builds of every change:
1. Open this repository on GitHub → **Actions** → the latest green **Android build** run.
2. Under **Artifacts**, download `StackUp-<number>` (a zip), open it, and tap the `.apk` inside.
   `StackUp-debug-<number>` is the larger test build of the same code.
3. Allow installs from your browser or file manager when Android asks.
Signing: releases and CI builds are signed with the project's key (repository secret `DEBUG_KEYSTORE_B642`,
certificate SHA-256 `15c3c751…3d0671`), so each release installs over the last and keeps your data.

## What works now
- First run: three one-tap questions (where you train, which days, kg or lb) give you ready-made starter
  routines and a plan you can start straight away. Today always shows the next step, a weekly goal and a
  short getting-started list. Why it works this way: [docs/UX_FIRST_RUN.md](docs/UX_FIRST_RUN.md).
- Choose the home-screen icon (four characters, with or without background) in Settings → Look.
- 304 exercises with pictures (gym, home, cardio, yoga, Surya Namaskar, dand-baithak, gada, mudgar, mallakhamb,
  sports), search by name or alias, filters, favourites, custom exercises.
- Routines with goal weights and rep ranges; start one in a tap, or repeat a past workout.
- Live workout: a logging panel under your thumb (weight in plate steps with the barbell plates shown, reps as a
  row of numbers, one Log button), last time in cyan beside every set, what changed once a set is done,
  warm-up/drop/failure sets, RPE/RIR, supersets, notes and a rest timer that takes over the panel.
  Everything is saved as you type, so closing the app loses nothing.
- Finish screen: which lifts went up against last time, new records, totals. Making today's numbers a routine's
  goals happens only when you choose it.
- History with calendar, edit or delete past workouts.
- Stats: "Are you getting stronger?" answered first, a week-by-week grid per lift (more, same or less), personal records (heaviest, estimated 1-rep max, most reps, best set and workout volume, and time,
  distance and pace for cardio), exercise charts, "vs last time" while you lift, weekly/monthly summaries,
  consistency, muscle sets with a front/back body map, and a plate calculator.
- Body: body weight and measurements (waist, chest, hips, arms, thighs, calves, custom) with charts and kg/lb,
  cm/in. Progress photos kept privately inside the app, with side-by-side comparison.
- Steps from Health Connect (Samsung Health and other apps that share steps), 7-day, 30-day and 12-week views,
  and which apps the steps came from. Read-only, steps only.
- Follows Android's "Remove animations" setting: no screen transitions or press movement when it is on.
- Import a plan: Excel template + AI instructions → import → routines and "Next in your plan". If you already have routines it asks: Replace them (every other routine is removed; optionally keep hand-made ones and your place in the plan) or Keep both (the old plan is paused with its place). Days that repeat across weeks share one routine.
- Clear all routines (Train → Routines, bottom): needs a switch turned on before Delete all; workouts, records and charts stay.
  See [docs/PLAN_IMPORT.md](docs/PLAN_IMPORT.md). Export your routines to the same Excel format.
- Your data: backup and restore to a file (photos optional), CSV export, optional Google Drive backup.
- How numbers are counted: [docs/ANALYTICS.md](docs/ANALYTICS.md).

## Steps (Health Connect)
1. In Samsung Health: Settings → Health Connect (or "Connected services") → allow it to share **Steps**.
   Labels vary by version.
2. In StackUp: Body → Steps → Connect (or during setup), and allow **Steps** only.
3. Steps appear after Samsung Health syncs to Health Connect; pull to refresh or reopen the screen.
Other apps work only if they write steps to Health Connect. A day with no data shows "no data", not 0.

## Google Drive backup (optional, needs one-time setup by the owner)
Backups go to the app's hidden Drive folder (only StackUp can see it), newest 5 kept. It needs a free Google
Cloud project with an **Android OAuth client**:
1. console.cloud.google.com → new project → APIs & Services → enable **Google Drive API**.
2. OAuth consent screen → External → add your Gmail as a test user → add scope `.../auth/drive.appdata`.
3. Credentials → Create OAuth client ID → Android → package `io.github.harshaggarwal18.stackup`,
   SHA-1 `87:2B:1B:10:17:42:97:46:FC:77:FE:1B:D4:59:A8:B4:D5:9F:60:87` (the stable signing key).
No code change is needed after that. Until it is set up, the Drive button reports that sign-in failed;
file backups work without it.

## Known limitations
- Not tested on a real phone from this build environment: notifications timing, vibration/sound, Health Connect
  with Samsung Health (including the app names shown as step sources), camera capture, Google sign-in,
  switching the app icon, and the shrunk release build at run time.
- 304 exercises (not 500+), and no written step-by-step instructions yet; "ski erg" has no picture.
- Weights for an imported "70%" goal are shown as a percentage; the app does not calculate them for you.

## Making a release (owner)
1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`; optionally add `docs/releases/v<version>.md`.
2. GitHub → Actions → **Release** → Run workflow → tag `v<version>` (or push that tag).
The workflow tests, builds, checks the APK is signed with the stable key and matches the tag, then publishes it.

## Build it yourself
JDK 21 and the Android SDK (platform 37.2, build-tools 37.0.0). Then `./gradlew assembleRelease`
(14 MB, signed with the debug key so it installs over test builds) or `./gradlew assembleDebug`.
Tests: `./gradlew testDebugUnitTest`. More in [CLAUDE.md](CLAUDE.md).

## Privacy
- Everything is stored on the phone. The app has no analytics and makes no network calls in normal use.
  The internet permission is used only when you start a Google Drive backup or restore.
- Permissions: notifications (rest timer), vibration, internet (Drive only), Health Connect **steps read** only.
- Progress photos stay in the app's private storage. They leave it only if you tick "include photos" in a
  backup, and the app warns that such a file is sensitive.
- Android's own backup is allowed only when it is end-to-end encrypted with your screen lock; progress photos are
  never included in it.

## Credits
- Font: Barlow and Barlow Condensed, SIL Open Font License 1.1 (`app/src/main/assets/licenses/`).
- Characters and exercise pictures were made for StackUp. Exercise list and muscle mapping: StackUp, Apache-2.0.
