# Import a workout plan

Get a plan from an AI, a trainer or yourself into StackUp as ready-to-start routines.
Open it from **Settings → Import plan**, or from the Today screen.

## The loop
1. **Get the template.** "Save Excel template" writes `StackUp-plan-template.xlsx` with four sheets:
   - **Plan**: the header row to fill in.
   - **How to fill**: one line per column.
   - **Exercises**: every exercise in your library, with its tracking type, so names can be spelled exactly.
   - **Example**: a small finished plan.
2. **Hand it over.**
   - To a trainer: send the Excel file.
   - To an AI chat: tap "Copy AI instructions" (or Share). Paste it, fill in your goal, days, equipment and
     limits, and send. The instructions already contain the column rules and your exercise list.
3. **Bring it back.** Open the filled `.xlsx` or `.csv`, or paste the AI's reply as text (code fences are fine).
4. **Check the preview.** Errors (with their row number) block the import; warnings do not.
   For each exercise the app could not match you pick: an exercise from the suggestions, "Create it" (a custom
   exercise), or "Leave out".
5. **Import.** One routine is made per training day ("Push A · Week 2" when the plan has several weeks).
   The plan then appears on Today as **Next in your plan**.

## Following the plan
- The plan runs **in order**, not on fixed weekdays: the next workout is simply the next day of the plan,
  so a missed day breaks nothing.
- Finishing a workout started from the plan's current day moves the plan on (finishing twice never skips a day).
- **Skip day** moves on without a workout; a Rest day has **Rest day done**. After the last day the plan starts
  round 2. **Stop plan** keeps the routines and history.

## Exporting your own routines
"Export my routines to Excel" writes all routines in the same format. Use it to back them up, edit them in a
spreadsheet, share them, or give them to an AI to adjust, then import the result.

## Columns
`plan, week, day, day_name, order, superset, exercise, sets, reps, weight, unit, time, distance, rpe, rir, rest,
set_type, notes`. Required: `day`, `day_name`, `exercise` (blank only on Rest rows or day notes).
- reps: `8`, `8-12` or `AMRAP` (AMRAP becomes a note; the goal is left open).
- weight: a number, `BW`, `BW+10` or `70%` (percent of your 1-rep max, shown as a goal).
- time: seconds or `m:ss`; distance: `400 m`, `5 km`, `3 mi`.
- set_type: blank, `warmup`, `drop` or `failure`.

## Why Excel and CSV, not JSON
- Excel is what trainers and people edit comfortably on a phone or laptop.
- AI chats write CSV reliably; one malformed character in JSON would reject the whole plan,
  while a CSV error is reported per row.
- Both use the same columns, so either file goes through the same checks.

## Limits
- Files up to 3000 rows / 2 MB of text. Only the first sheet named "Plan" (or the first sheet) is read.
- The app never invents weights: a blank weight stays blank for you to choose.
- The AI's advice is not checked by the app. Plans from any source are your responsibility to judge.
