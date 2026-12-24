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
import io.github.harshaggarwal18.stackup.data.catalog.CatalogSeeder
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.ui.components.AssetImages
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import io.github.harshaggarwal18.stackup.ui.theme.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.performScrollTo
import kotlinx.coroutines.flow.first
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import io.github.harshaggarwal18.stackup.core.MassUnit
import io.github.harshaggarwal18.stackup.data.plan.Match
import io.github.harshaggarwal18.stackup.ui.plan.PlanImportScreen
import androidx.compose.ui.test.onNodeWithText

/** The plan screen with a long plan: the Import button stays on screen, and replacing a followed plan asks first. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xxhdpi")
class PlanScreenTest {
    @get:Rule val compose = createComposeRule()
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val c get() = (ctx as StackUpApp).container

    private fun csv(name: String, weeks: Int, days: List<String>) = buildString {
        append("plan,week,day,day_name,order,exercise,sets,reps\n")
        for (w in 1..weeks) days.forEachIndexed { d, day ->
            listOf("Barbell Bench Press", "Barbell Back Squat", "Pull-Up").forEachIndexed { o, ex -> append("$name,$w,${d + 1},$day,${o + 1},$ex,3,8-10\n") }
        }
    }

    @Before fun data() = runBlocking {
        Mascot.entries.forEach { AssetImages.load(ctx, it.path) }
        CatalogSeeder(ctx, c.database).seedIfNeeded(0)
        val a = c.plans.parseText(csv("Strength block", 1, listOf("Push", "Pull", "Legs")), MassUnit.KG)
        c.plans.import(a, c.plans.match(a).mapValues { Match.Existing(it.value!!) }, MassUnit.KG)
        c.plans.skip()
        c.routines.save(io.github.harshaggarwal18.stackup.data.repo.RoutineDraft(name = "My arms"))
        Unit
    }

    @Test fun clearAllNeedsTheSwitchFirst() {
        compose.setContent { StackUpTheme(ThemeMode.DARK) { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.background(StackUpTheme.colors.bg)) { io.github.harshaggarwal18.stackup.ui.routines.RoutinesPane({}, {}, {}, {}, {}) } } }
        waitFor("My arms")
        compose.onNodeWithText("Clear all routines").performScrollTo().performClick()
        waitFor("Yes, delete all of them")
        val delete = compose.onNode(hasText("Delete all") and hasClickAction())
        delete.assertIsNotEnabled()
        compose.onNodeWithText("Yes, delete all of them").performClick()
        delete.assertIsEnabled()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screenshots/p_clear_all.png")
        delete.performClick()
        waitFor("No routines yet")
        runBlocking { org.junit.Assert.assertNull(c.plans.state.first()) }
    }

    @Test fun exercisePageStartsAWorkoutWithIt() {
        var opened: String? = null
        compose.setContent { StackUpTheme(ThemeMode.DARK) { io.github.harshaggarwal18.stackup.ui.library.ExerciseScreen("BB03", Settings(theme = ThemeMode.DARK), {}, {}, onOpenWorkout = { opened = it }) } }
        waitFor("Start a workout with it")
        compose.onRoot().captureRoboImage("build/screenshots/p_exercise_add.png")
        compose.onNodeWithText("Start a workout with it").performClick()
        compose.waitUntil(10_000) { opened != null }
        val ids = runBlocking { c.database.sessionDao().exercises(opened!!).map { it.exerciseId } }
        org.junit.Assert.assertEquals(listOf("BB03"), ids)
        // Now it is in the open workout, so the button goes away.
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Start a workout with it").fetchSemanticsNodes().isEmpty() && compose.onAllNodesWithText("Add to workout").fetchSemanticsNodes().isEmpty() }
    }

    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    private fun waitFor(text: String) = compose.waitUntil(10_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test fun plansPage() {
        runBlocking {
            val b = c.plans.parseText(csv("Home routine", 1, listOf("Full body")), MassUnit.KG)
            c.plans.import(b, c.plans.match(b).mapValues { Match.Existing(it.value!!) }, MassUnit.KG)
        }
        compose.setContent { StackUpTheme(ThemeMode.DARK) { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.background(StackUpTheme.colors.bg)) { PlanImportScreen(Settings(theme = ThemeMode.DARK), {}, {}) } } }
        waitFor("Paused plans")
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screenshots/p_plans.png")
    }

    @Test fun longPlanKeepsImportOnScreenAndAsksBeforeReplacing() {
        val long = runBlocking { c.plans.parseText(csv("Hypertrophy 8 weeks", 8, listOf("Push", "Pull", "Legs", "Upper")), MassUnit.KG) }
        compose.setContent { StackUpTheme(ThemeMode.DARK) { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.background(StackUpTheme.colors.bg)) { PlanImportScreen(Settings(theme = ThemeMode.DARK), {}, {}, preload = long) } } }
        waitFor("Week 8")
        val import = compose.onNode(hasText("Import") and hasClickAction())
        compose.waitUntil(10_000) { runCatching { import.assertIsDisplayed() }.isSuccess }
        import.assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/screenshots/p_preview.png")

        import.performClick()
        waitFor("Replace them")
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screenshots/p_replace.png")
    }
}
