package io.github.harshaggarwal18.stackup.ui.components

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.harshaggarwal18.stackup.ui.theme.Dimens
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme

/** The one segmented control for every either/or choice (kg/lb, theme, ranges). [equal]: same-width segments filling the row. */
@Composable
fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier, equal: Boolean = false) {
    val c = StackUpTheme.colors
    Row(
        modifier.clip(Dimens.chipShape).background(c.surface).padding(4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { o ->
            val on = o == selected
            Box(
                Modifier
                    .then(if (equal) Modifier.weight(1f) else Modifier)
                    .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .then(if (on) Modifier.background(c.surface3) else Modifier)
                    .selectable(selected = on, role = Role.Tab, onClick = { onSelect(o) })
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label(o), style = StackUpTheme.type.button.copy(fontSize = sp14()), color = if (on) c.ink else c.ink2, maxLines = 1)
            }
        }
    }
}

private fun sp14() = androidx.compose.ui.unit.TextUnit(14f, androidx.compose.ui.unit.TextUnitType.Sp)

/** A choice chip: outlined, white fill once chosen ("a choice you made"). */
@Composable
fun SelectChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector? = null) {
    val c = StackUpTheme.colors
    Row(
        modifier
            .defaultMinSize(minHeight = Dimens.touch)
            .clip(Dimens.chipShape)
            .background(if (selected) c.selected else androidx.compose.ui.graphics.Color.Transparent)
            .then(if (selected) Modifier else Modifier.border(Dimens.stroke, c.outline, Dimens.chipShape))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        val fg = if (selected) c.onSelected else c.ink
        if (icon != null) androidx.compose.material3.Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
        Text(text, style = StackUpTheme.type.button, color = fg, maxLines = 1)
    }
}

/** A number chip (weight steps, reps): filled grey, lime when it is the value that will be logged. */
@Composable
fun NumberChip(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, on: Boolean = false, description: String? = null) {
    val c = StackUpTheme.colors
    Box(
        modifier
            .defaultMinSize(minWidth = Dimens.touch, minHeight = Dimens.touch)
            .clip(Dimens.chipShape)
            .background(if (on) c.action else c.surface2)
            .clickable(role = Role.Button, onClick = onClick)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = StackUpTheme.type.numberS, color = if (on) c.onAction else c.ink, maxLines = 1)
    }
}

/** Switch: lime track when on. The whole row passed as [modifier] can carry the toggle instead. */
@Composable
fun StackSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val c = StackUpTheme.colors
    Row(
        modifier.size(width = 52.dp, height = 32.dp).clip(CircleShape).background(if (checked) c.action else c.surface3).padding(horizontal = 4.dp),
        horizontalArrangement = if (checked) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(24.dp).clip(CircleShape).background(if (checked) c.onAction else c.ink2))
    }
}

/** A settings row: label, optional note, and a switch; the whole row is the touch target. */
@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, note: String? = null) {
    Row(
        Modifier.defaultMinSize(minHeight = 56.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
            Text(label, style = StackUpTheme.type.bodyStrong, color = StackUpTheme.colors.ink)
            if (note != null) Muted(note)
        }
        StackSwitch(checked)
    }
}
