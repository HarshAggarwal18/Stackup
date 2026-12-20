package io.github.harshaggarwal18.stackup

import android.os.Bundle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.harshaggarwal18.stackup.nav.StackUpRoot
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.launch

class AppActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as StackUpApp).container
        var ready = false
        // Keep the splash until settings are read, so first-run setup never flashes for people who finished it.
        splash.setKeepOnScreenCondition { !ready }
        // People updating from a version without setup already have data: never show them setup.
        var checked by mutableStateOf(false)
        lifecycleScope.launch {
            val s = container.settings.settings.first()
            if (!s.setupDone && container.database.metaDao().hasUserData()) container.settings.update { it.copy(setupDone = true) }
            checked = true
        }
        setContent {
            val loaded by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val settings = loaded?.takeIf { checked } ?: return@setContent
            ready = true
            val scope = rememberCoroutineScope()
            StackUpTheme(mode = settings.theme) {
                StackUpRoot(settings = settings, onSettingsChange = { f -> scope.launch { container.settings.update(f) } })
            }
        }
    }

    override fun onStart() {
        super.onStart()
        io.github.harshaggarwal18.stackup.data.timer.RestTimerController.foreground = true
    }

    override fun onStop() {
        io.github.harshaggarwal18.stackup.data.timer.RestTimerController.foreground = false
        super.onStop()
    }
}
