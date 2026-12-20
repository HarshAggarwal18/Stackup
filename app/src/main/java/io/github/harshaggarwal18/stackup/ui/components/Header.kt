package io.github.harshaggarwal18.stackup.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.harshaggarwal18.stackup.ui.theme.Dimens
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme

/**
 * Screen header: plain background, a title row, and optionally a guide line from a character
 * (speech bubble beside a free-standing cut-out, never boxed). [tint] is kept for old call sites and ignored.
 */
@Composable
fun StackHeader(
    title: String,
    tint: Color = Color.Unspecified,
    modifier: Modifier = Modifier,
    navigation: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bubble: (@Composable (Modifier) -> Unit)? = null,
    mascot: Mascot? = null,
) {
    val c = StackUpTheme.colors
    Column(
        modifier = modifier
            .zIndex(1f)
            .fillMaxWidth()
            .background(c.bg)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(bottom = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(64.dp).padding(start = if (navigation != null) 4.dp else 20.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            navigation?.invoke()
            Text(
                title, style = StackUpTheme.type.screenTitle.copy(fontSize = androidx.compose.ui.unit.TextUnit(24f, androidx.compose.ui.unit.TextUnitType.Sp)), color = c.ink,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            actions()
        }
        if (bubble != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                bubble(Modifier.weight(1f).padding(bottom = 16.dp))
                if (mascot != null) MascotImage(mascot, 96.dp, decorative = true)
            }
        }
    }
}

/** Header of a bottom-bar tab: title and the initials button that opens Settings. */
@Composable
fun TabHeader(title: String, userName: String, onOpenSettings: () -> Unit, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    val c = StackUpTheme.colors
    Row(
        Modifier.fillMaxWidth().background(c.bg).windowInsetsPadding(WindowInsets.statusBars).height(64.dp).padding(start = 20.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            if (subtitle != null) Text(subtitle, style = StackUpTheme.type.label, color = c.ink2)
            Text(title, style = StackUpTheme.type.screenTitle.copy(fontSize = androidx.compose.ui.unit.TextUnit(24f, androidx.compose.ui.unit.TextUnitType.Sp)), color = c.ink, modifier = Modifier.semantics { heading() })
        }
        actions()
        InitialsButton(userName, onOpenSettings)
    }
}
