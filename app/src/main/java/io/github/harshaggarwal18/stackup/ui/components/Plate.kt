package io.github.harshaggarwal18.stackup.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The design's hard offset shadow, drawn behind a shape. It is the one signal of "pressable" in the
 * app, so only buttons and tappable cards get it. Compose scales the press animation with the
 * system animation setting, so it is instant when animations are off.
 */
fun Modifier.plateShadow(depth: Dp, shape: Shape, color: Color): Modifier =
    if (depth <= 0.dp) this else drawBehind {
        val outline = shape.createOutline(size, layoutDirection, this)
        translate(top = depth.toPx()) { drawOutline(outline, color) }
    }

/** Returns the pressed-in offset (0 when idle, [depth] while pressed) for a plate-style control. */
@Composable
fun pressDepth(interaction: MutableInteractionSource, depth: Dp): Dp {
    val pressed by interaction.collectIsPressedAsState()
    val reduced = io.github.harshaggarwal18.stackup.ui.theme.LocalReducedMotion.current
    val offset by animateDpAsState(if (pressed) depth else 0.dp, if (reduced) androidx.compose.animation.core.snap() else tween(100), label = "press")
    return offset
}

/** Moves content down while pressed and shrinks the shadow to match, like pressing a plate. */
fun Modifier.pressable(offset: Dp): Modifier = graphicsLayer { translationY = offset.toPx() }

@Composable
fun rememberInteraction() = remember { MutableInteractionSource() }
