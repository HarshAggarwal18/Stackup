# Build plan

Each phase ends with a green CI run and an APK artifact the owner can install.

| Phase | Content | Exit check |
|---|---|---|
| A. Foundation | Gradle (AGP 9.5.3, Kotlin 2.5.0, compileSdk 37.2, min 28, target 36), Room schema v1, units, theme + components from the canvas, 4-tab navigation, Settings (units, theme), CI | Unit + DB + screenshot tests pass; APK installs |
| B. Workout core | Exercise catalog (303 exercises with pictures) + search, custom exercises, routines editor, active workout (sets, types, notes, supersets, reuse last values), rest timer + notification, finish/summary, history + calendar, edit history, routine update from workout | Start → log → finish → history; process-death restore; duplicate-start guard |
| C. Progress | Volume, e1RM, PRs (chronological, recomputed on edit), charts, muscle distribution + heatmap, cardio pace, plate calculator, weekly/monthly summaries | Hand-calculated fixtures; edit/delete recompute |
| D. Body, steps, data | Body weight + measurements, progress photos, Health Connect steps, backup/restore (zip), CSV export, plan import (xlsx/csv/paste), Google Drive backup (after owner creates the Cloud project) | Round-trip backup; invalid-input rejection; permission-denied states |
| E. Release check | Accessibility pass (TalkBack labels, 200% font, contrast), dark theme, empty/error states, performance on long history, README | Lint clean; all tests; final APK |
