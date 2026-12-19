package io.github.harshaggarwal18.stackup.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.github.harshaggarwal18.stackup.ui.theme.Dimens
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme

enum class TailSide { Left, Right, None }

/**
 * The character's speech bubble. It states facts (last workout, backup time), never pressure.
 * The tail points at the character standing beside it.
 */
@Composable
fun Bubble(text: AnnotatedString, modifier: Modifier = Modifier, tail: TailSide = TailSide.Right) {
    val c = StackUpTheme.colors
    Box(
        modifier = modifier
            .drawBehind {
                val stroke = Dimens.stroke.toPx()
                val r = 18.dp.toPx()
                val shadow = 3.dp.toPx()
                val inset = stroke / 2
                // shadow, body, border
                translate(top = shadow) {
                    drawRoundRect(c.shadow, Offset(0f, 0f), size, CornerRadius(r, r))
                }
                drawRoundRect(c.surface, Offset.Zero, size, CornerRadius(r, r))
                drawRoundRect(c.line, Offset(inset, inset), Size(size.width - stroke, size.height - stroke), CornerRadius(r, r), style = Stroke(stroke))
                if (tail != TailSide.None) {
                    val t = 10.dp.toPx()
                    val y = size.height - 18.dp.toPx()
                    val x = if (tail == TailSide.Right) size.width - inset else inset
                    val dir = if (tail == TailSide.Right) 1f else -1f
                    val p = Path().apply {
                        moveTo(x, y - t)
                        lineTo(x + dir * t, y)
                        lineTo(x, y + t)
                    }
                    drawPath(p, c.surface)
                    drawPath(p, c.line, style = Stroke(stroke))
                }
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(text, style = StackUpTheme.type.bubble, color = c.ink)
    }
}

@Composable
fun Bubble(text: String, modifier: Modifier = Modifier, tail: TailSide = TailSide.Right) =
    Bubble(AnnotatedString(text), modifier, tail)
