package io.github.harshaggarwal18.stackup.ui

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.nav.StackUpRoot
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

/** Renders real screens at a common phone size (390 x 844 dp) in light, dark and 200% font. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    @Before fun preloadPictures() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        Mascot.entries.forEach { AssetImages.load(ctx, it.path) }
    }

    private fun shot(name: String, theme: ThemeMode) {
        compose.setContent { StackUpTheme(theme) { StackUpRoot(Settings(theme = theme, setupDone = true), {}) } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Test fun todayLight() = shot("today_light", ThemeMode.LIGHT)
    @Test fun todayDark() = shot("today_dark", ThemeMode.DARK)

    @Config(qualifiers = "w390dp-h844dp-xxhdpi", fontScale = 2.0f)
    @Test fun todayLargeFont() = shot("today_font200", ThemeMode.LIGHT)
}
