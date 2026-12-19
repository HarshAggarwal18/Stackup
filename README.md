# StackUp

A private, offline workout journal for Android: see what you did last time, log today in seconds, and watch
your progress. Built for gym lifting, home workouts, yoga and Indian traditional training. No account, no ads,
no server. Personal open-source project (Apache-2.0).

Status: **in development** (phase A of E done). See [docs/PROGRESS.md](docs/PROGRESS.md).

## Get the app on your phone
1. Open this repository on GitHub → **Actions** → the latest green **Android build** run.
2. Under **Artifacts**, download `StackUp-debug-<number>` (a zip), open it, and tap the `.apk` inside.
3. Allow installs from your browser or file manager when Android asks.
Every build is signed with the same key, so a new build installs over the old one and keeps your data.

## Build it yourself
JDK 21 and the Android SDK (platform 37.2, build-tools 37.0.0). Then `./gradlew assembleDebug`.
Tests: `./gradlew testDebugUnitTest`. More in [CLAUDE.md](CLAUDE.md).

## Privacy
- Everything is stored on the phone. The app has no analytics and makes no network calls in normal use.
- Android's own backup is allowed only when it is end-to-end encrypted with your screen lock; progress photos are
  never included in it.

## Credits
- Fonts: Fredoka and Nunito, SIL Open Font License 1.1 (`app/src/main/assets/licenses/`).
- Characters and exercise pictures were made for StackUp.
