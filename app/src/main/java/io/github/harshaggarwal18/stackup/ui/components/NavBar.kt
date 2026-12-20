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
import androidx.compose.foundation.selection.selectableGroup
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
    Train("Train", { StackIcons.Dumbbell }),
    History("History", { StackIcons.Clock }),
    Stats("Stats", { StackIcons.Chart }),
    Body("Body", { StackIcons.Body }),
}

/** Bottom navigation: four tabs, the active one marked by a pill behind its icon. */
@Composable
fun StackNavBar(selected: TopTab, onSelect: (TopTab) -> Unit, modifier: Modifier = Modifier) {
    val c = StackUpTheme.colors
    Box(
        modifier
            .zIndex(1f)
            .fillMaxWidth()
            .background(c.bg)
            .drawBehind { drawLine(c.line, Offset(0f, 0f), Offset(size.width, 0f), Dimens.stroke.toPx()) }
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Row(Modifier.fillMaxWidth().height(72.dp).padding(horizontal = 8.dp).selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
            TopTab.entries.forEach { NavItem(it, it == selected, onSelect, Modifier.weight(1f)) }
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
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier.width(56.dp).height(30.dp).clip(CircleShape).then(if (selected) Modifier.background(c.surface3) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(tab.icon(), contentDescription = null, tint = if (selected) c.ink else c.ink2, modifier = Modifier.size(22.dp))
        }
        NavLabel(tab.label, if (selected) c.ink else c.ink2)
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
