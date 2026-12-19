# StackUp

A private, offline workout journal for Android: see what you did last time, log today in seconds, and watch
your progress. Built for gym lifting, home workouts, yoga and Indian traditional training. No account, no ads,
no server. Personal open-source project (Apache-2.0).

Status: **in development** (phases A and B of E done: workout logging works). See [docs/PROGRESS.md](docs/PROGRESS.md).

## Get the app on your phone
1. Open this repository on GitHub → **Actions** → the latest green **Android build** run.
2. Under **Artifacts**, download `StackUp-debug-<number>` (a zip), open it, and tap the `.apk` inside.
3. Allow installs from your browser or file manager when Android asks.
Signing: builds are signed with one fixed key only once the repository secret `DEBUG_KEYSTORE_B64` is set
(Settings → Secrets and variables → Actions). Until then each build gets a new throwaway key, so Android refuses to
install it over the previous one: you would have to uninstall first, which deletes the app's data.

## What works now
- 304 exercises with pictures (gym, home, cardio, yoga, Surya Namaskar, dand-baithak, gada, mudgar, mallakhamb,
  sports), search by name or alias, filters, favourites, custom exercises.
- Routines with goal weights and rep ranges; start one in a tap, or repeat a past workout.
- Live workout: last time beside every set, goals, one-tap tick, warm-up/drop/failure sets, RPE/RIR, supersets,
  notes, rest timer. Everything is saved as you type, so closing the app loses nothing.
- History with calendar, edit or delete past workouts, update a routine from a workout only when you choose to.
- How numbers are counted: [docs/ANALYTICS.md](docs/ANALYTICS.md).

## Build it yourself
JDK 21 and the Android SDK (platform 37.2, build-tools 37.0.0). Then `./gradlew assembleDebug`.
Tests: `./gradlew testDebugUnitTest`. More in [CLAUDE.md](CLAUDE.md).

## Privacy
- Everything is stored on the phone. The app has no analytics and makes no network calls in normal use.
- Android's own backup is allowed only when it is end-to-end encrypted with your screen lock; progress photos are
  never included in it.

## Credits
- Fonts: Fredoka and Nunito, SIL Open Font License 1.1 (`app/src/main/assets/licenses/`).
- Characters and exercise pictures were made for StackUp. Exercise list and muscle mapping: StackUp, Apache-2.0.
