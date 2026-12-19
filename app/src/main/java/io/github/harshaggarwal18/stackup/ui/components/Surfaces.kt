package io.github.harshaggarwal18.stackup.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineTint
import io.github.harshaggarwal18.stackup.ui.theme.Dimens
import io.github.harshaggarwal18.stackup.ui.theme.StackUpColors
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme

/**
 * Bordered card. With [onClick] it becomes a pressable plate (hard shadow, presses in);
 * without, it is flat, because a shadow means "you can press this".
 */
@Composable
fun StackCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    hero: Boolean = false,
    color: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val c = StackUpTheme.colors
    val shape = Dimens.cardShape
    val interaction = rememberInteraction()
    val depth = when {
        onClick == null -> 0.dp
        hero -> Dimens.shadowHero
        else -> Dimens.shadowCard
    }
    val offset = pressDepth(interaction, depth)
    Box(
        modifier = modifier
            .plateShadow(depth - offset, shape, c.shadow)
            .pressable(offset)
            .clip(shape)
            .background(color ?: c.surface)
            .border(Dimens.stroke, c.line, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interaction, indication = null, role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
                } else Modifier,
            ),
        content = content,
    )
}

/** Small bordered pill label. [pr] uses the one personal-record style: gold with a trophy. */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier, color: Color? = null, icon: ImageVector? = null) {
    val c = StackUpTheme.colors
    Row(
        modifier = modifier
            .height(26.dp)
            .clip(Dimens.pill)
            .background(color ?: Color.Transparent)
            .border(Dimens.stroke, c.line, Dimens.pill)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val fg = if (color == c.gold || color == c.teal || color == c.sprout) c.onBright else c.ink
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(14.dp))
        Text(text, style = StackUpTheme.type.tag, color = fg, maxLines = 1)
    }
}

@Composable
fun PrTag(modifier: Modifier = Modifier) = Tag("PR", modifier, color = StackUpTheme.colors.gold, icon = StackIcons.Trophy)

/** Soft routine tint (backgrounds) and its saturated partner (small marks). */
fun StackUpColors.tintSoft(t: RoutineTint): Color = when (t) {
    RoutineTint.TEAL -> tealL
    RoutineTint.CORAL -> coralL
    RoutineTint.GOLD -> goldL
    RoutineTint.SPROUT -> sproutL
}

fun StackUpColors.tintStrong(t: RoutineTint): Color = when (t) {
    RoutineTint.TEAL -> teal
    RoutineTint.CORAL -> coral
    RoutineTint.GOLD -> gold
    RoutineTint.SPROUT -> sprout
}
