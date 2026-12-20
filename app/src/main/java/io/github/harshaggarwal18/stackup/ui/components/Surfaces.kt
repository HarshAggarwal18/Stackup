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
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineTint
import io.github.harshaggarwal18.stackup.ui.theme.StackUpColors

/** Card: one surface step above the background, radius 18, no border or shadow. Tappable with [onClick]. */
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
    Box(
        modifier = modifier
            .clip(Dimens.cardShape)
            .background(color ?: c.surface)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick) else Modifier),
        content = content,
    )
}

/** What a tag means. Up: more than last time or a record. Down: less. Info: last time, plan. Neutral: anything else. */
enum class TagTone { Up, Down, Info, Neutral }

@Composable
fun Tag(text: String, modifier: Modifier = Modifier, tone: TagTone = TagTone.Neutral, icon: ImageVector? = null) {
    val c = StackUpTheme.colors
    val (bg, fg) = when (tone) {
        TagTone.Up -> c.upTint to c.up
        TagTone.Down -> c.lessTint to c.less
        TagTone.Info -> c.infoTint to c.info
        TagTone.Neutral -> c.surface2 to c.ink2
    }
    Row(
        modifier = modifier.heightIn(min = 24.dp).clip(RoundedCornerShape(8.dp)).background(bg).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(14.dp))
        Text(text, style = StackUpTheme.type.tag, color = fg, maxLines = 1)
    }
}

/** Old colour-based call sites: map the colour to its meaning. */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier, color: Color?, icon: ImageVector? = null) {
    val c = StackUpTheme.colors
    val tone = when (color) {
        null -> TagTone.Neutral
        c.action, c.up -> TagTone.Up
        c.less -> TagTone.Down
        c.info -> TagTone.Info
        else -> TagTone.Neutral
    }
    Tag(text, modifier, tone, icon)
}

@Composable
fun PrTag(modifier: Modifier = Modifier) = Tag("Record", modifier, TagTone.Up, StackIcons.Trophy)

/** Routine marks: soft tint for backgrounds, strong colour for small marks. */
fun StackUpColors.tintSoft(t: RoutineTint): Color = when (t) {
    RoutineTint.TEAL -> infoTint
    RoutineTint.CORAL -> lessTint
    RoutineTint.GOLD, RoutineTint.SPROUT -> upTint
}

fun StackUpColors.tintStrong(t: RoutineTint): Color = when (t) {
    RoutineTint.TEAL -> info
    RoutineTint.CORAL -> less
    RoutineTint.GOLD, RoutineTint.SPROUT -> up
}
