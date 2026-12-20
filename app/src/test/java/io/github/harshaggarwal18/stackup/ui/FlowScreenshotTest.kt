package io.github.harshaggarwal18.stackup.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.harshaggarwal18.stackup.StackUpApp
import io.github.harshaggarwal18.stackup.data.catalog.CatalogSeeder
import io.github.harshaggarwal18.stackup.data.db.dao.StartResult
import io.github.harshaggarwal18.stackup.data.db.entity.LoadConvention
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineTint
import io.github.harshaggarwal18.stackup.data.db.entity.SetTarget
import io.github.harshaggarwal18.stackup.data.db.entity.SetType
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.data.repo.RoutineDraft
import io.github.harshaggarwal18.stackup.data.repo.RoutineExerciseDraft
import io.github.harshaggarwal18.stackup.data.repo.RoutineSetDraft
import io.github.harshaggarwal18.stackup.nav.StackUpRoot
import io.github.harshaggarwal18.stackup.ui.components.AssetImages
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.history.HistoryScreen
import io.github.harshaggarwal18.stackup.ui.library.LibraryScreen
import io.github.harshaggarwal18.stackup.ui.routines.RoutinesPane
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import io.github.harshaggarwal18.stackup.ui.theme.ThemeMode
import io.github.harshaggarwal18.stackup.ui.workout.WorkoutScreen
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Screens with real data from the bundled catalog: a routine, a finished workout and one in progress. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xxhdpi")
class FlowScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var activeId: String

    @Before fun data() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        Mascot.entries.forEach { AssetImages.load(ctx, it.path) }
        listOf("bb03", "db08", "bw07", "in01", "in02", "ys00", "bb01", "bb09", "cb04", "mc18").forEach { AssetImages.load(ctx, "exercises/$it.webp", 440) }
        val c = (ctx as StackUpApp).container
        CatalogSeeder(ctx, c.database).seedIfNeeded(0)
        val rid = c.routines.save(
            RoutineDraft(
                name = "Push day", tint = RoutineTint.CORAL,
                exercises = listOf(
                    RoutineExerciseDraft(exerciseId = "BB03", name = "", tracking = Tracking.WEIGHT_REPS, load = LoadConvention.TOTAL, imageKey = null,
                        sets = List(3) { RoutineSetDraft(target = SetTarget(repsMin = 8, repsMax = 10, loadMg = 60_000_000)) }),
                    RoutineExerciseDraft(exerciseId = "DB08", name = "", tracking = Tracking.WEIGHT_REPS, load = LoadConvention.PER_IMPLEMENT, imageKey = null),
                    RoutineExerciseDraft(exerciseId = "BW07", name = "", tracking = Tracking.BODYWEIGHT_REPS, load = LoadConvention.BODYWEIGHT_PLUS, imageKey = null),
                ),
            ),
        )
        c.routines.save(RoutineDraft(name = "Desi strength", tint = RoutineTint.GOLD, exercises = listOf(
            RoutineExerciseDraft(exerciseId = "IN01", name = "", tracking = Tracking.BODYWEIGHT_REPS, load = LoadConvention.BODYWEIGHT_PLUS, imageKey = null),
            RoutineExerciseDraft(exerciseId = "IN02", name = "", tracking = Tracking.BODYWEIGHT_REPS, load = LoadConvention.BODYWEIGHT_PLUS, imageKey = null),
            RoutineExerciseDraft(exerciseId = "YS00", name = "", tracking = Tracking.REPS_ONLY, load = LoadConvention.NONE, imageKey = null),
        )))
        // A finished workout last time, so "last time" has values.
        val past = (c.workouts.startRoutine(rid, "past") as StartResult.Started).session
        val dao = c.database.sessionDao()
        dao.exercises(past.id).forEach { se ->
            dao.sets(se.id).forEachIndexed { i, s ->
                val v = when (se.exerciseId) { "BB03" -> s.copy(loadMg = 57_500_000, reps = 9 - i); "DB08" -> s.copy(loadMg = 8_000_000, reps = 12); else -> s.copy(reps = 8 - i) }
                c.workouts.setCompleted(v, true, null, se.trackingSnapshot)
            }
        }
        c.workouts.finish(past.id)
        // Today's workout, part done.
        val now = (c.workouts.startRoutine(rid, "now") as StartResult.Started).session
        activeId = now.id
        val bench = dao.exercises(now.id)[0]
        val sets = dao.sets(bench.id)
        c.workouts.updateSet(sets[0].copy(setType = SetType.WARMUP))
        c.workouts.setCompleted(sets[0].copy(loadMg = 40_000_000, reps = 10), true, null, Tracking.WEIGHT_REPS)
        c.workouts.setCompleted(sets[1].copy(loadMg = 60_000_000, reps = 9), true, null, Tracking.WEIGHT_REPS)
        c.restTimer.start(now.id, sets[1].id, 90)
    }

    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    private fun shot(name: String, theme: ThemeMode = ThemeMode.LIGHT, waitFor: String, content: @Composable () -> Unit) {
        compose.setContent { StackUpTheme(theme) { content() } }
        compose.waitUntil(10_000) { compose.onAllNodesWithText(waitFor, substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Test fun today() = shot("b_today", waitFor = "Resume workout") { StackUpRoot(Settings(setupDone = true), {}) }
    @Test fun workout() = shot("b_workout", waitFor = "Barbell Bench Press") { WorkoutScreen(activeId, Settings(), null, {}, {}, {}, {}, {}, {}) }
    @Test fun workoutDark() = shot("b_workout_dark", ThemeMode.DARK, "Barbell Bench Press") { WorkoutScreen(activeId, Settings(theme = ThemeMode.DARK), null, {}, {}, {}, {}, {}, {}) }
    @Test fun workoutLog() {
        runBlocking { (ApplicationProvider.getApplicationContext<Context>() as StackUpApp).container.restTimer.skip() }
        shot("b_workout_log", ThemeMode.DARK, "Log ") { WorkoutScreen(activeId, Settings(theme = ThemeMode.DARK), null, {}, {}, {}, {}, {}, {}) }
    }
    @Test fun summary() {
        runBlocking { (ApplicationProvider.getApplicationContext<Context>() as StackUpApp).container.workouts.finish(activeId) }
        shot("b_summary_dark", ThemeMode.DARK, "against last time") { io.github.harshaggarwal18.stackup.ui.workout.SummaryScreen(activeId, Settings(theme = ThemeMode.DARK)) {} }
    }
    @Test fun routines() = shot("b_routines", waitFor = "Desi strength") { RoutinesPane({}, {}, {}, {}, {}) }
    @Test fun library() = shot("b_library", waitFor = "Barbell Bench Press") { LibraryScreen(true, {}, {}, {}, {}) }
    @Test fun history() = shot("b_history", waitFor = "Pull-Up") { HistoryScreen("", {}, {}) }
}
