package io.github.harshaggarwal18.stackup.ui.today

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
fun TodayScreen(onOpenSettings: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        StackHeader(
            title = "Today",
            tint = if (StackUpTheme.colors.isDark) StackUpTheme.colors.tealL else StackUpTheme.colors.teal,
            actions = { SettingsAction(onOpenSettings) },
            bubble = { Bubble("Each workout adds a plate to your week's stack.", it) },
            mascot = Mascot.CoachHappyWelcome,
        )
        ScreenBody(withMascot = true) {
            EmptyState(
                Mascot.BuddyHappyIdle,
                title = "Welcome to StackUp",
                body = "Log a workout in seconds and see what you did last time. No account needed. Workout logging arrives in the next build.",
            )
        }
    }
}
