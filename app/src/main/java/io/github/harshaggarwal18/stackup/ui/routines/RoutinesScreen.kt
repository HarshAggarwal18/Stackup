package io.github.harshaggarwal18.stackup.ui.routines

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
fun RoutinesScreen(onOpenSettings: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        StackHeader(
            title = "Routines",
            tint = StackUpTheme.colors.sproutL,
            actions = { SettingsAction(onOpenSettings) },
            bubble = { Bubble("Plans you save appear here. Editing a plan never changes workouts you've already logged.", it) },
            mascot = Mascot.CoachWritingNotebook,
        )
        ScreenBody(withMascot = true) {
            EmptyState(Mascot.BuddyThinking, title = "No routines yet", body = "Routines and plan import arrive in the next build.")
        }
    }
}
