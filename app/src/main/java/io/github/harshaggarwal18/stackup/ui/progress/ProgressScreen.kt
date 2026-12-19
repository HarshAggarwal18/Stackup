package io.github.harshaggarwal18.stackup.ui.progress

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
fun ProgressScreen(onOpenSettings: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        StackHeader(
            title = "Progress",
            tint = StackUpTheme.colors.coralL,
            actions = { SettingsAction(onOpenSettings) },
            bubble = { Bubble("Records and trends come from your own logged sets, nothing made up.", it) },
            mascot = Mascot.CoachChartBoard,
        )
        ScreenBody(withMascot = true) {
            EmptyState(Mascot.BuddyFlexingStrong, title = "Nothing to chart yet", body = "Records, charts and weekly summaries appear after a few workouts.")
        }
    }
}
