package io.github.harshaggarwal18.stackup

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.nav.StackUpRoot
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as StackUpApp).container
        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = Settings())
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
