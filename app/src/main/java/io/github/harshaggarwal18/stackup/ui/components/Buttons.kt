package io.github.harshaggarwal18.stackup.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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

/**
 * Primary: lime, the one main action on a screen. Default: outlined. Soft: filled grey.
 * Quiet: text only. Coral: destructive. Gold is kept as an alias of Primary.
 */
enum class ButtonKind { Primary, Default, Soft, Quiet, Coral, Gold }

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
        ButtonKind.Primary, ButtonKind.Gold -> c.action to c.onAction
        ButtonKind.Default -> Color.Transparent to c.ink
        ButtonKind.Soft -> c.surface2 to c.ink
        ButtonKind.Quiet -> Color.Transparent to c.ink
        ButtonKind.Coral -> c.lessTint to c.less
    }
    val shape = if (large) Dimens.buttonShape else Dimens.chipShape
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = if (large) Dimens.touchLarge else Dimens.touch)
            .clip(shape)
            .background(bg)
            .then(if (kind == ButtonKind.Default) Modifier.border(Dimens.stroke, c.outline, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = if (large) 22.dp else 16.dp),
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

/** 48 dp icon button; [boxed] gives it a filled square-ish background. */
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
    val shape = if (boxed) RoundedCornerShape(16.dp) else CircleShape
    Box(
        modifier = modifier
            .size(Dimens.touch)
            .clip(shape)
            .then(if (boxed || background != null) Modifier.background(background ?: c.surface2) else Modifier)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint ?: c.ink, modifier = Modifier.size(22.dp))
    }
}

/** The round initials button in the top corner that opens Settings. */
@Composable
fun InitialsButton(name: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = StackUpTheme.colors
    val initials = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1).uppercase() }
    Box(
        modifier.size(Dimens.touch).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "Open settings", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(c.surface2), contentAlignment = Alignment.Center) {
            if (initials.isEmpty()) Icon(StackIcons.Settings, "Settings", tint = c.info, modifier = Modifier.size(22.dp))
            else Text(initials, style = StackUpTheme.type.bodyStrong.copy(fontSize = androidx.compose.ui.unit.TextUnit(17f, androidx.compose.ui.unit.TextUnitType.Sp)), color = c.info)
        }
    }
}
