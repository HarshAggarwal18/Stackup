package io.github.harshaggarwal18.stackup.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.harshaggarwal18.stackup.StackUpApp
import io.github.harshaggarwal18.stackup.core.MassUnit
import io.github.harshaggarwal18.stackup.data.catalog.CatalogSeeder
import io.github.harshaggarwal18.stackup.data.db.dao.StartResult
import io.github.harshaggarwal18.stackup.data.db.entity.MeasurementKind
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.data.repo.BodyRepository
import io.github.harshaggarwal18.stackup.ui.body.BodyScreen
import io.github.harshaggarwal18.stackup.ui.components.AssetImages
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.data.BackupScreen
import io.github.harshaggarwal18.stackup.ui.library.ExerciseScreen
import io.github.harshaggarwal18.stackup.ui.plan.PlanImportScreen
import io.github.harshaggarwal18.stackup.ui.progress.ProgressScreen
import io.github.harshaggarwal18.stackup.ui.steps.StepsScreen
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import io.github.harshaggarwal18.stackup.ui.theme.ThemeMode
import io.github.harshaggarwal18.stackup.ui.tools.PlateScreen
import io.github.harshaggarwal18.stackup.ui.workout.SummaryScreen
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.math.BigDecimal
import java.time.LocalDate

/** Phase C/D screens with real data: four weeks of bench and squat, body weight entries. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xxhdpi")
class MoreScreensScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var lastId: String

    @Before fun data() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        Mascot.entries.forEach { AssetImages.load(ctx, it.path) }
        listOf("bb03", "bb01").forEach { AssetImages.load(ctx, "exercises/$it.webp", 440) }
        val c = (ctx as StackUpApp).container
        CatalogSeeder(ctx, c.database).seedIfNeeded(0)
        val dao = c.database.sessionDao()
        val plan = listOf(55 to 8, 57 to 8, 60 to 6, 60 to 8, 62 to 6, 65 to 5)
        plan.forEachIndexed { n, (kg, reps) ->
            val s = (c.workouts.startEmpty("w$n") as StartResult.Started).session
            c.workouts.addExercises(s.id, listOf("BB03", "BB01"))
            dao.exercises(s.id).forEach { se ->
                while (dao.sets(se.id).size < 3) c.workouts.addSet(se.id)
                dao.sets(se.id).forEach { set ->
                    val load = if (se.exerciseId == "BB03") kg else kg + 20
                    c.workouts.setCompleted(set.copy(loadMg = load * 1_000_000L, reps = reps), true, null, Tracking.WEIGHT_REPS)
                }
            }
            c.workouts.finish(s.id)
            lastId = s.id
        }
        val today = LocalDate.now()
        listOf("74.2", "73.8", "73.5", "73.9", "73.1").forEachIndexed { i, w ->
            c.body.addMeasurement(MeasurementKind.BODY_WEIGHT, null, BodyRepository.Value.Mass(BigDecimal(w), MassUnit.KG), today.minusDays(28L - i * 7), null)
        }
    }

    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    private fun shot(name: String, waitFor: String, theme: ThemeMode = ThemeMode.LIGHT, content: @Composable () -> Unit) {
        compose.setContent { StackUpTheme(theme) { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.background(StackUpTheme.colors.bg)) { content() } } }
        compose.waitUntil(10_000) { compose.onAllNodesWithText(waitFor, substring = true, ignoreCase = true).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Test fun progress() = shot("c_progress", "Your exercises") { ProgressScreen(Settings(), {}, {}, {}, {}, {}, {}) }
    @Test fun progressDark() = shot("c_progress_dark", "Your exercises", ThemeMode.DARK) { ProgressScreen(Settings(theme = ThemeMode.DARK), {}, {}, {}, {}, {}, {}) }
    @Test fun exercise() = shot("c_exercise", "Barbell Bench Press") { ExerciseScreen("BB03", Settings(), {}, {}) }
    @Test fun summaryDark() = shot("c_summary_dark", "New records", ThemeMode.DARK) { SummaryScreen(lastId, Settings(theme = ThemeMode.DARK), {}) }
    @Test fun summary() = shot("c_summary", "New records") { SummaryScreen(lastId, Settings(), {}) }
    @Test fun plates() = shot("c_plates", "Target") { PlateScreen(Settings(), {}, {}) }
    @Test fun body() = shot("d_body", "Latest") { BodyScreen(Settings(), {}) }
    @Test fun steps() {
        val c = (ApplicationProvider.getApplicationContext<Context>() as StackUpApp).container
        runBlocking {
            val today = c.steps.today()
            c.database.bodyDao().upsertSteps((0..9).map { io.github.harshaggarwal18.stackup.data.db.entity.StepDayEntity(today.minusDays(it.toLong()).toString(), 5200L + it * 610, 0, complete = it > 0) })
            c.database.metaDao().put(io.github.harshaggarwal18.stackup.data.db.entity.AppMetaEntity("step_sources", "com.google.android.apps.fitness,com.sec.android.app.shealth"))
        }
        shot("d_steps", "WHERE THESE STEPS") { StepsScreen({}) }
    }
    @Test fun plan() = shot("d_plan", "template") { PlanImportScreen(Settings(), {}, {}) }
    @Test fun backup() = shot("d_backup", "Back up") { BackupScreen(Settings(), {}, {}) }
}
