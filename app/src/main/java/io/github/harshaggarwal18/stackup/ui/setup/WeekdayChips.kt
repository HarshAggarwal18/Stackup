package io.github.harshaggarwal18.stackup.ui.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/** Seven round day toggles, Monday first. Each is at least 44 dp wide and 48 dp tall. */
@Composable
fun WeekdayChips(selected: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit, modifier: Modifier = Modifier) {
    val c = StackUpTheme.colors
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DayOfWeek.entries.forEach { d ->
            val on = d in selected
            val full = d.getDisplayName(TextStyle.FULL, locale)
            Box(
                Modifier.weight(1f).aspectRatio(1f).defaultMinSize(minHeight = 48.dp).clip(CircleShape)
                    .background(if (on) c.selected else c.surface)
                    .border(2.dp, c.line, CircleShape)
                    .toggleable(on, role = Role.Checkbox) { onChange(if (it) selected + d else selected - d) }
                    .semantics { contentDescription = full },
                contentAlignment = Alignment.Center,
            ) {
                Text(d.getDisplayName(TextStyle.NARROW, locale), style = StackUpTheme.type.bodyStrong, color = if (on) c.onSelected else c.ink)
            }
        }
    }
}

fun daysText(days: Set<DayOfWeek>): String = when (days.size) {
    0 -> "No training days picked"
    7 -> "Every day"
    else -> days.sorted().joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) } + ": ${days.size} day${if (days.size == 1) "" else "s"} a week"
}
