package io.github.harshaggarwal18.stackup.ui.steps

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme

/** Shown by Health Connect when someone asks why StackUp wants step access. */
class PrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StackUpTheme {
                val c = StackUpTheme.colors
                Column(
                    Modifier.fillMaxSize().background(c.bg).systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("How StackUp uses your steps", style = StackUpTheme.type.screenTitle, color = c.ink)
                    listOf(
                        "StackUp reads only your daily step count from Health Connect, to show today's steps and a 7- and 30-day trend.",
                        "It does not read heart rate, sleep, exercise sessions or anything else, and it never writes to Health Connect.",
                        "Step totals are kept on this phone only, in StackUp's private storage. There is no account, server or analytics. Nothing is uploaded or shared.",
                        "Steps are read only while you have StackUp open; there is no background tracking.",
                        "You can remove access at any time in Health Connect. StackUp's workouts keep working without it.",
                    ).forEach { Text(it, style = StackUpTheme.type.body, color = c.ink) }
                    StackButton("Close", { finish() }, kind = ButtonKind.Primary)
                }
            }
        }
    }
}
