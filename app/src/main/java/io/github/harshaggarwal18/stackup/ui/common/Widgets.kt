package io.github.harshaggarwal18.stackup.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.components.StackIconButton
import io.github.harshaggarwal18.stackup.ui.components.StackIcons
import io.github.harshaggarwal18.stackup.ui.components.rememberAssetBitmap
import io.github.harshaggarwal18.stackup.ui.theme.Dimens
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme

/** Compact top bar for screens below the tabs: back, title, actions. */
@Composable
fun TopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, backLabel: String = "Back", actions: @Composable RowScope.() -> Unit = {}) {
    val c = StackUpTheme.colors
    Row(
        modifier.fillMaxWidth().background(c.bg).statusBarsPadding().padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StackIconButton(StackIcons.Back, backLabel, onBack)
        Text(title, Modifier.weight(1f).padding(horizontal = 6.dp), style = StackUpTheme.type.h2, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        actions()
    }
}

/** Exercise picture, free-standing (transparent PNG art, never boxed); a neutral mark when there is none. */
@Composable
fun ExerciseThumb(imageKey: String?, size: Dp, modifier: Modifier = Modifier) {
    val c = StackUpTheme.colors
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        val bmp = imageKey?.let { rememberAssetBitmap("exercises/$it.webp", maxEdgePx = 440) }
        if (bmp != null) {
            Image(bmp, null, Modifier.fillMaxWidth().padding(3.dp), contentScale = ContentScale.Fit)
        } else {
            Icon(StackIcons.Progress, null, Modifier.size(size / 2.4f), tint = c.ink2)
        }
    }
}

/** A bordered text input. [hint] shows greyed when empty. */
@Composable
fun StackField(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "",
    label: String? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    style: TextStyle = StackUpTheme.type.body,
    align: TextAlign = TextAlign.Start,
    singleLine: Boolean = true,
    error: Boolean = false,
    background: Color? = null,
    minHeight: Dp = Dimens.touch,
) {
    val c = StackUpTheme.colors
    BasicTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.heightIn(min = minHeight).semantics { if (label != null) contentDescription = label },
        textStyle = style.copy(color = c.ink, textAlign = align),
        singleLine = singleLine,
        cursorBrush = SolidColor(c.action),
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboard,
            imeAction = if (singleLine) ImeAction.Next else ImeAction.Default,
            capitalization = if (keyboard == KeyboardType.Text) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
        ),
        decorationBox = { inner ->
            Box(
                Modifier.clip(Dimens.fieldShape).background(background ?: c.surface)
                    .border(BorderStroke(Dimens.stroke, if (error) c.less else c.outline), Dimens.fieldShape)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = if (align == TextAlign.Center) Alignment.Center else Alignment.CenterStart,
            ) {
                if (value.isEmpty() && hint.isNotEmpty()) {
                    Text(hint, style = style.copy(textAlign = align), color = c.ink2.copy(alpha = 0.55f), maxLines = 1, modifier = Modifier.fillMaxWidth())
                }
                inner()
            }
        },
    )
}

/** Toggle chip used for filters and multi-select. */
@Composable
fun ToggleChip(text: String, selected: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val c = StackUpTheme.colors
    Box(
        modifier.heightIn(min = 40.dp).clip(Dimens.chipShape)
            .background(if (selected) c.selected else androidx.compose.ui.graphics.Color.Transparent)
            .border(Dimens.stroke, if (selected) c.selected else c.outline, Dimens.chipShape)
            .toggleable(selected, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = StackUpTheme.type.button.copy(fontSize = androidx.compose.ui.unit.TextUnit(14f, androidx.compose.ui.unit.TextUnitType.Sp)), color = if (selected) c.onSelected else c.ink)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.padding(top = 18.dp, bottom = 8.dp), style = StackUpTheme.type.label, color = StackUpTheme.colors.ink2)

@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    dismiss: String = "Cancel",
) {
    val c = StackUpTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = Dimens.cardShape,
        title = { Text(title, style = StackUpTheme.type.h2, color = c.ink) },
        text = { Text(body, style = StackUpTheme.type.body, color = c.ink2) },
        confirmButton = { StackButton(confirm, onConfirm, kind = if (destructive) ButtonKind.Coral else ButtonKind.Primary) },
        dismissButton = { StackButton(dismiss, onDismiss, kind = ButtonKind.Quiet) },
    )
}

/** Dialog with one text field (names, notes, rest seconds). */
@Composable
fun TextDialog(
    title: String,
    initial: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    hint: String = "",
    keyboard: KeyboardType = KeyboardType.Text,
    multiline: Boolean = false,
    note: String? = null,
) {
    val c = StackUpTheme.colors
    var text by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = Dimens.cardShape,
        title = { Text(title, style = StackUpTheme.type.h2, color = c.ink) },
        text = {
            androidx.compose.foundation.layout.Column {
                StackField(text, { text = it }, Modifier.fillMaxWidth(), hint = hint, label = title, keyboard = keyboard, singleLine = !multiline, minHeight = if (multiline) 110.dp else Dimens.touch)
                if (note != null) Text(note, Modifier.padding(top = 8.dp), style = StackUpTheme.type.small, color = c.ink2)
            }
        },
        confirmButton = { StackButton("Save", { onSave(text) }, kind = ButtonKind.Primary) },
        dismissButton = { StackButton("Cancel", onDismiss, kind = ButtonKind.Quiet) },
    )
}

@Composable
fun Gap(h: Dp = 12.dp) = Spacer(Modifier.size(h))

@Composable
fun RowScope.Fill() = Spacer(Modifier.weight(1f))

@Composable
fun StatBlock(value: String, label: String, modifier: Modifier = Modifier) {
    val c = StackUpTheme.colors
    androidx.compose.foundation.layout.Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(value, style = StackUpTheme.type.numberL, color = c.ink, maxLines = 1)
        Text(label, style = StackUpTheme.type.small, color = c.ink2, maxLines = 1)
    }
}

@Composable
fun ClickRow(onClick: () -> Unit, modifier: Modifier = Modifier, label: String? = null, content: @Composable RowScope.() -> Unit) =
    Row(
        modifier.fillMaxWidth().heightIn(min = Dimens.touch).clickable(onClickLabel = label, onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )

@Composable
fun Hspace(w: Dp) = Spacer(Modifier.width(w))
