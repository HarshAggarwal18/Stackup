package io.github.harshaggarwal18.stackup.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.harshaggarwal18.stackup.ui.theme.Dimens
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme

enum class TopTab(val label: String, val icon: () -> ImageVector) {
    Today("Today", { StackIcons.Today }),
    Routines("Routines", { StackIcons.Routines }),
    History("History", { StackIcons.History }),
    Progress("Progress", { StackIcons.Progress }),
}

/**
 * Bottom navigation: four tabs with a raised "Start" plate in the middle, within thumb reach.
 * [onStart] null means Start is unavailable (shown dimmed and announced as such).
 */
@Composable
fun StackNavBar(selected: TopTab, onSelect: (TopTab) -> Unit, onStart: (() -> Unit)?, modifier: Modifier = Modifier) {
    val c = StackUpTheme.colors
    Box(
        modifier
            .zIndex(1f)
            .fillMaxWidth()
            .background(c.surface)
            .drawBehind { drawLine(c.line, Offset(0f, 0f), Offset(size.width, 0f), Dimens.stroke.toPx()) }
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Row(Modifier.fillMaxWidth().height(76.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val tabs = TopTab.entries
            tabs.take(2).forEach { NavItem(it, it == selected, onSelect, Modifier.weight(1f)) }
            StartPlate(onStart, Modifier.weight(1f))
            tabs.drop(2).forEach { NavItem(it, it == selected, onSelect, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun NavItem(tab: TopTab, selected: Boolean, onSelect: (TopTab) -> Unit, modifier: Modifier) {
    val c = StackUpTheme.colors
    Column(
        modifier
            .fillMaxHeight()
            .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(tab) }),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier
                .width(56.dp)
                .height(30.dp)
                .clip(CircleShape)
                .then(if (selected) Modifier.background(c.tealL).border(Dimens.stroke, c.line, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(tab.icon(), contentDescription = null, tint = if (selected) c.ink else c.ink2, modifier = Modifier.size(22.dp))
        }
        NavLabel(tab.label, if (selected) c.ink else c.ink2)
    }
}

@Composable
private fun StartPlate(onStart: (() -> Unit)?, modifier: Modifier) {
    val c = StackUpTheme.colors
    val interaction = rememberInteraction()
    val depth = if (onStart != null) Dimens.shadowCard else 0.dp
    val offset = pressDepth(interaction, depth)
    Box(
        modifier
            .fillMaxHeight()
            .alpha(if (onStart != null) 1f else 0.45f)
            .clickable(interactionSource = interaction, indication = null, enabled = onStart != null, role = Role.Button) { onStart?.invoke() }
            .semantics { contentDescription = if (onStart != null) "Start a workout" else "Start a workout, not available yet" },
    ) {
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-24).dp)
                .size(68.dp)
                .plateShadow(depth - offset, CircleShape, c.shadow)
                .pressable(offset)
                .clip(CircleShape)
                .background(c.teal)
                .border(Dimens.stroke, c.line, CircleShape)
                .drawBehind {
                    val inset = 8.dp.toPx()
                    drawCircle(
                        Color(0x8C17302C), radius = size.minDimension / 2 - inset,
                        style = Stroke(Dimens.stroke.toPx()),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(18.dp).clip(CircleShape).background(c.bg).border(Dimens.stroke, c.line, CircleShape))
        }
        NavLabel("Start", c.ink, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
    }
}

/** Tab labels grow with the font setting up to 1.3x, then stay put so all five still fit one row. */
@Composable
private fun NavLabel(text: String, color: Color, modifier: Modifier = Modifier) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale.coerceAtMost(1.3f))) {
        Text(text, style = StackUpTheme.type.nav, color = color, maxLines = 1, modifier = modifier)
    }
}
