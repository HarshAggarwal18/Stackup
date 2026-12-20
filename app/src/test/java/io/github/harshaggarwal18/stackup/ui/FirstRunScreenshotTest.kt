package io.github.harshaggarwal18.stackup.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.harshaggarwal18.stackup.StackUpApp
import io.github.harshaggarwal18.stackup.data.catalog.CatalogSeeder
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.nav.StackUpRoot
import io.github.harshaggarwal18.stackup.ui.components.AssetImages
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.help.FeaturesScreen
import io.github.harshaggarwal18.stackup.ui.settings.SettingsScreen
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import io.github.harshaggarwal18.stackup.ui.theme.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek

/** A brand-new install: setup step by step, the new-user Today, features and settings. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xxhdpi")
class FirstRunScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val container get() = (ctx as StackUpApp).container

    @Before fun data() = runBlocking {
        Mascot.entries.forEach { AssetImages.load(ctx, it.path) }
        CatalogSeeder(ctx, container.database).seedIfNeeded(0)
        Unit
    }

    private fun set(theme: ThemeMode = ThemeMode.LIGHT, content: @Composable () -> Unit) =
        compose.setContent { StackUpTheme(theme) { Box(Modifier.background(StackUpTheme.colors.bg)) { content() } } }

    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    private fun waitText(text: String) {
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
    }

    private fun capture(name: String) = compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    private fun click(text: String) = compose.onAllNodesWithText(text, substring = true).onFirst().performClick()

    private fun scrollClick(text: String) = compose.onAllNodesWithText(text, substring = true).onFirst().performScrollTo().performClick()

    @Test fun setupFlowCreatesAPlan() {
        set(ThemeMode.DARK) { StackUpRoot(Settings(theme = ThemeMode.DARK), {}) }
        waitText("Hi, I'm Coach"); capture("f1_setup_you")
        click("Continue")
        waitText("How do you train?")
        scrollClick("At a gym"); scrollClick("Strength"); scrollClick("New to this")
        compose.waitForIdle(); capture("f2_setup_training")
        scrollClick("Continue")
        waitText("Body and kit")
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("72.5")
        scrollClick("8,000")
        compose.waitForIdle(); capture("f3_setup_kit")
        scrollClick("Make my plan")
        waitText("Your plan is ready"); capture("f4_setup_ready")
        runBlocking {
            val s = container.settings.settings.first()
            assertTrue(s.setupDone)
            assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY), s.trainDays)
            assertEquals(io.github.harshaggarwal18.stackup.domain.start.TrainGoal.STRENGTH, s.trainGoal)
            assertEquals(io.github.harshaggarwal18.stackup.domain.start.Experience.NEW, s.experience)
            assertEquals(8000, s.stepGoal)
            assertEquals(2, container.routines.routines.first().size)
            assertEquals("Gym full body", container.plans.state.first()?.name)
            assertEquals("body weight logged from setup", 1, container.body.measurements.first().size)
        }
        scrollClick("Later, show me around")
        waitText("Full body A"); capture("f5_today_after_setup")
    }

    @Test fun skippedSetupShowsClearChoices() {
        set { StackUpRoot(Settings(), {}) }
        waitText("Hi, I'm Coach")
        click("Skip")
        waitText("Get a starter plan"); capture("f7_today_new_user")
        runBlocking { assertTrue(container.settings.settings.first().setupDone) }
    }

    @Test fun newUserTodayDark() {
        set(ThemeMode.DARK) { StackUpRoot(Settings(setupDone = true, theme = ThemeMode.DARK), {}) }
        waitText("Get a starter plan"); capture("f8_today_new_user_dark")
    }

    @Test fun features() {
        set { FeaturesScreen(onBack = {}) }
        waitText("Log a set"); capture("f9_features")
    }

    @Config(qualifiers = "w390dp-h2600dp-xxhdpi")
    @Test fun settingsWithIconPicker() {
        set { SettingsScreen(Settings(setupDone = true, userName = "Asha", trainDays = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)), {}, {}) }
        waitText("App icon"); capture("f10_settings")
    }
}
