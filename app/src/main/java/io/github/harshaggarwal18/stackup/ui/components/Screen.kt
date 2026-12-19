package io.github.harshaggarwal18.stackup.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme

/** Settings / sliders icon button used in every tab header. */
@Composable
fun SettingsAction(onOpenSettings: () -> Unit) =
    StackIconButton(StackIcons.Settings, "Settings", onOpenSettings)

/** Scrolling body under a header; leaves room for a mascot stepping over the header edge. */
@Composable
fun ScreenBody(withMascot: Boolean, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = if (withMascot) 26.dp else 16.dp, bottom = 16.dp),
        content = content,
    )
}

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) =
    androidx.compose.material3.Text(text, modifier, style = StackUpTheme.type.small, color = StackUpTheme.colors.ink2)
