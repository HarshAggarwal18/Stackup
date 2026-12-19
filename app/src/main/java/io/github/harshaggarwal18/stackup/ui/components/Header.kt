package io.github.harshaggarwal18.stackup.ui.components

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
 * Screen header from the canvas: tinted block with a rounded bottom edge, a title row, and
 * optionally a character standing on the bottom edge (feet step over the border) next to a bubble.
 * Content below needs [Dimens.headerMascotOverhang] + 12 dp of top padding when a mascot is shown.
 */
@Composable
fun StackHeader(
    title: String,
    tint: Color,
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
            .drawBehind {
                val stroke = Dimens.stroke.toPx()
                val r = 30.dp.toPx()
                // Extend past the top and sides so only the rounded bottom edge shows a border.
                val rr = RoundRect(-stroke, -stroke, size.width + stroke, size.height - stroke / 2, CornerRadius.Zero, CornerRadius.Zero, CornerRadius(r, r), CornerRadius(r, r))
                val path = Path().apply { addRoundRect(rr) }
                drawPath(path, tint)
                drawPath(path, c.line, style = Stroke(stroke))
            }
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(bottom = if (mascot != null) 0.dp else 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(60.dp).padding(start = if (navigation != null) 4.dp else 20.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            navigation?.invoke()
            Text(
                title, style = StackUpTheme.type.screenTitle, color = c.ink,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            actions()
        }
        if (mascot != null || bubble != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (bubble != null) bubble(Modifier.weight(1f).padding(bottom = 22.dp)) else Row(Modifier.weight(1f)) {}
                if (mascot != null) {
                    MascotImage(
                        mascot, Dimens.headerMascot, decorative = bubble != null,
                        modifier = Modifier.offset(y = Dimens.headerMascotOverhang),
                    )
                }
            }
        }
    }
}
