# First run and "what do I do now?" (1.2.0)

## The problem
The owner installed 1.1.0 and never used it. Today was empty, every feature had to be found and set up
by hand, and the app gave no next step. The result was "I'll do it later", and the app stayed unused.

## What changed
1. **Three one-tap questions, then a ready plan.** Where you train (gym, dumbbells, bodyweight, yoga),
   which days, and kg or lb. StackUp then creates real starter routines and follows them as a plan,
   so the first screen after setup has a "Start" button for an actual workout. Name is optional.
   Skip is on every step. "I already have a plan" goes straight to Import.
2. **Today always has a next step.**
   - With a plan: today's routine, or "Rest day" with "Train anyway" on non-training days.
   - With nothing set up: four clear choices (starter plan, import a plan, build a routine, just log).
   - A weekly goal ("2 of 3 workouts") with planned days ringed in gold.
3. **A short getting-started list** (plan, first workout, body weight, features). Each item ticks itself
   from real data; tapping an item takes you to the place that does it. It can be hidden.
4. **Tips where the feature is used, once.** The workout screen, routine editor, exercise picker and
   Progress each show one coach tip with "Got it". Settings → Help → Show tips again restores them.
5. **All features in one place**: Settings → Help → All features & how to use them (one line each),
   also in [FEATURES.md](FEATURES.md).
6. **People updating from 1.1.0 never see setup**: if any routine, workout or body entry exists,
   setup is marked done before the first screen draws.

## Why (sources, with their limits)
- **Keep onboarding short; teach in context.** Nielsen Norman Group recommends skippable, minimal
  onboarding and contextual help over up-front tutorials; in their small usability study a tutorial
  did not clearly improve task success.
  [Mobile-app onboarding](https://www.nngroup.com/articles/mobile-app-onboarding/),
  [Mobile tutorials](https://www.nngroup.com/articles/mobile-tutorials/).
- **Show progress that has already been made.** The "endowed progress effect" (Nunes & Drèze, 2006,
  *Journal of Consumer Research* 32(4):504–512): people given a head start on a goal were more likely to
  finish it. StackUp only ticks steps that are really done; it never fakes progress.
  [Paper record](https://ideas.repec.org/a/oup/jconrs/v32y2006i4p504-512.html).
- **Decide when you will act.** Implementation intentions ("I'll train Mon, Wed, Fri") improved goal
  attainment across many studies (Gollwitzer & Sheeran, 2006, meta-analysis of 94 studies); a later
  meta-analysis focused on physical activity found a smaller effect, so this is a nudge, not a promise.
  [Meta-analysis record](https://kops.uni-konstanz.de/entities/publication/2e749bfb-8533-437c-8203-7e788c910c5f),
  [Physical-activity meta-analysis](https://pmc.ncbi.nlm.nih.gov/articles/PMC8149892).
- **Ask for permissions in context**, not at first launch: Android's
  [permission guidance](https://developer.android.com/training/permissions/requesting). Setup asks for
  none; notifications are asked when the first rest timer starts; Health Connect only on the Steps screen.

## Not verified
These choices follow the sources above, but StackUp has not been tested with users. The real test is
whether the owner (and anyone they share it with) logs a first workout in the first session.
