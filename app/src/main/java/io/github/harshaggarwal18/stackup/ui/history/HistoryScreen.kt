package io.github.harshaggarwal18.stackup.ui.history

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.harshaggarwal18.stackup.ui.components.Bubble
import io.github.harshaggarwal18.stackup.ui.components.EmptyState
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.components.ScreenBody
import io.github.harshaggarwal18.stackup.ui.components.SettingsAction
import io.github.harshaggarwal18.stackup.ui.components.StackHeader
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme

@Composable
fun HistoryScreen(onOpenSettings: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        StackHeader(
            title = "History",
            tint = StackUpTheme.colors.tealL,
            actions = { SettingsAction(onOpenSettings) },
            bubble = { Bubble("Every finished workout is listed here by day.", it) },
            mascot = Mascot.CoachThinkingMagnifier,
        )
        ScreenBody(withMascot = true) {
            EmptyState(Mascot.BuddyTired, title = "No workouts yet", body = "Finished workouts will show here with a calendar.")
        }
    }
}
