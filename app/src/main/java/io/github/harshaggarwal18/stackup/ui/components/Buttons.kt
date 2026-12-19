package io.github.harshaggarwal18.stackup.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.harshaggarwal18.stackup.ui.theme.Dimens
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme

enum class ButtonKind { Primary, Default, Soft, Quiet, Coral, Gold }

/** Pill button with the plate shadow. Large size is for the one main action on a screen. */
@Composable
fun StackButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Default,
    large: Boolean = false,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val c = StackUpTheme.colors
    val (bg, fg) = when (kind) {
        ButtonKind.Primary -> c.tealD to c.onTeal
        ButtonKind.Default -> c.surface to c.ink
        ButtonKind.Soft -> c.tealL to c.ink
        ButtonKind.Quiet -> Color.Transparent to c.ink
        ButtonKind.Coral -> c.coralD to c.onCoral
        ButtonKind.Gold -> c.gold to c.onBright
    }
    val quiet = kind == ButtonKind.Quiet
    val interaction = rememberInteraction()
    val depth = if (quiet || !enabled) 0.dp else Dimens.shadowButton
    val offset = pressDepth(interaction, depth)
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = if (large) Dimens.touchLarge else Dimens.touch)
            .plateShadow(depth - offset, Dimens.pill, c.shadow)
            .pressable(offset)
            .clip(Dimens.pill)
            .background(bg)
            .then(if (quiet) Modifier else Modifier.border(BorderStroke(Dimens.stroke, c.line), Dimens.pill))
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(horizontal = if (large) 22.dp else 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides fg) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(if (large) 22.dp else 20.dp))
                Text(
                    text, style = if (large) StackUpTheme.type.buttonLarge else StackUpTheme.type.button, color = fg,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 48 dp round icon button; [boxed] gives it the bordered plate look. */
@Composable
fun StackIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    boxed: Boolean = false,
    background: Color? = null,
    tint: Color? = null,
) {
    val c = StackUpTheme.colors
    val interaction = rememberInteraction()
    val depth = if (boxed) Dimens.shadowButton else 0.dp
    val offset = pressDepth(interaction, depth)
    val shape = Dimens.pill
    Box(
        modifier = modifier
            .size(Dimens.touch)
            .plateShadow(depth - offset, shape, c.shadow)
            .pressable(offset)
            .clip(shape)
            .then(if (boxed) Modifier.background(background ?: c.surface).border(Dimens.stroke, c.line, shape) else Modifier)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint ?: c.ink, modifier = Modifier.size(22.dp))
    }
}
