package io.github.harshaggarwal18.stackup.ui.components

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
        modifier.clip(Dimens.pill).background(c.surface).border(Dimens.stroke, c.line, Dimens.pill).selectableGroup(),
    ) {
        options.forEachIndexed { i, o ->
            if (i > 0) Box(Modifier.width(Dimens.stroke).height(Dimens.touch).background(c.line))
            val on = o == selected
            Box(
                Modifier
                    .then(if (equal) Modifier.weight(1f) else Modifier)
                    .defaultMinSize(minWidth = Dimens.touch, minHeight = Dimens.touch)
                    .then(if (on) Modifier.background(c.tealL) else Modifier)
                    .selectable(selected = on, role = Role.RadioButton, onClick = { onSelect(o) })
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label(o), style = StackUpTheme.type.button.copy(fontSize = sp14()), color = c.ink)
            }
        }
    }
}

private fun sp14() = androidx.compose.ui.unit.TextUnit(14f, androidx.compose.ui.unit.TextUnitType.Sp)

/** The design's plate switch; the whole row passed as [modifier] can carry the toggle instead. */
@Composable
fun StackSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val c = StackUpTheme.colors
    Row(
        modifier.size(width = 56.dp, height = 34.dp).clip(CircleShape).background(if (checked) c.sprout else c.surface2)
            .border(Dimens.stroke, c.line, CircleShape).padding(horizontal = 3.dp),
        horizontalArrangement = if (checked) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(24.dp).clip(CircleShape).background(c.surface).border(Dimens.stroke, c.line, CircleShape))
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
